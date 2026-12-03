package de.studienplaner.service;

/** Runde 10: Texte der eigenen Titelleiste und der Fußzeile. Die Version steht nur hier (und in der pom.xml, geprüft von FensterTextTest). */
public final class FensterText {

    /** Runde 11: der sichtbare Name der App (Fenstertitel, Taskleiste, Meldungen); Dateinamen und Datenordner heißen weiter studienplaner. */
    public static final String NAME = "Alloy";
    public static final String VERSION = "0.16.0";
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

    // Runde 11 (Prüfung 26.11.): Startkarte
    public static final String UNTERTITEL = "All your life’s elements, forged into one.";
    public static final String START_DATEN = "Daten werden geöffnet";
    public static final String START_OBERFLAECHE = "Oberfläche wird vorbereitet";
    public static final String START_FERTIG = "Fertig";

    /** Prozent des Ladebalkens, „0 %“ bis „100 %“. */
    public static String prozent(double anteil) {
        return Math.round(Math.max(0, Math.min(1, anteil)) * 100) + " %";
    }

    /** Was gerade passiert: bis die Datenbank steht (Zwischenstand 0,75), dann der Aufbau der Oberfläche. */
    public static String startStatus(double meilenstein, boolean fertig) {
        return fertig ? START_FERTIG : meilenstein >= 0.75 ? START_OBERFLAECHE : START_DATEN;
    }

    // Runde 16 (C1): gemeinsame Knöpfe der Fenster
    public static final String SPEICHERN = "Speichern";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String UEBERNEHMEN = "Übernehmen";
    public static final String ZURUECKSETZEN = "Zurücksetzen";
    public static final String HINZUFUEGEN = "Hinzufügen";
    public static final String OEFFNEN = "Öffnen";
}
