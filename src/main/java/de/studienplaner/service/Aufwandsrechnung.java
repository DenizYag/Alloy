package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Die EINZIGE Stelle für die empfohlene Lernzeit eines Moduls (reine Rechnung, ohne JavaFX):
 * <ul>
 *   <li>Lernzeit = LP / 6 × Einheiten der Stufe (Rookie 20, Boss 28, Nerd 35) × 2 Stunden. Das ist die GESAMTE Zeit: Vorlesungen, Übungen,
 *       Nacharbeit und Prüfungsvorbereitung sind darin enthalten, egal wie der Student sie bearbeitet (vor Ort, nebenbei, zu Hause
 *       mit den Folien). Es wird KEINE Präsenzzeit abgezogen und keine geschätzt.</li>
 *   <li>Ein "Eigener Lernaufwand" ersetzt die Rechnung.</li>
 *   <li>Ohne LP (0 oder weniger) gibt es keine Werte.</li>
 * </ul>
 * Die gespeicherten Angaben Präsenz, Selbststudium laut Handbuch und Übungs-LP sind reine Angaben und gehen in keine Rechnung ein.
 */
public final class Aufwandsrechnung {

    private Aufwandsrechnung() {
    }

    /** Eine Zeile der Tabelle: die Stufe mit ihrer Lernzeit in Stunden. */
    public record Stufenzeile(Lernstufe stufe, BigDecimal stunden) { }

    /**
     * Alles, was das Modul-Panel zeigt.
     *
     * @param stufen             die drei Stufen; leer ohne LP oder bei einem Eigenen Lernaufwand (er ersetzt die Rechnung)
     * @param eigenerLernaufwand der eigene Wert in Stunden; null = die Rechnung gilt
     * @param creditPoints       die LP des Moduls (für die Rechenerklärung im Popover)
     */
    public record Aufwand(List<Stufenzeile> stufen, Integer eigenerLernaufwand, int creditPoints) { }

    /** Lernzeit in Minuten: LP / 6 × Einheiten der Stufe × Referenzdauer (3 LP Boss = 1680 min = 28 h). */
    public static long lernminuten(int creditPoints, Lernstufe stufe) {
        return (long) creditPoints * stufe.getEinheitenJeBasis() * Lernstufe.REFERENZ_MINUTEN / Lernstufe.BASIS_LP;
    }

    /** Lernzeit in Stunden (für 1 LP und 28 Einheiten ergibt sich ein Bruch, darum zwei Stellen). */
    public static BigDecimal lernzeit(int creditPoints, Lernstufe stufe) {
        return BigDecimal.valueOf(lernminuten(creditPoints, stufe)).divide(BigDecimal.valueOf(60), 2, java.math.RoundingMode.HALF_UP);
    }

    /** Anzahl der Einheiten für diese Zielzeit bei der gewählten Einheitsdauer, aufgerundet (105 h bei 2 h = 53). */
    public static int einheiten(long zielMinuten, int einheitMinuten) {
        return einheitMinuten <= 0 ? 0 : (int) ((zielMinuten + einheitMinuten - 1) / einheitMinuten);
    }

    /** Alle Werte für ein Modul (nur die LP und der Eigene Lernaufwand zählen). */
    public static Aufwand berechne(int creditPoints, ModulInfo info) {
        Integer eigener = info.eigenerLernaufwandStunden();
        List<Stufenzeile> stufen = new ArrayList<>();
        if (creditPoints > 0 && eigener == null) {
            for (Lernstufe stufe : Lernstufe.values()) {
                stufen.add(new Stufenzeile(stufe, lernzeit(creditPoints, stufe)));
            }
        }
        return new Aufwand(stufen, eigener, creditPoints);
    }
}