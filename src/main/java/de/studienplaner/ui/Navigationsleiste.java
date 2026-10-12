package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Leiste oben im Fenster, sobald ein Profil geöffnet ist:
 * links die Zurück-Knöpfe, rechts der Name des Profils.
 */
public class Navigationsleiste extends HBox {

    private final Button zumMenue = new Button("Zurück zum Menü");
    private final Label profilName = new Label();

    public Navigationsleiste(Runnable zumMenueAktion, Runnable zuDenProfilenAktion) {
        zumMenue.setOnAction(event -> zumMenueAktion.run());
        Button zuDenProfilen = new Button("Zurück zu den Profilen");
        zuDenProfilen.setOnAction(event -> zuDenProfilenAktion.run());

        // Ein leeres Element, das allen freien Platz einnimmt: Es schiebt den Profilnamen nach rechts.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(8, 15, 8, 15));
        setAlignment(Pos.CENTER_LEFT);
        // Dünne Linie unten als Trennung zum Inhalt (CSS: oben rechts unten links).
        setStyle("-fx-border-color: lightgray; -fx-border-width: 0 0 1 0;");
        getChildren().addAll(zumMenue, zuDenProfilen, abstand, profilName);
    }

    /**
     * Passt die Leiste an die aktuelle Seite an.
     *
     * @param imMenue true im Profilmenü selbst: Dort ist "Zurück zum Menü" ausgegraut
     */
    public void anzeigen(Studiengang profil, boolean imMenue) {
        profilName.setText(profil.getProfilName());
        zumMenue.setDisable(imMenue);
    }
}
