package de.studienplaner.ui;

import de.studienplaner.service.Sprache;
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

    static final String TITEL = Sprache.t("Änderungen speichern?", "Save changes?");
    static final String TEXT = ""; // Runde 13c: der Titel sagt alles

    static final String VERWERFEN_TITEL = Sprache.t("Änderungen verwerfen?", "Discard changes?");
    static final String VERWERFEN_TEXT = Sprache.t("Pflichtfelder fehlen, speichern geht noch nicht.", "Required fields are missing, saving is not possible yet.");

    private AenderungenDialog() {
    }

    /**
     * Die Frage für ein Formular, das sich nicht speichern lässt (Pflichtfelder fehlen): "Verwerfen" oder "Zurück" (Standard, Esc und
     * Schließen-Kreuz). true = verwerfen.
     */
    static boolean verwerfenFragen() {
        ButtonType verwerfen = new ButtonType(Sprache.t("Verwerfen", "Discard"), ButtonBar.ButtonData.NO);
        ButtonType zurueck = new ButtonType(Sprache.t("Zurück", "Back"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, VERWERFEN_TEXT, verwerfen, zurueck);
        Formularbausteine.frageAufbauen(abfrage, de.studienplaner.service.DialogFrage.kurz(VERWERFEN_TITEL, VERWERFEN_TEXT));
        Formularbausteine.gefahr(abfrage, verwerfen);
        ((Button) abfrage.getDialogPane().lookupButton(verwerfen)).setDefaultButton(false);
        ((Button) abfrage.getDialogPane().lookupButton(zurueck)).setDefaultButton(true);
        Optional<ButtonType> antwort = abfrage.showAndWait();
        return antwort.isPresent() && antwort.get() == verwerfen;
    }

    static Antwort fragen() {
        // YES, NO und CANCEL_CLOSE stehen unter Windows von links nach rechts: Speichern, Verwerfen, Abbrechen.
        ButtonType speichern = new ButtonType(Sprache.t("Speichern", "Save"), ButtonBar.ButtonData.YES);
        ButtonType verwerfen = new ButtonType(Sprache.t("Verwerfen", "Discard"), ButtonBar.ButtonData.NO);
        ButtonType abbrechen = new ButtonType(Sprache.t("Abbrechen", "Cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, TEXT, speichern, verwerfen, abbrechen);
        Formularbausteine.frageAufbauen(abfrage, de.studienplaner.service.DialogFrage.kurz(TITEL, TEXT));
        Formularbausteine.gefahr(abfrage, verwerfen);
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
