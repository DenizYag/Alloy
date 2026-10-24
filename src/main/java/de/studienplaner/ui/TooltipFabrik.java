package de.studienplaner.ui;

import javafx.scene.control.Tooltip;
import javafx.util.Duration;

/**
 * Die EINZIGE Stelle, die Tooltips erzeugt: Alle erscheinen nach 0,5 s und bleiben so lange stehen, dass auch längere Sätze
 * gelesen werden können. Der Tooltip eines deaktivierten Elements gehört per {@code Tooltip.install} an einen umgebenden Knoten
 * (ein deaktivierter Knoten bekommt keine Mausereignisse).
 */
final class TooltipFabrik {

    static final Duration VERZOEGERUNG = Duration.millis(500);
    static final Duration ANZEIGEDAUER = Duration.seconds(30);

    private TooltipFabrik() {
    }

    static Tooltip neu() {
        Tooltip tipp = new Tooltip();
        tipp.setShowDelay(VERZOEGERUNG);
        tipp.setShowDuration(ANZEIGEDAUER);
        return tipp;
    }

    static Tooltip neu(String text) {
        Tooltip tipp = neu();
        tipp.setText(text);
        return tipp;
    }
}
