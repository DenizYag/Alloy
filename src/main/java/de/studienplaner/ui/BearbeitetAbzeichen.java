package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Das kleine runde ✎-Abzeichen (14 px, weißer Kreis, Stift in der Farbe der Kennzeichnung) oben rechts an größeren
 * Kacheln des bearbeiteten Eintrags (Blöcke in Woche und Tag, Balken, Aufgaben-Teile): ein Formhinweis, damit die
 * Kennzeichnung nicht nur an der Farbe hängt. Chips im Monat bekommen keins. Das Abzeichen ist ein eigener Knoten
 * neben der Kachel im selben Container (nicht verwaltet, mausdurchlässig): Es verändert weder Größe noch Lage
 * irgendeiner Kachel.
 */
final class BearbeitetAbzeichen {

    /** Eigenschaft einer Kachel, die ein Abzeichen tragen darf. */
    static final String ERLAUBT = "abzeichenErlaubt";
    static final double GROESSE = 14;
    private static final String KNOTEN = "abzeichenKnoten";
    private static final double RAND = 3;

    private BearbeitetAbzeichen() {
    }

    /** Erlaubt der Kachel ein Abzeichen (sie ist groß genug, kein Chip). */
    static void erlauben(Node kachel) {
        kachel.getProperties().put(ERLAUBT, Boolean.TRUE);
    }

    /** Das Abzeichen selbst: weißer Kreis mit Stift. */
    static StackPane abzeichen() {
        Circle kreis = new Circle(GROESSE / 2, Color.WHITE);
        Label stift = new Label(Symbole.BEARBEITEN);
        stift.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + BearbeitetMarkierung.RAND_FARBE + ";");
        StackPane feld = new StackPane(kreis, stift);
        feld.setMinSize(GROESSE, GROESSE);
        feld.setPrefSize(GROESSE, GROESSE);
        feld.setMaxSize(GROESSE, GROESSE);
        feld.setManaged(false);
        feld.setMouseTransparent(true);
        feld.setViewOrder(-2);
        return feld;
    }

    /** Setzt oder entfernt das Abzeichen an einer Kachel (nur wenn sie eins tragen darf). */
    static void setzen(Node kachel, boolean aktiv) {
        if (!Boolean.TRUE.equals(kachel.getProperties().get(ERLAUBT))) {
            return;
        }
        StackPane alt = (StackPane) kachel.getProperties().get(KNOTEN);
        if (!aktiv) {
            if (alt != null) {
                entfernen(alt);
                kachel.getProperties().remove(KNOTEN);
            }
            return;
        }
        if (alt != null) {
            return;
        }
        StackPane neu = abzeichen();
        kachel.getProperties().put(KNOTEN, neu);
        Runnable platzieren = () -> {
            neu.setLayoutX(kachel.getLayoutX() + kachel.getLayoutBounds().getMaxX() - GROESSE - RAND);
            neu.setLayoutY(kachel.getLayoutY() + RAND);
        };
        kachel.layoutXProperty().addListener((o, a, b) -> platzieren.run());
        kachel.layoutYProperty().addListener((o, a, b) -> platzieren.run());
        kachel.layoutBoundsProperty().addListener((o, a, b) -> platzieren.run());
        // Die Kachel hängt beim Anmelden oft noch nicht in ihrem Container: Das Abzeichen folgt ihr dorthin.
        kachel.parentProperty().addListener((o, alterContainer, neuerContainer) -> {
            if (kachel.getProperties().get(KNOTEN) != neu) {
                return;
            }
            entfernen(neu);
            anhaengen(neuerContainer, neu);
            platzieren.run();
        });
        anhaengen(kachel.getParent(), neu);
        platzieren.run();
    }

    private static void anhaengen(Parent container, Node abzeichen) {
        if (container instanceof Pane pane && !pane.getChildren().contains(abzeichen)) {
            pane.getChildren().add(abzeichen);
        }
    }

    private static void entfernen(Node abzeichen) {
        if (abzeichen.getParent() instanceof Pane pane) {
            pane.getChildren().remove(abzeichen);
        }
    }
}
