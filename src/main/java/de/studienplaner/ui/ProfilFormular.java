package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.StudiengangService;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Formular zum Anlegen eines neuen Profils (nur das Formular, ohne Tabelle).
 * <p>
 * Das Formular sammelt nur Eingaben. Ob sie gültig sind, entscheidet der StudiengangService.
 * Was nach "Speichern" oder "Abbrechen" passiert, bestimmt die aufrufende Ansicht.
 */
public class ProfilFormular extends VBox {

    private final StudiengangService service;
    // Wird mit dem neu gespeicherten Profil aufgerufen.
    private final Consumer<Studiengang> gespeichert;
    // Wird ausgeführt, wenn der Benutzer abbricht.
    private final Runnable abgebrochen;

    private final TextField name = new TextField();
    private final ComboBox<Abschluss> abschluss = new ComboBox<>();
    private final Spinner<Integer> aktuellesSemester = zahlenSpinner(1, 20, 1);
    private final Spinner<Integer> gesamtCp = zahlenSpinner(1, 400, 180);
    private final Spinner<Integer> regelstudienzeit = zahlenSpinner(1, 20, 6);
    private final Spinner<Integer> erreichteCp = zahlenSpinner(0, 400, 0);
    private final Spinner<Integer> erlaubteVersuche = zahlenSpinner(1, 10, 4);
    private final Label meldung = new Label();

    public ProfilFormular(StudiengangService service, Consumer<Studiengang> gespeichert, Runnable abgebrochen) {
        this.service = service;
        this.gespeichert = gespeichert;
        this.abgebrochen = abgebrochen;

        name.setPromptText("z. B. Wirtschaftsinformatik");
        abschluss.getItems().addAll(Abschluss.values());
        abschluss.setPromptText("Bitte wählen");
        abschluss.setConverter(new AbschlussAnzeige());

        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Studiengang"), name);
        raster.addRow(1, new Label("Abschluss"), abschluss);
        raster.addRow(2, new Label("Aktuelles Semester"), aktuellesSemester);
        raster.addRow(3, new Label("Gesamt-CP"), gesamtCp);
        raster.addRow(4, new Label("Regelstudienzeit (Semester)"), regelstudienzeit);
        raster.addRow(5, new Label("Bereits erreichte CP"), erreichteCp);
        raster.addRow(6, new Label("Erlaubte Prüfungsversuche pro Modul"), erlaubteVersuche);

        Button speichern = new Button("Speichern");
        // Event-Handler: Diese Methode läuft, sobald jemand auf den Knopf klickt.
        speichern.setOnAction(event -> speichern());
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setOnAction(event -> {
            zuruecksetzen();
            abgebrochen.run();
        });

        setSpacing(10);
        getChildren().addAll(ueberschrift("Neues Profil"), raster, new HBox(10, speichern, abbrechen), meldung);
    }

    /** Liest die Eingaben, übergibt sie dem Service und meldet das Ergebnis weiter. */
    private void speichern() {
        try {
            Studiengang profil = service.profilAnlegen(
                    name.getText(),
                    abschluss.getValue(),
                    zahl(aktuellesSemester),
                    zahl(gesamtCp),
                    zahl(regelstudienzeit),
                    zahl(erreichteCp),
                    zahl(erlaubteVersuche));

            zuruecksetzen();
            gespeichert.accept(profil);
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
    }

    /** Setzt alle Felder auf ihre Startwerte zurück und löscht die Meldung. */
    private void zuruecksetzen() {
        name.clear();
        abschluss.setValue(null);
        aktuellesSemester.getValueFactory().setValue(1);
        gesamtCp.getValueFactory().setValue(180);
        regelstudienzeit.getValueFactory().setValue(6);
        erreichteCp.getValueFactory().setValue(0);
        erlaubteVersuche.getValueFactory().setValue(4);
        meldung.setText("");
    }

    /** Legt fest, wie ein Abschluss in der Auswahlliste angezeigt wird. */
    private static class AbschlussAnzeige extends StringConverter<Abschluss> {
        @Override
        public String toString(Abschluss wert) {
            if (wert == null) {
                return "";
            }
            return switch (wert) {
                case BACHELOR -> "Bachelor";
                case MASTER -> "Master";
            };
        }

        @Override
        public Abschluss fromString(String text) {
            // Wird nur bei bearbeitbaren ComboBoxen gebraucht, unsere ist es nicht.
            return null;
        }
    }
}
