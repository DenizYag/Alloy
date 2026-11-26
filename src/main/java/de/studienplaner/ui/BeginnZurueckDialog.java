package de.studienplaner.ui;

import de.studienplaner.service.ProfilText;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/** Die Rückfrage im Planer, bevor "Aktuelles Semester ändern" den Studienbeginn im Profil zurücksetzt: Weiter oder Abbrechen. */
final class BeginnZurueckDialog {

    private BeginnZurueckDialog() {
    }

    /** Wahr bei "Weiter"; falsch bei "Abbrechen", Esc und Schließen. */
    static boolean bestaetigen() {
        ButtonType weiter = new ButtonType(ProfilText.BEGINN_ZURUECK_WEITER, ButtonBar.ButtonData.OK_DONE);
        ButtonType abbrechen = new ButtonType(ProfilText.BEGINN_ZURUECK_ABBRECHEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, ProfilText.BEGINN_ZURUECK_FRAGE, weiter, abbrechen);
        Formularbausteine.stylen(abfrage.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        abfrage.setTitle(ProfilText.BEGINN_ZURUECK_TITEL);
        abfrage.setHeaderText(null);
        abfrage.getDialogPane().getStylesheets().add(BeginnZurueckDialog.class.getResource("/studienplaner.css").toExternalForm());
        ((Button) abfrage.getDialogPane().lookupButton(weiter)).setDefaultButton(true);
        ((Button) abfrage.getDialogPane().lookupButton(abbrechen)).setDefaultButton(false);
        return abfrage.showAndWait().filter(antwort -> antwort == weiter).isPresent();
    }
}
