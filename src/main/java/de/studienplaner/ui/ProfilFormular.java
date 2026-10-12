package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.StudiengangService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Formular zum Anlegen eines Studiengang-Profils, darunter eine Tabelle aller Profile.
 * <p>
 * Das Formular sammelt nur Eingaben und zeigt Meldungen an.
 * Ob die Eingaben gültig sind, entscheidet der StudiengangService.
 */
public class ProfilFormular extends VBox {

    private final StudiengangService service;
    // Wird nach jedem erfolgreichen Speichern ausgeführt (z. B. Statusleiste aktualisieren).
    private final Runnable nachDemSpeichern;
    // Wird mit dem gewählten Profil aufgerufen, wenn es geöffnet werden soll.
    private final Consumer<Studiengang> profilOeffnen;

    private final TextField name = new TextField();
    private final ComboBox<Abschluss> abschluss = new ComboBox<>();
    private final Spinner<Integer> aktuellesSemester = zahlenSpinner(1, 20, 1);
    private final Spinner<Integer> gesamtCp = zahlenSpinner(1, 400, 180);
    private final Spinner<Integer> regelstudienzeit = zahlenSpinner(1, 20, 6);
    private final Spinner<Integer> erreichteCp = zahlenSpinner(0, 400, 0);
    private final Spinner<Integer> erlaubteVersuche = zahlenSpinner(1, 10, 4);
    private final Label meldung = new Label();
    // Jede Zeile der Tabelle ist ein Studiengang-Objekt.
    private final TableView<Studiengang> profilTabelle = new TableView<>();

    public ProfilFormular(StudiengangService service, Runnable nachDemSpeichern,
                          Consumer<Studiengang> profilOeffnen) {
        this.service = service;
        this.nachDemSpeichern = nachDemSpeichern;
        this.profilOeffnen = profilOeffnen;

        name.setPromptText("z. B. Wirtschaftsinformatik");
        abschluss.getItems().addAll(Abschluss.values());
        abschluss.setPromptText("Bitte wählen");
        abschluss.setConverter(new AbschlussAnzeige());

        // GridPane = Tabelle aus Zeilen und Spalten: links Beschriftung, rechts Eingabefeld.
        GridPane raster = new GridPane();
        raster.setHgap(10);
        raster.setVgap(8);
        raster.addRow(0, new Label("Studiengang"), name);
        raster.addRow(1, new Label("Abschluss"), abschluss);
        raster.addRow(2, new Label("Aktuelles Semester"), aktuellesSemester);
        raster.addRow(3, new Label("Gesamt-CP"), gesamtCp);
        raster.addRow(4, new Label("Regelstudienzeit (Semester)"), regelstudienzeit);
        raster.addRow(5, new Label("Bereits erreichte CP"), erreichteCp);
        raster.addRow(6, new Label("Erlaubte Prüfungsversuche pro Modul"), erlaubteVersuche);

        Button speichern = new Button("Profil speichern");
        // Event-Handler: Diese Methode läuft, sobald jemand auf den Knopf klickt.
        speichern.setOnAction(event -> speichern());

        tabelleEinrichten();
        // Die Tabelle soll den restlichen Platz nach unten ausfüllen.
        VBox.setVgrow(profilTabelle, Priority.ALWAYS);

        Button oeffnen = new Button("Profil öffnen");
        oeffnen.setOnAction(event -> ausgewaehltesProfilOeffnen());
        // Binding: Der Knopf ist automatisch gesperrt, solange keine Zeile ausgewählt ist.
        oeffnen.disableProperty().bind(profilTabelle.getSelectionModel().selectedItemProperty().isNull());

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(raster, speichern, meldung,
                new Label("Gespeicherte Profile"), profilTabelle, oeffnen);

        tabelleAktualisieren();
    }

    /** Lädt die Profile neu aus der Datenbank (z. B. nach "Zurück"). */
    public void tabelleAktualisieren() {
        profilTabelle.getItems().setAll(service.alleProfile());
    }

    /** Legt die Spalten der Tabelle und den Doppelklick fest. */
    private void tabelleEinrichten() {
        // Nur einfache Felder des Studiengangs, keine Module:
        // Die Module werden verzögert (LAZY) geladen und würden hier einen Fehler auslösen.
        profilTabelle.getColumns().add(spalte("Profil", Studiengang::getProfilName));
        profilTabelle.getColumns().add(zahlenSpalte("Semester", Studiengang::getAktuellesSemester));
        profilTabelle.getColumns().add(zahlenSpalte("Regelstudienzeit", Studiengang::getRegelstudienzeit));
        profilTabelle.getColumns().add(zahlenSpalte("CP erreicht", Studiengang::getErreichteCp));
        profilTabelle.getColumns().add(zahlenSpalte("CP gesamt", Studiengang::getGesamtCp));

        // Die Spalten teilen sich die volle Breite und wachsen mit dem Fenster mit.
        // (Nachfolger von CONSTRAINED_RESIZE_POLICY, das seit JavaFX 20 veraltet ist.)
        profilTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        profilTabelle.setPlaceholder(new Label("Noch keine Profile gespeichert."));

        // RowFactory: Für jede Tabellenzeile erzeugen wir selbst das Zeilenobjekt
        // und hängen einen Maus-Handler daran. Zwei Klicks = Profil öffnen.
        profilTabelle.setRowFactory(tabelle -> {
            TableRow<Studiengang> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    profilOeffnen.accept(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    private void ausgewaehltesProfilOeffnen() {
        Studiengang ausgewaehlt = profilTabelle.getSelectionModel().getSelectedItem();
        if (ausgewaehlt != null) {
            profilOeffnen.accept(ausgewaehlt);
        }
    }

    /** Liest die Eingaben, übergibt sie dem Service und zeigt das Ergebnis an. */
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

            zeigeMeldung("Profil gespeichert: " + profil.getProfilName(), Color.GREEN);
            zuruecksetzen();
            tabelleAktualisieren();
            nachDemSpeichern.run();
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }

    /** Setzt alle Felder auf ihre Startwerte zurück. */
    private void zuruecksetzen() {
        name.clear();
        abschluss.setValue(null);
        aktuellesSemester.getValueFactory().setValue(1);
        gesamtCp.getValueFactory().setValue(180);
        regelstudienzeit.getValueFactory().setValue(6);
        erreichteCp.getValueFactory().setValue(0);
        erlaubteVersuche.getValueFactory().setValue(4);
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
