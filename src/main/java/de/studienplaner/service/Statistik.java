package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Ergebnis der Auswertung eines Studiengangs.
 * <p>
 * Ein record ist eine kompakte Klasse nur für Daten: Java erzeugt Konstruktor,
 * Getter (z. B. erreichteCp()), equals(), hashCode() und toString() automatisch.
 * Die Werte sind unveränderlich, ein einmal berechnetes Ergebnis bleibt also gleich.
 *
 * @param erreichteCp         Startwert aus dem Profil plus CP aller bestandenen Module (auch nachgetragene)
 * @param verbleibendeCp      CP, die bis zum Abschluss noch fehlen
 * @param notenschnitt        nach CP gewichteter Schnitt mit genau zwei Nachkommastellen
 *                            (abgeschnitten, siehe Notenrechnung), null wenn es noch keine Note gibt
 * @param fortschrittProzent  Anteil erreichter CP am Ziel, 0 bis 100
 * @param gesamtCp            Ziel des Studiengangs (für "x von y CP")
 * @param bereiche            eine Auswertung pro Modulbereich, in der Reihenfolge des Studiengangs
 * @param hatDaten            false, wenn das Profil weder Module noch Bereiche hat
 * @param modulCp            CP aus bestandenen Modulen (ohne Startwert), "Aus Modulen: x CP"
 * @param eingeplanteCpJeSemester eingeplante CP je Semester (Modul zählt in jedem seiner Semester);
 *                            Semester ohne Einplanung fehlen in der Map
 * @param bestandeneCpJeSemester  CP der Module, deren bestandener Versuch in diesem Semester liegt
 */
public record Statistik(
        int erreichteCp,
        int verbleibendeCp,
        BigDecimal notenschnitt,
        double fortschrittProzent,
        int gesamtCp,
        List<BereichStatistik> bereiche,
        boolean hatDaten,
        int modulCp,
        Map<Integer, Integer> eingeplanteCpJeSemester,
        Map<Integer, Integer> bestandeneCpJeSemester
) {
}
