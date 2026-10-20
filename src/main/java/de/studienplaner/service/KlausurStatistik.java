package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Zahlen für das Statistik-Feld der Klausurübersicht zu EINEM Versuch (vom KlausurService berechnet, die UI zeigt
 * nur an). Grundlage ist allein der veröffentlichte Notenspiegel (nur Teilnehmer mit Note; Krankmeldungen werden nicht
 * abgebildet).
 *
 * @param datum              Klausurdatum, null = kein Termin
 * @param semesterTermin     "Semester 3 · 2. Termin" bzw. "Ohne Semester"
 * @param versuchText        "Versuch 2 von 4"
 * @param hatNotenspiegel    false bei Ergebnis GEPLANT oder ohne Teilnehmer (dann sind die Werte unten leer)
 * @param bestandenProzent   Anteil ohne 5,0 in ganzen Prozent (HALF_UP); zugleich die Bestehensquote
 * @param durchgefallenProzent Anteil mit 5,0 in ganzen Prozent (HALF_UP)
 * @param durchschnittAlle   Mittel aller Teilnehmer inklusive 5,0, zwei Stellen abgeschnitten (DOWN)
 * @param durchschnittBestandene Mittel ohne 5,0, zwei Stellen abgeschnitten (DOWN); null, wenn es keine gibt
 * @param eigeneNote         "2,0", "B" (bestanden ohne Note) oder "5,0" (nicht bestanden); null bei GEPLANT
 * @param topProzent         "Top x % der bestandenen Ergebnisse" (CEILING); nur bei bestanden mit Note, sonst null
 * @param besserAlsProzent   "besser als y % der Teilnehmer" (FLOOR); nur bei bestanden mit Note, sonst null
 * @param verteilung         Anzahl je Note für das Balkendiagramm
 * @param eigeneStufe        Schlüssel deiner Note in der Verteilung ("2,0"), sonst null
 */
public record KlausurStatistik(
        String modulName,
        LocalDate datum,
        String semesterTermin,
        String versuchText,
        Versuchsergebnis ergebnis,
        boolean hatNotenspiegel,
        int teilnehmer,
        int bestanden,
        Integer bestandenProzent,
        int durchgefallen,
        Integer durchgefallenProzent,
        BigDecimal durchschnittAlle,
        BigDecimal durchschnittBestandene,
        String eigeneNote,
        Integer topProzent,
        Integer besserAlsProzent,
        Map<String, Integer> verteilung,
        String eigeneStufe
) {
}
