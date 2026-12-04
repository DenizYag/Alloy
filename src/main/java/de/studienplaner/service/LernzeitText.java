package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (10, 11): Texte des Reiters „Lernzeit“ im Lern-Planer (Heatmap und beste Lernzeiten). */
public final class LernzeitText {

    public static final String REITER = Sprache.t("Lernzeit", "Study time");
    public static final String HEATMAP = Sprache.t("Lernzeit im Semester", "Study time this semester");
    public static final String HEATMAP_TIPP = Sprache.t("Jedes Feld ist ein Tag des laufenden Semesters, eine Spalte eine Woche (oben Montag). Je kräftiger "
            + "die Farbe, desto mehr Lernzeit: abgehakte Lerneinheiten und freie Lernzeit aus dem Lern-Timer und den Karteikarten.",
            "Each square is a day of the current semester, each column a week (Monday at the top). The stronger "
            + "the color, the more study time: checked-off study sessions and free study time from the study timer and flashcards.");
    public static final String KENNZAHL_GESAMT = Sprache.t("Gesamt im Semester", "Total this semester");
    public static final String KENNZAHL_SCHNITT = Sprache.t("Ø pro Lerntag", "Avg. per study day");
    public static final String KENNZAHL_ZEIT = Sprache.t("Beste Tageszeit", "Best time of day");
    public static final String KENNZAHL_TAG = Sprache.t("Bester Wochentag", "Best weekday");
    public static final String VORSCHLAG_TITEL = Sprache.t("Vorschlag für den Wochenplan", "Suggestion for the weekly plan");
    public static final String WENIGER = Sprache.t("Weniger", "Less");
    public static final String MEHR = Sprache.t("Mehr", "More");
    public static final String TAGESZEIT = Sprache.t("Nach Tageszeit", "By time of day");
    public static final String WOCHENTAG = Sprache.t("Nach Wochentag", "By weekday");
    public static final String NOCH_NICHTS = Sprache.t("Noch keine Lernzeit in diesem Semester. Hake Lerneinheiten ab oder miss deine Zeit mit dem Lern-Timer.",
            "No study time this semester yet. Check off study sessions or track your time with the study timer.");

    private static final String[] KURZ = Sprache.englisch() ? new String[] {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}
            : new String[] {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
    private static final String[] NAME = Sprache.englisch() ? new String[] {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"}
            : new String[] {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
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
        if (Sprache.englisch()) {
            return minuten < 60 ? minuten + (minuten == 1 ? " minute" : " minutes")
                    : minuten / 60 + " hr" + (minuten % 60 == 0 ? "" : " " + minuten % 60 + " min");
        }
        return minuten < 60 ? minuten + (minuten == 1 ? " Minute" : " Minuten")
                : minuten / 60 + " Std." + (minuten % 60 == 0 ? "" : " " + minuten % 60 + " Min.");
    }

    /** Der kurze Monatsname über der Heatmap, etwa „Okt“. */
    public static String monatKurz(java.time.Month monat) {
        return monat.getDisplayName(java.time.format.TextStyle.SHORT, Sprache.locale()).replace(".", "");
    }

    /** Der ganze Wochentag, etwa „Dienstag“. */
    public static String wochentag(DayOfWeek tag) {
        return NAME[tag.getValue() - 1];
    }

    /** Zusatz der Karte „Gesamt“: „an 12 Lerntagen“. */
    public static String lerntage(int tage) {
        return Sprache.englisch() ? "on " + tage + (tage == 1 ? " study day" : " study days") : "an " + tage + (tage == 1 ? " Lerntag" : " Lerntagen");
    }

    /** Der Vorschlag für den Wochenplan. */
    public static String vorschlag(DayOfWeek tag, Lernzeitauswertung.Tageszeit zeit) {
        return Sprache.englisch() ? "Schedule fixed study sessions in the weekly plan on " + NAME[tag.getValue() - 1] + " " + zeit.anzeige()
                + ", when you study the most so far."
                : "Leg feste Lerneinheiten im Wochenplan auf " + NAME[tag.getValue() - 1] + " " + zeit.anzeige()
                + ", dort lernst du bisher am meisten.";
    }
}
