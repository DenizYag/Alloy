package de.studienplaner.ui;

import de.studienplaner.service.DialogFrage;
import de.studienplaner.service.RueckfrageText;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 13c: die eine Rückfrage (Frage als Titel, höchstens drei Punkte, Kernzahl als Badge, Gefahr-Knopf), lesbar im dunklen Design. */
@org.junit.jupiter.api.Tag("ui")
class RueckfrageDialogTest {

    @Test
    void modulLoeschenZeigtFrageZahlenUndGefahrKnopf() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            DialogFrage frage = RueckfrageText.modulLoeschen("BDB", 1, 55, null);
            ButtonType loeschen = new ButtonType("Löschen", ButtonBar.ButtonData.OK_DONE);
            Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, frage.text(), loeschen, ButtonType.CANCEL);
            Formularbausteine.frageAufbauen(dialog, frage);
            Formularbausteine.gefahr(dialog, loeschen);

            List<Label> labels = new ArrayList<>();
            sammle(dialog.getDialogPane().getContent(), labels);
            assertThat(dialog.getTitle()).isEqualTo("Modul „BDB“ löschen?");
            assertThat(labels).filteredOn(l -> l.getStyleClass().contains("dialog-titel")).extracting(Label::getText)
                    .containsExactly("Modul „BDB“ löschen?");
            assertThat(labels).filteredOn(l -> l.getStyleClass().contains("dialog-badge")).extracting(Label::getText)
                    .containsExactly("1", "55");
            assertThat(labels).filteredOn(l -> l.getStyleClass().contains("dialog-leise")).hasSize(1);
            assertThat(dialog.getDialogPane().lookupButton(loeschen).getStyleClass()).contains("knopf-gefahr");
            assertThat(LesbarkeitPruefung.pruefeFenster("Rückfrage Modul", dialog.getDialogPane().getScene())).isEmpty();
        });
    }

    private static void sammle(Node knoten, List<Label> labels) {
        if (knoten instanceof Label l) {
            labels.add(l);
        }
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammle(k, labels));
        }
    }
}
