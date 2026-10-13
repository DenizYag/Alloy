package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

/**
 * Ein Prüfungsversuch, so wie die Oberfläche ihn braucht: nur einfache Werte.
 * Der ModulService füllt ihn innerhalb seiner Transaktion.
 *
 * @param semester  null bei nachgetragenen Versuchen (Semester unbekannt)
 * @param note      nur bei BESTANDEN gesetzt, sonst null
 * @param kommentar null, wenn es keinen Kommentar gibt
 */
public record VersuchZeile(
        Long id,
        Integer semester,
        Versuchsergebnis ergebnis,
        Double note,
        String kommentar
) {
}
