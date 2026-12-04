package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Bearbeitungsstand eines Moduls.
 */
public enum ModulStatus {
    OFFEN(Sprache.t("Offen", "Open")),
    BESTANDEN(Sprache.t("Bestanden", "Passed")),
    NICHT_BESTANDEN(Sprache.t("Nicht bestanden", "Failed"));

    private final String anzeigename;

    ModulStatus(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
