package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDateTime;

/**
 * Ein konkreter Termin im Kalender (Ergebnis von KalenderService.termineImZeitraum).
 *
 * @param ende            null bei Folien (nur ein Verfügbar-Zeitpunkt)
 * @param hatFrist        true, wenn der Termin eine Frist als Ende hat
 * @param serieId         Id des Eintrags, aus dem der Termin entstanden ist
 * @param klausur         nur bei Klausuren (aus Versuchen, nicht aus einem Eintrag), sonst null; ihre eintragId ist
 *                        negativ (-versuchId), damit sie nie mit einem echten Eintrag zusammenfällt
 * @param aufgabeErledigt dieses Vorkommen einer Aufgabe oder Frist ist abgehakt (gilt nur, wenn
 *                        {@link #hatErledigtHaken()} wahr ist)
 * @param arbeit          nur bei Arbeitstermine (Art ARBEIT), sonst null: Job und Status des Vorkommens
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
        KlausurInfo klausur,
        boolean aufgabeErledigt,
        ArbeitInfo arbeit) {

    /** Zusatzangaben einer Klausur für Tooltip, Infofeld und Darstellung. */
    public record KlausurInfo(Long versuchId, String terminText, int versuchNr, int maxVersuche,
                              Versuchsergebnis ergebnis, boolean ganztaegig) {
    }

    /** Konstruktor für Klausuren und Einträge ohne Erledigt-Haken und ohne Arbeitsangaben. */
    public KalenderTermin(Long eintragId, String titel, KalenderArt art, String artName, KalenderTyp typ,
                          String modulName, String ort, LocalDateTime start, LocalDateTime ende, boolean hatFrist,
                          Long serieId, String zeitText, KlausurInfo klausur) {
        this(eintragId, titel, art, artName, typ, modulName, ort, start, ende, hatFrist, serieId, zeitText, klausur,
                false, null);
    }

    /** Konstruktor für normale Einträge (keine Klausur). */
    public KalenderTermin(Long eintragId, String titel, KalenderArt art, String artName, KalenderTyp typ,
                          String modulName, String ort, LocalDateTime start, LocalDateTime ende, boolean hatFrist,
                          Long serieId, String zeitText) {
        this(eintragId, titel, art, artName, typ, modulName, ort, start, ende, hatFrist, serieId, zeitText, null);
    }

    /** Dieselbe Angabe mit gesetztem Erledigt-Haken (für Tests und den Service). */
    public KalenderTermin mitErledigt(boolean erledigt) {
        return new KalenderTermin(eintragId, titel, art, artName, typ, modulName, ort, start, ende, hatFrist, serieId,
                zeitText, klausur, erledigt, arbeit);
    }

    /** Schlüssel eines Vorkommens: Eintrag-ID plus Beginn (derselbe wie bei der Auswahl im Kalender). */
    public static String schluessel(Long eintragId, LocalDateTime beginn) {
        return eintragId + "|" + beginn;
    }

    /** Der Schlüssel dieses Vorkommens. */
    public String schluessel() {
        return schluessel(eintragId, start);
    }

    public boolean istKlausur() {
        return klausur != null;
    }

    /** Aufgaben und Fristen (nicht Klausuren, nicht feste Termine) haben den Erledigt-Haken. */
    public boolean hatErledigtHaken() {
        return klausur == null && typ != KalenderTyp.FESTER_TERMIN;
    }

    /** Aufgabe oder Frist, die abgehakt ist. */
    public boolean abgehakt() {
        return hatErledigtHaken() && aufgabeErledigt;
    }

    /** Ausgefallener Arbeitseinsatz: durchgestrichen und gedämpft, zählt nirgends. */
    public boolean ausgefallen() {
        return arbeit != null && arbeit.ausgefallen();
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
