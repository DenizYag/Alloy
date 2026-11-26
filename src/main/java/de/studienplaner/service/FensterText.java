package de.studienplaner.service;

/** Runde 10: Texte der eigenen Titelleiste und der Fußzeile. Die Version steht nur hier (und in der pom.xml, geprüft von FensterTextTest). */
public final class FensterText {

    /** Runde 11: der sichtbare Name der App (Fenstertitel, Taskleiste, Meldungen); Dateinamen und Datenordner heißen weiter studienplaner. */
    public static final String NAME = "Alloy";
    public static final String VERSION = "0.10.0";
    public static final String MINIMIEREN = "Minimieren";
    public static final String SCHLIESSEN = "Schließen";

    private FensterText() {
    }

    public static String version() {
        return "Version " + VERSION;
    }

    public static String profile(int anzahl) {
        return "Gespeicherte Profile: " + anzahl;
    }
}
