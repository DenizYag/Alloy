package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Reine Regeln (ohne JavaFX), welches Datum ein neues Formular vorbelegt, wenn der Nutzer keines gewählt hat: HEUTE.
 * Die Vorbelegung ist änderbar und, wo das Feld optional ist, löschbar.
 * <ul>
 *   <li>Vorbelegt mit heute: Datum eines Eintrags oder Einsatzes, "Von" einer Serie, "Verfügbar ab", Frist-Datum einer
 *       einmaligen Aufgabe, "Wiederholt von", "Beschäftigt seit" eines Job-Profils, Datum einer Buchung im Stundenkonto.</li>
 *   <li>Kein Standarddatum: Prüfungsversuche (Datum nur in der Prüfungsphase, "Kein Termin" ist zulässig), alle Enddaten
 *       ("Bis", "Beschäftigt bis", "Wiederholt bis"), die Daten der Status (heute erst beim Statuswechsel) und alles, bei
 *       dem "heute" fachlich falsch wäre.</li>
 *   <li>Wählt der Nutzer einen Tag (Klick im Kalender, Formular aus einem Tag), gilt dieser Tag.</li>
 *   <li>Der Von-Bis-Abgleich gilt zusammen damit: Ein vorgeschlagenes "Bis" vor heute wird nicht vorbelegt.</li>
 * </ul>
 */
public final class StandardDatum {

    private StandardDatum() {
    }

    /** Das Datum eines neuen Eintrags: der gewählte Tag, sonst heute. */
    public static LocalDate eintrag(LocalDate gewaehlterTag, LocalDate heute) {
        return gewaehlterTag != null ? gewaehlterTag : heute;
    }

    /**
     * Das Datum eines neuen Einsatzes auf der Seite Arbeit: Zeigt die Seite den laufenden Monat, gilt heute; hat der Nutzer
     * einen anderen Monat gewählt, der erste Tag dieses Monats (der Monat ist dann die Wahl des Nutzers).
     */
    public static LocalDate einsatzImMonat(YearMonth angezeigterMonat, LocalDate heute) {
        return YearMonth.from(heute).equals(angezeigterMonat) ? heute : angezeigterMonat.atDay(1);
    }

    /**
     * Der vorausgewählte Wochentag eines neuen wöchentlichen Eintrags (Wochentag der Termine, "Verfügbar ab"): der Wochentag
     * des gewählten Tags, sonst der von heute.
     */
    public static DayOfWeek wochentag(LocalDate gewaehlterTag, LocalDate heute) {
        return eintrag(gewaehlterTag, heute).getDayOfWeek();
    }

    /**
     * Das Datum von "Verfügbar ab" und der Frist einer neuen einmaligen Aufgabe: der gewählte Tag, sonst heute. Beide
     * bekommen denselben Tag; die Frist liegt damit nie vor "Verfügbar ab" (die Uhrzeiten 08:00 und 23:59 sichern das).
     */
    public static LocalDate aufgabe(LocalDate gewaehlterTag, LocalDate heute) {
        return eintrag(gewaehlterTag, heute);
    }

    /** "Von" einer neuen Serie (Termin oder Aufgabe) und "Wiederholt von": heute (oder der gewählte Tag). */
    public static LocalDate vonEinerSerie(LocalDate gewaehlterTag, LocalDate heute) {
        return eintrag(gewaehlterTag, heute);
    }

    /** "Beschäftigt seit" eines neuen Job-Profils: heute. */
    public static LocalDate beschaeftigtSeit(LocalDate heute) {
        return heute;
    }

    /** Das Datum einer neuen Buchung im Stundenkonto: heute. */
    public static LocalDate buchung(LocalDate heute) {
        return heute;
    }

    /**
     * Das Datum einer neuen Buchung: heute; ist im Stundenkonto ein anderer Monat gewählt, der erste Tag dieses Monats (die
     * Buchung gehört dann in diesen Monat).
     */
    public static LocalDate buchungImMonat(YearMonth gewaehlterMonat, LocalDate heute) {
        return gewaehlterMonat == null ? buchung(heute) : einsatzImMonat(gewaehlterMonat, heute);
    }

    /**
     * Das Datum, das ein neuer Status einer Gehaltszahlung vorbelegt ("Fertig am", "Erhalten am"): heute, bei einem Monat, der noch
     * nicht begonnen hat, der Monatsanfang.
     */
    public static LocalDate monatsStatus(YearMonth monat, LocalDate heute) {
        return heute.isBefore(monat.atDay(1)) ? monat.atDay(1) : heute;
    }

    /** Enddaten bekommen nie ein Standarddatum ("Bis", "Beschäftigt bis", "Wiederholt bis"). */
    public static LocalDate enddatum() {
        return null;
    }

    /**
     * Ein vorgeschlagenes "Bis" (z. B. das Semesterende) gilt nur, wenn es nicht vor dem Start ("Von", ohne Auswahl heute)
     * liegt; sonst bleibt es leer.
     */
    public static LocalDate bisVorschlag(LocalDate vorschlag, LocalDate start) {
        return vorschlag == null || vorschlag.isBefore(start) ? null : vorschlag;
    }

    /** Prüfungsversuche haben kein Standarddatum (es gibt "Kein Termin"). */
    public static LocalDate pruefungstermin() {
        return null;
    }
}
