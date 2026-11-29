package de.studienplaner.service;

import de.studienplaner.model.Wertung;

/**
 * Der Wertungsvorschlag für Bereiche beim Import (rein, Entscheidung d/j): nur bei bekannten Bereichsnamen ("Freier Wahlbereich"
 * zählt nicht, "Abschlussmodul" vierfach, "Proseminar" zählt nicht), sonst "Zählt normal". Nur ein Vorschlag, in der Vorschau änderbar.
 */
public final class WertungsVorschlag {

    private WertungsVorschlag() {
    }

    public static Wertung fuerBereich(String bereichsname) {
        if (BereichsSchluesselwort.istFreierWahlbereich(bereichsname) || BereichsSchluesselwort.enthaelt(bereichsname, "Proseminar")) {
            return Wertung.OHNE;
        }
        if (BereichsSchluesselwort.enthaelt(bereichsname, "Abschlussmodul")) {
            return Wertung.VIERFACH;
        }
        return Wertung.NORMAL;
    }
}
