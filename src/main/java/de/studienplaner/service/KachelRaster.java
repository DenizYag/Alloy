package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Wie die Kacheln des Menüs auf Zeilen verteilt werden (rein): höchstens drei je Zeile, die Zeilen so gleichmäßig wie möglich (die
 * vorderen bekommen eine mehr). Jede Zeile füllt die volle Breite, so bleibt nie ein leerer Platz (9 = 3, 3, 3; 8 = 3, 3, 2; 7 = 3, 2, 2).
 */
public final class KachelRaster {

    public static final int HOECHSTENS_JE_ZEILE = 3;

    private KachelRaster() {
    }

    /** Die Anzahl der Kacheln je Zeile, oben nach unten; leer bei 0. */
    public static List<Integer> zeilen(int kacheln) {
        List<Integer> zeilen = new ArrayList<>();
        if (kacheln <= 0) {
            return zeilen;
        }
        int anzahl = (kacheln + HOECHSTENS_JE_ZEILE - 1) / HOECHSTENS_JE_ZEILE;
        for (int i = 0; i < anzahl; i++) {
            zeilen.add(kacheln / anzahl + (i < kacheln % anzahl ? 1 : 0));
        }
        return zeilen;
    }
}
