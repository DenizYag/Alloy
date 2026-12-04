package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Warum eine Buchung im Stundenkonto steht. Urlaub, Krank und Feiertag sind Gutschriften (positive Stunden: Der Tag zählt
 * wie gearbeitet); "Sonstiges" darf ein beliebiges Vorzeichen haben (auch ein Abzug).
 */
public enum BuchungsGrund {
    URLAUB(Sprache.t("Urlaub", "Vacation"), true),
    KRANK(Sprache.t("Krank", "Sick"), true),
    FEIERTAG(Sprache.t("Feiertag", "Public holiday"), true),
    SONSTIGES(Sprache.t("Sonstiges", "Other"), false);

    private final String anzeigename;
    private final boolean nurGutschrift;

    BuchungsGrund(String anzeigename, boolean nurGutschrift) {
        this.anzeigename = anzeigename;
        this.nurGutschrift = nurGutschrift;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** true: Die Stunden müssen größer als 0 sein; false (Sonstiges): ungleich 0, Vorzeichen frei. */
    public boolean istNurGutschrift() {
        return nurGutschrift;
    }
}
