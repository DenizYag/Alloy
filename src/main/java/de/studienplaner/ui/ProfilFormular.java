package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.StudiengangService;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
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
 * Formular zum Anlegen oder Bearbeiten eines Profils (nur das Formular, ohne Tabelle).
 * <p>
 * Das Formular sammelt nur Eingaben. Ob sie gültig sind, entscheidet der StudiengangService.
 * Was nach "Speichern" oder "Abbrechen" passiert, bestimmt die aufrufende Ansicht.
 * Gleiches Muster wie in ModulbereichAnsicht: Id gesetzt = Modus "Bearbeiten", null = "Neu".
 */
public class ProfilFormular extends VBox {

    private final StudiengangService service;
    // Wird mit dem gespeicherten Profil aufgerufen (neu angelegt oder geändert).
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

    // Teile, die sich je nach Modus (Neu / Bearbeiten) ändern.
    private final Label formularUeberschrift = ueberschrift("");
    private final Button speichernKnopf = new Button();
    // Id des bearbeiteten Profils; null = Modus "Neu".
    private Long bearbeiteteId;
    // Lage des 1. Fachsemesters: zwei Auswahlknöpfe. Die ToggleGroup sorgt dafür,
    // dass immer nur einer von beiden gewählt ist (wie bei einem Radio-Sender).
    private final ToggleGroup lageGruppe = new ToggleGroup();
    private final RadioButton winter = new RadioButton("Wintersemester");
    private final RadioButton sommer = new RadioButton("Sommersemester");

    public ProfilFormular(StudiengangService service, Consumer<Studiengang> gespeichert, Runnable abgebrochen) {
        this.service = service;
        this.gespeichert = gespeichert;
        this.abgebrochen = abgebrochen;

        name.setPromptText("z. B. Wirtschaftsinformatik");
        abschluss.getItems().addAll(Abschluss.values());
        abschluss.setPromptText("Bitte wählen");
        abschluss.setConverter(new AbschlussAnzeige());
        winter.setToggleGroup(lageGruppe);
        sommer.setToggleGroup(lageGruppe);
        winter.setSelected(true); // Neu: Wintersemester ist vorausgewählt

        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Studiengang"), name);
        raster.addRow(1, new Label("Abschluss"), abschluss);
        raster.addRow(2, new Label("1. Fachsemester"), new HBox(15, winter, sommer));
        raster.addRow(3, new Label("Aktuelles Semester"), aktuellesSemester);
        raster.addRow(4, new Label("Gesamt-CP"), gesamtCp);
        raster.addRow(5, new Label("Regelstudienzeit (Semester)"), regelstudienzeit);
        raster.addRow(6, new Label("Bereits erreichte CP"), erreichteCp);
        raster.addRow(7, new Label("Erlaubte Prüfungsversuche pro Modul"), erlaubteVersuche);

        // Event-Handler: Diese Methode läuft, sobald jemand auf den Knopf klickt.
        speichernKnopf.setOnAction(event -> speichern());
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setOnAction(event -> {
            zuruecksetzen();
            abgebrochen.run();
        });

        setSpacing(10);
        getChildren().addAll(formularUeberschrift, raster, new HBox(10, speichernKnopf, abbrechen), meldung);
        setzeModus(null);
    }

    /**
     * Füllt das Formular mit den Werten eines Profils und schaltet in den Modus "Bearbeiten".
     * Nur einfache Felder, kein getModule()/getModulbereiche() (LAZY).
     */
    public void bearbeiten(Studiengang profil) {
        name.setText(profil.getName());
        abschluss.setValue(profil.getAbschluss());
        aktuellesSemester.getValueFactory().setValue(profil.getAktuellesSemester());
        gesamtCp.getValueFactory().setValue(profil.getGesamtCp());
        regelstudienzeit.getValueFactory().setValue(profil.getRegelstudienzeit());
        erreichteCp.getValueFactory().setValue(profil.getErreichteCp());
        erlaubteVersuche.getValueFactory().setValue(profil.getErlaubteVersuche());
        // Den gespeicherten Wert auswählen; die ToggleGroup wählt den anderen Knopf ab.
        (profil.getErsteSemesterLage() == Semesterlage.SOMMER ? sommer : winter).setSelected(true);
        meldung.setText("");
        setzeModus(profil.getId());
    }

    /** Passt Überschrift und Knopftext an den Modus an (id = null bedeutet "Neu"). */
    private void setzeModus(Long id) {
        bearbeiteteId = id;
        boolean bearbeiten = id != null;
        formularUeberschrift.setText(bearbeiten ? "Profil bearbeiten" : "Neues Profil");
        speichernKnopf.setText(bearbeiten ? "Änderungen speichern" : "Speichern");
    }

    /** Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf. */
    private void speichern() {
        try {
            Studiengang profil;
            if (bearbeiteteId == null) {
                profil = service.profilAnlegen(name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahl(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage());
            } else {
                profil = service.profilAendern(bearbeiteteId, name.getText(), abschluss.getValue(),
                        zahl(aktuellesSemester), zahl(gesamtCp), zahl(regelstudienzeit),
                        zahl(erreichteCp), zahl(erlaubteVersuche), gewaehlteLage());
            }

            zuruecksetzen();
            // Das vom Service zurückgegebene Objekt ist der aktuelle Stand aus der Datenbank.
            gespeichert.accept(profil);
        } catch (IllegalArgumentException fehler) {
            // Der Service hat die Eingabe abgelehnt: Meldung zeigen, Felder stehen lassen.
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
    }

    /** Liest die Auswahl der beiden Knöpfe als Semesterlage. */
    private Semesterlage gewaehlteLage() {
        return sommer.isSelected() ? Semesterlage.SOMMER : Semesterlage.WINTER;
    }

    /** Setzt alle Felder auf ihre Startwerte zurück, löscht die Meldung und schaltet auf "Neu". */
    private void zuruecksetzen() {
        setzeModus(null);
        winter.setSelected(true);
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
