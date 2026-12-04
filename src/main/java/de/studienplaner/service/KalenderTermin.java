package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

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
        ArbeitInfo arbeit,
        LocalDate ursprung) {

    /**
     * Ohne Angabe des ursprünglichen Tages: Das Vorkommen ist nicht verschoben, sein Tag ist der Starttag. Der ursprüngliche
     * Tag ist die Identität des Vorkommens (Status, Erledigt, Ausnahmen, Auswahl); ein verschobenes Vorkommen steht an einem
     * anderen Tag als sein Ursprung.
     */
    public KalenderTermin(Long eintragId, String titel, KalenderArt art, String artName, KalenderTyp typ,
                          String modulName, String ort, LocalDateTime start, LocalDateTime ende, boolean hatFrist,
                          Long serieId, String zeitText, KlausurInfo klausur, boolean aufgabeErledigt, ArbeitInfo arbeit) {
        this(eintragId, titel, art, artName, typ, modulName, ort, start, ende, hatFrist, serieId, zeitText, klausur,
                aufgabeErledigt, arbeit, start.toLocalDate());
    }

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
                zeitText, klausur, erledigt, arbeit, ursprung);
    }

    /** Dasselbe Vorkommen {@code tage} Tage später (Beginn und Ende); der ursprüngliche Tag bleibt. */
    public KalenderTermin verschobenUm(long tage) {
        return new KalenderTermin(eintragId, titel, art, artName, typ, modulName, ort, start.plusDays(tage),
                ende == null ? null : ende.plusDays(tage), hatFrist, serieId, zeitText, klausur, aufgabeErledigt, arbeit,
                ursprung);
    }

    /** Dasselbe Vorkommen mit anderem Ende und Zeittext (eigene Abgabe-Frist eines Termins). */
    public KalenderTermin mitEnde(LocalDateTime neuesEnde, String neuerZeitText) {
        return new KalenderTermin(eintragId, titel, art, artName, typ, modulName, ort, start, neuesEnde, hatFrist, serieId,
                neuerZeitText, klausur, aufgabeErledigt, arbeit, ursprung);
    }

    /** Wurde dieses Vorkommen auf einen anderen Tag verschoben? */
    public boolean verschoben() {
        return !ursprung.equals(start.toLocalDate());
    }

    /** Der Beginn, den das Vorkommen ohne Verschiebung hätte (die Erledigt-Markierung hängt daran). */
    public LocalDateTime ursprungStart() {
        return start.minusDays(java.time.temporal.ChronoUnit.DAYS.between(ursprung, start.toLocalDate()));
    }

    /** "Verschoben, ursprünglich Mo 05.10." für den Tooltip; null, wenn das Vorkommen nicht verschoben ist. */
    public String verschobenText() {
        return verschoben() ? Sprache.t("Verschoben, ursprünglich ", "Moved, originally ") + KalenderText.kurz(ursprung.getDayOfWeek()) + " "
                + ursprung.format(DateTimeFormatter.ofPattern("dd.MM.")) : null;
    }

    /** Schlüssel eines Vorkommens: Eintrag-ID plus Beginn (derselbe wie bei der Auswahl im Kalender). */
    public static String schluessel(Long eintragId, LocalDateTime beginn) {
        return eintragId + "|" + beginn;
    }

    /** Der Schlüssel dieses Vorkommens. */
    public String schluessel() {
        // Der ursprüngliche Beginn: Auswahl und Kennzeichnung bleiben beim Verschieben am selben Vorkommen.
        return schluessel(eintragId, ursprungStart());
    }

    public boolean istKlausur() {
        return klausur != null;
    }

    /** Runde 15: Termine aus Bewerbungen (Frist, Gespräch) haben Nummern unter dieser Grenze; Klausuren (-versuchId) liegen weit darüber. */
    public static final long BEWERBUNG_BASIS = -1_000_000_000_000L;

    /** Runde 15: aus einer Bewerbung abgeleitet (bearbeitet und gelöscht auf der Seite Bewerbungen, nicht im Kalender). */
    public boolean istBewerbung() {
        return eintragId != null && eintragId <= BEWERBUNG_BASIS;
    }

    /** Aufgaben, Fristen und Lerneinheiten (nicht Klausuren, nicht die übrigen festen Termine) haben den Erledigt-Haken. */
    public boolean hatErledigtHaken() {
        return klausur == null && !istBewerbung() && art != null && art.hatErledigtHaken();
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
