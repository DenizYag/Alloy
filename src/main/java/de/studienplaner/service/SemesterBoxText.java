package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Runde 13 (P4): die Texte der Menü-Box „Dieses Semester“ und des gleichnamigen Filters der Modulseite; Texte mit Zahlen sind Methoden. */
public final class SemesterBoxText {

    private SemesterBoxText() {
    }

    public static final String TITEL = Sprache.t("Dieses Semester", "This semester");
    public static final String KEINE_MODULE = Sprache.t("Noch keine Module in diesem Semester eingeplant.", "No modules planned for this semester yet.");
    public static final String ZUM_PLANER = Sprache.t("Zum Klausur-Planer ›", "To exam planner ›");
    public static final String ERHOEHEN = Sprache.t("Erhöhen", "Advance");
    /** Runde 13c: Link bei einem Modul ohne Prüfungstermin (öffnet den Klausur-Planer mit dem Modul). */
    public static final String TERMIN_EINTRAGEN = Sprache.t("Termin eintragen ›", "Add date ›");
    public static final String TERMIN_EINTRAGEN_TIPP = Sprache.t("Öffnet den Klausur-Planer mit diesem Modul.", "Opens the exam planner with this module.");
    /** Filter der Modulseite. */
    public static final String FILTER = Sprache.t("Nur dieses Semester", "This semester only");
    public static final String FILTER_TIPP = Sprache.t("Zeigt nur Module mit einem Versuch im aktuellen Semester.",
            "Shows only modules with an attempt in the current semester.");
    public static final String FILTER_LEER = Sprache.t("Kein Modul hat einen Versuch in diesem Semester.", "No module has an attempt in this semester.");

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern(Sprache.t("dd.MM.", "dd/MM"));

    /** Runde 13c: der Hinweis in einer Zeile; der ganze Satz ({@link ProfilText#neuesSemester}) steht im Tooltip. */
    public static String neuesSemester(int vorschlag) {
        return Sprache.englisch() ? "New semester: raise to " + vorschlag + "?" : "Neues Semester: auf " + vorschlag + " erhöhen?";
    }

    /** Runde 13c: der Tag in der Badge, „10.02.“. */
    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }

    /** Runde 13c: der Rest in der Badge, „in 76 Tagen“. */
    public static String rest(LocalDate datum, LocalDate heute) {
        return KlausurService.resttageText(ChronoUnit.DAYS.between(heute, datum));
    }

    /** Runde 15: Tooltip des Kürzel-Chips: voller Modulname, darunter der Bereich (falls es einen gibt). */
    public static String modulTipp(String name, String bereich) {
        return bereich == null ? name : name + Sprache.t("\nBereich: ", "\nArea: ") + bereich;
    }

    /** Der Link unter der Liste, wenn nicht alle Module in die Box passen. */
    public static String weitere(int anzahl) {
        return Sprache.englisch() ? "+" + anzahl + " more ›" : "+" + anzahl + " weitere ›";
    }
}
