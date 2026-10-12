package de.studienplaner.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Einfache Seite für Funktionen, die noch nicht gebaut sind.
 */
public class PlatzhalterSeite extends VBox {

    public PlatzhalterSeite(String titel, String hinweis) {
        setSpacing(10);
        setPadding(new Insets(20));
        getChildren().addAll(ueberschrift(titel), new Label(hinweis));
    }
}
