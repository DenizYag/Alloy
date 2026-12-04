package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Ergebnis eines einzelnen Prüfungsversuchs.
 */
public enum Versuchsergebnis {
    // Eingeplant, aber noch kein Ergebnis.
    GEPLANT(Sprache.t("Geplant", "Planned")),
    BESTANDEN(Sprache.t("Bestanden", "Passed")),
    NICHT_BESTANDEN(Sprache.t("Nicht bestanden", "Failed"));

    private final String anzeigename;

    Versuchsergebnis(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
