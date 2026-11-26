package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

/**
 * Runde 10: eigene Titelleiste statt der Windows-Leiste (Fenster ohne Rahmen): nur „−“ (minimieren) und „✕“ (beendet wie bisher mit
 * Rückfrage). Die Leiste selbst zieht das Fenster; die Größe bleibt fest.
 */
final class FensterLeiste extends HBox {

    static final double HOEHE = 30;
    private double greifX;
    private double greifY;
    private final Button minimieren = new Button(Symbole.MINIMIEREN);
    private final Button schliessen = new Button(Symbole.ENTFERNEN);

    FensterLeiste(Stage fenster, Runnable beenden) {
        getStyleClass().add("fenster-leiste");
        setAlignment(Pos.CENTER_RIGHT);
        setMinHeight(HOEHE);
        setPrefHeight(HOEHE);
        setMaxHeight(HOEHE);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        for (Button b : new Button[] {minimieren, schliessen}) {
            b.getStyleClass().add("fenster-knopf");
            b.setFocusTraversable(false);
        }
        schliessen.getStyleClass().add("fenster-schliessen");
        minimieren.setTooltip(TooltipFabrik.neu(FensterText.MINIMIEREN));
        schliessen.setTooltip(TooltipFabrik.neu(FensterText.SCHLIESSEN));
        minimieren.setOnAction(e -> fenster.setIconified(true));
        schliessen.setOnAction(e -> beenden.run());
        getChildren().addAll(luecke, minimieren, schliessen);
        setOnMousePressed(e -> {
            greifX = e.getScreenX() - fenster.getX();
            greifY = e.getScreenY() - fenster.getY();
        });
        setOnMouseDragged(e -> {
            fenster.setX(e.getScreenX() - greifX);
            fenster.setY(e.getScreenY() - greifY);
        });
    }

    Button minimierenFuerTest() {
        return minimieren;
    }

    Button schliessenFuerTest() {
        return schliessen;
    }
}
