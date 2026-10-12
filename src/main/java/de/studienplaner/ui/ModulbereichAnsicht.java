package de.studienplaner.ui;

import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulbereichService;
import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.List;

import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.optionaleZahl;
import static de.studienplaner.ui.Formularbausteine.optionalesZahlenfeld;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Modulbereiche eines Profils anzeigen und neue anlegen.
 * <p>
 * Die Ansicht kennt den Studiengang nur zum Anzeigen (Name, Gesamt-CP).
 * An den Service gibt sie nur die Id weiter, die Prüfungen macht der Service.
 */
public class ModulbereichAnsicht extends VBox {

    private final ModulbereichService service;
    private final Studiengang studiengang;

    private final Label info = new Label();
    private final TextField name = new TextField();
    private final Spinner<Integer> mindestCp = zahlenSpinner(0, 400, 0);
    private final CheckBox pflichtbereich = new CheckBox("Pflichtbereich (feste Module, die ich einzeln eintrage)");
    private final Spinner<Integer> erreichteCp = zahlenSpinner(0, 400, 0);
    // Schaltet die beiden Felder zur Modulanzahl ein und aus.
    private final CheckBox modulVorgabe = new CheckBox("Vorgabe zur Modulanzahl?");
    private final TextField mindestModule = optionalesZahlenfeld();
    private final TextField maximalModule = optionalesZahlenfeld();
    private final Label meldung = new Label();
    private final TableView<Modulbereich> tabelle = new TableView<>();
    // Als Feld gespeichert, damit wir die Spalte später ein- und ausblenden können.
    private final TableColumn<Modulbereich, String> modulanzahlSpalte =
            spalte("Modulanzahl", ModulbereichAnsicht::modulText);

    // Zurück-Knöpfe gibt es hier nicht mehr: Das übernimmt die Navigationsleiste oben.
    public ModulbereichAnsicht(ModulbereichService service, Studiengang studiengang) {
        this.service = service;
        this.studiengang = studiengang;

        name.setPromptText("z. B. Wahlpflicht");

        // Raster mit begrenzter Feldbreite, damit das Formular kompakt bleibt.
        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Name"), name);
        raster.addRow(1, new Label("Mindest-CP"), mindestCp);
        raster.addRow(2, new Label("Art"), pflichtbereich);
        raster.addRow(3, new Label("Bereits erreichte CP in diesem Bereich"), erreichteCp);
        // Die einblendbaren Felder stehen ganz unten: Ausgeblendete Zeilen am Ende
        // des GridPane hinterlassen keine Lücke (in der Mitte bliebe der Zeilenabstand stehen).
        raster.add(modulVorgabe, 1, 4);
        Label mindestLabel = new Label("Mindestanzahl Module");
        Label maximalLabel = new Label("Höchstanzahl Module");
        raster.addRow(5, mindestLabel, mindestModule);
        raster.addRow(6, maximalLabel, maximalModule);

        nurSichtbarWenn(modulVorgabe.selectedProperty(), mindestLabel, mindestModule, maximalLabel, maximalModule);
        // Listener: läuft bei jeder Änderung der Checkbox. Beim Abhaken die Felder leeren,
        // damit keine unsichtbaren alten Werte übrig bleiben.
        modulVorgabe.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                mindestModule.clear();
                maximalModule.clear();
            }
        });

        Button speichern = new Button("Modulbereich speichern");
        speichern.setOnAction(event -> speichern());

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Modulbereiche"), info, raster, speichern, meldung, tabelle);

        tabelleAktualisieren();
    }

    private void tabelleEinrichten() {
        // Nur einfache Felder lesen, niemals getModule() (LAZY, würde hier einen Fehler auslösen).
        tabelle.getColumns().add(spalte("Name", Modulbereich::getName));
        tabelle.getColumns().add(zahlenSpalte("Mindest-CP", Modulbereich::getMindestCp));
        tabelle.getColumns().add(spalte("Pflicht", ModulbereichAnsicht::pflichtText));
        tabelle.getColumns().add(modulanzahlSpalte);
        tabelle.getColumns().add(zahlenSpalte("CP erreicht", Modulbereich::getErreichteCp));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Modulbereiche angelegt."));
    }

    /** Liest die Eingaben, übergibt sie mit der Studiengang-Id an den Service. */
    private void speichern() {
        try {
            Modulbereich bereich = service.modulbereichAnlegen(
                    studiengang.getId(),
                    name.getText(),
                    zahl(mindestCp),
                    pflichtbereich.isSelected(),
                    // Ohne Haken gibt es keine Vorgabe: null an den Service.
                    modulVorgabe.isSelected() ? optionaleZahl(mindestModule) : null,
                    modulVorgabe.isSelected() ? optionaleZahl(maximalModule) : null,
                    zahl(erreichteCp));

            zeigeMeldung("Modulbereich gespeichert: " + bereich.getName(), Color.GREEN);
            zuruecksetzen();
            tabelleAktualisieren();
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Lädt die Bereiche neu und aktualisiert die Infozeile. */
    private void tabelleAktualisieren() {
        List<Modulbereich> bereiche = service.modulbereicheVon(studiengang.getId());
        tabelle.getItems().setAll(bereiche);

        // Spalte "Modulanzahl" nur zeigen, wenn mindestens ein Bereich eine Vorgabe hat.
        // anyMatch prüft die Bedingung und hört beim ersten Treffer auf.
        modulanzahlSpalte.setVisible(bereiche.stream()
                .anyMatch(b -> b.getMindestModule() != null || b.getMaximalModule() != null));

        // Nur eine Summe für die Anzeige; die eigentliche Regel prüft der Service beim Speichern.
        int verplant = bereiche.stream().mapToInt(Modulbereich::getMindestCp).sum();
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
        erreichteCp.getValueFactory().setValue(0);
        // Abhaken blendet die Felder aus, der Listener leert sie.
        modulVorgabe.setSelected(false);
    }

    /**
     * Koppelt Sichtbarkeit an eine Bedingung (Binding).
     * visible = wird gezeichnet, managed = belegt Platz im Layout. Beide müssen zusammen
     * umschalten, sonst bliebe eine leere Lücke stehen.
     */
    private static void nurSichtbarWenn(ObservableBooleanValue bedingung, Node... elemente) {
        for (Node element : elemente) {
            element.visibleProperty().bind(bedingung);
            element.managedProperty().bind(bedingung);
        }
    }

    private static String pflichtText(Modulbereich bereich) {
        return bereich.isPflichtbereich() ? "Ja" : "Nein";
    }

    /** Beschreibt die Modulgrenzen kurz, z. B. "4–6", "ab 4", "bis 6" oder "–". */
    private static String modulText(Modulbereich bereich) {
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
