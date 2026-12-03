package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import javafx.animation.PauseTransition;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.Iterator;
import java.util.List;

/**
 * Wärmt JavaFX nach dem Start auf: Die ERSTE Seite jeder Art (Tabelle, Formular) kostete das Zehnfache der folgenden (gemessen: Modulbereiche
 * erstes Öffnen rund 0,8 s, danach rund 0,1 s), weil JavaFX beim ersten Mal Klassen lädt, das Stylesheet liest und die Tabellen-Skins baut.
 * Hier entstehen in einer unsichtbaren Szene (kein Fenster) je ein paar Steuerelemente, Formularfelder und eine Tabelle mit dem Stylesheet der
 * App, einmal mit CSS und Layout; danach wirft die App sie weg. Jeder Schritt läuft in einem eigenen Impuls, damit die Oberfläche nie lange
 * steht. Es werden keine Daten gelesen und nichts angezeigt; ein Fehler hier bleibt folgenlos.
 */
final class Vorwaermen {

    private Vorwaermen() {
    }

    /** Die Schritte (jeder höchstens rund 150 ms): Steuerelemente und Formularfelder, Tabelle. */
    static List<Runnable> schritte() {
        return List.of(Vorwaermen::steuerelemente, Vorwaermen::tabelle);
    }

    /** Startet die Schritte nach dem Anzeigen des Fensters, einen je Impuls (auf dem FX-Thread aufrufen). */
    static void imLeerlauf() {
        Iterator<Runnable> schritte = schritte().iterator();
        Runnable[] naechster = new Runnable[1];
        naechster[0] = () -> {
            if (!schritte.hasNext()) {
                return;
            }
            try {
                schritte.next().run();
            } catch (RuntimeException ignorieren) {
                // Aufwärmen ist nur eine Hilfe
            }
            PauseTransition pause = new PauseTransition(Duration.millis(40));
            pause.setOnFinished(ereignis -> naechster[0].run());
            pause.play();
        };
        PauseTransition anfang = new PauseTransition(Duration.millis(400)); // erst das Fenster, dann das Aufwärmen
        anfang.setOnFinished(ereignis -> naechster[0].run());
        anfang.play();
    }

    private static void zeigen(Parent inhalt) {
        BorderPane wurzel = new BorderPane(inhalt);
        Scene szene = new Scene(wurzel, 1280, 820);
        szene.getStylesheets().add(Vorwaermen.class.getResource("/studienplaner.css").toExternalForm());
        wurzel.applyCss();
        wurzel.layout();
    }

    private static void steuerelemente() {
        Button haupt = new Button(FensterText.SPEICHERN);
        haupt.getStyleClass().add("hauptknopf");
        ComboBox<String> auswahl = new ComboBox<>();
        auswahl.getItems().setAll("Eins", "Zwei");
        Formularbausteine.platzhalterAuswahl(auswahl, "Bitte wählen");
        TextField text = new TextField();
        text.setPromptText("Beispiel");
        DatePicker datum = new DatePicker();
        VBox formular = new VBox(8, new Label(AnsichtText.BEISPIEL), text, auswahl, datum, new ToggleButton(AnsichtText.MO),
                new HBox(8, haupt, new Button(FensterText.ABBRECHEN)));
        zeigen(formular);
        TooltipFabrik.neu("Beispiel"); // lädt auch die Tooltip-Klassen
    }

    private static void tabelle() {
        TableView<Integer> tabelle = new TableView<>();
        for (int s = 0; s < 7; s++) {
            TableColumn<Integer, String> spalte = new TableColumn<>("Spalte " + s);
            spalte.setCellValueFactory(daten -> new javafx.beans.property.SimpleStringProperty("Wert " + daten.getValue()));
            tabelle.getColumns().add(spalte);
        }
        for (int z = 0; z < 30; z++) {
            tabelle.getItems().add(z);
        }
        zeigen(tabelle);
    }
}
