package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.util.List;

/**
 * Ein Versuch in einem bestimmten Semester, so wie die Semestertabelle im Planer ihn braucht:
 * eingeplant, nicht bestanden oder bestanden. Pro Modul und Semester gibt es höchstens eine Zeile (R1).
 *
 * @param bereichName  Name des Modulbereichs, null wenn kein Bereich
 * @param note         nur bei BESTANDEN, null = "B" (bestanden ohne Note) bzw. kein Ergebnis
 * @param versuchText  "Versuch x von y" für genau diesen Versuch (beim letzten möglichen mit Zusatz)
 * @param warnstufe    LETZTER_VERSUCH, wenn dieser eingeplante Versuch der letzte mögliche ist
 * @param warnungen    Hinweise für das ⚠ in der Planer-Tabelle, leer = keine (siehe ModulService.warnungen)
 */
public record PlanerZeile(
        Long modulId,
        String name,
        int creditPoints,
        String bereichName,
        Long versuchId,
        Versuchsergebnis ergebnis,
        Double note,
        String versuchText,
        Warnstufe warnstufe,
        List<String> warnungen
) {

    /** Nur eingeplante Versuche lassen sich verschieben oder rausnehmen. */
    public boolean eingeplant() {
        return ergebnis == Versuchsergebnis.GEPLANT;
    }
}
