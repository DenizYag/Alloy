package de.studienplaner.ui;

import de.studienplaner.service.KlausurTerminText;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.List;

/**
 * Das kleine Fenster "Neues Modul anlegen" für die Vorschauen der Importe (Klausur-Termin-Import und Kalender-Import): Der Klausur-Termin-Import belegt Name
 * und Kürzel vor (nur die Punkte fehlen), der Kalender-Import lässt alle Felder leer. Die EINE Stelle dieses Fensters; die Eingabeprüfung ist die des Modul-Formulars (der {@code anleger} wirft eine IllegalArgumentException).
 */
final class ModulSchnellAnlegen {

    private ModulSchnellAnlegen() {
    }

    /** Legt das Modul an und liefert seine Id. */
    @FunctionalInterface
    interface Anleger {
        Long anlegen(String name, String kuerzel, int punkte);
    }

    /** Das Fenster selbst (Tests ersetzen es und prüfen die Vorbelegung). */
    @FunctionalInterface
    interface Fenster {
        Long zeigen(String vorName, String vorKuerzel, Anleger anleger);
    }

    static Fenster fenster = ModulSchnellAnlegen::fensterZeigen;

    /**
     * @param vorName    Vorbelegung des Namens (Klausur-Termin-Import: der Name aus Stine); null = leer (Kalender-Import: nie der Titel eines Termins)
     * @param vorKuerzel Vorbelegung des Kürzels; null = leer
     * @return die Id des neuen Moduls, null bei Abbruch
     */
    static Long zeigen(String vorName, String vorKuerzel, Anleger anleger) {
        return fenster.zeigen(vorName, vorKuerzel, anleger);
    }

    private static Long fensterZeigen(String vorName, String vorKuerzel, Anleger anleger) {
        Dialog<ButtonType> dialog = new Dialog<>();
        Formularbausteine.stylen(dialog.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        dialog.setTitle(KlausurTerminText.QUICK_TITEL);
        TextField name = new TextField(vorName == null ? "" : vorName);
        TextField kuerzel = new TextField(vorKuerzel == null ? "" : vorKuerzel);
        TextField punkte = new TextField();
        Label fehler = new Label();
        fehler.getStyleClass().add("plausi-fehler");
        fehler.setWrapText(true);
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(8);
        raster.setPadding(new Insets(12));
        raster.addRow(0, Formularbausteine.beschriftung(KlausurTerminText.QUICK_NAME), name);
        raster.addRow(1, Formularbausteine.beschriftung(KlausurTerminText.QUICK_KUERZEL), kuerzel);
        raster.addRow(2, Formularbausteine.beschriftung(KlausurTerminText.QUICK_PUNKTE), punkte);
        Label hinweis = new Label(KlausurTerminText.QUICK_HINWEIS);
        hinweis.getStyleClass().add("optionen-erklaerung");
        hinweis.setWrapText(true);
        hinweis.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        raster.add(hinweis, 0, 3, 2, 1);
        raster.add(fehler, 0, 4, 2, 1);
        dialog.getDialogPane().setContent(raster);
        ButtonType anlegen = new ButtonType(KlausurTerminText.QUICK_ANLEGEN, javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(anlegen, ButtonType.CANCEL);
        Long[] neu = {null};
        dialog.getDialogPane().lookupButton(anlegen).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            for (TextField f : List.of(name, kuerzel, punkte)) {
                FehlerZelle.setzen(f, false);
            }
            try {
                if (!punkte.getText().strip().matches("\\d{1,3}")) {
                    FehlerZelle.setzen(punkte, true);
                    throw new IllegalArgumentException(KlausurTerminText.QUICK_PUNKTE_FEHLT);
                }
                neu[0] = anleger.anlegen(name.getText(), kuerzel.getText(), Integer.parseInt(punkte.getText().strip()));
            } catch (IllegalArgumentException ungueltig) {
                fehler.setText(ungueltig.getMessage());
                if (ungueltig.getMessage().toLowerCase().contains("name")) {
                    FehlerZelle.setzen(name, true);
                }
                if (ungueltig.getMessage().toLowerCase().contains("kürzel")) {
                    FehlerZelle.setzen(kuerzel, true);
                }
                event.consume(); // das Fenster bleibt offen, der Grund steht darin
            }
        });
        dialog.showAndWait();
        return neu[0];
    }
}
