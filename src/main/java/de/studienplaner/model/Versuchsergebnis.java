package de.studienplaner.model;

/**
 * Ergebnis eines einzelnen Prüfungsversuchs.
 */
public enum Versuchsergebnis {
    // Eingeplant, aber noch kein Ergebnis.
    GEPLANT("geplant"),
    BESTANDEN("bestanden"),
    NICHT_BESTANDEN("nicht bestanden");

    private final String anzeigename;

    Versuchsergebnis(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
