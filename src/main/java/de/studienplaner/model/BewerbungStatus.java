package de.studienplaner.model;

/**
 * Runde 15 (Karriere): wo eine Bewerbung steht. Die Reihenfolge ist die der Spalten auf der Seite Bewerbungen (Zusage und Absage teilen
 * die letzte Spalte). Gespeichert als Text (VARCHAR), die Anzeige-Namen stehen in {@code KarriereText}.
 */
public enum BewerbungStatus {
    MERKLISTE, BEWORBEN, GESPRAECH, ZUSAGE, ABSAGE;

    /** Abgeschickt und noch ohne Ergebnis. */
    public boolean offen() {
        return this == BEWORBEN || this == GESPRAECH;
    }

    /** Eine Antwort der Firma: Einladung, Zusage oder Absage. */
    public boolean antwort() {
        return this == GESPRAECH || this == ZUSAGE || this == ABSAGE;
    }
}
