package de.studienplaner.service;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Eine Zeile der Klausurübersicht: ein Versuch mit (oder ohne) Termin.
 *
 * @param semester     null, wenn der Versuch kein Semester hat
 * @param semesterLage Lage dieses Semesters laut Profil, null ohne Semester
 * @param terminNr     1 oder 2 (Termin im Semester), null ohne Semester
 * @param versuchNr    Position des Versuchs im Modul (wie in der Versuchstabelle)
 * @param maxVersuche  erlaubte Versuche des Moduls (für "Versuch 2 von 4")
 * @param resttage     Tage von heute bis zum Datum (negativ = vorbei), null ohne Datum
 * @param resttageText "heute", "morgen", "in 5 Tagen", "gestern", "vor 3 Tagen" oder "kein Termin"
 * @param markierungen Warnungen mit Feld (Spalte), für die Markierung der Zelle
 * @param note         Note bei bestandenem Versuch, null bei B oder ohne Ergebnis
 * @param warnungen    Warnungen des Versuchs (Fälle 1 bis 7) plus Hinweise auf weitere geplante Versuche
 *                     des Moduls; leer = keine
 */
public record KlausurZeile(
        Long versuchId,
        Long modulId,
        String modulName,
        Integer semester,
        Semesterlage semesterLage,
        Integer terminNr,
        int versuchNr,
        int maxVersuche,
        Versuchsergebnis ergebnis,
        LocalDate datum,
        LocalTime uhrzeit,
        String ort,
        Long resttage,
        String resttageText,
        List<String> warnungen,
        Double note,
        List<Warnung> markierungen
) {
}
