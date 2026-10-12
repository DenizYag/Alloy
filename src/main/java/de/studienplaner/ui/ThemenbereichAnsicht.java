package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Themenbereich;
import de.studienplaner.service.ThemenbereichService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.List;

import static de.studienplaner.ui.Formularbausteine.optionaleZahl;
import static de.studienplaner.ui.Formularbausteine.optionalesZahlenfeld;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Themenbereiche eines Profils anzeigen und neue anlegen.
 * <p>
 * Die Ansicht kennt den Studiengang nur zum Anzeigen (Name, Gesamt-CP).
 * An den Service gibt sie nur die Id weiter, die Prüfungen macht der Service.
 */
public class ThemenbereichAnsicht extends VBox {

    private final ThemenbereichService service;
    private final Studiengang studiengang;

    private final Label info = new Label();
    private final TextField name = new TextField();
    private final Spinner<Integer> mindestCp = zahlenSpinner(0, 400, 0);
    private final CheckBox pflichtbereich = new CheckBox("Pflichtbereich");
    private final TextField mindestModule = optionalesZahlenfeld();
    private final TextField maximalModule = optionalesZahlenfeld();
    private final Spinner<Integer> erreichteCp = zahlenSpinner(0, 400, 0);
    private final Label meldung = new Label();
    private final TableView<Themenbereich> tabelle = new TableView<>();

    /**
     * @param zurueck wird ausgeführt, wenn "Zurück zu den Profilen" geklickt wird
     */
    public ThemenbereichAnsicht(ThemenbereichService service, Studiengang studiengang, Runnable zurueck) {
        this.service = service;
        this.studiengang = studiengang;

        Label ueberschrift = new Label("Themenbereiche – " + studiengang.getProfilName());
        ueberschrift.setFont(Font.font(null, FontWeight.BOLD, 16));

        name.setPromptText("z. B. Wahlpflicht");

        GridPane raster = new GridPane();
        raster.setHgap(10);
        raster.setVgap(8);
        raster.addRow(0, new Label("Name"), name);
        raster.addRow(1, new Label("Mindest-CP"), mindestCp);
        raster.addRow(2, new Label("Art"), pflichtbereich);
        raster.addRow(3, new Label("Mindestanzahl Module"), mindestModule);
        raster.addRow(4, new Label("Höchstanzahl Module"), maximalModule);
        raster.addRow(5, new Label("Bereits erreichte CP in diesem Bereich"), erreichteCp);

        Button speichern = new Button("Themenbereich speichern");
        speichern.setOnAction(event -> speichern());

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        Button zurueckKnopf = new Button("Zurück zu den Profilen");
        zurueckKnopf.setOnAction(event -> zurueck.run());

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift, info, raster, speichern, meldung, tabelle, zurueckKnopf);

        tabelleAktualisieren();
    }

    private void tabelleEinrichten() {
        // Nur einfache Felder lesen, niemals getModule() (LAZY, würde hier einen Fehler auslösen).
        tabelle.getColumns().add(spalte("Name", Themenbereich::getName));
        tabelle.getColumns().add(zahlenSpalte("Mindest-CP", Themenbereich::getMindestCp));
        tabelle.getColumns().add(spalte("Pflicht", ThemenbereichAnsicht::pflichtText));
        tabelle.getColumns().add(spalte("Module", ThemenbereichAnsicht::modulText));
        tabelle.getColumns().add(zahlenSpalte("CP erreicht", Themenbereich::getErreichteCp));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Themenbereiche angelegt."));
    }

    /** Liest die Eingaben, übergibt sie mit der Studiengang-Id an den Service. */
    private void speichern() {
        try {
            Themenbereich bereich = service.themenbereichAnlegen(
                    studiengang.getId(),
                    name.getText(),
                    zahl(mindestCp),
                    pflichtbereich.isSelected(),
                    optionaleZahl(mindestModule),
                    optionaleZahl(maximalModule),
                    zahl(erreichteCp));

            zeigeMeldung("Themenbereich gespeichert: " + bereich.getName(), Color.GREEN);
            zuruecksetzen();
            tabelleAktualisieren();
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Lädt die Bereiche neu und aktualisiert die Infozeile. */
    private void tabelleAktualisieren() {
        List<Themenbereich> bereiche = service.themenbereicheVon(studiengang.getId());
        tabelle.getItems().setAll(bereiche);

        // Nur eine Summe für die Anzeige; die eigentliche Regel prüft der Service beim Speichern.
        int verplant = bereiche.stream().mapToInt(Themenbereich::getMindestCp).sum();
        int gesamt = studiengang.getGesamtCp();
        info.setText("Gesamt-CP: " + gesamt + " | Mindest-CP verplant: " + verplant
                + " | noch frei: " + (gesamt - verplant));
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }

    private void zuruecksetzen() {
        name.clear();
        mindestCp.getValueFactory().setValue(0);
        pflichtbereich.setSelected(false);
        mindestModule.clear();
        maximalModule.clear();
        erreichteCp.getValueFactory().setValue(0);
    }

    private static String pflichtText(Themenbereich bereich) {
        return bereich.isPflichtbereich() ? "Ja" : "Nein";
    }

    /** Beschreibt die Modulgrenzen kurz, z. B. "4–6", "ab 4", "bis 6" oder "–". */
    private static String modulText(Themenbereich bereich) {
        Integer min = bereich.getMindestModule();
        Integer max = bereich.getMaximalModule();
        if (min != null && max != null) {
            return min + "–" + max;
        }
        if (min != null) {
            return "ab " + min;
        }
        if (max != null) {
            return "bis " + max;
        }
        return "–";
    }
}
