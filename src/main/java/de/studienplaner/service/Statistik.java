package de.studienplaner.service;

/**
 * Ergebnis der Auswertung eines Studiengangs.
 * <p>
 * Ein record ist eine kompakte Klasse nur für Daten: Java erzeugt Konstruktor,
 * Getter (z. B. erreichteCp()), equals(), hashCode() und toString() automatisch.
 * Die Werte sind unveränderlich, ein einmal berechnetes Ergebnis bleibt also gleich.
 *
 * @param erreichteCp         Start-CP plus CP der bestandenen, nicht nachgetragenen Module
 * @param verbleibendeCp      CP, die bis zum Abschluss noch fehlen
 * @param nochEinzutragendeCp Start-CP, für die noch keine nachgetragenen Module erfasst sind
 * @param notenschnitt        nach CP gewichteter Schnitt, null wenn es noch keine Note gibt
 * @param fortschrittProzent  Anteil erreichter CP am Ziel, 0 bis 100
 */
public record Statistik(
        int erreichteCp,
        int verbleibendeCp,
        int nochEinzutragendeCp,
        Double notenschnitt,
        double fortschrittProzent
) {
}
