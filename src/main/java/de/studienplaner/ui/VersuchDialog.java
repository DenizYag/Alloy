package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.VersuchLoeschenText;
import de.studienplaner.service.VersuchZeile;
import de.studienplaner.model.Versuchsergebnis;
import java.util.function.BooleanSupplier;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.BorderPane;

/**
 * Das Formular Sprache.t("Prüfungsversuch bearbeiten", "Edit exam attempt") in einem Fenster (derselbe {@link VersuchFormular} wie im Seitenpanel der Klausurübersicht,
 * Layout SEITENPANEL, nichts kopiert). Speichern, Abbrechen und Löschen schließen das Fenster; nach Speichern und Löschen läuft
 * {@code danach} (zum Beispiel die Analyse neu rechnen). Ein Fehler beim Öffnen steht als Meldung im Statusband.
 */
final class VersuchDialog {

    private VersuchDialog() {
    }

    /** Löscht den Versuch nur nach Rückfrage; true, wenn er weg ist. Ein Fehler steht im Statusband (hier gibt es kein Formular). */
    static boolean loeschen(ModulService modulService, VersuchZeile versuch, BooleanSupplier bestaetigt) {
        return loeschen(modulService, versuch, bestaetigt, null);
    }

    /** Wie oben; ein Fehler steht als Blase am {@code anker} (im Fenster mit dem Formular), nur ohne Anker im Statusband. */
    static boolean loeschen(ModulService modulService, VersuchZeile versuch, BooleanSupplier bestaetigt, Node anker) {
        if (!bestaetigt.getAsBoolean()) {
            return false;
        }
        try {
            LoeschSchutz.ausfuehren(() -> modulService.versuchLoeschen(versuch.id()));
            return true;
        } catch (IllegalArgumentException fehler) {
            if (anker == null) {
                Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            } else {
                FehlerKonzept.amKnopf(fehler.getMessage(), anker);
            }
            return false;
        }
    }

    static void zeigen(ModulService modulService, KlausurService klausurService, Studiengang studiengang, Long versuchId, Runnable danach) {
        Dialog<Void> dialog = new Dialog<>();
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(Sprache.t("Prüfungsversuch bearbeiten", "Edit exam attempt"));
        VersuchFormular[] formular = new VersuchFormular[1];
        boolean[] geaendert = {false};
        try {
            formular[0] = new VersuchFormular(modulService, klausurService, studiengang, VersuchFormular.Layout.SEITENPANEL,
                    text -> {
                        geaendert[0] = true;
                        Statusband.zeigen(MeldungBox.Typ.ERFOLG, text); // der Text des Formulars ging bisher verloren
                        dialog.close();
                    }, dialog::close, v -> {
                        if (loeschen(modulService, v, () -> Formularbausteine.loeschen(
                                VersuchLoeschenText.frage(v.ergebnis() != Versuchsergebnis.GEPLANT)), formular[0])) {
                            geaendert[0] = true;
                            dialog.close();
                        }
                    });
            formular[0].bearbeiten(versuchId);
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return;
        }
        Node inhalt = formular[0];
        BorderPane rahmen = new BorderPane(inhalt);
        rahmen.setPrefWidth(TrackerRechts.BREITE + 40);
        rahmen.setMinHeight(420);
        // Die Sprechblasen des Fehlerkonzepts brauchen in diesem eigenen Fenster ihre eigene Ebene (und das Aussehen der App)
        dialog.getDialogPane().getStylesheets().add(VersuchDialog.class.getResource("/studienplaner.css").toExternalForm());
        dialog.getDialogPane().setContent(new javafx.scene.layout.StackPane(rahmen, Sprechblase.installieren()));
        // Das Fenster hat keine eigenen Knöpfe: Das Formular bringt Speichern, Abbrechen und Löschen mit; das Kreuz schließt.
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setManaged(false);
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setVisible(false);
        dialog.showAndWait();
        if (geaendert[0] && danach != null) {
            danach.run();
        }
    }
}
