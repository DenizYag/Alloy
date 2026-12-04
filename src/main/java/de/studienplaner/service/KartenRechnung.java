package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Rechnung für die Karte unter einer Laufstrecke (rein, ohne JavaFX und Spring): Web-Mercator wie bei OpenStreetMap. Kacheln sind 256 × 256
 * Pixel; bei Zoom z ist die Welt 256 · 2^z Pixel breit. Gesucht ist der größte Zoom, bei dem die ganze Strecke mit Rand in die Fläche passt.
 */
public final class KartenRechnung {

    public static final int KACHEL = 256;
    /** Höchstens so nah (Runde 6: 16 statt 17), damit auch eine sehr kleine Runde noch Straßen und Umgebung zeigt. */
    public static final int ZOOM_MAX = 16;
    /** Kleiner als so viele Meter in jede Richtung ist keine Strecke (Laufband, GPS ohne Empfang): alle Punkte liegen an einem Ort. */
    public static final double MIN_METER = 25;
    public static final int ZOOM_MIN = 3;

    /** Ein Ausschnitt: Zoom, linke obere Ecke in Weltpixeln, und die Kacheln (x, y) darin. */
    public record Ausschnitt(int zoom, double links, double oben, List<int[]> kacheln) { }

    private KartenRechnung() {
    }

    /** Weltpixel (x, y) eines Punkts (Breite, Länge in Grad) bei Zoom z. */
    public static double[] pixel(double breite, double laenge, int zoom) {
        double welt = KACHEL * Math.pow(2, zoom);
        double x = (laenge + 180) / 360 * welt;
        double sin = Math.sin(Math.toRadians(Math.max(-85.0511, Math.min(85.0511, breite))));
        double y = (0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI)) * welt;
        return new double[] {x, y};
    }

    /** Der Ausschnitt für die Strecke in einer Fläche {@code breite} × {@code hoehe} mit {@code rand} Pixeln Luft; die Strecke steht mittig. */
    public static Ausschnitt ausschnitt(List<double[]> punkte, double breite, double hoehe, double rand) {
        if (punkte.isEmpty()) {
            throw new IllegalArgumentException(Sprache.t("Ohne Punkte gibt es keine Karte.", "Without points there is no map."));
        }
        int zoom = ZOOM_MAX;
        double[] grenzen = grenzen(punkte, zoom);
        while (zoom > ZOOM_MIN && (grenzen[2] - grenzen[0] > breite - 2 * rand || grenzen[3] - grenzen[1] > hoehe - 2 * rand)) {
            zoom--;
            grenzen = grenzen(punkte, zoom);
        }
        double links = (grenzen[0] + grenzen[2]) / 2 - breite / 2;
        double oben = (grenzen[1] + grenzen[3]) / 2 - hoehe / 2;
        int anzahl = 1 << zoom;
        List<int[]> kacheln = new ArrayList<>();
        for (int y = (int) Math.floor(oben / KACHEL); y <= (int) Math.floor((oben + hoehe) / KACHEL); y++) {
            for (int x = (int) Math.floor(links / KACHEL); x <= (int) Math.floor((links + breite) / KACHEL); x++) {
                if (y >= 0 && y < anzahl) {
                    kacheln.add(new int[] {Math.floorMod(x, anzahl), y, x});
                }
            }
        }
        return new Ausschnitt(zoom, links, oben, kacheln);
    }

    /** Wie weit die Strecke reicht: die größere Seite des umgebenden Rechtecks in Metern (genähert, genügt für kurze Strecken). */
    public static double ausdehnungMeter(List<double[]> punkte) {
        double minB = Double.MAX_VALUE;
        double maxB = -Double.MAX_VALUE;
        double minL = Double.MAX_VALUE;
        double maxL = -Double.MAX_VALUE;
        for (double[] p : punkte) {
            minB = Math.min(minB, p[0]);
            maxB = Math.max(maxB, p[0]);
            minL = Math.min(minL, p[1]);
            maxL = Math.max(maxL, p[1]);
        }
        if (punkte.isEmpty()) {
            return 0;
        }
        double meterJeGrad = 111_320;
        return Math.max((maxB - minB) * meterJeGrad, (maxL - minL) * meterJeGrad * Math.cos(Math.toRadians((minB + maxB) / 2)));
    }

    /** Ob es überhaupt eine Strecke zu zeigen gibt (mindestens zwei Punkte, nicht alle an einem Ort). */
    public static boolean istStrecke(List<double[]> punkte) {
        return punkte.size() >= 2 && ausdehnungMeter(punkte) >= MIN_METER;
    }

    /** minX, minY, maxX, maxY in Weltpixeln. */
    private static double[] grenzen(List<double[]> punkte, int zoom) {
        double[] g = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double[] p : punkte) {
            double[] xy = pixel(p[0], p[1], zoom);
            g[0] = Math.min(g[0], xy[0]);
            g[1] = Math.min(g[1], xy[1]);
            g[2] = Math.max(g[2], xy[0]);
            g[3] = Math.max(g[3], xy[1]);
        }
        return g;
    }
}
