package de.studienplaner.service;

import java.math.BigDecimal;

/** Phase 2 (Gruppe A): alle Texte von Lern-Serie, Erfolgen, Wochenrückblick und nächstem Schritt. Texte mit Zahlen sind Methoden. */
public final class MotivationText {

    private MotivationText() {
    }

    // ---------- Lern-Serie

    public static String serie(int tage) {
        return "🔥 " + tage + (tage == 1 ? " Tag" : " Tage") + " Lern-Serie";
    }

    public static String serieTooltip(int rekord, boolean heuteErfuellt) {
        return "Tage in Folge mit einer erledigten Lerneinheit oder mindestens " + LernSerie.MIN_MINUTEN + " Minuten Lernzeit. Rekord: "
                + rekord + (rekord == 1 ? " Tag." : " Tage.") + (heuteErfuellt ? "" : " Lerne heute, damit die Serie weiterläuft.");
    }

    // ---------- Erfolge

    public static final String ERFOLGE = "Erfolge";
    public static final String NOCH_BUDGET = "noch kein Monat im Budget";

    public static String erfolgTitel(Erfolge.Erfolg e) {
        return switch (e.art) {
            case KLAUSUR -> "Erste Klausur bestanden";
            case LP -> e.ziel == 100 ? "Studium geschafft" : e.ziel + " % geschafft";
            case LERNEN -> e.ziel + " Stunden gelernt";
            case SERIE -> e.ziel + " Tage in Folge";
            case BUDGET -> "Erster Monat im Budget";
        };
    }

    public static String erreichtAm(java.time.LocalDate tag) {
        return "erreicht am " + datum(tag);
    }

    private static String datum(java.time.LocalDate tag) {
        return tag.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    public static String nochKlausur() {
        return "noch 1 Klausur";
    }

    public static String nochLp(int lp) {
        return "noch " + Math.max(1, lp) + " " + Leistungseinheit.name();
    }

    public static String nochStunden(int minuten) {
        return "noch " + ArbeitRechnung.stundenText(Math.max(1, minuten));
    }

    public static String nochTage(int tage) {
        return "noch " + Math.max(1, tage) + (tage <= 1 ? " Tag" : " Tage");
    }

    /** Die Meldung beim Menü-Aufbau: ein neuer Erfolg mit Namen, mehrere mit Anzahl. */
    public static String neueErfolge(java.util.List<String> titel) {
        return titel.size() == 1 ? "Neuer Erfolg: " + titel.get(0) + ". Alle Erfolge stehen unter Profil bearbeiten."
                : titel.size() + " neue Erfolge. Alle Erfolge stehen unter Profil bearbeiten.";
    }

    // ---------- Wochenrückblick

    public static final String WOCHE_TITEL = "Deine Woche";
    public static final String SCHLIESSEN = "Schließen";
    public static final String LERNZEIT = "Gelernt";
    public static final String ERLEDIGT = "Erledigt";
    public static final String ARBEIT = "Gearbeitet";
    public static final String AUSGABEN = "Ausgaben";

    public static String wocheUntertitel(java.time.LocalDate von, java.time.LocalDate bis) {
        return "Letzte Woche, " + datum(von) + " bis " + datum(bis) + ", im Vergleich zur Woche davor.";
    }

    public static String erledigt(int anzahl) {
        return anzahl + (anzahl == 1 ? " Aufgabe oder Lerneinheit" : " Aufgaben und Lerneinheiten");
    }

    public static String ausgaben(BigDecimal ausgaben, BigDecimal budget) {
        return ArbeitRechnung.geld(ausgaben) + (budget == null || budget.signum() <= 0 ? "" : " von " + ArbeitRechnung.geld(budget) + " Budget");
    }

    /** „▲ 2,50 h mehr als in der Vorwoche“; der Unterschied ist schon als Text gebaut. */
    public static String vergleich(int vorzeichen, String unterschied) {
        return vorzeichen == 0 ? "= wie in der Vorwoche"
                : (vorzeichen > 0 ? "▲ " : "▼ ") + unterschied + (vorzeichen > 0 ? " mehr" : " weniger") + " als in der Vorwoche";
    }

    // ---------- Nächster Schritt

    public static final String ALLES_ERLEDIGT = "Alles erledigt 🎉";
    public static final String SCHRITT_TOOLTIP = "Dein nächster Schritt: das Wichtigste, was gerade offen ist. Klick führt hin.";

    public static String ueberfaellig(int anzahl) {
        return "▶ " + anzahl + (anzahl == 1 ? " Lerneinheit ist überfällig" : " Lerneinheiten sind überfällig");
    }

    public static String klausurOhnePlan(String modul, int tage) {
        return "▶ " + modul + (tage == 0 ? " heute" : tage == 1 ? " morgen" : " in " + tage + " Tagen") + ": Lernplan anlegen";
    }

    public static String einsaetzeOhneStatus(int anzahl) {
        return "▶ " + (anzahl == 1 ? "Einsatz von gestern: Status setzen" : anzahl + " Einsätze von gestern: Status setzen");
    }

    public static String lohnOffen(int anzahl) {
        return "▶ " + (anzahl == 1 ? "Lohn oder Gehalt noch offen" : anzahl + "-mal Lohn oder Gehalt noch offen");
    }
}
