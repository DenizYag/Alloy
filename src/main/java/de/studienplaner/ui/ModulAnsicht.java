package de.studienplaner.ui;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.bestaetigen;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.nurSichtbarWenn;
import static de.studienplaner.ui.Formularbausteine.semesterMitLage;
import static de.studienplaner.ui.Formularbausteine.sichtbar;
import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahl;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;
import static de.studienplaner.ui.Formularbausteine.zahlenSpinner;

/**
 * Module eines Profils: Tabelle aller Module (mit ✎ Bearbeiten und ✕ Löschen) und ein
 * Formular für ein neues oder ein bestehendes Modul. Ein Doppelklick auf eine Zeile öffnet
 * die Versuchsseite des Moduls (VersuchAnsicht) an Stelle der Tabelle.
 * <p>
 * Die Ansicht spricht nur mit ModulService und ModulbereichService. Sie bekommt fertige
 * ModulZeilen und liest vom Studiengang nur einfache Felder (Id, Semesterlage), kein LAZY.
 * Das Formular erscheint erst nach "Neues Modul", und zwar statt der Tabelle.
 */
public class ModulAnsicht extends VBox {

    private final ModulService modulService;
    private final ModulbereichService modulbereichService;
    private final Studiengang studiengang;

    // --- Tabellenbereich ---
    private final TableView<ModulZeile> tabelle = new TableView<>();
    private final VBox tabellenBereich;

    // --- Formular ---
    private final VBox formular;
    private final TextField name = new TextField();
    private final Spinner<Integer> cp = zahlenSpinner(1, 30, 6);
    // Das Regelsemester gibt es im Modell weiter, die UI blendet es vorerst aus (immer null).
    private final ComboBox<BereichAuswahl> bereich = new ComboBox<>();
    private final CheckBox soSe = new CheckBox("SoSe-Modul");
    private final CheckBox wiSe = new CheckBox("WiSe-Modul");
    private final CheckBox nachgetragen = new CheckBox("Bereits bestanden / anerkannt (nachgetragen)");
    private final TextField note = new TextField();
    // Überschrift wechselt zwischen "Neues Modul" und "Modul bearbeiten".
    private final Label formularUeberschrift = ueberschrift("");
    // Die Zeile, die gerade bearbeitet wird; null = Modus "Neu".
    // Aus ihr kommen beim Speichern die Werte, die das Formular nicht zeigt
    // (Regelsemester, "nachgetragen").
    private ModulZeile bearbeitet;

    // Die gerade offene Versuchsseite (Doppelklick auf ein Modul); null = keine.
    private VersuchAnsicht offeneVersuche;
    // true, wenn das Bearbeiten-Formular von der Versuchsseite aus geöffnet wurde.
    private boolean zurueckZuVersuchen;

    private final Label meldung = new Label();

    public ModulAnsicht(ModulService modulService, ModulbereichService modulbereichService,
                        Studiengang studiengang) {
        this.modulService = modulService;
        this.modulbereichService = modulbereichService;
        this.studiengang = studiengang;

        // Tabelle mit Knopf "Neues Modul" darüber.
        tabelleEinrichten();
        Button neu = new Button("Neues Modul");
        neu.setOnAction(event -> neuesModul());
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        tabellenBereich = new VBox(10, neu, tabelle);
        VBox.setVgrow(tabellenBereich, Priority.ALWAYS);

        formular = formularBauen();
        sichtbar(formular, false);

        setSpacing(10);
        setPadding(new Insets(15));
        getChildren().addAll(ueberschrift("Module"), tabellenBereich, formular, meldung);

        tabelleAktualisieren();
    }

    // ---------- Tabelle ----------

    private void tabelleEinrichten() {
        // Nur Werte aus ModulZeile: Der Service hat alles schon in seiner Transaktion gelesen.
        tabelle.getColumns().add(spalte("Name", ModulZeile::name));
        tabelle.getColumns().add(zahlenSpalte("CP", ModulZeile::creditPoints));
        tabelle.getColumns().add(spalte("Bereich", ModulAnsicht::bereichText));
        tabelle.getColumns().add(spalte("Angeboten", ModulAnsicht::angebotenText));
        tabelle.getColumns().add(spalte("Status", ModulAnsicht::statusText));
        tabelle.getColumns().add(spalte("Versuch", ModulZeile::versuchText));
        tabelle.getColumns().add(spalte("Geplant", this::geplantText));
        tabelle.getColumns().add(spalte("Kommentar", ModulAnsicht::kommentarText));
        // Ganz rechts: ✎ öffnet das Formular im Bearbeiten-Modus, ✕ löscht nach Rückfrage.
        tabelle.getColumns().add(aktionsSpalte(this::modulBearbeiten, this::modulLoeschen));

        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("Noch keine Module angelegt."));

        // Doppelklick auf eine Zeile öffnet die Versuchsseite dieses Moduls.
        tabelle.setRowFactory(t -> {
            TableRow<ModulZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    versucheOeffnen(zeile.getItem());
                }
            });
            return zeile;
        });
    }

    /** Ersetzt Tabelle und Formular durch die Versuchsseite des Moduls. */
    private void versucheOeffnen(ModulZeile zeile) {
        // Methodenverweise: versucheSchliessen läuft bei "Zurück zu den Modulen",
        // modulAusVersuchenBearbeiten beim Knopf "Modul bearbeiten" auf der Versuchsseite.
        offeneVersuche = new VersuchAnsicht(modulService, studiengang, zeile,
                this::versucheSchliessen, this::modulAusVersuchenBearbeiten);
        sichtbar(tabellenBereich, false);
        sichtbar(formular, false);
        meldung.setText("");
        // Vor der Meldungszeile einfügen (die Meldung ist das letzte Element).
        getChildren().add(getChildren().indexOf(meldung), offeneVersuche);
    }

    /**
     * Knopf "Modul bearbeiten" auf der Versuchsseite: dasselbe Formular wie ✎ in der Tabelle.
     * Danach (Speichern oder Abbrechen) geht es zurück zur Versuchsseite, nicht zur Tabelle.
     */
    private void modulAusVersuchenBearbeiten(ModulZeile zeile) {
        getChildren().remove(offeneVersuche);
        offeneVersuche = null;
        zurueckZuVersuchen = true;
        modulBearbeiten(zeile);
    }

    /** Entfernt die Versuchsseite und zeigt die Tabelle mit frischen Daten. */
    private void versucheSchliessen() {
        getChildren().remove(offeneVersuche);
        offeneVersuche = null;
        // Neu laden: Status, Versuch und Kommentar-✓ können sich geändert haben.
        tabelleAktualisieren();
        sichtbar(tabellenBereich, true);
    }

    private void tabelleAktualisieren() {
        tabelle.getItems().setAll(modulService.alleModule(studiengang.getId()));
    }

    // Kleine Methoden für den Text der Spalten. "" statt null: Die Zelle bleibt einfach leer.

    private static String bereichText(ModulZeile zeile) {
        return zeile.bereichName() == null ? "" : zeile.bereichName();
    }

    private static String angebotenText(ModulZeile zeile) {
        return zeile.semesterTyp().getAnzeigename();
    }

    private static String statusText(ModulZeile zeile) {
        return zeile.status().getAnzeigename();
    }

    /** "Semester 2 (SoSe)" oder leer. Braucht den Studiengang, deshalb nicht static. */
    private String geplantText(ModulZeile zeile) {
        Integer semester = zeile.geplantesSemester();
        return semester == null ? "" : semesterMitLage(studiengang, semester);
    }

    private static String kommentarText(ModulZeile zeile) {
        return zeile.hatKommentar() ? "✓" : "";
    }

    // ---------- Formular ----------

    private VBox formularBauen() {
        name.setPromptText("z. B. Mathematik 1");
        note.setPromptText("z. B. 1,7");
        // Eigene Zelle für die geschlossene ComboBox: zeigt den Hinweistext grau, solange
        // nichts gewählt ist (siehe HinweisZelle). Die aufgeklappte Liste nutzt die
        // Standard-Zellen von JavaFX (keine eigene CellFactory, also keine geteilte Zelle).
        bereich.setButtonCell(new HinweisZelle());

        // Hinweis unter den Ankreuzfeldern, etwas kleiner und grau.
        Label hinweis = new Label("nichts oder beides = in jedem Semester");
        hinweis.setStyle("-fx-font-size: 11px; -fx-text-fill: gray;");
        VBox angeboten = new VBox(4, new HBox(15, soSe, wiSe), hinweis);

        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Name"), name);
        raster.addRow(1, new Label("CP"), cp);
        raster.addRow(2, new Label("Bereich"), bereich);
        raster.addRow(3, new Label("Angeboten"), angeboten);
        raster.add(nachgetragen, 1, 4);
        // Das Notenfeld steht ganz unten: Ausgeblendet hinterlässt es so keine Lücke.
        Label noteLabel = new Label("Note");
        raster.addRow(5, noteLabel, note);

        // Note nur bei "nachgetragen" sichtbar; beim Abhaken leeren.
        nurSichtbarWenn(nachgetragen.selectedProperty(), noteLabel, note);
        nachgetragen.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (!jetzt) {
                note.clear();
            }
        });

        Button speichern = new Button("Speichern");
        speichern.setOnAction(event -> speichern());
        Button abbrechen = new Button("Abbrechen");
        // "bearbeitet" wird erst beim Klick gelesen: die Zeile, die gerade im Formular steht.
        abbrechen.setOnAction(event -> formularBeenden(bearbeitet, null));

        return new VBox(10, formularUeberschrift, raster, new HBox(10, speichern, abbrechen));
    }

    /** "Neues Modul": leeres Formular im Modus "Neu". */
    private void neuesModul() {
        zuruecksetzen();
        setzeModus(null);
        zeigeFormular(true);
    }

    /**
     * ✎: Formular im Modus "Bearbeiten", vorbelegt aus der ModulZeile.
     * Nur Werte aus der Zeile, kein Nachladen von Entities (kein LAZY).
     */
    private void modulBearbeiten(ModulZeile zeile) {
        zuruecksetzen(); // lädt auch die Bereiche frisch
        name.setText(zeile.name());
        cp.getValueFactory().setValue(zeile.creditPoints());
        // Den Bereich mit derselben Id auswählen. Ohne Bereich bleibt grau "auswählen" stehen.
        bereich.getItems().stream()
                .filter(auswahl -> auswahl.id().equals(zeile.bereichId()))
                .findFirst()
                .ifPresent(bereich::setValue);
        // Umkehrung von Semesterlage.ausAuswahl: BEIDE = nichts angehakt.
        soSe.setSelected(zeile.semesterTyp() == Semesterlage.SOMMER);
        wiSe.setSelected(zeile.semesterTyp() == Semesterlage.WINTER);
        setzeModus(zeile);
        zeigeFormular(true);
    }

    /**
     * Stellt Überschrift und sichtbare Felder auf "Neu" (null) oder "Bearbeiten".
     * "nachgetragen" und Note gibt es nur beim Anlegen: modulAendern im Service kann
     * den Haken nicht ändern und hat keinen Parameter für die Note.
     */
    private void setzeModus(ModulZeile zeile) {
        bearbeitet = zeile;
        boolean bearbeiten = zeile != null;
        formularUeberschrift.setText(bearbeiten ? "Modul bearbeiten" : "Neues Modul");
        sichtbar(nachgetragen, !bearbeiten);
    }

    /** Schaltet zwischen Tabelle und Formular um. */
    private void zeigeFormular(boolean formularAnzeigen) {
        if (!formularAnzeigen) {
            bearbeitet = null; // Abbrechen oder fertig: zurück in den Modus "Neu"
        }
        sichtbar(formular, formularAnzeigen);
        sichtbar(tabellenBereich, !formularAnzeigen);
        meldung.setText("");
    }

    /**
     * Formular schließen (nach Speichern oder Abbrechen). Kam man von der Versuchsseite,
     * öffnet sie sich wieder mit der aktuellen Zeile (z. B. geändertem Namen), sonst die Tabelle.
     *
     * @param aktuell     die aktuelle ModulZeile (null bei Abbrechen eines neuen Moduls)
     * @param gruenerText Erfolgsmeldung oder null
     */
    private void formularBeenden(ModulZeile aktuell, String gruenerText) {
        boolean zurueck = zurueckZuVersuchen && aktuell != null;
        zurueckZuVersuchen = false;
        zeigeFormular(false);
        if (zurueck) {
            versucheOeffnen(aktuell);
        } else {
            tabelleAktualisieren();
        }
        if (gruenerText != null) {
            zeigeMeldung(gruenerText, Color.GREEN);
        }
    }

    /** ✕: Nach Rückfrage das Modul mit allen Versuchen und Kommentaren löschen. */
    private void modulLoeschen(ModulZeile zeile) {
        boolean bestaetigt = bestaetigen("Modul löschen",
                "Modul '" + zeile.name() + "' wirklich löschen? Alle Versuche und Kommentare "
                        + "dieses Moduls werden mit gelöscht.",
                "Löschen");
        if (!bestaetigt) {
            return;
        }
        try {
            modulService.modulLoeschen(zeile.id());
            tabelleAktualisieren();
            zeigeMeldung("'" + zeile.name() + "' gelöscht.", Color.GREEN);
        } catch (IllegalArgumentException fehler) {
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Liest die Eingaben und ruft je nach Modus "anlegen" oder "ändern" im Service auf. */
    private void speichern() {
        // Bereich ist im Formular Pflicht. Ohne Bereich gar nicht erst zum Service gehen.
        if (bereich.getItems().isEmpty()) {
            zeigeMeldung("Bitte zuerst einen Modulbereich anlegen.", Color.RED);
            return;
        }
        BereichAuswahl gewaehlt = bereich.getValue();
        if (gewaehlt == null) {
            zeigeMeldung("Bitte einen Bereich auswählen.", Color.RED);
            return;
        }
        try {
            // Die Umrechnung der Ankreuzfelder steht im Enum, nicht in der UI.
            Semesterlage lage = Semesterlage.ausAuswahl(soSe.isSelected(), wiSe.isSelected());

            ModulZeile gespeichert;
            String text;
            if (bearbeitet == null) {
                boolean istNachgetragen = nachgetragen.isSelected();
                gespeichert = modulService.modulAnlegen(
                        studiengang.getId(),
                        name.getText(),
                        zahl(cp),
                        null, // Regelsemester: in der UI ausgeblendet
                        gewaehlt.id(),
                        lage,
                        istNachgetragen,
                        istNachgetragen ? Notenformat.parsen(note.getText()) : null);
                text = "Modul angelegt: ";
            } else {
                // Regelsemester und "nachgetragen" zeigt das Formular nicht: unverändert übernehmen.
                gespeichert = modulService.modulAendern(
                        bearbeitet.id(),
                        name.getText(),
                        zahl(cp),
                        bearbeitet.regelsemester(),
                        gewaehlt.id(),
                        lage,
                        bearbeitet.nachgetragen());
                text = "Modul geändert: ";
            }

            formularBeenden(gespeichert, text + gespeichert.name());
        } catch (IllegalArgumentException fehler) {
            // Formular bleibt, wie es ist: Man kann direkt korrigieren.
            zeigeMeldung(fehler.getMessage(), Color.RED);
        }
    }

    /** Setzt alle Felder auf Startwerte und lädt die Bereiche des Profils neu. */
    private void zuruecksetzen() {
        name.clear();
        cp.getValueFactory().setValue(6);
        soSe.setSelected(false);
        wiSe.setSelected(false);
        nachgetragen.setSelected(false); // der Listener leert die Note

        // Bereiche frisch laden: Sie könnten seit dem letzten Öffnen geändert worden sein.
        // Nur Id und Name übernehmen, kein Entity-Objekt in der Auswahl.
        bereich.getItems().setAll(modulbereichService.modulbereicheVon(studiengang.getId()).stream()
                .map(b -> new BereichAuswahl(b.getId(), b.getName()))
                .toList());
        // Ohne Bereiche kann man nichts wählen: gesperrt mit erklärendem Hinweis.
        boolean keineBereiche = bereich.getItems().isEmpty();
        bereich.setDisable(keineBereiche);
        // Das Standard-Design (Modena) macht gesperrte Controls per -fx-opacity: 0.4 blasser.
        // Ein Inline-Style hat Vorrang vor dem Stylesheet: So bleibt der Hinweis gut lesbar.
        bereich.setStyle(keineBereiche ? "-fx-opacity: 1;" : "");
        // Normaler Aufruf, keine Bindung: JavaFX setzt den Text der Zellen selbst.
        bereich.setPromptText(keineBereiche ? "keine Bereiche angelegt" : "auswählen");
        bereich.setValue(null); // startet ohne Auswahl
        // Neue Button-Zelle setzen: So wird der (evtl. geänderte) Hinweis sicher neu gezeichnet.
        bereich.setButtonCell(new HinweisZelle());
    }

    /**
     * Zelle für den geschlossenen Zustand der ComboBox ("Button-Zelle").
     * Hintergrund: Bei einer nicht bearbeitbaren ComboBox erscheint der PromptText nicht
     * zuverlässig wieder, nachdem schon einmal etwas gewählt war. Diese Zelle zeigt bei
     * Wert null den PromptText grau an.
     * Wichtig: Nur setText(), niemals textProperty().bind(...). JavaFX ruft selbst setText()
     * auf dieser Zelle auf; ein gebundener Text würde dann eine Exception auslösen.
     * Nicht-statische innere Klasse: Sie darf auf das Feld "bereich" der Ansicht zugreifen.
     */
    private class HinweisZelle extends ListCell<BereichAuswahl> {
        @Override
        protected void updateItem(BereichAuswahl auswahl, boolean leer) {
            super.updateItem(auswahl, leer);
            if (leer || auswahl == null) {
                setText(bereich.getPromptText());
                // Dunkleres Grau als "gray", damit der Hinweis gut lesbar bleibt.
                setStyle("-fx-text-fill: #444444;");
            } else {
                setText(auswahl.name());
                setStyle("");
            }
        }
    }

    private void zeigeMeldung(String text, Color farbe) {
        meldung.setText(text);
        meldung.setTextFill(farbe);
    }

    /**
     * Ein Eintrag der Bereichsauswahl: nur Id und Name, kein Entity-Objekt.
     * toString() bestimmt den Text in der aufgeklappten Liste der ComboBox.
     */
    private record BereichAuswahl(Long id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
