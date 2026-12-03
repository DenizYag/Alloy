package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (10, 11): Texte des Reiters „Lernzeit“ im Lern-Planer (Heatmap und beste Lernzeiten). */
public final class LernzeitText {

    public static final String REITER = "Lernzeit";
    public static final String HEATMAP = "Lernzeit im Semester";
    public static final String HEATMAP_TIPP = "Jedes Feld ist ein Tag des laufenden Semesters, eine Spalte eine Woche (oben Montag). Je kräftiger "
            + "die Farbe, desto mehr Lernzeit: abgehakte Lerneinheiten und freie Lernzeit aus dem Lern-Timer und den Karteikarten.";
    public static final String KENNZAHL_GESAMT = "Gesamt im Semester";
    public static final String KENNZAHL_SCHNITT = "Ø pro Lerntag";
    public static final String KENNZAHL_ZEIT = "Beste Tageszeit";
    public static final String KENNZAHL_TAG = "Bester Wochentag";
    public static final String VORSCHLAG_TITEL = "Vorschlag für den Wochenplan";
    public static final String WENIGER = "Weniger";
    public static final String MEHR = "Mehr";
    public static final String BESTE = "Beste Lernzeiten";
    public static final String TAGESZEIT = "Nach Tageszeit";
    public static final String WOCHENTAG = "Nach Wochentag";
    public static final String NOCH_NICHTS = "Noch keine Lernzeit in diesem Semester. Hake Lerneinheiten ab oder miss deine Zeit mit dem Lern-Timer.";

    private static final String[] KURZ = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
    private static final String[] ADVERB = {"montags", "dienstags", "mittwochs", "donnerstags", "freitags", "samstags", "sonntags"};
    private static final String[] NAME = {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private LernzeitText() {
    }

    public static String wochentagKurz(DayOfWeek tag) {
        return KURZ[tag.getValue() - 1];
    }

    /** Tooltip eines Heatmap-Felds. */
    public static String feld(LocalDate datum, int minuten) {
        return wochentagKurz(datum.getDayOfWeek()) + ", " + TAG.format(datum) + ": " + minuten(minuten);
    }

    /** „45 Minuten“, „1 Std. 30 Min.“. */
    public static String minuten(int minuten) {
        return minuten < 60 ? minuten + (minuten == 1 ? " Minute" : " Minuten")
                : minuten / 60 + " Std." + (minuten % 60 == 0 ? "" : " " + minuten % 60 + " Min.");
    }

    /** Der kurze Monatsname über der Heatmap, etwa „Okt“. */
    public static String monatKurz(java.time.Month monat) {
        return monat.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.GERMAN).replace(".", "");
    }

    /** Der ganze Wochentag, etwa „Dienstag“. */
    public static String wochentag(DayOfWeek tag) {
        return NAME[tag.getValue() - 1];
    }

    /** Zusatz der Karte „Gesamt“: „an 12 Lerntagen“. */
    public static String lerntage(int tage) {
        return "an " + tage + (tage == 1 ? " Lerntag" : " Lerntagen");
    }

    /** „Du lernst am meisten dienstags abends.“ */
    public static String aussage(DayOfWeek tag, Lernzeitauswertung.Tageszeit zeit) {
        return "Du lernst am meisten " + ADVERB[tag.getValue() - 1] + " " + zeit.adverb() + ".";
    }

    /** Der Vorschlag für den Wochenplan. */
    public static String vorschlag(DayOfWeek tag, Lernzeitauswertung.Tageszeit zeit) {
        return "Leg feste Lerneinheiten im Wochenplan auf " + NAME[tag.getValue() - 1] + " " + zeit.anzeige()
                + ", dort lernst du bisher am meisten.";
    }
}
