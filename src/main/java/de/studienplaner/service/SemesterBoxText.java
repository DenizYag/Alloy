package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Runde 13 (P4): die Texte der Menü-Box „Dieses Semester“ und des gleichnamigen Filters der Modulseite; Texte mit Zahlen sind Methoden. */
public final class SemesterBoxText {

    private SemesterBoxText() {
    }

    public static final String TITEL = "Dieses Semester";
    public static final String KEIN_TERMIN = "noch kein Termin";
    public static final String KEINE_MODULE = "Noch keine Module in diesem Semester eingeplant.";
    public static final String ZUM_PLANER = "Zum Klausur-Planer ›";
    public static final String ERHOEHEN = "Erhöhen";
    /** Filter der Modulseite. */
    public static final String FILTER = "Nur dieses Semester";
    public static final String FILTER_TIPP = "Zeigt nur Module mit einem Versuch im aktuellen Semester.";
    public static final String FILTER_LEER = "Kein Modul hat einen Versuch in diesem Semester.";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");

    /** „10.02. · in 76 Tagen“; ohne Datum „noch kein Termin“. */
    public static String termin(LocalDate datum, LocalDate heute) {
        return datum == null ? KEIN_TERMIN : datum.format(TAG) + " · " + KlausurService.resttageText(ChronoUnit.DAYS.between(heute, datum));
    }

    /** Der Link unter der Liste, wenn nicht alle Module in die Box passen. */
    public static String weitere(int anzahl) {
        return "+" + anzahl + " weitere ›";
    }
}
