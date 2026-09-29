package de.studienplaner.model;

/**
 * Bearbeitungsstand eines Moduls.
 */
public enum ModulStatus {
    OFFEN("Offen"),
    BESTANDEN("Bestanden"),
    NICHT_BESTANDEN("Nicht bestanden");

    private final String anzeigename;

    ModulStatus(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
