package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Leiste oben im Fenster, sobald ein Profil geöffnet ist: links "Zurück zum Menü", rechts der Profilname als
 * Dropdown mit "Profil bearbeiten", "Allgemeine Optionen" und "Profil wechseln". Das ist die einzige Stelle für diese Profil-Aktionen
 * (im Profilmenü gibt es dafür keine Kacheln und kein zweites Dropdown).
 */
public class Navigationsleiste extends HBox {

    private static final String NORMAL = "-fx-font-weight: bold; -fx-background-color: transparent;";
    private static final String HOVER = "-fx-font-weight: bold; -fx-background-color: #E8F0FE;";

    private final Button zumMenue = new Button("Zurück zum Menü");
    private final MenuButton profilName = new MenuButton();

    /**
     * @param zumMenueAktion  "Zurück zum Menü"
     * @param profilBearbeiten Eintrag "Profil bearbeiten" (nach dem Speichern landet man im Menü)
     * @param optionen         Eintrag "Allgemeine Optionen" (Seite mit den Optionen dieses Profils)
     * @param profilWechseln   Eintrag "Profil wechseln" (Profilauswahl, danach das Menü des gewählten Profils)
     */
    public Navigationsleiste(Runnable zumMenueAktion, Runnable profilBearbeiten, Runnable optionen,
                             Runnable profilWechseln) {
        zumMenue.setOnAction(event -> zumMenueAktion.run());

        // Der Name selbst ist das Dropdown; beim Überfahren hellt er sich leicht auf, ein Klick öffnet das Menü.
        profilName.setStyle(NORMAL);
        profilName.setOnMouseEntered(event -> profilName.setStyle(HOVER));
        profilName.setOnMouseExited(event -> profilName.setStyle(NORMAL));
        MenuItem bearbeiten = new MenuItem("Profil bearbeiten");
        bearbeiten.setOnAction(event -> profilBearbeiten.run());
        MenuItem optionenEintrag = new MenuItem("Allgemeine Optionen");
        optionenEintrag.setOnAction(event -> optionen.run());
        MenuItem wechseln = new MenuItem("Profil wechseln");
        wechseln.setOnAction(event -> profilWechseln.run());
        profilName.getItems().addAll(bearbeiten, optionenEintrag, wechseln);

        // Ein leeres Element, das allen freien Platz einnimmt: Es schiebt den Profilnamen nach rechts.
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(8, 15, 8, 15));
        setAlignment(Pos.CENTER_LEFT);
        // Dünne Linie unten als Trennung zum Inhalt (CSS: oben rechts unten links).
        setStyle("-fx-border-color: lightgray; -fx-border-width: 0 0 1 0;");
        getChildren().addAll(zumMenue, abstand, profilName);
    }

    /**
     * Passt die Leiste an die aktuelle Seite an.
     *
     * @param imMenue true im Profilmenü selbst: Dort ist "Zurück zum Menü" ausgeblendet
     */
    public void anzeigen(Studiengang profil, boolean imMenue) {
        profilName.setText(profil.getProfilName());
        // Auf dem Menü selbst wird "Zurück zum Menü" ausgeblendet (nicht ausgegraut).
        Formularbausteine.sichtbar(zumMenue, !imMenue);
    }
}
