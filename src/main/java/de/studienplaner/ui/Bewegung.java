package de.studienplaner.ui;

import javafx.animation.FadeTransition;
import javafx.scene.Node;
import javafx.util.Duration;

import java.util.function.BooleanSupplier;

/**
 * Runde 10: weiche Übergänge an EINER Stelle. Ob sie laufen, entscheidet die globale Option „Animationen“ (gesetzt beim Start in
 * {@code StudienplanerFx}); aus heißt: sofort, ohne Übergang.
 */
final class Bewegung {

    /** Dauer eines Übergangs (Hover, Aufklappen, Seitenwechsel). */
    static final Duration DAUER = Duration.millis(180);

    /** Option „Animationen“ (global); ohne Start der App an. */
    static BooleanSupplier an = () -> true;

    private Bewegung() {
    }

    /** Blendet einen Knoten ein (sichtbar) oder aus. */
    static void blenden(Node knoten, boolean sichtbar) {
        double ziel = sichtbar ? 1 : 0;
        if (!an.getAsBoolean()) {
            knoten.setOpacity(ziel);
            return;
        }
        FadeTransition f = new FadeTransition(DAUER, knoten);
        f.setToValue(ziel);
        f.play();
    }
}
