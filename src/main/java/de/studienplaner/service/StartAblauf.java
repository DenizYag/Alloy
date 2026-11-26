package de.studienplaner.service;

/**
 * Runde 10 (Teil 8): die Regeln der Startanimation (rein, ohne JavaFX und Spring). Sie läuft nur mit der Option „Animationen“ und nie in
 * Tests ({@code -Dtestruhe=an}); die Bildfolge spielt mit {@link #FPS} und pendelt danach im Strahlen-Teil, bis die App fertig gestartet ist; dann
 * blendet sie in {@link #AUSBLENDEN_MS} aus, also nie länger als der Start plus 0,5 s.
 */
public final class StartAblauf {

    public static final int FPS = 30;
    public static final int AUSBLENDEN_MS = 300;
    /** Ab diesem Bild pendelt die Folge (nach der Überblendung zum Strahlen-Teil). */
    public static final int SCHLEIFE_AB = 36;

    private StartAblauf() {
    }

    /** Zeigen? Nur mit Option an und nicht in der Testruhe. */
    public static boolean zeigen(boolean optionAn, String testruhe) {
        return optionAn && !"an".equalsIgnoreCase(testruhe);
    }

    /**
     * Runde 10 (Prüfung 22.11.): Das Bild (0 bis bilder−1) nach {@code vergangenMs}. Nach dem ersten Durchlauf pendelt die Folge zwischen
     * {@code schleifeAb} und dem letzten Bild hin und her (ohne Sprung), bis die App fertig gestartet ist.
     */
    public static int bild(long vergangenMs, int bilder, int schleifeAb) {
        if (bilder <= 0) {
            return 0;
        }
        long i = Math.max(0, vergangenMs) * FPS / 1000;
        if (i < bilder) {
            return (int) i;
        }
        int ab = Math.max(0, Math.min(schleifeAb, bilder - 1));
        int laenge = bilder - 1 - ab;
        if (laenge <= 0) {
            return bilder - 1;
        }
        long weg = (i - (bilder - 1)) % (2L * laenge);
        return (int) (weg < laenge ? bilder - 1 - weg : ab + (weg - laenge));
    }

    /** Ohne gemerkte Dauer (erster Start) rechnet der Ladebalken mit so vielen Millisekunden. */
    public static final long ERWARTET_STANDARD_MS = 6000;

    /**
     * Runde 10: Stand des Ladebalkens (0 bis 1). Bis zur Dauer des letzten Starts linear bis 0,9, danach langsam gegen 0,97;
     * 1 erst, wenn das Fenster steht. Ein gemeldeter Zwischenstand der App ({@code meilenstein}) zieht den Balken nach vorn, nie zurück.
     */
    public static double fortschritt(long vergangenMs, long erwartetMs, double meilenstein) {
        double t = Math.max(0, vergangenMs) / (double) (erwartetMs > 0 ? erwartetMs : ERWARTET_STANDARD_MS);
        double geschaetzt = t <= 1 ? 0.9 * t : 0.9 + 0.07 * (1 - Math.exp(-2 * (t - 1)));
        return Math.min(0.97, Math.max(geschaetzt, Math.min(meilenstein, 0.97)));
    }
}
