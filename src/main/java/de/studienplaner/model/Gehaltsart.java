package de.studienplaner.model;

/**
 * Wie ein Gehalt (monatlich) berechnet wird: fester Betrag, Stundenlohn mal gearbeitete Stunden des Monats (Ist) oder
 * Stundenlohn mal Soll-Stunden des Monats (jeden Monat gleich).
 */
public enum Gehaltsart {
    FEST("Festes Monatsgehalt"),
    NACH_STUNDEN("Stundenlohn × Ist-Stunden"),
    NACH_SOLL_STUNDEN("Stundenlohn × Soll-Stunden");

    private final String anzeigename;

    Gehaltsart(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Bei dieser Berechnung ist der Betrag ein Stundenlohn (sonst das Monatsgehalt). */
    public boolean hatStundenlohn() {
        return this != FEST;
    }
}
