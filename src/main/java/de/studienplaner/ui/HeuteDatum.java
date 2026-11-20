package de.studienplaner.ui;

import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.control.DatePicker;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Ein Datumsfeld, das „heute“ zeigt und mitgeht: Wird die Seite wieder gezeigt oder bekommt das Fenster den Fokus (z. B. nach einer Nacht im
 * Tray), springt ein Feld, das noch auf dem alten „heute“ steht, auf den neuen Tag. Ein Datum, das man selbst gewählt hat, bleibt.
 */
final class HeuteDatum {

    private static final String AUTO = "heuteDatum.auto";
    private static final String HALTER = "heuteDatum.halter";

    private HeuteDatum() {
    }

    static void einrichten(DatePicker feld, Supplier<LocalDate> heute) {
        feld.getProperties().put(AUTO, heute.get());
        feld.setValue(heute.get());
        // setzt die Seite das Feld selbst auf heute (z. B. nach dem Speichern), gilt das wieder als „automatisch“
        feld.valueProperty().addListener((o, a, n) -> {
            if (n != null && n.equals(heute.get())) {
                feld.getProperties().put(AUTO, n);
            }
        });
        ChangeListener<Boolean> fokus = (o, a, an) -> {
            if (an) {
                auffrischen(feld, heute);
            }
        };
        feld.getProperties().put(HALTER, fokus); // hält den schwachen Zuhörer am Leben, solange es das Feld gibt
        ChangeListener<Window> fenster = (o, alt, neu) -> {
            if (neu != null) {
                neu.focusedProperty().addListener(new WeakChangeListener<>(fokus));
            }
        };
        feld.getProperties().put(HALTER + ".fenster", fenster);
        feld.sceneProperty().addListener((o, alt, neu) -> {
            if (neu != null) {
                auffrischen(feld, heute);
                neu.windowProperty().addListener(new WeakChangeListener<>(fenster));
                if (neu.getWindow() != null) {
                    neu.getWindow().focusedProperty().addListener(new WeakChangeListener<>(fokus));
                }
            }
        });
    }

    /** Steht das Feld noch auf dem automatisch gesetzten Tag und ist inzwischen ein neuer Tag, zeigt es den neuen. */
    static void auffrischen(DatePicker feld, Supplier<LocalDate> heute) {
        LocalDate jetzt = heute.get();
        Object auto = feld.getProperties().get(AUTO);
        if (auto != null && Objects.equals(feld.getValue(), auto) && !jetzt.equals(auto)) {
            feld.setValue(jetzt);
        }
    }
}
