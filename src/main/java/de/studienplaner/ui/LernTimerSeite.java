package de.studienplaner.ui;

import de.studienplaner.service.ProduktivText;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.function.Supplier;

/** Die Seite „Lern-Timer“ (Bereich Produktivität): dieselbe {@link TimerKarte} wie im Widget, mit einem kurzen Satz, was gespeichert wird. */
final class LernTimerSeite extends BorderPane {

    private final TimerKarte karte;

    LernTimerSeite(TimerSteuerung steuerung, Supplier<Long> profil) {
        setPadding(new Insets(15));
        karte = new TimerKarte(steuerung, profil, false);
        karte.setMaxWidth(520);
        Label erklaerung = Formularbausteine.grauerText("Gespeicherte Lernzeit steht als erledigte Lerneinheit im Kalender und zählt im Lernfortschritt des Moduls."
                + " Pausen zählen nicht.");
        erklaerung.setWrapText(true);
        erklaerung.setMaxWidth(520);
        karte.getStyleClass().add("timer-flaeche");
        javafx.scene.layout.HBox mitte = new javafx.scene.layout.HBox(karte);
        mitte.setAlignment(javafx.geometry.Pos.TOP_CENTER);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(ProduktivText.TIMER), erklaerung, mitte);
        setCenter(inhalt);
    }

    TimerKarte karteFuerTest() {
        return karte;
    }
}
