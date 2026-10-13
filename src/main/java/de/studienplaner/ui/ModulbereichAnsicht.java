package de.studienplaner.ui;

import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulbereichService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.List;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.nurSichtbarWenn;
import static de.studienplaner.ui.Formularbausteine.optionaleZahl;
import static de.studienplaner.ui.Formularbausteine.optionalesZahlenfeld;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Modulbereiche eines Profils anzeigen, neue anlegen und vorhandene bearbeiten.
 * <p>
 * Dasselbe Formular dient für beides: Ein Doppelklick auf eine Zeile lädt den Bereich
 * ins Formular (Modus "Bearbeiten"), sonst ist es im Modus "Neu".
 * Die Ansicht kennt den Studiengang nur zum Anzeigen (Name, Gesamt-CP).
 * An den Service gibt sie nur Ids weiter, die Prüfungen macht der Service.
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

    // Teile des Formulars, die sich je nach Modus (Neu / Bearbeiten) ändern.
    private final Label formularUeberschrift = new Label();
    private final Button speichernKnopf = new Button();
    private final Button abbrechenKnopf = new Button("Abbrechen");
    private final Button loeschenKnopf = new Button("Löschen");
    // Id des gerade bearbeiteten Bereichs; null = Modus "Neu".
    private Long bearbeiteteId;
    // Name beim Laden, für Sicherheitsabfrage und Meldung (das Namensfeld könnte schon geändert sein).
    private String bearbeiteterName;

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

        formularUeberschrift.setStyle("-fx-font-weight: bold;");
        speichernKnopf.setOnAction(event -> speichern());
        abbrechenKnopf.setOnAction(event -> {
            meldung.setText("");
            zuruecksetzen();
            tabelleAktualisieren();
        });
        loeschenKnopf.setOnAction(event -> loeschen());

        tabelleEinrichten();
        VBox.setVgrow(tabelle, Priority.ALWAYS);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Modulbereiche"), info, formularUeberschrift, raster,
                new HBox(10, speichernKnopf, abbrechenKnopf, loeschenKnopf), meldung, tabelle);

        setzeModus(null);
        tabelleAktualisieren();
    }

    /**
     * Schaltet zwischen "Neu" (id = null) und "Bearbeiten" (id gesetzt) um:
     * passt Überschrift und Knopftext an und zeigt "Abbrechen" und "Löschen" nur beim Bearbeiten.
     */
    private void setzeModus(Long id) {
        bearbeiteteId = id;
        boolean bearbeiten = id != null;
        formularUeberschrift.setText(bearbeiten ? "Modulbereich bearbeiten" : "Neuer Modulbereich");
        speichernKnopf.setText(bearbeiten ? "Änderungen speichern" : "Modulbereich speichern");
        sichtbar(abbrechenKnopf, bearbeiten);
        sichtbar(loeschenKnopf, bearbeiten);
    }

    /** Knopf "Löschen" im Bearbeiten-Modus: löscht den gerade bearbeiteten Bereich. */
    private void loeschen() {
        if (bearbeiteteId != null) {
            bereichLoeschen(bearbeiteteId, bearbeiteterName);
        }
    }

    /**
     * Fragt nach und löscht dann einen Bereich. Seine Module bleiben erhalten.
     * Wird vom ✕ in der Tabelle und vom Knopf "Löschen" im Formular benutzt.
     */
    private void bereichLoeschen(Long id, String name) {
        boolean bestaetigt = bestaetigen("Modulbereich löschen",
                "Bereich '" + name + "' wirklich löschen? Die Module darin bleiben erhalten, "
                        + "haben danach aber keinen Bereich.",
                "Löschen");
        if (!bestaetigt) {
            return;
        }
        try {
            service.modulbereichLoeschen(id);
            // War dieser Bereich gerade im Formular geöffnet, das Formular leeren.
            if (id.equals(bearbeiteteId)) {
                zuruecksetzen();
            }
            // Lädt die Tabelle neu: aktualisiert auch Infozeile und Spalte "Modulanzahl".
            tabelleAktualisieren();
            zeigeMeldung("'" + name + "' gelöscht.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /**
     * Lädt einen Bereich aus der Tabelle ins Formular.
     * Nur einfache Felder, die der Service schon geliefert hat, kein getModule() (LAZY).
     */
    private void bereichLaden(Modulbereich bereich) {
        name.setText(bereich.getName());
        mindestCp.getValueFactory().setValue(bereich.getMindestCp());
        pflichtbereich.setSelected(bereich.isPflichtbereich());
        erreichteCp.getValueFactory().setValue(bereich.getErreichteCp());

        // Erst die Checkbox setzen, dann die Felder füllen:
        // Das Abhaken leert die Felder (Listener), das würde sonst die Werte wieder löschen.
        Integer min = bereich.getMindestModule();
        Integer max = bereich.getMaximalModule();
        modulVorgabe.setSelected(min != null || max != null);
        mindestModule.setText(min == null ? "" : String.valueOf(min));
        maximalModule.setText(max == null ? "" : String.valueOf(max));

        meldung.setText("");
        bearbeiteterName = bereich.getName();
        setzeModus(bereich.getId());
    }

    private void tabelleEinrichten() {
        // Nur einfache Felder lesen, niemals getModule() (LAZY, würde hier einen Fehler auslösen).
        tabelle.getColumns().add(spalte("Name", Modulbereich::getName));
        tabelle.getColumns().add(zahlenSpalte("Mindest-CP", Modulbereich::getMindestCp));
        tabelle.getColumns().add(spalte("Pflicht", ModulbereichAnsicht::pflichtText));
        tabelle.getColumns().add(modulanzahlSpalte);
        tabelle.getColumns().add(zahlenSpalte("CP erreicht", Modulbereich::getErreichteCp));
        // ✎ macht dasselbe wie ein Doppelklick (bereichLaden), ✕ löscht nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::bereichLaden,
                b -> bereichLoeschen(b.getId(), b.getName())));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Modulbereiche angelegt."));

        // Doppelklick auf eine Zeile lädt den Bereich zum Bearbeiten (wie in ProfilAuswahl).
        tabelle.setRowFactory(t -> {
            TableRow<Modulbereich> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    bereichLaden(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    /**
     * Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf.
     * Bei einem Fehler bleibt das Formular unverändert, damit man korrigieren kann.
     */
    private void speichern() {
        try {
            String eingabeName = name.getText();
            int eingabeMindestCp = zahl(mindestCp);
            boolean eingabePflicht = pflichtbereich.isSelected();
            // Ohne Haken gibt es keine Vorgabe: null an den Service.
            Integer eingabeMin = modulVorgabe.isSelected() ? optionaleZahl(mindestModule) : null;
            Integer eingabeMax = modulVorgabe.isSelected() ? optionaleZahl(maximalModule) : null;
            int eingabeErreichteCp = zahl(erreichteCp);

            Modulbereich bereich;
            String text;
            if (bearbeiteteId == null) {
                bereich = service.modulbereichAnlegen(studiengang.getId(), eingabeName, eingabeMindestCp,
                        eingabePflicht, eingabeMin, eingabeMax, eingabeErreichteCp);
                text = "Modulbereich gespeichert: ";
            } else {
                bereich = service.modulbereichAendern(bearbeiteteId, eingabeName, eingabeMindestCp,
                        eingabePflicht, eingabeMin, eingabeMax, eingabeErreichteCp);
                text = "Modulbereich geändert: ";
            }

            zeigeMeldung(text + bereich.getName(), Color.GREEN);
            zuruecksetzen();
            // Lädt die Tabelle neu: aktualisiert auch Infozeile und Spalte "Modulanzahl".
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

    /** Leert das Formular und schaltet zurück in den Modus "Neu". */
    private void zuruecksetzen() {
        name.clear();
        mindestCp.getValueFactory().setValue(0);
        pflichtbereich.setSelected(false);
        erreichteCp.getValueFactory().setValue(0);
        // Abhaken blendet die Felder aus, der Listener leert sie.
        modulVorgabe.setSelected(false);
        setzeModus(null);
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
