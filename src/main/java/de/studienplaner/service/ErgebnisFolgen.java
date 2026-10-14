package de.studienplaner.service;

import java.util.List;

/**
 * Was ein Ergebnis für einen Versuch (Semester S) zusätzlich ändert: beim Eintragen an einem
 * eingeplanten Versuch und beim Ändern eines vorhandenen Ergebnisses.
 * Der ModulService liefert es nach dem Eintragen und vorher als Vorschau (ergebnisFolgen).
 *
 * @param semesterAufNichtBestanden frühere eingeplante Versuche (Semester kleiner S), die automatisch
 *                                  "Nicht bestanden" werden
 * @param geloeschteVersuche        spätere Versuche (Semester größer S, auch mit Ergebnis), die bei
 *                                  "Bestanden" gelöscht werden; bei "Fehlversuch" immer leer
 * @param letzterVersuch            true, wenn danach bei "nicht bestanden" alle Versuche verbraucht wären
 * @param modul                     das Modul danach (bei der Vorschau: der unveränderte Stand)
 */
public record ErgebnisFolgen(
        List<Integer> semesterAufNichtBestanden,
        List<VersuchZeile> geloeschteVersuche,
        boolean letzterVersuch,
        ModulZeile modul
) {

    /** Nur die Semester der gelöschten Versuche, z. B. [3, 4]. */
    public List<Integer> geloeschteSemester() {
        return geloeschteVersuche.stream().map(VersuchZeile::semester).toList();
    }

    /** true, wenn das Ergebnis weitere Versuche ändert oder löscht. */
    public boolean hatFolgen() {
        return !semesterAufNichtBestanden.isEmpty() || !geloeschteVersuche.isEmpty();
    }
}
