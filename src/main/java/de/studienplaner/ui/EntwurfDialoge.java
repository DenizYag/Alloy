package de.studienplaner.ui;

import de.studienplaner.service.EntwurfText;
import de.studienplaner.ui.FormularAuswahl.Antwort;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.Region;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Die zwei Dialoge der Entwürfe im Dialogstil der App (wie {@link AenderungenDialog}): "Zwischenspeichern?" beim Verlassen eines
 * Ablaufs mit Änderungen und "Weiter machen, wo du zuletzt aufgehört hast?" beim Öffnen eines Ablaufs mit vorhandenem Entwurf. Sie
 * entscheiden nichts; was die Antwort bewirkt, steht in {@link EntwurfSteuerung}. Tests setzen {@link #zwischenFrage} und
 * {@link #fortsetzenFrage}.
 */
final class EntwurfDialoge {

    /** Antwort beim Öffnen. */
    enum Fortsetzen { WEITERMACHEN, LOESCHEN, ABBRECHEN }

    static Supplier<Antwort> zwischenFrage = EntwurfDialoge::zwischenspeichernFragen;
    static Function<String, Fortsetzen> fortsetzenFrage = EntwurfDialoge::fortsetzenFragen;
    /** true = Ersetzen, false = Behalten. */
    static Supplier<Boolean> ersetzenFrage = EntwurfDialoge::ersetzenFragen;

    private EntwurfDialoge() {
    }

    // ---------------------------------------------------------------- Zwischenspeichern?

    /** Der Dialog (noch nicht gezeigt): Knöpfe Zwischenspeichern (Hauptknopf, Enter), Nicht speichern, Zurück (Esc und Kreuz). */
    static Alert zwischenspeichernDialog() {
        ButtonType speichern = new ButtonType(EntwurfText.ZWISCHENSPEICHERN, ButtonBar.ButtonData.YES);
        ButtonType nicht = new ButtonType(EntwurfText.NICHT_SPEICHERN, ButtonBar.ButtonData.NO);
        ButtonType zurueck = new ButtonType(EntwurfText.ZURUECK, ButtonBar.ButtonData.CANCEL_CLOSE);
        return dialog(EntwurfText.ZWISCHEN_TITEL, EntwurfText.ZWISCHEN_TEXT, speichern, nicht, zurueck);
    }

    /** Die Antwort aus dem Ergebnis des Dialogs: Zwischenspeichern = SPEICHERN, Nicht speichern = VERWERFEN, sonst ABBRECHEN. */
    static Antwort antwort(Alert dialog) {
        Optional<ButtonType> ergebnis = Optional.ofNullable(dialog.getResult());
        if (ergebnis.isPresent() && ergebnis.get().getButtonData() == ButtonBar.ButtonData.YES) {
            return Antwort.SPEICHERN;
        }
        if (ergebnis.isPresent() && ergebnis.get().getButtonData() == ButtonBar.ButtonData.NO) {
            return Antwort.VERWERFEN;
        }
        return Antwort.ABBRECHEN;
    }

    /** Für Tests: die echte Frage, um den Hook {@link #zwischenFrage} zurückzusetzen. */
    static Antwort zwischenspeichernFragenFuerTest() {
        return zwischenspeichernFragen();
    }

    private static Antwort zwischenspeichernFragen() {
        Alert dialog = zwischenspeichernDialog();
        dialog.showAndWait();
        return antwort(dialog);
    }

    // ---------------------------------------------------------------- Weiter machen, wo du zuletzt aufgehört hast?

    /** Der Dialog (noch nicht gezeigt): Weitermachen (Hauptknopf, Enter), Löschen und neu beginnen, Abbrechen (Esc und Kreuz). */
    static Alert fortsetzenDialog(String text) {
        ButtonType weiter = new ButtonType(EntwurfText.WEITERMACHEN, ButtonBar.ButtonData.YES);
        ButtonType loeschen = new ButtonType(EntwurfText.LOESCHEN_NEU, ButtonBar.ButtonData.NO);
        ButtonType abbrechen = new ButtonType(EntwurfText.ABBRECHEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        return dialog(EntwurfText.FORTSETZEN_TITEL, text, weiter, loeschen, abbrechen);
    }

    static Fortsetzen fortsetzen(Alert dialog) {
        Antwort a = antwort(dialog);
        return a == Antwort.SPEICHERN ? Fortsetzen.WEITERMACHEN : a == Antwort.VERWERFEN ? Fortsetzen.LOESCHEN : Fortsetzen.ABBRECHEN;
    }

    /** Für Tests: die echte Frage, um den Hook {@link #fortsetzenFrage} zurückzusetzen. */
    static Fortsetzen fortsetzenFragenFuerTest(String text) {
        return fortsetzenFragen(text);
    }

    private static Fortsetzen fortsetzenFragen(String text) {
        Alert dialog = fortsetzenDialog(text);
        dialog.showAndWait();
        return fortsetzen(dialog);
    }

    // ---------------------------------------------------------------- Für dieses Semester gibt es schon einen Entwurf

    /** Der Dialog (noch nicht gezeigt): Ersetzen (Hauptknopf, Enter), Behalten (Esc und Kreuz). */
    static Alert ersetzenDialog() {
        ButtonType ersetzen = new ButtonType(EntwurfText.ERSETZEN, ButtonBar.ButtonData.YES);
        ButtonType behalten = new ButtonType(EntwurfText.BEHALTEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, EntwurfText.ERSETZEN_TEXT, ersetzen, behalten);
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(EntwurfText.ERSETZEN_TITEL);
        dialog.setHeaderText(null);
        dialog.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        ((Button) dialog.getDialogPane().lookupButton(ersetzen)).setDefaultButton(true);
        ((Button) dialog.getDialogPane().lookupButton(behalten)).setDefaultButton(false);
        return dialog;
    }

    static boolean ersetzen(Alert dialog) {
        return dialog.getResult() != null && dialog.getResult().getButtonData() == ButtonBar.ButtonData.YES;
    }

    /** Für Tests: die echte Frage, um den Hook {@link #ersetzenFrage} zurückzusetzen. */
    static boolean ersetzenFragenFuerTest() {
        return ersetzenFragen();
    }

    private static boolean ersetzenFragen() {
        Alert dialog = ersetzenDialog();
        dialog.showAndWait();
        return ersetzen(dialog);
    }

    // ---------------------------------------------------------------- gemeinsam

    /** Hauptknopf ist der erste; der Text bricht um und wird nie abgeschnitten (Höhe nach Inhalt). */
    private static Alert dialog(String titel, String text, ButtonType haupt, ButtonType mitte, ButtonType abbrechen) {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, text, haupt, mitte, abbrechen);
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(titel);
        dialog.setHeaderText(null);
        dialog.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        ((Button) dialog.getDialogPane().lookupButton(haupt)).setDefaultButton(true);
        ((Button) dialog.getDialogPane().lookupButton(mitte)).setDefaultButton(false);
        ((Button) dialog.getDialogPane().lookupButton(abbrechen)).setDefaultButton(false);
        return dialog;
    }
}
