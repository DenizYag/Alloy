package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Runde 13 (P4): die Texte der Menü-Box „Dieses Semester“ und des gleichnamigen Filters der Modulseite; Texte mit Zahlen sind Methoden. */
public final class SemesterBoxText {

    private SemesterBoxText() {
    }

    public static final String TITEL = "Dieses Semester";
    public static final String KEINE_MODULE = "Noch keine Module in diesem Semester eingeplant.";
    public static final String ZUM_PLANER = "Zum Klausur-Planer ›";
    public static final String ERHOEHEN = "Erhöhen";
    /** Runde 13c: Link bei einem Modul ohne Prüfungstermin (öffnet den Klausur-Planer mit dem Modul). */
    public static final String TERMIN_EINTRAGEN = "Termin eintragen ›";
    public static final String TERMIN_EINTRAGEN_TIPP = "Öffnet den Klausur-Planer mit diesem Modul.";
    /** Filter der Modulseite. */
    public static final String FILTER = "Nur dieses Semester";
    public static final String FILTER_TIPP = "Zeigt nur Module mit einem Versuch im aktuellen Semester.";
    public static final String FILTER_LEER = "Kein Modul hat einen Versuch in diesem Semester.";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");

    /** Runde 13c: der Hinweis in einer Zeile; der ganze Satz ({@link ProfilText#neuesSemester}) steht im Tooltip. */
    public static String neuesSemester(int vorschlag) {
        return "Neues Semester: auf " + vorschlag + " erhöhen?";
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
        return bereich == null ? name : name + "\nBereich: " + bereich;
    }

    /** Der Link unter der Liste, wenn nicht alle Module in die Box passen. */
    public static String weitere(int anzahl) {
        return "+" + anzahl + " weitere ›";
    }
}
