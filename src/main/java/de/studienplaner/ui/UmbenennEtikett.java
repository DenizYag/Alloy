package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.util.function.Consumer;

/**
 * Runde 9 (D4): ein Name, den man direkt umbenennt, überall gleich (größte Ausgaben, Bündel). Ein Klick auf den Namen macht ihn zum
 * Eingabefeld; Enter oder ein Klick irgendwo anders im Fenster speichert, Esc bricht ab. Ein leerer Name heißt: zurück zum ursprünglichen
 * (das entscheidet, wer {@code speichern} bekommt; er erhält dann den leeren Text).
 */
final class UmbenennEtikett extends StackPane {

    private final Label anzeige;
    private final TextField feld = new TextField();
    private final Consumer<String> speichern;
    private EventHandler<MouseEvent> klickWoanders;
    private boolean bearbeitet;

    /** @param urspruenglich der Name vor dem Umbenennen, für den Tooltip; null = nicht umbenannt */
    UmbenennEtikett(String name, String urspruenglich, Consumer<String> speichern) {
        this.speichern = speichern;
        anzeige = new Label(name);
        anzeige.getStyleClass().add("umbenennbar");
        anzeige.setMinWidth(USE_PREF_SIZE); // Wichtiges nie abgeschnitten
        javafx.scene.control.Tooltip.install(anzeige, TooltipFabrik.neu(urspruenglich == null ? Sprache.t("Klicken zum Umbenennen", "Click to rename")
                : Sprache.englisch() ? "Original: " + urspruenglich + ". Click to rename, empty = original name."
                : "Ursprünglich: " + urspruenglich + ". Klicken zum Umbenennen, leer = ursprünglicher Name."));
        feld.setVisible(false);
        feld.setPrefColumnCount(14);
        getChildren().addAll(anzeige, feld);
        setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        anzeige.setOnMouseClicked(e -> beginnen());
        feld.setOnAction(e -> fertig(true));
        feld.setOnKeyPressed(k -> {
            if (k.getCode() == KeyCode.ESCAPE) {
                fertig(false);
                k.consume();
            }
        });
        feld.focusedProperty().addListener((o, a, fokus) -> {
            if (!fokus && bearbeitet) {
                fertig(true);
            }
        });
    }

    /** Macht den Namen zum Eingabefeld (wie ein Klick darauf). */
    void beginnen() {
        bearbeitet = true;
        feld.setText(anzeige.getText());
        anzeige.setVisible(false);
        feld.setVisible(true);
        feld.requestFocus();
        feld.selectAll();
        Scene szene = getScene();
        if (szene != null) {
            // ein Klick irgendwo anders speichert, auch auf eine Fläche, die keinen Fokus nimmt
            klickWoanders = e -> {
                if (!(e.getTarget() instanceof Node n) || !istIn(n, feld)) {
                    fertig(true);
                }
            };
            szene.addEventFilter(MouseEvent.MOUSE_PRESSED, klickWoanders);
        }
    }

    private static boolean istIn(Node n, Node in) {
        for (Node x = n; x != null; x = x.getParent()) {
            if (x == in) {
                return true;
            }
        }
        return false;
    }

    /** Beendet das Bearbeiten: speichern (Enter, Klick woanders) oder abbrechen (Esc). */
    void fertig(boolean uebernehmen) {
        if (!bearbeitet) {
            return;
        }
        bearbeitet = false;
        if (getScene() != null && klickWoanders != null) {
            getScene().removeEventFilter(MouseEvent.MOUSE_PRESSED, klickWoanders);
        }
        klickWoanders = null;
        feld.setVisible(false);
        anzeige.setVisible(true);
        String neu = feld.getText() == null ? "" : feld.getText().strip();
        if (uebernehmen && !neu.equals(anzeige.getText())) {
            speichern.accept(neu);
        }
    }

    boolean bearbeitetGerade() {
        return bearbeitet;
    }

    TextField feldFuerTest() {
        return feld;
    }

    String text() {
        return anzeige.getText();
    }
}
