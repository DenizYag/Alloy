package de.studienplaner.service;

/**
 * Runde 10: Texte der eigenen Titelleiste und der Fußzeile. Die Version steht nur hier (und in der pom.xml, geprüft von FensterTextTest).
 * Runde 17: Vorbild für die Übersetzung, jeder Text über {@link Sprache#t} (Muster in docs/SPRACHE.md).
 */
public final class FensterText {

    /** Runde 11: der sichtbare Name der App (Fenstertitel, Taskleiste, Meldungen); Dateinamen und Datenordner heißen weiter studienplaner. */
    public static final String NAME = "Alloy";
    public static final String VERSION = "0.17.0";
    public static final String MINIMIEREN = Sprache.t("Minimieren", "Minimize");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");

    private FensterText() {
    }

    public static String version() {
        return "Version " + VERSION; // in beiden Sprachen gleich
    }

    public static String profile(int anzahl) {
        return Sprache.t("Gespeicherte Profile: ", "Saved profiles: ") + anzahl;
    }

    // Runde 11 (Prüfung 26.11.): Startkarte; der Untertitel ist in beiden Sprachen englisch
    public static final String UNTERTITEL = "All your life’s elements, forged into one.";
    public static final String START_DATEN = Sprache.t("Daten werden geöffnet", "Opening data");
    public static final String START_OBERFLAECHE = Sprache.t("Oberfläche wird vorbereitet", "Preparing the interface");
    public static final String START_FERTIG = Sprache.t("Fertig", "Done");

    /** Prozent des Ladebalkens, „0 %“ bis „100 %“ (englisch ohne Leerzeichen: „100%“). */
    public static String prozent(double anteil) {
        return Math.round(Math.max(0, Math.min(1, anteil)) * 100) + Sprache.t(" %", "%");
    }

    /** Was gerade passiert: bis die Datenbank steht (Zwischenstand 0,75), dann der Aufbau der Oberfläche. */
    public static String startStatus(double meilenstein, boolean fertig) {
        return fertig ? START_FERTIG : meilenstein >= 0.75 ? START_OBERFLAECHE : START_DATEN;
    }

    // Runde 16 (C1): gemeinsame Knöpfe der Fenster
    public static final String SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String UEBERNEHMEN = Sprache.t("Übernehmen", "Apply");
    public static final String ZURUECKSETZEN = Sprache.t("Zurücksetzen", "Reset");
    public static final String HINZUFUEGEN = Sprache.t("Hinzufügen", "Add");
    public static final String OEFFNEN = Sprache.t("Öffnen", "Open");
}
