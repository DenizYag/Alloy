package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/**
 * Alle Eingabefelder eines Kalendereintrags. Felder, die zur Art nicht passen, müssen null sein
 * (der Service lehnt Mischfelder ab). Beim Ändern darf die Art wechseln.
 */
public record KalenderEingabe(
        KalenderArt art,
        String titel,
        Long modulId,
        String kommentar,
        String ort,
        Set<DayOfWeek> wochentage,
        LocalTime beginn,
        LocalTime ende,
        LocalDate startdatum,
        LocalDate enddatum,
        DayOfWeek verfuegbarWochentag,
        LocalTime verfuegbarUhrzeit,
        DayOfWeek fristWochentag,
        LocalTime fristUhrzeit,
        LocalDate faelligDatum,
        LocalTime faelligUhrzeit,
        LocalDate verfuegbarDatum,
        Integer dauerMinuten) {

    /** Ohne geplante Bearbeitungszeit (alle Arten außer Übungsblatt, Altbestand). */
    public KalenderEingabe(KalenderArt art, String titel, Long modulId, String kommentar, String ort,
                           Set<DayOfWeek> wochentage, LocalTime beginn, LocalTime ende, LocalDate startdatum,
                           LocalDate enddatum, DayOfWeek verfuegbarWochentag, LocalTime verfuegbarUhrzeit,
                           DayOfWeek fristWochentag, LocalTime fristUhrzeit, LocalDate faelligDatum,
                           LocalTime faelligUhrzeit, LocalDate verfuegbarDatum) {
        this(art, titel, modulId, kommentar, ort, wochentage, beginn, ende, startdatum, enddatum,
                verfuegbarWochentag, verfuegbarUhrzeit, fristWochentag, fristUhrzeit, faelligDatum, faelligUhrzeit,
                verfuegbarDatum, null);
    }

    /** Ohne "Verfügbar ab"-Datum (wöchentliche Aufgaben, feste Termine, Fristen ohne Start). */
    public KalenderEingabe(KalenderArt art, String titel, Long modulId, String kommentar, String ort,
                           Set<DayOfWeek> wochentage, LocalTime beginn, LocalTime ende, LocalDate startdatum,
                           LocalDate enddatum, DayOfWeek verfuegbarWochentag, LocalTime verfuegbarUhrzeit,
                           DayOfWeek fristWochentag, LocalTime fristUhrzeit, LocalDate faelligDatum,
                           LocalTime faelligUhrzeit) {
        this(art, titel, modulId, kommentar, ort, wochentage, beginn, ende, startdatum, enddatum,
                verfuegbarWochentag, verfuegbarUhrzeit, fristWochentag, fristUhrzeit, faelligDatum, faelligUhrzeit,
                null, null);
    }

    /** Dieselbe Eingabe mit anderem Titel. */
    public KalenderEingabe mitTitel(String neuerTitel) {
        return new KalenderEingabe(art, neuerTitel, modulId, kommentar, ort, wochentage, beginn, ende, startdatum, enddatum,
                verfuegbarWochentag, verfuegbarUhrzeit, fristWochentag, fristUhrzeit, faelligDatum, faelligUhrzeit,
                verfuegbarDatum, dauerMinuten);
    }

    /** Dieselbe Eingabe mit anderer Bearbeitungszeit. */
    public KalenderEingabe mitDauer(Integer minuten) {
        return new KalenderEingabe(art, titel, modulId, kommentar, ort, wochentage, beginn, ende, startdatum, enddatum,
                verfuegbarWochentag, verfuegbarUhrzeit, fristWochentag, fristUhrzeit, faelligDatum, faelligUhrzeit,
                verfuegbarDatum, minuten);
    }

    /**
     * Der Typ ergibt sich aus der Art und dem Haken "Wöchentlich": Bei Aufgaben-Arten zeigen Wochentag, Frist-Wochentag
     * oder Zeitraum (Start/Ende) eine wöchentliche Aufgabe, "Verfügbar ab"-Datum oder Fälligkeit eine einmalige.
     * Fehlt beides, gilt der Standardtyp der Art.
     */
    public KalenderTyp typ() {
        if (art.getTyp() == KalenderTyp.FESTER_TERMIN) {
            return KalenderTyp.FESTER_TERMIN;
        }
        if (verfuegbarWochentag != null || fristWochentag != null || startdatum != null || enddatum != null) {
            return KalenderTyp.WOECHENTLICHE_AUFGABE;
        }
        if (faelligDatum != null || faelligUhrzeit != null || verfuegbarDatum != null) {
            return KalenderTyp.EINMALIGE_FRIST;
        }
        return art.getTyp();
    }
}
