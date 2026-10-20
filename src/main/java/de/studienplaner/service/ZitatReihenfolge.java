package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Reine Logik: Welches Zitat steht an einem Tag? Jeden Tag ein anderes, ohne Wiederholung, bis alle einmal dran waren.
 * <p>
 * Die Tage werden ab 1.1.1970 durchgezählt (Tagesnummer). Ein Durchlauf umfasst so viele Tage, wie es Zitate gibt; die
 * Reihenfolge eines Durchlaufs ist gemischt, und zwar nur aus der Nummer des Durchlaufs berechnet. So bleibt das Zitat den
 * ganzen Tag und nach einem Neustart gleich, ohne dass etwas gespeichert wird. Das erste Zitat eines Durchlaufs ist nie das
 * letzte des vorigen (bei einem einzigen Zitat unvermeidbar, bei zwei wechseln sie sich ab).
 */
public final class ZitatReihenfolge {

    private ZitatReihenfolge() {
    }

    /**
     * Der Platz des Zitats (0 bis anzahl - 1) für diesen Tag.
     *
     * @param anzahl Zahl der Zitate (mindestens 1)
     */
    public static int index(int anzahl, LocalDate tag) {
        if (anzahl < 1) {
            throw new IllegalArgumentException("Es braucht mindestens ein Zitat.");
        }
        long tagesnummer = tag.toEpochDay();
        int platz = (int) Math.floorMod(tagesnummer, (long) anzahl);
        if (anzahl <= 2) {
            return platz; // 1: immer dasselbe; 2: abwechselnd, also nie zweimal hintereinander
        }
        return durchlauf(anzahl, Math.floorDiv(tagesnummer, (long) anzahl)).get(platz);
    }

    /** Die Reihenfolge eines ganzen Durchlaufs (jede Zahl von 0 bis anzahl - 1 genau einmal). */
    static List<Integer> durchlauf(int anzahl, long nummer) {
        List<Integer> reihenfolge = gemischt(anzahl, nummer);
        int letztesDavor = gemischt(anzahl, nummer - 1).get(anzahl - 1);
        if (reihenfolge.get(0) == letztesDavor) {
            // Nur die ersten beiden tauschen: Das letzte Zitat des Durchlaufs bleibt, wie es ist (anzahl >= 3).
            Collections.swap(reihenfolge, 0, 1);
        }
        return reihenfolge;
    }

    private static List<Integer> gemischt(int anzahl, long nummer) {
        List<Integer> liste = new ArrayList<>();
        for (int i = 0; i < anzahl; i++) {
            liste.add(i);
        }
        // Random mit festem Startwert und Collections.shuffle sind in Java genau beschrieben und liefern immer dasselbe.
        Collections.shuffle(liste, new Random(nummer * 0x9E3779B97F4A7C15L + 0x2545F4914F6CDD1DL));
        return liste;
    }
}
