package de.studienplaner.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.util.List;

/** Hilfen der Tests für das Fehlerkonzept: grauer Knopf, Blasenebene um einen Inhalt legen, Blasentexte lesen. */
final class FehlerkonzeptHilfe {

    private FehlerkonzeptHilfe() {
    }

    /** Der Knopf ist "unvollständig": grau, aber nie gesperrt (klickbar, per Tab erreichbar). */
    static boolean grau(Button knopf) {
        return !knopf.isDisabled() && knopf.getStyleClass().contains("knopf-unvollstaendig") && !knopf.getStyleClass().contains("hauptknopf");
    }

    /**
     * Legt eine Blasenebene über den Inhalt (wie StudienplanerFx): Hat der Inhalt schon eine Szene, wird deren Wurzel getauscht, sonst
     * entsteht ein Fenster von 1280 x 820. Gibt die Hülle zurück; ein zweiter Aufruf für denselben Inhalt liefert dieselbe Hülle.
     */
    static StackPane huelle(Node inhalt) {
        if (inhalt.getParent() instanceof StackPane vorhanden && vorhanden.getStyleClass().contains("test-huelle")) {
            return vorhanden;
        }
        Scene szene = inhalt.getScene();
        if (szene != null) {
            szene.setRoot(new Group());
        }
        StackPane huelle = new StackPane(inhalt, Sprechblase.installieren());
        huelle.getStyleClass().add("test-huelle");
        if (szene == null) {
            szene = new Scene(huelle, 1280, 820);
        } else {
            szene.setRoot(huelle);
        }
        szene.getStylesheets().add(FehlerkonzeptHilfe.class.getResource("/studienplaner.css").toExternalForm());
        huelle.applyCss();
        huelle.layout();
        return huelle;
    }

    /** Die Sätze der Blasen, die gerade im Fenster stehen. */
    static List<String> blasen(Node huelle) {
        return huelle.lookupAll(".sprechblase").stream().map(n -> ((Label) n).getText()).toList();
    }
}
