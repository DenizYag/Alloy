package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Die EINZIGE Stelle für die empfohlene Lernzeit eines Moduls (reine Rechnung, ohne JavaFX):
 * <ul>
 *   <li>Lernzeit = LP × Stunden pro LP der Stufe (Rookie 20, Boss 25, Nerd 30). Das ist die GESAMTE Zeit: Vorlesungen, Übungen,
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

    /** Lernzeit in Stunden: LP × Stunden pro LP der Stufe. */
    public static BigDecimal lernzeit(int creditPoints, Lernstufe stufe) {
        return BigDecimal.valueOf((long) creditPoints * stufe.getStundenProCp());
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