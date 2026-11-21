package de.studienplaner.ui;

import de.studienplaner.service.WidgetRegeln;
import javafx.scene.Node;

import java.util.function.Supplier;

/**
 * Der Inhalt des Widgets (für das Widget selbst und die Vorschau in den Einstellungen). Runde 9 (7b): nur noch der Timer, als Stoppuhr im
 * Barren-Look ({@code .widget-stoppuhr} in der CSS); Heute, To-dos und Lernfortschritt sind weg (gespeicherte alte Werte fallen beim Lesen
 * weg, {@link WidgetRegeln#lesen}).
 */
final class WidgetInhalt {

    static final double BREITE = 220;

    private WidgetInhalt() {
    }

    /** Der Teil eines Inhalts; es gibt nur den Timer. */
    static Node teil(WidgetRegeln.Inhalt i, Supplier<Node> timer) {
        return switch (i) {
            case TIMER -> timer.get();
        };
    }
}
