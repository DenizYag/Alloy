package de.studienplaner.service;

import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/**
 * Reine Logik (ohne JavaFX): Wie dringend ist eine Frist oder eine geplante Klausur? Stufen: UEBERFAELLIG (nicht
 * erledigt und das Ende liegt vor "jetzt"), HEUTE, MORGEN, BALD (in 2 bis 3 Tagen), SPAETER (ab 4 Tagen). Sie gilt für
 * Fristen (Aufgaben und Fristen mit Frist, also das Ende bzw. die einzelne Frist, nie der Start) und für Klausuren mit
 * Ergebnis GEPLANT. Einträge anderer Arten (feste Termine, Folien ohne Frist, Klausuren mit Ergebnis) haben keine
 * Dringlichkeit. Eine abgehakte (erledigte) Aufgabe oder Frist hat nie eine Dringlichkeit: weder ÜBERFÄLLIG noch eine
 * der anderen Stufen.
 * <p>
 * "Heute" zählt bis zur Fristzeit (bei Klausuren bis zum Beginn; ohne Uhrzeit der ganze Tag). Danach ist eine offene
 * Aufgabe oder Frist ÜBERFÄLLIG; eine vergangene Klausur hat keine Dringlichkeit mehr.
 */
public final class FristDringlichkeit {

    /** Wie dringend. */
    public enum Stufe { UEBERFAELLIG, HEUTE, MORGEN, BALD, SPAETER }

    /**
     * Die Dringlichkeit eines Eintrags.
     *
     * @param tage    Tage von jetzt bis zur Frist (0 = heute, bei ÜBERFÄLLIG negativ)
     * @param klausur true bei einer Klausur (Etikett "KLAUSUR"), sonst "FRIST"
     */
    public record Frist(Stufe stufe, long tage, boolean klausur) {

        /** ÜBERFÄLLIG, HEUTE und MORGEN stehen innerhalb eines Tages oben. */
        public boolean dringend() {
            return stufe == Stufe.UEBERFAELLIG || stufe == Stufe.HEUTE || stufe == Stufe.MORGEN;
        }

        /** Offen und das Ende liegt vor "jetzt". */
        public boolean ueberfaellig() {
            return stufe == Stufe.UEBERFAELLIG;
        }

        /** "ÜBERFÄLLIG", "⚠ FRIST HEUTE", "FRIST MORGEN", "FRIST IN 3 TAGEN" oder "FRIST" (bei Klausuren "KLAUSUR …"). */
        public String etikett() {
            String name = klausur ? Sprache.t("KLAUSUR", "EXAM") : Sprache.t("FRIST", "DEADLINE");
            return switch (stufe) {
                case UEBERFAELLIG -> Sprache.t("ÜBERFÄLLIG", "OVERDUE");
                case HEUTE -> "⚠ " + name + Sprache.t(" HEUTE", " TODAY");
                case MORGEN -> name + Sprache.t(" MORGEN", " TOMORROW");
                case BALD -> name + Sprache.t(" IN " + tage + " TAGEN", " IN " + tage + " DAYS");
                case SPAETER -> name;
            };
        }
    }

    private FristDringlichkeit() {
    }

    /**
     * Die Dringlichkeit eines Termins zum Zeitpunkt {@code jetzt}; null, wenn der Eintrag keine hat (andere Art,
     * Aufgabe erledigt, Klausur vorbei).
     */
    public static Frist von(KalenderTermin t, LocalDateTime jetzt) {
        LocalDateTime frist;
        boolean klausur = t.istKlausur();
        if (klausur) {
            if (t.klausur().ergebnis() != Versuchsergebnis.GEPLANT) {
                return null;
            }
            frist = t.ganztaegig() ? t.start().toLocalDate().atTime(LocalTime.MAX) : t.start();
            if (frist.isBefore(jetzt)) {
                return null; // vorbei: "heute" zählt nur bis zur Fristzeit
            }
        } else if (t.typ() != KalenderTyp.FESTER_TERMIN && t.ende() != null) {
            if (t.abgehakt()) {
                return null; // erledigt: keine Dringlichkeit, keine Warnung
            }
            frist = t.ende();
            if (frist.isBefore(jetzt)) {
                return new Frist(Stufe.UEBERFAELLIG, ChronoUnit.DAYS.between(jetzt.toLocalDate(), frist.toLocalDate()),
                        false);
            }
        } else {
            return null;
        }
        long tage = ChronoUnit.DAYS.between(jetzt.toLocalDate(), frist.toLocalDate());
        Stufe stufe = tage == 0 ? Stufe.HEUTE : tage == 1 ? Stufe.MORGEN : tage <= 3 ? Stufe.BALD : Stufe.SPAETER;
        return new Frist(stufe, tage, klausur);
    }
}
