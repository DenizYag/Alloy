package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Runde 10 (Teil 9): der ruhige Weltraum-Hintergrund als reine Rechnung (ohne JavaFX). Drei Schichten Sterne driften verschieden langsam nach
 * links (Tiefe) und funkeln leicht; immer dieselben Sterne (fester Startwert), damit nichts springt.
 */
public final class Sternenfeld {

    /** Pixel je Sekunde je Schicht (hinten langsam, vorn schneller), alles sehr ruhig. */
    static final double[] DRIFT = {1.5, 3.5, 7};

    /** Ein Stern: Lage beim Start, Radius, Grundhelligkeit 0–1, Schicht 0–2, Phase des Funkelns. */
    public record Stern(double x, double y, double radius, double hell, int schicht, double phase) { }

    private Sternenfeld() {
    }

    public static List<Stern> erzeugen(long startwert, int anzahl, double breite, double hoehe) {
        Random z = new Random(startwert);
        List<Stern> sterne = new ArrayList<>(anzahl);
        for (int i = 0; i < anzahl; i++) {
            int schicht = z.nextDouble() < 0.6 ? 0 : z.nextDouble() < 0.7 ? 1 : 2;
            sterne.add(new Stern(z.nextDouble() * breite, z.nextDouble() * hoehe, 0.5 + schicht * 0.45 + z.nextDouble() * 0.4,
                    0.35 + z.nextDouble() * 0.65, schicht, z.nextDouble() * Math.PI * 2));
        }
        return sterne;
    }

    /** Die x-Lage nach {@code sekunden}: nach links driftend, rechts wieder herein (immer im Bild). */
    public static double x(Stern s, double sekunden, double breite) {
        double x = (s.x() - DRIFT[s.schicht()] * sekunden) % breite;
        return x < 0 ? x + breite : x;
    }

    /** Die Helligkeit nach {@code sekunden}: leichtes Funkeln um die Grundhelligkeit (nie unter 60 %). */
    public static double helligkeit(Stern s, double sekunden) {
        return s.hell() * (0.8 + 0.2 * Math.sin(sekunden * (0.6 + s.schicht() * 0.4) + s.phase()));
    }
}
