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
        return "Verfügbar ab";
    }

    /** Das Ende des Zeitfensters: "Frist bis" beim Online-Test, sonst "Abgabe bis". */
    public static String fristName(KalenderArt art) {
        return art == KalenderArt.ONLINE_TEST ? "Frist bis" : "Abgabe bis";
    }

    /** Der Haken, der die Frist einer wöchentlichen Aufgabe einschaltet. */
    public static String mitFristName(KalenderArt art) {
        return art == KalenderArt.ONLINE_TEST ? "Mit Frist" : "Mit Abgabefrist";
    }

    /** Kurzer Hilfetext zur Art, in einfachen Worten (leer bei Klausur: Sie ist keine wählbare Art). */
    public static String hilfe(KalenderArt art) {
        return switch (art) {
            case VORLESUNG, UEBUNG -> "Ein fester Termin mit Uhrzeit, meist jede Woche.";
            case ARBEIT -> "Deine Arbeitszeiten, zum Beispiel Dienstag 09:00–15:00.";
            case SONSTIGES_TERMIN -> "Ein Termin, der zu keiner anderen Art passt.";
            case SPORT -> "Dein eigener Sporttermin. Er zählt als Pause zwischen zwei Lerneinheiten.";
            case LERNEINHEIT -> LernplanText.HILFE_LERNEINHEIT;
            case UEBUNGSBLATT -> "Ein Aufgabenblatt mit Start und Abgabefrist, einmalig oder jede Woche.";
            case ONLINE_TEST -> "Ein Test im Netz mit Zeitfenster und Frist, einmalig oder jede Woche.";
            case FOLIEN -> "Vorlesungsfolien, die du bis zu einer Frist durcharbeiten willst, einmalig oder jede Woche.";
            case HAUSARBEIT -> "Eine Abgabe mit Frist.";
            case PRAESENTATION -> "Ein Vortrag mit Frist.";
            case SONSTIGE_FRIST -> "Eine Frist, die zu keiner anderen Art passt.";
            case LEHRVERANSTALTUNG -> "Ein Termin aus dem Kalender-Import (ICS).";
            case MOODLE_FRIST -> "Eine Frist aus dem Kalender-Import (ICS).";
            case KLAUSUR -> "";
        };
    }
}
