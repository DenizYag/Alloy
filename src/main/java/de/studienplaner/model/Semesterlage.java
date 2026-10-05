package de.studienplaner.model;

/**
 * In welchem Semester ein Modul angeboten wird.
 */
public enum Semesterlage {
    WINTER("Wintersemester"),
    SOMMER("Sommersemester"),
    BEIDE("Winter- und Sommersemester");

    private final String anzeigename;

    Semesterlage(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
