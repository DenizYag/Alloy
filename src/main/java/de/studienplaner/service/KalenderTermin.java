package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDateTime;

/**
 * Ein konkreter Termin im Kalender (Ergebnis von KalenderService.termineImZeitraum).
 *
 * @param ende     null bei Folien (nur ein Verfügbar-Zeitpunkt)
 * @param hatFrist true, wenn der Termin eine Frist als Ende hat
 * @param serieId  Id des Eintrags, aus dem der Termin entstanden ist
 * @param klausur  nur bei Klausuren (aus Versuchen, nicht aus einem Eintrag), sonst null; ihre eintragId ist
 *                 negativ (-versuchId), damit sie nie mit einem echten Eintrag zusammenfällt
 */
public record KalenderTermin(
        Long eintragId,
        String titel,
        KalenderArt art,
        String artName,
        KalenderTyp typ,
        String modulName,
        String ort,
        LocalDateTime start,
        LocalDateTime ende,
        boolean hatFrist,
        Long serieId,
        String zeitText,
        KlausurInfo klausur) {

    /** Zusatzangaben einer Klausur für Tooltip, Infofeld und Darstellung. */
    public record KlausurInfo(Long versuchId, String terminText, int versuchNr, int maxVersuche,
                              Versuchsergebnis ergebnis, boolean ganztaegig) {
    }

    /** Konstruktor für normale Einträge (keine Klausur). */
    public KalenderTermin(Long eintragId, String titel, KalenderArt art, String artName, KalenderTyp typ,
                          String modulName, String ort, LocalDateTime start, LocalDateTime ende, boolean hatFrist,
                          Long serieId, String zeitText) {
        this(eintragId, titel, art, artName, typ, modulName, ort, start, ende, hatFrist, serieId, zeitText, null);
    }

    public boolean istKlausur() {
        return klausur != null;
    }

    /** Klausur mit Ergebnis (bestanden oder nicht bestanden): wird blasser dargestellt. */
    public boolean erledigt() {
        return klausur != null && klausur.ergebnis() != Versuchsergebnis.GEPLANT;
    }

    /** Ganztägige Klausur (kein Zeitraster, nur Chip bzw. Aufgabenbereich). */
    public boolean ganztaegig() {
        return klausur != null && klausur.ganztaegig();
    }
}
