package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Runde 10 (Teil 9): der ruhige Weltraum-Hintergrund als reine Rechnung (ohne JavaFX). Drei Schichten Sterne driften verschieden langsam nach
 * links (Tiefe) und funkeln leicht; immer dieselben Sterne (fester Startwert), damit nichts springt.
 */
public final class Sternenfeld {

    /** Pixel je Sekunde je Schicht (hinten langsam, vorn schneller), ruhig. Runde 12 (R10-7): etwas schneller (vorher 1,5 / 3,5 / 7). */
    static final double[] DRIFT = {3, 6, 9.5};
    /** Runde 12: die Sterne ziehen leicht schräg nach unten (Anteil der Drift). */
    static final double SCHRAEGE = 0.25;
    /** Runde 12: so viele Farben hat die Nebula (die Farbwerte selbst stehen im Canvas, {@code SternenHimmel}). */
    public static final int NEBEL_FARBEN = 4;

    /** Runde 12: eine Wolke der Nebula: Mitte, Radius, Farbe 0 bis {@link #NEBEL_FARBEN} − 1, Deckkraft der Mitte. */
    public record Nebel(double x, double y, double radius, int farbe, double deckkraft) { }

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

    /** Runde 12: die y-Lage nach {@code sekunden}: leicht schräg nach unten, oben wieder herein (immer im Bild). */
    public static double y(Stern s, double sekunden, double hoehe) {
        double y = (s.y() + DRIFT[s.schicht()] * SCHRAEGE * sekunden) % hoehe;
        return y < 0 ? y + hoehe : y;
    }

    /**
     * Runde 12 (R10-7): eine violette Nebula wie eine langsame Explosion: ein leuchtender Kern rechts oben und fünf Wolken, die ihn sehr langsam
     * umkreisen, sich vom Kern weg und wieder heran bewegen und atmen (Radius, Deckkraft). Alles mit langen Perioden (Minuten), dezent.
     */
    public static List<Nebel> nebel(double sekunden, double breite, double hoehe) {
        double mx = breite * 0.64;
        double my = hoehe * 0.36;
        List<Nebel> wolken = new ArrayList<>();
        wolken.add(new Nebel(mx, my, breite * (0.16 + 0.02 * Math.sin(sekunden * 0.11)), 1, 0.22 + 0.03 * Math.sin(sekunden * 0.13)));
        for (int i = 0; i < 5; i++) {
            double winkel = i * Math.PI * 2 / 5 + sekunden * 0.012;
            double abstand = breite * (0.13 + 0.05 * Math.sin(sekunden * 0.045 + i * 1.7));
            double x = Math.max(0, Math.min(breite, mx + Math.cos(winkel) * abstand * 1.3));
            double y = Math.max(0, Math.min(hoehe, my + Math.sin(winkel) * abstand * 0.8));
            wolken.add(new Nebel(x, y, breite * (0.20 + 0.05 * Math.sin(sekunden * 0.07 + i * 1.3)), i % NEBEL_FARBEN,
                    0.15 + 0.06 * Math.sin(sekunden * 0.09 + i)));
        }
        return wolken;
    }

    /** Die Helligkeit nach {@code sekunden}: leichtes Funkeln um die Grundhelligkeit (nie unter 60 %). */
    public static double helligkeit(Stern s, double sekunden) {
        return s.hell() * (0.8 + 0.2 * Math.sin(sekunden * (0.6 + s.schicht() * 0.4) + s.phase()));
    }
}
