package de.studienplaner.ui;

import de.studienplaner.service.MotivationText;
import de.studienplaner.service.WochenRueckblick;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Phase 2 (A3): der einmalige Dialog „Deine Woche“ beim Öffnen des Menüs (nicht blockierend). Schließen merkt die Kalenderwoche;
 * die Zahlen und Sätze kommen fertig aus {@link WochenRueckblick}.
 */
final class WochenRueckblickDialog {

    private WochenRueckblickDialog() {
    }

    static Dialog<Void> zeigen(Window fenster, WochenRueckblick.Inhalt inhalt, Runnable geschlossen) {
        Dialog<Void> dialog = new Dialog<>();
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        if (fenster != null) {
            dialog.initOwner(fenster);
        }
        dialog.setTitle(MotivationText.WOCHE_TITEL);
        dialog.setHeaderText(null);
        Label titel = new Label(MotivationText.WOCHE_TITEL);
        titel.getStyleClass().add("woche-titel");
        Label untertitel = new Label(inhalt.untertitel());
        untertitel.getStyleClass().add("woche-grau");
        untertitel.setWrapText(true);
        GridPane raster = new GridPane();
        raster.setHgap(16);
        raster.setVgap(8);
        int zeile = 0;
        for (WochenRueckblick.Zeile z : inhalt.zeilen()) {
            Label name = new Label(z.titel());
            name.getStyleClass().add("woche-grau");
            Label wert = new Label(z.wert());
            wert.getStyleClass().add("woche-wert");
            Label vergleich = new Label(z.vergleich());
            vergleich.getStyleClass().add(z.besser() == null ? "woche-grau" : z.besser() ? "woche-besser" : "woche-schlechter");
            raster.addRow(zeile++, name, wert, vergleich);
        }
        VBox box = new VBox(12, titel, untertitel, raster);
        box.setMaxWidth(560);
        untertitel.setMaxWidth(560);
        dialog.getDialogPane().setContent(box);
        dialog.getDialogPane().getButtonTypes().add(new ButtonType(MotivationText.SCHLIESSEN, ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.setOnHidden(e -> geschlossen.run());
        dialog.show();
        return dialog;
    }
}
