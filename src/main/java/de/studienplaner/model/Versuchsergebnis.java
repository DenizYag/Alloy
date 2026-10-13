package de.studienplaner.model;

/**
 * Ergebnis eines einzelnen Prüfungsversuchs.
 */
public enum Versuchsergebnis {
    // Eingeplant, aber noch kein Ergebnis.
    GEPLANT("Geplant"),
    BESTANDEN("Bestanden"),
    NICHT_BESTANDEN("Nicht bestanden");

    private final String anzeigename;

    Versuchsergebnis(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
