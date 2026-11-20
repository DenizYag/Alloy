package de.studienplaner.ui;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.shape.Line;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Der Zeiger eines Liniendiagramms (Runde 5): Man muss keinen Punkt genau treffen. Wo die Maus über der Fläche steht, sucht der Zeiger den
 * nächsten Tag mit Wert, zeigt dort eine senkrechte Linie, hebt die Punkte aller Linien an diesem Tag hervor und nennt ihre Werte in einem
 * Tooltip. Den Text je Punkt legt {@link LebenBausteine} am Punkt ab ({@link #TEXT}); ohne Text zählt der Punkt nicht (z. B. eine Ziellinie).
 */
final class DiagrammZeiger {

    /** Schlüssel in den Eigenschaften eines Punkt-Knotens: ein {@code Supplier<String>} mit Datum, Linie und Wert. */
    static final String TEXT = "zeiger-text";
    private static final String AKTIV = "zeiger-aktiv";
    /** Weiter als so viele Pixel vom nächsten Punkt entfernt zeigt der Zeiger nichts. */
    private static final double FANG = 60;

    private DiagrammZeiger() {
    }

    static void einrichten(LineChart<Number, Number> diagramm) {
        Line senkrecht = new Line();
        senkrecht.getStyleClass().add("zeiger-linie");
        senkrecht.setManaged(false);
        senkrecht.setMouseTransparent(true);
        senkrecht.setVisible(false);
        Tooltip tipp = TooltipFabrik.neu("");
        List<Node> aktiv = new ArrayList<>();
        diagramm.getProperties().put("zeiger-linie", senkrecht);
        diagramm.addEventFilter(MouseEvent.MOUSE_MOVED, e -> bewegen(diagramm, e, senkrecht, tipp, aktiv));
        diagramm.addEventFilter(MouseEvent.MOUSE_EXITED, e -> {
            senkrecht.setVisible(false);
            tipp.hide();
            aktiv.forEach(n -> n.getStyleClass().remove(AKTIV));
            aktiv.clear();
        });
    }

    private static void bewegen(LineChart<Number, Number> diagramm, MouseEvent e, Line senkrecht, Tooltip tipp, List<Node> aktiv) {
        if (senkrecht.getParent() == null) {
            // erst jetzt gibt es die Fläche (die Skin baut sie beim ersten Zeigen); die Linie kommt in ihr Elternteil
            Node flaeche = diagramm.lookup(".chart-plot-background");
            if (flaeche != null && flaeche.getParent() instanceof javafx.scene.Group gruppe) {
                gruppe.getChildren().add(senkrecht);
            } else if (flaeche != null && flaeche.getParent() instanceof javafx.scene.layout.Pane plot) {
                plot.getChildren().add(senkrecht);
            }
        }
        NumberAxis x = (NumberAxis) diagramm.getXAxis();
        Point2D inAchse = x.sceneToLocal(e.getSceneX(), e.getSceneY());
        double mausX = inAchse.getX();
        // nächster Punkt (in Pixeln) über alle Linien mit Text
        double bester = Double.MAX_VALUE;
        Number besterTag = null;
        for (XYChart.Series<Number, Number> reihe : diagramm.getData()) {
            for (XYChart.Data<Number, Number> d : reihe.getData()) {
                if (d.getNode() == null || !(d.getNode().getProperties().get(TEXT) instanceof Supplier<?>)) {
                    continue;
                }
                double abstand = Math.abs(x.getDisplayPosition(d.getXValue()) - mausX);
                if (abstand < bester) {
                    bester = abstand;
                    besterTag = d.getXValue();
                }
            }
        }
        aktiv.forEach(n -> n.getStyleClass().remove(AKTIV));
        aktiv.clear();
        if (besterTag == null || bester > FANG) {
            senkrecht.setVisible(false);
            tipp.hide();
            return;
        }
        List<String> zeilen = new ArrayList<>();
        Node erster = null;
        for (XYChart.Series<Number, Number> reihe : diagramm.getData()) {
            for (XYChart.Data<Number, Number> d : reihe.getData()) {
                if (d.getNode() != null && d.getXValue().doubleValue() == besterTag.doubleValue()
                        && d.getNode().getProperties().get(TEXT) instanceof Supplier<?> text) {
                    String t = String.valueOf(text.get());
                    // die erste Zeile (Datum) nur einmal
                    if (zeilen.isEmpty()) {
                        zeilen.add(t);
                    } else {
                        zeilen.add(t.contains("\n") ? t.substring(t.indexOf('\n') + 1) : t);
                    }
                    d.getNode().getStyleClass().add(AKTIV);
                    aktiv.add(d.getNode());
                    erster = erster == null ? d.getNode() : erster;
                }
            }
        }
        if (erster == null) {
            return;
        }
        Node flaeche = diagramm.lookup(".chart-plot-background");
        if (flaeche != null && senkrecht.getParent() != null) {
            Point2D oben = senkrecht.getParent().sceneToLocal(flaeche.localToScene(0, 0));
            Point2D unten = senkrecht.getParent().sceneToLocal(flaeche.localToScene(0, flaeche.getLayoutBounds().getHeight()));
            double px = senkrecht.getParent().sceneToLocal(erster.localToScene(erster.getLayoutBounds().getCenterX(), 0)).getX();
            senkrecht.setStartX(px);
            senkrecht.setEndX(px);
            senkrecht.setStartY(oben.getY());
            senkrecht.setEndY(unten.getY());
            senkrecht.setVisible(true);
            senkrecht.toFront();
        }
        tipp.setText(String.join("\n", zeilen));
        if (!tipp.isShowing()) {
            tipp.show(diagramm, e.getScreenX() + 16, e.getScreenY() + 12);
        } else {
            tipp.setAnchorX(e.getScreenX() + 16);
            tipp.setAnchorY(e.getScreenY() + 12);
        }
    }
}
