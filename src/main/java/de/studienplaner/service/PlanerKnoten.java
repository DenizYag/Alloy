package de.studienplaner.service;

import java.util.List;

/**
 * Ein Knoten des Semesterbaums im Planer, so wie die Oberfläche ihn anzeigt: Beschriftung, die
 * beiden CP-Spalten und die Warnungen. Alle Werte rechnet der {@link PlanerService}.
 *
 * @param art           Wurzel, Anerkannt, Nicht eingeplant oder ein Semester
 * @param semester      Nummer bei Art SEMESTER, sonst 0
 * @param name          Beschriftung, z. B. "3. Semester (WiSe) · aktuell" oder "Anerkannt (2)"
 * @param eingeplanteCp CP der Versuche mit Ergebnis GEPLANT; null = Spalte bleibt leer
 * @param bestandeneCp  CP der Versuche mit Ergebnis BESTANDEN; null = Spalte bleibt leer
 * @param warnungen     alle Warnungen dieses Knotens (bei Semestern mit Modulnamen davor, bei der Wurzel
 *                      alle Warnungen aller Semester); leer = keine
 */
public record PlanerKnoten(
        Art art,
        int semester,
        String name,
        Integer eingeplanteCp,
        Integer bestandeneCp,
        List<String> warnungen
) {

    /** Art des Knotens. */
    public enum Art { WURZEL, ANERKANNT, NICHT_EINGEPLANT, SEMESTER }
}
