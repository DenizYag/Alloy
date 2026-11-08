package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.Control;

/**
 * Die EINE Stelle für "diese Zelle oder dieses Feld hat einen Fehler": roter Rand über die CSS-Klasse {@code fehlerfeld}
 * (studienplaner.css), optional mit Tooltip, der den Grund nennt. Warnungen sind etwas anderes (orange, {@code warnFelder}).
 */
final class FehlerZelle {

    static final String KLASSE = "fehlerfeld";

    private FehlerZelle() {
    }

    static void setzen(Node knoten, boolean fehler) {
        if (fehler == hat(knoten)) {
            return; // nichts ändern: Jedes Umschalten der Klasse stößt ein neues Anwenden des CSS an (stört zum Beispiel offene Listen)
        }
        if (fehler) {
            knoten.getStyleClass().add(KLASSE);
        } else {
            knoten.getStyleClass().remove(KLASSE);
        }
    }

    /** Roter Rand mit dem Grund als Tooltip; {@code grund == null} nimmt Rand und Tooltip weg. */
    static void setzen(Control knoten, String grund) {
        setzen(knoten, grund != null);
        knoten.setTooltip(grund == null ? null : TooltipFabrik.geteilt(grund));
    }

    static boolean hat(Node knoten) {
        return knoten.getStyleClass().contains(KLASSE);
    }
}
