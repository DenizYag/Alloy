package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/**
 * Ein Prüfungsversuch, so wie die Oberfläche ihn braucht: nur einfache Werte.
 * Der ModulService füllt ihn innerhalb seiner Transaktion.
 *
 * @param semester  null bei nachgetragenen Versuchen (Semester unbekannt)
 * @param note      nur bei BESTANDEN gesetzt, sonst null
 * @param kommentar nur der Text des Nutzers, null wenn es keinen Kommentar gibt
 * @param ergebnisAenderbar true, wenn der Service das Ändern des Ergebnisses erlaubt
 *                          (jeder Versuch, Modul nicht nachgetragen).
 *                          Die UI rechnet das nicht selbst nach.
 * @param aenderungsvermerk neueste automatische Notiz (z. B. "Note von 2,0 auf 1,7 geändert"), sonst null
 * @param warnungen        ALLE Hinweise für das ⚠ dieses Versuchs (leer = keine); nur eine Anzeige,
 *                          nie ein Fehler
 * @param zuruecksetzenSperre Grund, warum "Auf geplant zurücksetzen" nicht geht, sonst null
 * @param terminNr  1 oder 2 (1. oder 2. Termin im Semester), null ohne Semester
 * @param datum     Klausurdatum, null = kein Termin
 * @param uhrzeit   Uhrzeit der Klausur, optional
 * @param ort       Ort der Klausur, optional
 * @param markierungen  dieselben Warnungen mit dem Feld (der Spalte), das sie verursacht; die Tabellen markieren damit die Zelle
 * @param notenspiegel Anzahl je Note ("1,0" bis "5,0"); leer = keiner eingetragen
 */
public record VersuchZeile(
        Long id,
        Integer semester,
        Versuchsergebnis ergebnis,
        Double note,
        String kommentar,
        boolean ergebnisAenderbar,
        String aenderungsvermerk,
        List<String> warnungen,
        String zuruecksetzenSperre,
        Integer terminNr,
        LocalDate datum,
        LocalTime uhrzeit,
        String ort,
        Map<String, Integer> notenspiegel,
        List<Warnung> markierungen
) {
}
