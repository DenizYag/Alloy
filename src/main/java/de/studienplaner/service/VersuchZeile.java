package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.util.List;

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
        String zuruecksetzenSperre
) {
}
