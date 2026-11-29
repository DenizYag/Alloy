package de.studienplaner.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/**
 * Runde 15: die eine Stelle für den Fensterrahmen. Jedes Nebenfenster und jeder Dialog öffnet ohne Windows-Leiste und bekommt oben
 * dieselbe {@link FensterLeiste} wie das Hauptfenster (Titel, „−“, „✕“, ziehbar).
 */
final class FensterRahmen {

    private FensterRahmen() {
    }

    /** Eigenes Fenster: nach {@code setScene} und vor dem Zeigen aufrufen. Eine feste Szenengröße wächst um die Leiste. */
    static void einrichten(Stage fenster) {
        fenster.initStyle(StageStyle.UNDECORATED);
        Scene szene = fenster.getScene();
        double breite = szene.getWidth();
        double hoehe = szene.getHeight();
        Parent inhalt = szene.getRoot();
        szene.setRoot(new Region()); // ein Szenen-Wurzelknoten darf nicht zugleich Kind sein
        BorderPane rahmen = new BorderPane(inhalt);
        rahmen.setTop(new FensterLeiste(fenster));
        rahmen.getStyleClass().add("fenster-rahmen");
        szene.setRoot(rahmen);
        if (breite > 0 && hoehe > 0) {
            fenster.setWidth(breite);
            fenster.setHeight(hoehe + FensterLeiste.HOEHE);
        }
    }

    /** Dialog (über {@link Formularbausteine#stylen}): die Leiste steht als Kopf der DialogPane. Mehrfacher Aufruf schadet nicht. */
    static void einrichten(DialogPane pane) {
        if (pane.getScene() == null || !(pane.getScene().getWindow() instanceof Stage fenster)
                || fenster.isShowing() || fenster.getStyle() != StageStyle.DECORATED) {
            return;
        }
        fenster.initStyle(StageStyle.UNDECORATED);
        // Ein eigener Kopf ersetzt den Kopftext von JavaFX: ein gesetzter Kopftext steht darum unter der Leiste.
        Label kopfText = new Label();
        kopfText.getStyleClass().add("dialog-kopftext");
        kopfText.setWrapText(true);
        kopfText.textProperty().bind(pane.headerTextProperty());
        Formularbausteine.nurSichtbarWenn(kopfText.textProperty().isNotEmpty(), kopfText);
        pane.setHeader(new VBox(new FensterLeiste(fenster), kopfText));
    }
}
