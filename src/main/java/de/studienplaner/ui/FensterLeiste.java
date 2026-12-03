package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

/**
 * Runde 10: eigene Titelleiste statt der Windows-Leiste (Fenster ohne Rahmen): nur „−“ (minimieren) und „✕“ (beendet wie bisher mit
 * Rückfrage). Die Leiste selbst zieht das Fenster; die Größe bleibt fest. Runde 15: dieselbe Leiste mit dem Fenstertitel in jedem
 * Dialog und Nebenfenster ({@link FensterRahmen}).
 */
final class FensterLeiste extends HBox {

    static final double HOEHE = 30;
    private double greifX;
    private double greifY;
    private final Button minimieren = new Button(Symbole.MINIMIEREN);
    private final Button schliessen = new Button(Symbole.ENTFERNEN);

    /** Nebenfenster und Dialoge: „✕“ wirkt wie das Kreuz der Windows-Leiste (Schließ-Anfrage, die das Fenster selbst prüfen kann). */
    FensterLeiste(Stage fenster) {
        this(fenster, () -> fenster.fireEvent(new WindowEvent(fenster, WindowEvent.WINDOW_CLOSE_REQUEST)));
    }

    FensterLeiste(Stage fenster, Runnable beenden) {
        getStyleClass().add("fenster-leiste");
        setAlignment(Pos.CENTER_LEFT);
        setMinHeight(HOEHE);
        setPrefHeight(HOEHE);
        setMaxHeight(HOEHE);
        Label titel = new Label();
        titel.getStyleClass().add("fenster-titel");
        titel.textProperty().bind(fenster.titleProperty());
        titel.setMinWidth(0);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        for (Button b : new Button[] {minimieren, schliessen}) {
            b.getStyleClass().add("fenster-knopf");
            b.setFocusTraversable(false);
        }
        schliessen.getStyleClass().add("fenster-schliessen");
        minimieren.setTooltip(TooltipFabrik.neu(FensterText.MINIMIEREN));
        schliessen.setTooltip(TooltipFabrik.neu(FensterText.SCHLIESSEN));
        minimieren.setAccessibleText(FensterText.MINIMIEREN);
        schliessen.setAccessibleText(FensterText.SCHLIESSEN);
        // Ein Dialog minimiert das Hauptfenster: Windows nimmt die Dialoge mit und bringt sie beim Wiederherstellen zurück.
        minimieren.setOnAction(e -> oberstes(fenster).setIconified(true));
        schliessen.setOnAction(e -> beenden.run());
        getChildren().addAll(titel, luecke, minimieren, schliessen);
        setOnMousePressed(e -> {
            greifX = e.getScreenX() - fenster.getX();
            greifY = e.getScreenY() - fenster.getY();
        });
        setOnMouseDragged(e -> {
            fenster.setX(e.getScreenX() - greifX);
            fenster.setY(e.getScreenY() - greifY);
        });
    }

    private static Stage oberstes(Stage fenster) {
        Stage oben = fenster;
        for (Window w = fenster.getOwner(); w != null; w = w instanceof Stage s ? s.getOwner() : null) {
            if (w instanceof Stage s) {
                oben = s;
            }
        }
        return oben;
    }

    Button minimierenFuerTest() {
        return minimieren;
    }

    Button schliessenFuerTest() {
        return schliessen;
    }
}
