package de.studienplaner.ui;

import de.studienplaner.service.DialogFrage;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: einheitliche Fensterleiste, Hover ohne Verschieben. Nur erfundene Daten. */
@Tag("ui")
class Runde15UiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Test
    void rueckfragenOeffnenOhneWindowsLeisteMitEigenerLeiste() throws Exception {
        List<Object> ergebnis = new ArrayList<>();
        imFx(() -> {
            Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, "", ButtonType.OK, ButtonType.CANCEL);
            Formularbausteine.frageAufbauen(abfrage, DialogFrage.kurz("Beispiel löschen?", "Das lässt sich nicht rückgängig machen."));
            Stage fenster = (Stage) abfrage.getDialogPane().getScene().getWindow();
            ergebnis.add(fenster.getStyle());
            ergebnis.add(abfrage.getDialogPane().getHeader().lookup(".fenster-leiste") instanceof FensterLeiste);
            ergebnis.add(((Label) abfrage.getDialogPane().getHeader().lookup(".fenster-titel")).getText());
            ergebnis.add(abfrage.getDialogPane().getHeader().lookup(".dialog-kopftext").isVisible());
        });
        assertThat(ergebnis).as("Kopftext von JavaFX (Bestätigung) verschwindet").containsExactly(StageStyle.UNDECORATED, true, "Beispiel löschen?", false);
    }

    @Test
    void nebenfensterBekommtDieLeisteUndKreuzSchliesst() throws Exception {
        List<Object> ergebnis = new ArrayList<>();
        imFx(() -> {
            Stage fenster = new Stage();
            fenster.setScene(new Scene(new StackPane(new Label("Inhalt")), 300, 200));
            fenster.setTitle("Budget");
            FensterRahmen.einrichten(fenster);
            ergebnis.add(fenster.getStyle());
            BorderPane rahmen = (BorderPane) fenster.getScene().getRoot();
            ergebnis.add(rahmen.getTop() instanceof FensterLeiste);
            ergebnis.add(fenster.getHeight());
            fenster.show();
            ((FensterLeiste) rahmen.getTop()).schliessenFuerTest().fire();
            ergebnis.add(fenster.isShowing());
        });
        assertThat(ergebnis).containsExactly(StageStyle.UNDECORATED, true, 200 + FensterLeiste.HOEHE, false);
    }
}
