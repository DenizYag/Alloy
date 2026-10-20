package de.studienplaner.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Das feste rechte Feld (320 px) im Arbeit, wie das RechtesFeld der Klausurübersicht: Es zeigt entweder die
 * Statistik oder ein Formular und teilt sich den Platz mit ihnen. Es trägt die CSS-Klasse "inhaltsfeld": ein Klick
 * hinein löscht nie die Auswahl der Tabelle.
 */
final class TrackerRechts extends ScrollPane {

    static final double BREITE = 320;

    TrackerRechts() {
        getStyleClass().add(Leerklick.INHALTSFELD);
        setFitToWidth(true);
        // Der Inhalt füllt die Höhe: Im Stundenkonto nimmt die Liste den freien Platz, nur sie scrollt.
        setFitToHeight(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
    }

    /** Zeigt den Inhalt (Statistik oder Formular). */
    void zeige(Node inhalt) {
        setContent(inhalt);
    }

    /** Eine Zeile "Name … Wert" der Statistik: der Name links, der Wert rechts. */
    static HBox zeile(String name, String wert) {
        Label links = new Label(name);
        links.setWrapText(true);
        Label rechts = new Label(wert);
        rechts.setStyle("-fx-font-weight: bold;");
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        return new HBox(6, links, abstand, rechts);
    }

    /** Ein grauer, umbrechender Hinweistext. */
    static Label hinweis(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle(Formularbausteine.GRAUER_TEXT);
        return label;
    }

    /** Ein Inhaltsrahmen mit dem Innenabstand aller Seitenfelder. */
    static VBox rahmen() {
        VBox box = new VBox(6);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-font-size: 12px;");
        box.getStyleClass().add(Leerklick.INHALTSFELD);
        return box;
    }
}
