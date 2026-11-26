package de.studienplaner.ui;

import de.studienplaner.ui.FormularAuswahl.Antwort;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

import java.util.Optional;

/**
 * Der EINE Dialog "Änderungen speichern?" der ganzen App mit den Knöpfen "Speichern" (Standard, Enter), "Verwerfen" und
 * "Abbrechen" (Esc und das Schließen-Kreuz). Er entscheidet nichts; was die Antwort bewirkt, steht in {@link FormularAuswahl}.
 */
final class AenderungenDialog {

    static final String TITEL = "Änderungen speichern?";
    static final String TEXT = "Im Formular gibt es Änderungen, die noch nicht gespeichert sind.";

    static final String VERWERFEN_TITEL = "Änderungen verwerfen?";
    static final String VERWERFEN_TEXT = "Die Angaben sind noch nicht vollständig, deshalb lässt sich nichts speichern. Beim Wechsel gehen deine Änderungen verloren.";

    private AenderungenDialog() {
    }

    /**
     * Die Frage für ein Formular, das sich nicht speichern lässt (Pflichtfelder fehlen): "Verwerfen" oder "Zurück" (Standard, Esc und
     * Schließen-Kreuz). true = verwerfen.
     */
    static boolean verwerfenFragen() {
        ButtonType verwerfen = new ButtonType("Verwerfen", ButtonBar.ButtonData.NO);
        ButtonType zurueck = new ButtonType("Zurück", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, VERWERFEN_TEXT, verwerfen, zurueck);
        Formularbausteine.stylen(abfrage.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        abfrage.setTitle(VERWERFEN_TITEL);
        abfrage.setHeaderText(null);
        ((Button) abfrage.getDialogPane().lookupButton(verwerfen)).setDefaultButton(false);
        ((Button) abfrage.getDialogPane().lookupButton(zurueck)).setDefaultButton(true);
        Optional<ButtonType> antwort = abfrage.showAndWait();
        return antwort.isPresent() && antwort.get() == verwerfen;
    }

    static Antwort fragen() {
        // YES, NO und CANCEL_CLOSE stehen unter Windows von links nach rechts: Speichern, Verwerfen, Abbrechen.
        ButtonType speichern = new ButtonType("Speichern", ButtonBar.ButtonData.YES);
        ButtonType verwerfen = new ButtonType("Verwerfen", ButtonBar.ButtonData.NO);
        ButtonType abbrechen = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, TEXT, speichern, verwerfen, abbrechen);
        Formularbausteine.stylen(abfrage.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        abfrage.setTitle(TITEL);
        abfrage.setHeaderText(null);
        ((Button) abfrage.getDialogPane().lookupButton(speichern)).setDefaultButton(true);
        ((Button) abfrage.getDialogPane().lookupButton(verwerfen)).setDefaultButton(false);
        ((Button) abfrage.getDialogPane().lookupButton(abbrechen)).setDefaultButton(false);
        Optional<ButtonType> antwort = abfrage.showAndWait();
        if (antwort.isPresent() && antwort.get() == speichern) {
            return Antwort.SPEICHERN;
        }
        if (antwort.isPresent() && antwort.get() == verwerfen) {
            return Antwort.VERWERFEN;
        }
        return Antwort.ABBRECHEN; // Abbrechen, Esc und Schließen
    }
}
