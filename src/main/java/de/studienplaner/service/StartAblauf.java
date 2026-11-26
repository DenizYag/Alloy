package de.studienplaner.service;

/**
 * Runde 10 (Teil 8): die Regeln der Startanimation (rein, ohne JavaFX und Spring). Sie läuft nur mit der Option „Animationen“ und nie in
 * Tests ({@code -Dtestruhe=an}); ist die App fertig gestartet, blendet sie in {@link #AUSBLENDEN_MS} aus. Runde 11: Startkarte statt Bildfolge.
 */
public final class StartAblauf {

    public static final int AUSBLENDEN_MS = 300;

    private StartAblauf() {
    }

    /** Zeigen? Nur mit Option an und nicht in der Testruhe. */
    public static boolean zeigen(boolean optionAn, String testruhe) {
        return optionAn && !"an".equalsIgnoreCase(testruhe);
    }

    /** Ohne gemerkte Dauer (erster Start) rechnet der Ladebalken mit so vielen Millisekunden. */
    public static final long ERWARTET_STANDARD_MS = 5000; // Runde 11: der Start dauert mit Klassenarchiv etwa 4 s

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
