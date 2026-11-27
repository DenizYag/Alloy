package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Phase 2 (A2): die Erfolge (rein, ohne JavaFX und Spring). Aus Kennzahlen folgt, welche Abzeichen erreicht sind; ein einmal erreichtes
 * (gemerkt mit Datum) bleibt erreicht. Nur Abzeichen sichtbarer Bereiche stehen in der Liste.
 */
public final class Erfolge {

    public enum Art { KLAUSUR, LP, LERNEN, SERIE, BUDGET }

    /** Jedes Abzeichen mit seiner Art und seinem Ziel (Klausuren, Prozent, Stunden, Tage, Monate). */
    public enum Erfolg {
        ERSTE_KLAUSUR(Art.KLAUSUR, 1), LP_25(Art.LP, 25), LP_50(Art.LP, 50), LP_75(Art.LP, 75), LP_100(Art.LP, 100),
        LERNEN_10(Art.LERNEN, 10), LERNEN_50(Art.LERNEN, 50), LERNEN_100(Art.LERNEN, 100),
        SERIE_7(Art.SERIE, 7), SERIE_30(Art.SERIE, 30), BUDGET_MONAT(Art.BUDGET, 1);

        public final Art art;
        public final int ziel;

        Erfolg(Art art, int ziel) {
            this.art = art;
            this.ziel = ziel;
        }
    }

    /**
     * @param studium     Bereich Studium sichtbar und ein Studium angelegt
     * @param lernen      Lern-Planer oder Lern-Timer sichtbar
     * @param finanzen    Finanzen sichtbar
     * @param budgetMonat ein abgeschlossener Monat mit Budgets, in dem keins überschritten ist
     */
    public record Kennzahlen(boolean studium, int bestandeneKlausuren, int erreichteLp, int gesamtLp,
                             boolean lernen, int lernMinuten, int serie, int serieRekord, boolean finanzen, boolean budgetMonat) { }

    /** @param neu erreicht, aber noch nicht gemerkt (die Meldung kommt beim nächsten Menü-Aufbau) */
    public record Abzeichen(Erfolg erfolg, String titel, boolean erreicht, LocalDate datum, String rest, boolean neu) { }

    private Erfolge() {
    }

    public static List<Abzeichen> auswerten(Kennzahlen k, Map<Erfolg, LocalDate> gemerkt, LocalDate heute) {
        List<Abzeichen> liste = new ArrayList<>();
        for (Erfolg e : Erfolg.values()) {
            if (!sichtbar(e.art, k)) {
                continue;
            }
            LocalDate datum = gemerkt.get(e);
            boolean jetzt = erreicht(e, k);
            boolean erreicht = datum != null || jetzt;
            liste.add(new Abzeichen(e, MotivationText.erfolgTitel(e), erreicht, datum != null ? datum : jetzt ? heute : null,
                    erreicht ? null : rest(e, k), datum == null && jetzt));
        }
        return liste;
    }

    private static boolean sichtbar(Art art, Kennzahlen k) {
        return switch (art) {
            case KLAUSUR, LP -> k.studium();
            case LERNEN, SERIE -> k.lernen();
            case BUDGET -> k.finanzen();
        };
    }

    static boolean erreicht(Erfolg e, Kennzahlen k) {
        return switch (e.art) {
            case KLAUSUR -> k.bestandeneKlausuren() >= e.ziel;
            case LP -> k.gesamtLp() > 0 && (long) k.erreichteLp() * 100 >= (long) e.ziel * k.gesamtLp();
            case LERNEN -> k.lernMinuten() >= e.ziel * 60;
            case SERIE -> k.serieRekord() >= e.ziel;
            case BUDGET -> k.budgetMonat();
        };
    }

    private static String rest(Erfolg e, Kennzahlen k) {
        return switch (e.art) {
            case KLAUSUR -> MotivationText.nochKlausur();
            case LP -> MotivationText.nochLp((int) Math.ceil(e.ziel * k.gesamtLp() / 100.0) - k.erreichteLp());
            case LERNEN -> MotivationText.nochStunden(e.ziel * 60 - k.lernMinuten());
            case SERIE -> MotivationText.nochTage(e.ziel - k.serie());
            case BUDGET -> MotivationText.NOCH_BUDGET;
        };
    }
}
