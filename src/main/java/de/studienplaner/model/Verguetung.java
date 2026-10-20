package de.studienplaner.model;

/** Wie eine Job-Profil bezahlt wird: direkt pro Einheit (LOHN) oder mit festem Monatsgehalt (GEHALT). */
public enum Verguetung {
    GEHALT("Gehalt (monatlich)"),
    LOHN("Lohn (direkt)");

    private final String anzeigename;

    Verguetung(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
