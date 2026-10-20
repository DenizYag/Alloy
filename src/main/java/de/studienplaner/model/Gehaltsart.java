package de.studienplaner.model;

/** Wie ein Gehalt (monatlich) berechnet wird: fester Betrag im Monat oder Stunden des Monats mal Stundenlohn. */
public enum Gehaltsart {
    FEST("Festes Monatsgehalt"),
    NACH_STUNDEN("Nach Stunden (Stundenlohn)");

    private final String anzeigename;

    Gehaltsart(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
