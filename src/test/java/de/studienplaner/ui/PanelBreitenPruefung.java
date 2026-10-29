package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Prüft ein rechtes Panel bei realer Breite (320 px): Nichts ragt hinaus, kein "…" im angezeigten Text, keine waagerechte Leiste. */
final class PanelBreitenPruefung {

    private PanelBreitenPruefung() {
    }

    /** Liefert die Fehler als Texte (leer = in Ordnung). */
    static List<String> pruefe(String name, TrackerRechts panel) {
        StackPane huelle = new StackPane(panel);
        Scene szene = new Scene(huelle, TrackerRechts.BREITE, 820);
        szene.getStylesheets().add(PanelBreitenPruefung.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            huelle.applyCss();
            huelle.layout();
        }
        List<String> fehler = new ArrayList<>();
        double rechts = panel.localToScene(panel.getLayoutBounds()).getMaxX() + 0.5;
        pruefeKnoten(name, panel, rechts, fehler);
        return fehler;
    }

    private static void pruefeKnoten(String name, Node knoten, double rechts, List<String> fehler) {
        if (!knoten.isVisible() || !knoten.isManaged()) {
            return;
        }
        if (knoten instanceof ScrollBar leiste && leiste.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && leiste.isVisible()
                && leiste.getParent() != null && leiste.getBoundsInLocal().getWidth() > 0 && leiste.getParent().getParent() instanceof TrackerRechts) {
            fehler.add(name + ": waagerechte Leiste");
        }
        if (knoten instanceof Labeled l && l.getScene() != null) {
            double ende = knoten.localToScene(knoten.getLayoutBounds()).getMaxX();
            if (ende > rechts && !(knoten instanceof javafx.scene.control.ScrollBar)) {
                fehler.add(name + ": ragt hinaus " + l.getText());
            }
        }
        if (knoten instanceof Text t && !t.getText().isEmpty() && t.getText().contains("…")) {
            fehler.add(name + ": Auslassungspunkte in " + t.getText());
        }
        if (knoten instanceof Parent p) {
            for (Node kind : p.getChildrenUnmodifiable()) {
                pruefeKnoten(name, kind, rechts, fehler);
            }
        }
    }
}
