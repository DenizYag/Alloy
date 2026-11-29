package de.studienplaner.ui;

import de.studienplaner.service.LernTimerService;
import de.studienplaner.service.Option;
import de.studienplaner.service.OptionenText;
import de.studienplaner.service.ProduktivText;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runde 15: das kleine Fenster hinter dem Zahnrad im Lern-Timer: Fokus, kurze Pause, lange Pause, Runden bis zur langen Pause und Tagesziel.
 * Es sind dieselben Optionen wie in den Einstellungen ({@link LernTimerService#TIMER_OPTIONEN}); gespeichert wird über den Dienst.
 */
final class TimerEinstellungen {

    private final LernTimerService dienst;
    private final Long profilId;
    private final Map<Option, ComboBox<Integer>> auswahl = new LinkedHashMap<>();
    private final GridPane inhalt = new GridPane();

    TimerEinstellungen(LernTimerService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        inhalt.setHgap(12);
        inhalt.setVgap(8);
        int zeile = 0;
        for (Option option : LernTimerService.TIMER_OPTIONEN) {
            ComboBox<Integer> feld = new ComboBox<>();
            feld.getItems().setAll(option.getErlaubt());
            feld.setConverter(new StringConverter<>() {
                @Override
                public String toString(Integer wert) {
                    return wert == null ? "" : OptionenText.wert(option, wert);
                }

                @Override
                public Integer fromString(String text) {
                    return null;
                }
            });
            feld.setValue(dienst.timerOption(profilId, option));
            inhalt.addRow(zeile++, Formularbausteine.erklaert(new javafx.scene.control.Label(OptionenText.bezeichnung(option)),OptionenText.erklaerung(option)), feld);
            auswahl.put(option, feld);
        }
    }

    /** Öffnet das Fenster; „Speichern“ übernimmt alle Werte. Liefert, ob gespeichert wurde. */
    boolean zeigen(Window besitzer) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(besitzer);
        dialog.setTitle(ProduktivText.EINSTELLUNGEN_TITEL);
        dialog.setHeaderText(null);
        ButtonType speichern = new ButtonType(ProduktivText.SPEICHERN, ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(speichern, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(inhalt);
        Formularbausteine.stylen(dialog.getDialogPane());
        boolean ja = dialog.showAndWait().filter(speichern::equals).isPresent();
        if (ja) {
            speichern();
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, ProduktivText.EINSTELLUNGEN_GESPEICHERT);
        }
        return ja;
    }

    void speichern() {
        auswahl.forEach((option, feld) -> dienst.timerOptionSetzen(profilId, option, feld.getValue()));
    }

    Map<Option, ComboBox<Integer>> auswahlFuerTest() {
        return auswahl;
    }
}
