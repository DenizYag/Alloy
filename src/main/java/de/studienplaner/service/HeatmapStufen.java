package de.studienplaner.service;

import java.util.Collection;

/**
 * Runde 15: Stufen 0 bis 4 für die Felder einer Heatmap (rein, ohne Begriffe einer Funktion). Gilt für jede Zahl je Tag, etwa erledigte
 * Gewohnheiten oder Lernminuten: 0 = nichts, 4 = Höchstwert erreicht.
 */
public final class HeatmapStufen {

    /** Die höchste Stufe. */
    public static final int MAX_STUFE = 4;

    private HeatmapStufen() {
    }

    /** Stufe von {@code wert} gegenüber dem Höchstwert {@code max}: 0 bei nichts, sonst 1 bis 4 (aufgerundet, nie über 4). */
    public static int stufe(int wert, int max) {
        if (wert <= 0) {
            return 0;
        }
        int hoechst = Math.max(max, wert);
        return Math.max(1, (int) Math.ceil((double) wert * MAX_STUFE / hoechst));
    }

    /** Der größte Wert der Menge, mindestens 0. */
    public static int hoechstwert(Collection<Integer> werte) {
        return werte.stream().filter(w -> w != null).mapToInt(Integer::intValue).max().orElse(0);
    }
}
