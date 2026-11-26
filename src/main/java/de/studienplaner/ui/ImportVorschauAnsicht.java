package de.studienplaner.ui;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.BereichsFarbe;
import de.studienplaner.service.ImportAuswahl;
import de.studienplaner.service.ImportErgaenzen;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportVorschau;
import de.studienplaner.service.ImportWarnung;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Die Vorschau des Stine-Imports: zeigt, was in ein neues Profil käme, und ändert NUR die Auswahl ({@link ImportAuswahl}):
 * Bereiche und Module abwählen, Farbe und Wertung eines Bereichs wählen, Kürzel selbst vergebener Module ändern. Die Seite
 * rechnet nichts und enthält keine Importlogik; Zahlen und Hinweise kommen aus dem {@link ImportPaket}, der Import selbst wird
 * über den Rückruf angestoßen. Sie wird ohne Datei, Netz und Datenbank allein aus der Vorschau aufgebaut.
 */
final class ImportVorschauAnsicht extends BorderPane implements Verlassbar {

    private final ImportVorschau vorschau;
    private final ImportAuswahl auswahl;
    private final Function<ImportPaket, ImportErgaenzen.Plan> plan;
    private final Map<Integer, Label> modulPlanStatus = new LinkedHashMap<>();
    private final Map<Integer, Label> bereichPlanStatus = new LinkedHashMap<>();
    private final Consumer<ImportPaket> beiImport;
    private final Label zusammenfassung = new Label();
    private final Label satz = new Label();

    /** Runde 10 (Prüfung 26.11.): Der Satz unter dem Titel nennt das Ziel (neues Profil, ergänzen oder ersetzen). */
    void satzSetzen(String text) {
        satz.setText(text);
    }

    private final TitledPane hinweise = new TitledPane();
    private final Formularbausteine.GrundKnopf importieren;
    private final ImportFuss.Knoepfe fuss;
    private final Map<Integer, Label> bereichPunkte = new LinkedHashMap<>();
    private final Map<Integer, Label> modulStatus = new LinkedHashMap<>();
    private final List<TitledPane> bereichZeilen = new ArrayList<>();
    private final Map<Integer, TextField> kuerzelFelder = new LinkedHashMap<>();
    private final Map<Integer, BereichsFarbWahl> farbWahlen = new LinkedHashMap<>();
    private final Map<Integer, VBox> bereichModule = new LinkedHashMap<>();
    private boolean geaendert;

    ImportVorschauAnsicht(ImportVorschau vorschau, Consumer<ImportPaket> beiImport, Runnable beiAbbrechen) {
        this(vorschau, new ImportAuswahl(), beiImport, null, beiAbbrechen, null);
    }

    /**
     * @param auswahl die Änderungen des Nutzers (aus der Sitzung, bleiben beim Hin- und Herwechseln der Schritte erhalten)
     * @param beiZurueck läuft bei "Zurück" (null = gesperrt)
     * @param plan       beim Ergänzen: sagt zum Paket, was neu ist, ergänzt wird und schon da ist (null = alles ist neu)
     */
    ImportVorschauAnsicht(ImportVorschau vorschau, ImportAuswahl auswahl, Consumer<ImportPaket> beiImport, Runnable beiZurueck,
                          Runnable beiAbbrechen, Function<ImportPaket, ImportErgaenzen.Plan> plan) {
        this.plan = plan;
        this.vorschau = vorschau;
        this.auswahl = auswahl;
        this.beiImport = beiImport;
        this.geaendert = auswahl.istGeaendert();
        getStyleClass().add("import-seite");

        satz.setText(ImportText.SEITE_SATZ);
        satz.getStyleClass().add("optionen-erklaerung");
        satz.setWrapText(true);
        zusammenfassung.getStyleClass().add("import-zusammenfassung");
        SchalterZelle ergebnisse = new SchalterZelle(ImportText.ERGEBNISSE_UEBERNEHMEN);
        ergebnisse.setSelected(auswahl.ergebnisseUebernehmen());
        ergebnisse.setTooltip(TooltipFabrik.geteilt(ImportText.ERGEBNISSE_TIPP));
        ergebnisse.selectedProperty().addListener((o, alt, neu) -> {
            auswahl.ergebnisseUebernehmen(neu);
            geaendert = true;
            aktualisieren();
        });

        VBox liste = new VBox(6);
        for (ImportVorschau.Bereich bereich : vorschau.bereiche()) {
            TitledPane zeile = bereichZeile(bereich);
            bereichZeilen.add(zeile);
            liste.getChildren().add(zeile);
        }
        hinweise.getStyleClass().add("import-hinweise");
        hinweise.setExpanded(false);

        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(ImportText.SEITE_TITEL), satz, zusammenfassung, ergebnisse, liste,
                hinweise);
        inhalt.setPadding(new Insets(15));
        ScrollPane scroll = new ScrollPane(inhalt);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().addAll("panel-scroll", Leerklick.INHALTSFELD);
        setCenter(scroll);

        fuss = ImportFuss.bauen(ImportText.IMPORTIEREN, beiZurueck, this::importStarten, beiAbbrechen);
        importieren = fuss.weiter();
        setBottom(fuss.fuss());

        aktualisieren();
    }

    // ---------------------------------------------------------------- Bereiche und Module

    private TitledPane bereichZeile(ImportVorschau.Bereich bereich) {
        CheckBox dabei = new CheckBox();
        dabei.setSelected(auswahl.bereichGewaehlt(bereich.index()));
        dabei.setTooltip(TooltipFabrik.geteilt(ImportText.BEREICH_AUS));

        Label chip = BereichsChip.neu(bereich.name(), auswahl.farbe(bereich.index(), bereich.farbe()).name());
        chip.getStyleClass().add("import-chip");
        chip.setTooltip(TooltipFabrik.geteilt(ImportText.FARBE_TIPP));
        farbwahlAn(chip, bereich);

        ComboBox<Wertung> wertung = WertungAuswahl.erstellen(false);
        wertung.setValue(auswahl.wertung(bereich.index(), bereich.wertung()));
        wertung.setPrefWidth(230);
        wertung.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null) {
                auswahl.wertungSetzen(bereich.index(), neu);
                geaendert = true;
            }
        });

        Label punkte = new Label();
        punkte.getStyleClass().add("import-punkte");
        punkte.setMinWidth(90);
        punkte.setAlignment(Pos.CENTER_RIGHT);
        bereichPunkte.put(bereich.index(), punkte);

        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(10, dabei, chip, abstand, wertung, punkte);
        if (plan != null) {
            Label planLabel = new Label();
            planLabel.getStyleClass().add("import-plan");
            planLabel.setMinWidth(110);
            bereichPlanStatus.put(bereich.index(), planLabel);
            kopf.getChildren().add(2, planLabel);
        }
        kopf.setAlignment(Pos.CENTER_LEFT);

        VBox module = new VBox(2);
        module.getStyleClass().add("import-module");
        bereichModule.put(bereich.index(), module);
        moduleFuellen(bereich.index());

        TitledPane zeile = new TitledPane();
        zeile.setGraphic(kopf);
        zeile.setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
        zeile.setContent(module);
        // Der Sammelbereich "Nicht zugeordnet" steht offen: Dort wartet Arbeit auf den Nutzer.
        zeile.setExpanded(bereich.fehlt());
        zeile.getStyleClass().add("import-bereich");
        kopf.prefWidthProperty().bind(zeile.widthProperty().subtract(45));
        if (!dabei.isSelected()) {
            module.setDisable(true);
            kopf.getChildren().stream().filter(k -> k == chip || k == wertung || k == punkte).forEach(k -> k.setDisable(true));
        }
        dabei.selectedProperty().addListener((o, alt, neu) -> {
            auswahl.bereichWaehlen(bereich.index(), neu);
            module.setDisable(!neu);
            kopf.getChildren().stream().filter(k -> k == chip || k == wertung || k == punkte).forEach(k -> k.setDisable(!neu));
            geaendert = true;
            aktualisieren();
        });
        return zeile;
    }

    /** Ein Klick auf den Chip öffnet die Palette (dieselben Farbfelder wie im Bereichsformular). */
    private void farbwahlAn(Label chip, ImportVorschau.Bereich bereich) {
        BereichsFarbWahl wahl = new BereichsFarbWahl();
        wahl.setPrefWrapLength(320);
        wahl.setzen(auswahl.farbe(bereich.index(), bereich.farbe()).name());
        farbWahlen.put(bereich.index(), wahl);
        ContextMenu menue = new ContextMenu(new CustomMenuItem(wahl, false));
        wahl.beiWahl(schluessel -> {
            BereichsFarbe farbe = BereichsFarbe.vonSchluessel(schluessel);
            chip.getStyleClass().removeIf(k -> k.startsWith("bereich-chip-"));
            chip.getStyleClass().add(farbe.cssKlasse());
            auswahl.farbeSetzen(bereich.index(), farbe);
            geaendert = true;
            menue.hide();
        });
        chip.setOnMouseClicked(event -> {
            menue.show(chip, Side.BOTTOM, 0, 4);
            event.consume();
        });
    }

    /** Füllt die Modulzeilen eines Bereichs neu (nach dem Verschieben eines Moduls in einen anderen Bereich). */
    private void moduleFuellen(int bereichIndex) {
        VBox box = bereichModule.get(bereichIndex);
        box.getChildren().clear();
        for (ImportVorschau.Modul modul : vorschau.moduleVon(bereichIndex, auswahl)) {
            box.getChildren().add(modulZeile(modul));
        }
    }

    private VBox modulZeile(ImportVorschau.Modul modul) {
        CheckBox dabei = new CheckBox();
        dabei.setSelected(auswahl.modulGewaehlt(modul.id()));
        dabei.setOnAction(event -> {
            auswahl.modulWaehlen(modul.id(), dabei.isSelected());
            geaendert = true;
            aktualisieren();
        });

        // Nur ein selbst vergebenes Kürzel (FW-n, ohne Handbuch) ist änderbar.
        boolean aenderbar = modul.kuerzelHerkunft() == Herkunft.VORSCHLAG && modul.handbuch() == null;
        javafx.scene.Node kuerzel;
        if (aenderbar) {
            TextField feld = new TextField(auswahl.kuerzel(modul.id(), modul.kuerzel()));
            feld.setTooltip(TooltipFabrik.geteilt(ImportText.KUERZEL_TIPP));
            feld.setPrefWidth(100);
            feld.textProperty().addListener((o, alt, neu) -> {
                auswahl.kuerzelSetzen(modul.id(), neu);
                geaendert = true;
            });
            kuerzelFelder.put(modul.id(), feld);
            kuerzel = feld;
        } else {
            Label label = new Label(modul.kuerzel() == null ? "–" : modul.kuerzel());
            label.setPrefWidth(100);
            label.setMinWidth(100);
            kuerzel = label;
        }

        Label name = new Label(modul.titel());
        name.setMinWidth(0);
        name.setTooltip(TooltipFabrik.geteilt(modul.titel()));
        HBox.setHgrow(name, Priority.ALWAYS);
        name.setMaxWidth(Double.MAX_VALUE);

        Label cp = new Label(ImportText.bereichPunkte(modul.cp()));
        cp.setMinWidth(60);
        cp.setAlignment(Pos.CENTER_RIGHT);

        Label status = new Label();
        status.setMinWidth(190);
        modulStatus.put(modul.id(), status);

        HBox zeile = new HBox(10, dabei, kuerzel, name, cp, status);
        if (modul.kuerzelHerkunft() != null) {
            Label marke = HerkunftMarke.quelle(modul.kuerzelHerkunft());
            marke.setMinWidth(80);
            zeile.getChildren().add(marke);
        }
        if (vorschau.bereiche().get(modul.bereichIndex()).fehlt()) {
            zeile.getChildren().add(bereichWahl(modul));
        }
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.getStyleClass().add("import-zeile");
        VBox block = new VBox(0, zeile);
        if (plan != null) {
            Label planZeile = new Label();
            planZeile.getStyleClass().add("import-plan");
            planZeile.setWrapText(true);
            planZeile.setMinHeight(Region.USE_PREF_SIZE);
            planZeile.setPadding(new Insets(0, 0, 0, 34));
            modulPlanStatus.put(modul.id(), planZeile);
            block.getChildren().add(planZeile);
        }
        if (!modul.fehlt().isEmpty()) {
            Label fehlt = new Label(ImportText.fehlt(modul.fehlt()));
            fehlt.getStyleClass().add("import-fehlt");
            fehlt.setWrapText(true);
            fehlt.setMinHeight(Region.USE_PREF_SIZE);
            fehlt.setPadding(new Insets(0, 0, 0, 34));
            block.getChildren().add(fehlt);
        }
        return block;
    }

    /** Bei einem Modul ohne Bereich: die Markierung "Bereich fehlt" und das Dropdown, mit dem der Nutzer den Bereich wählt. */
    private javafx.scene.Node bereichWahl(ImportVorschau.Modul modul) {
        ComboBox<ImportVorschau.Bereich> wahl = new ComboBox<>();
        wahl.getItems().addAll(vorschau.bereiche());
        wahl.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(ImportVorschau.Bereich b) {
                return b == null ? "" : b.name();
            }

            @Override
            public ImportVorschau.Bereich fromString(String text) {
                return null;
            }
        });
        wahl.setValue(vorschau.bereiche().get(auswahl.bereich(modul.id(), modul.bereichIndex())));
        wahl.setPrefWidth(230);
        wahl.setTooltip(TooltipFabrik.geteilt(ImportText.BEREICH_FEHLT_TIPP));
        wahl.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && alt != null && neu.index() != alt.index()) {
                auswahl.modulBereichSetzen(modul.id(), neu.index());
                geaendert = true;
                moduleFuellen(alt.index());
                moduleFuellen(neu.index());
                aktualisieren();
            }
        });
        Label marke = new Label(ImportText.BEREICH_FEHLT);
        marke.getStyleClass().add("import-bereich-fehlt");
        marke.setTooltip(TooltipFabrik.geteilt(ImportText.BEREICH_FEHLT_TIPP));
        return new HBox(6, marke, wahl);
    }

    // ---------------------------------------------------------------- Anzeige aus dem Paket

    /** Zeigt die Zahlen, Status und Hinweise des Pakets neu; rechnet selbst nichts. */
    private void aktualisieren() {
        ImportPaket paket = vorschau.paket(auswahl);
        ImportErgaenzen.Plan ergaenzen = plan == null ? null : plan.apply(paket);
        zusammenfassung.setText(ergaenzen == null
                ? ImportText.zusammenfassung(paket.bereiche().size(), paket.anzahlModule(), paket.anzahlBestanden())
                : ImportText.zusammenfassungErgaenzen(ergaenzen.anzahl(ImportErgaenzen.Status.NEU),
                        ergaenzen.anzahl(ImportErgaenzen.Status.ERGAENZT), ergaenzen.anzahl(ImportErgaenzen.Status.VORHANDEN)));
        if (ergaenzen != null) {
            planAnzeigen(paket, ergaenzen);
        }
        for (ImportVorschau.Bereich bereich : vorschau.bereiche()) {
            Label punkte = bereichPunkte.get(bereich.index());
            int summe = vorschau.punkteVon(bereich.index(), auswahl);
            punkte.setText(ImportText.bereichNoetig(bereich.mindestAusModulen() ? summe : bereich.mindestCp()));
            punkte.setTooltip(TooltipFabrik.geteilt(ImportText.bereichPunkteTipp(summe, bereich.mindestCp())));
        }
        for (ImportVorschau.Modul modul : vorschau.module()) {
            modulStatus.get(modul.id()).setText(statusText(modul));
        }
        List<ImportWarnung> alleHinweise = new ArrayList<>(paket.warnungen());
        if (ergaenzen != null) {
            alleHinweise.addAll(ergaenzen.hinweise());
        }
        hinweiseZeigen(alleHinweise);
        ImportFuss.weiterSetzen(importieren, paket.anzahlModule() == 0 ? ImportText.NICHTS_GEWAEHLT : null);
    }

    /** Beim Ergänzen: je Bereich und Modul "neu", "wird ergänzt: …" oder "schon vorhanden" (der Plan kommt aus dem Service). */
    private void planAnzeigen(ImportPaket paket, ImportErgaenzen.Plan ergaenzen) {
        Map<String, ImportErgaenzen.BereichPlan> nachName = new java.util.HashMap<>();
        ergaenzen.bereiche().forEach(b -> nachName.put(b.name(), b));
        for (ImportVorschau.Bereich bereich : vorschau.bereiche()) {
            ImportErgaenzen.BereichPlan b = nachName.get(bereich.name());
            Label label = bereichPlanStatus.get(bereich.index());
            if (label != null) {
                label.setText(b == null ? "" : b.status() == ImportErgaenzen.Status.NEU ? ImportText.BEREICH_NEU : ImportText.BEREICH_VORHANDEN);
            }
        }
        for (ImportVorschau.Modul modul : vorschau.module()) {
            ImportErgaenzen.ModulPlan m = ergaenzen.modul(modul.id());
            Label label = modulPlanStatus.get(modul.id());
            if (label != null) {
                label.setText(m == null ? "" : ImportText.statusMitTitel(switch (m.status()) {
                    case NEU -> ImportText.STATUS_NEU;
                    case VORHANDEN -> ImportText.STATUS_VORHANDEN;
                    case ERGAENZT -> ImportText.statusErgaenzt(m.anzeigeFelder());
                }, m.titelAbweicht()));
                String tipp = m == null ? null
                        : ImportText.statusTipp(m.status() == ImportErgaenzen.Status.ERGAENZT, m.anzeigeFelder(), m.titelAbweicht());
                label.setTooltip(tipp == null ? null : TooltipFabrik.geteilt(tipp));
            }
        }
    }

    private String statusText(ImportVorschau.Modul modul) {
        if (!modul.bestanden()) {
            return ImportText.STATUS_OFFEN;
        }
        if (!auswahl.ergebnisseUebernehmen()) {
            return ImportText.statusNichtEingetragen();
        }
        return ImportText.statusBestanden(modul.note() == null || modul.ohneNote() ? null : Notenformat.formatieren(modul.note()));
    }

    private void hinweiseZeigen(List<ImportWarnung> warnungen) {
        hinweise.setVisible(!warnungen.isEmpty());
        hinweise.setManaged(!warnungen.isEmpty());
        hinweise.setText(ImportText.hinweiseKopf(warnungen.size()));
        VBox inhalt = new VBox(8);
        inhalt.setPadding(new Insets(4, 8, 8, 8));
        for (ImportWarnung.Stufe stufe : ImportWarnung.Stufe.values()) {
            List<ImportWarnung> gruppe = warnungen.stream().filter(w -> w.stufe() == stufe).toList();
            if (gruppe.isEmpty()) {
                continue;
            }
            Label titel = new Label(ImportText.stufeTitel(stufe));
            titel.getStyleClass().add("import-hinweis-titel");
            inhalt.getChildren().add(titel);
            for (ImportWarnung warnung : gruppe) {
                Label text = new Label(warnung.text());
                text.getStyleClass().add("import-hinweis");
                text.setWrapText(true);
                text.setMinHeight(Region.USE_PREF_SIZE);
                inhalt.getChildren().add(text);
            }
        }
        hinweise.setContent(inhalt);
    }

    // ---------------------------------------------------------------- Aktionen

    private void importStarten() {
        beiImport.accept(vorschau.paket(auswahl));
    }

    /** Verlassen mit geänderter Auswahl fragt wie überall; "Speichern" startet den Import (die Seite bleibt, bis er fertig ist). */
    @Override
    public boolean verlassenErlaubt() {
        // "Speichern" startet hier den Import: nie still, auch bei "Automatisch zwischenspeichern" an
        return FormularAuswahl.pruefenImmerFragen(geaendert, () -> {
            importStarten();
            return false;
        }, () -> geaendert = false).weiter();
    }

    // ---------------------------------------------------------------- für Tests

    boolean hatAenderungen() { return geaendert; }
    /** Der Knopf "Importieren" (Anker für die Blase, wenn der Import scheitert). */
    Node importierenKnopf() { return importieren.knopf(); }

    ImportAuswahl auswahlFuerTest() { return auswahl; }
    Label zusammenfassungFuerTest() { return zusammenfassung; }
    TitledPane hinweiseFuerTest() { return hinweise; }
    Formularbausteine.GrundKnopf importierenFuerTest() { return importieren; }
    List<TitledPane> bereichZeilenFuerTest() { return bereichZeilen; }
    List<TextField> kuerzelFelderFuerTest() { return new ArrayList<>(kuerzelFelder.values()); }
    VBox moduleFuerTest(int bereichIndex) { return bereichModule.get(bereichIndex); }
    Map<Integer, BereichsFarbWahl> farbWahlenFuerTest() { return farbWahlen; }
    ImportPaket paketFuerTest() { return vorschau.paket(auswahl); }
}
