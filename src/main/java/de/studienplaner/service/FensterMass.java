package de.studienplaner.service;

/**
 * Wie stark das feste Fenster (1280 x 820 Inhalt + 30 px Titelleiste) verkleinert wird, damit es auf den Bildschirm passt.
 * Nie vergrößert; unter 0,6 wäre die Schrift nicht mehr lesbar.
 */
public final class FensterMass {

    public static final double BREITE = 1280;
    public static final double HOEHE = 820 + 30;
    static final double MINDESTENS = 0.6;

    private FensterMass() {
    }

    /** Faktor aus der nutzbaren Bildschirmfläche (ohne Taskleiste); 1 = unverändert. */
    public static double faktor(double breite, double hoehe) {
        return Math.max(MINDESTENS, Math.min(1, Math.min(breite / BREITE, hoehe / HOEHE)));
    }
}
