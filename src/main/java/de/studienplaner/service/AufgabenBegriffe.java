package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;

/**
 * Reine Texte der Aufgaben-Arten (Übungsblatt, Online-Test, Folien, Hausarbeit, Präsentation, Sonstige Frist), damit das
 * Formular nicht für jede Art feste Wörter enthält: Bei einem Übungsblatt gibt man etwas ab ("Abgabe bis"), bei einem
 * Online-Test gilt eine Frist ("Frist bis"). Eine neue Art braucht hier höchstens eine Zeile.
 */
public final class AufgabenBegriffe {

    private AufgabenBegriffe() {
    }

    /** Der Beginn des Zeitfensters: bei allen Aufgaben "Verfügbar ab". */
    public static String verfuegbarName(KalenderArt art) {
        return Sprache.t("Verfügbar ab", "Available from");
    }

    /** Das Ende des Zeitfensters: "Frist bis" beim Online-Test, sonst "Abgabe bis". */
    public static String fristName(KalenderArt art) {
        return art == KalenderArt.ONLINE_TEST ? Sprache.t("Frist bis", "Deadline until") : Sprache.t("Abgabe bis", "Due by");
    }

    /** Der Haken, der die Frist einer wöchentlichen Aufgabe einschaltet. */
    public static String mitFristName(KalenderArt art) {
        return art == KalenderArt.ONLINE_TEST ? Sprache.t("Mit Frist", "With deadline") : Sprache.t("Mit Abgabefrist", "With due date");
    }

    /** Kurzer Hilfetext zur Art, in einfachen Worten (leer bei Klausur: Sie ist keine wählbare Art). */
    public static String hilfe(KalenderArt art) {
        return switch (art) {
            case VORLESUNG, UEBUNG -> Sprache.t("Ein fester Termin mit Uhrzeit, meist jede Woche.", "A fixed event with a time, usually every week.");
            case ARBEIT -> Sprache.t("Deine Arbeitszeiten, zum Beispiel Dienstag 09:00–15:00.", "Your working hours, for example Tuesday 09:00–15:00.");
            case SONSTIGES_TERMIN -> Sprache.t("Ein Termin, der zu keiner anderen Art passt.", "An event that fits no other type.");
            case SPORT -> Sprache.t("Dein eigener Sporttermin. Er zählt als Pause zwischen zwei Lerneinheiten.",
                    "Your own sport session. It counts as a break between two study sessions.");
            case LERNEINHEIT -> LernplanText.HILFE_LERNEINHEIT;
            case UEBUNGSBLATT -> Sprache.t("Ein Aufgabenblatt mit Start und Abgabefrist, einmalig oder jede Woche.",
                    "An assignment sheet with a start and a due date, once or every week.");
            case ONLINE_TEST -> Sprache.t("Ein Test im Netz mit Zeitfenster und Frist, einmalig oder jede Woche.",
                    "An online test with a time window and a deadline, once or every week.");
            case FOLIEN -> Sprache.t("Vorlesungsfolien, die du bis zu einer Frist durcharbeiten willst, einmalig oder jede Woche.",
                    "Lecture slides you want to work through by a deadline, once or every week.");
            case HAUSARBEIT -> Sprache.t("Eine Abgabe mit Frist.", "A submission with a deadline.");
            case PRAESENTATION -> Sprache.t("Ein Vortrag mit Frist.", "A talk with a deadline.");
            case SONSTIGE_FRIST -> Sprache.t("Eine Frist, die zu keiner anderen Art passt.", "A deadline that fits no other type.");
            case LEHRVERANSTALTUNG -> Sprache.t("Ein Termin aus dem Kalender-Import (ICS).", "An event from the calendar import (ICS).");
            case MOODLE_FRIST -> Sprache.t("Eine Frist aus dem Kalender-Import (ICS).", "A deadline from the calendar import (ICS).");
            case KLAUSUR -> "";
        };
    }
}
