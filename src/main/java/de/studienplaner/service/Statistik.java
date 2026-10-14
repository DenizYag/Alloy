package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;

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
 * @param notenschnitt        nach CP gewichteter Schnitt mit genau zwei Nachkommastellen
 *                            (StatistikService.NOTEN_RUNDUNG), null wenn es noch keine Note gibt
 * @param fortschrittProzent  Anteil erreichter CP am Ziel, 0 bis 100
 * @param gesamtCp            Ziel des Studiengangs (für "x von y CP")
 * @param bereiche            eine Auswertung pro Modulbereich, in der Reihenfolge des Studiengangs
 * @param hatDaten            false, wenn das Profil weder Module noch Bereiche hat
 */
public record Statistik(
        int erreichteCp,
        int verbleibendeCp,
        int nochEinzutragendeCp,
        BigDecimal notenschnitt,
        double fortschrittProzent,
        int gesamtCp,
        List<BereichStatistik> bereiche,
        boolean hatDaten
) {
}
