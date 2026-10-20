package de.studienplaner.service;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Reine Logik für den Auswahlkalender im Versuch-Formular: In welchem Monat soll er öffnen?
 * Liegt der Wert in der Prüfungsphase, bei diesem Wert; ist er leer oder liegt er außerhalb (alte Daten), im
 * ersten Monat der Prüfungsphase, damit man nicht lange blättern muss.
 */
public final class DatumsAnzeige {

    private DatumsAnzeige() {
    }

    /** Der Tag, auf den der Kalender beim Öffnen zeigt (null, wenn es keine Phase gibt: dann Standard). */
    public static LocalDate startTag(LocalDate wert, SemesterDatum.Pruefungsphase phase) {
        if (phase == null) {
            return wert;
        }
        return phase.enthaelt(wert) ? wert : phase.von();
    }

    /** Der Monat, in dem der Kalender öffnet. */
    public static YearMonth ersterMonat(LocalDate wert, SemesterDatum.Pruefungsphase phase) {
        LocalDate tag = startTag(wert, phase);
        return tag == null ? YearMonth.now() : YearMonth.from(tag);
    }
}
