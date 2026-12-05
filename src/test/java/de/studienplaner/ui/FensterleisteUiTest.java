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

/** Einheitliche Fensterleiste, Hover ohne Verschieben. Nur erfundene Daten. */
@Tag("ui")
class FensterleisteUiTest {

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

    /** Hover und Fokus färben nur: Größe der Kategorie-Chips, Listenzellen, Auswahlzellen und Navigationsknöpfe bleibt gleich. */
    @Test
    void hoverVerschiebtNichts() throws Exception {
        List<String> verschoben = new ArrayList<>();
        imFx(() -> {
            javafx.scene.control.ComboBox<String> chip = new javafx.scene.control.ComboBox<>();
            chip.getStyleClass().add("kategorie-wahl");
            chip.setValue("Beispiel");
            javafx.scene.control.ComboBox<String> feld = new javafx.scene.control.ComboBox<>();
            feld.getStyleClass().add("kategorie-feld");
            feld.setValue("Beispiel");
            javafx.scene.control.Button navi = new javafx.scene.control.Button("Start");
            navi.getStyleClass().addAll("nav-knopf");
            javafx.scene.control.ListView<String> liste = new javafx.scene.control.ListView<>(javafx.collections.FXCollections.observableArrayList("Eins", "Zwei"));
            liste.setPrefHeight(120);
            Scene s = new Scene(new javafx.scene.layout.VBox(chip, feld, navi, liste), 400, 300);
            s.getStylesheets().add(FensterleisteUiTest.class.getResource("/studienplaner.css").toExternalForm());
            s.getRoot().applyCss();
            ((javafx.scene.Parent) s.getRoot()).layout();
            javafx.scene.Node zelle = liste.lookup(".list-cell");
            javafx.scene.Node auswahlZelle = chip.lookup(".list-cell"); // Zelle im Feld der Auswahl
            for (javafx.scene.Node n : new javafx.scene.Node[] {chip, feld, navi, zelle, auswahlZelle}) {
                if (n == null) {
                    continue;
                }
                double b = n.prefWidth(-1);
                double h = n.prefHeight(-1);
                for (String zustand : List.of("hover", "focused")) {
                    n.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass(zustand), true);
                    s.getRoot().applyCss();
                    if (n.prefWidth(-1) != b || n.prefHeight(-1) != h) {
                        verschoben.add(n.getStyleClass() + ":" + zustand + " " + b + "x" + h + " -> " + n.prefWidth(-1) + "x" + n.prefHeight(-1));
                    }
                    n.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass(zustand), false);
                }
            }
            double naviBreite = navi.prefWidth(-1);
            navi.getStyleClass().add("nav-fokus"); // Tastaturfokus in der Leiste
            s.getRoot().applyCss();
            if (navi.prefWidth(-1) != naviBreite) {
                verschoben.add("nav-fokus");
            }
        });
        assertThat(verschoben).isEmpty();
    }

    @Test
    void tooltipAnDerEckeBleibtImFensterUndBrichtUm() throws Exception {
        List<Double> werte = new ArrayList<>();
        imFx(() -> {
            Label ziel = new Label("Ecke");
            Stage fenster = new Stage();
            fenster.setScene(new Scene(new StackPane(ziel), 600, 400));
            fenster.setX(100);
            fenster.setY(100);
            fenster.show();
            javafx.scene.control.Tooltip tipp = TooltipFabrik.neu("Ein langer Beispieltext, der umbrechen muss, weil er sonst viel breiter "
                    + "als die Höchstbreite wäre und aus dem Fenster ragen würde.");
            tipp.setAutoFix(false); // die Testruhe schiebt Fenster aus dem Bildschirm; JavaFX holte den Tooltip sonst auf den Bildschirm
            tipp.show(ziel, fenster.getX() + 590, fenster.getY() + 390); // Mausspitze fast in der Ecke unten rechts
            werte.add(tipp.getWidth());
            werte.add(fenster.getX() + fenster.getWidth() - (tipp.getX() + tipp.getWidth()));
            werte.add(tipp.getY() + tipp.getHeight());
            werte.add(fenster.getY() + 390 - 7);
            tipp.hide();
            fenster.close();
        });
        assertThat(werte.get(0)).as("bricht um").isLessThanOrEqualTo(TooltipFabrik.MAX_BREITE + 40);
        assertThat(werte.get(1)).as("rechts mindestens 8 px Rand").isGreaterThanOrEqualTo(8 - 0.5);
        assertThat(werte.get(2)).as("steht über dem Zeiger, nicht darunter").isLessThan(werte.get(3));
    }
}
