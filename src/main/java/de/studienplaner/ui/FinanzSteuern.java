package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.SteuerPdf;
import de.studienplaner.service.SteuerRechnung;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 8: Reiter „Steuern“ (Lifestyle › Finanzen, zwischen Auswertung und Kredite). Antwort zuerst: drei Kacheln (über die Pauschbeträge
 * hinaus, Erstattung etwa, Steuerermäßigung), dann die Posten und die Buchungen zum Zuordnen (lernend); rechts, was fehlt, Hinweise und die
 * Liste zum Übertragen (auch als PDF). Ein Konto und ein Steuerjahr; deutlich: Schätzung, keine Steuerberatung. Die Seite rechnet nichts:
 * {@link SteuerRechnung} über {@link LebenService#steuer}.
 */
final class FinanzSteuern extends BorderPane {

    static final String NUR_GEFUNDENE = "Nur zugeordnete";
    static final String ALLE = "Alle Ausgaben";
    static final String OHNE_KONTO = "Ohne Konto";
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LebenService dienst;
    private final Long profilId;
    private final ComboBox<Integer> jahr = new ComboBox<>();
    private final ComboBox<String> konto = new ComboBox<>();
    private final ComboBox<String> filter = new ComboBox<>(FXCollections.observableArrayList(NUR_GEFUNDENE, ALLE));
    private final TableView<SteuerRechnung.Zeile> posten = new TableView<>();
    private final TableView<SteuerRechnung.Zuordnung> buchungen = new TableView<>();
    private final VBox kacheln = new VBox();
    private final VBox rechts = new VBox(8);
    private boolean laedt;
    private SteuerRechnung.Ergebnis ergebnis;

    FinanzSteuern(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Label warnung = new Label("Schätzung, keine Steuerberatung. Prüfe alles, bevor du es in die Steuererklärung überträgst.");
        warnung.getStyleClass().add("lifestyle-warnung");
        warnung.setWrapText(true);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(12, LebenBausteine.kopf("Steuern", warnung), luecke, new VBox(4, Formularbausteine.beschriftung("Konto"), konto),
                new VBox(4, Formularbausteine.beschriftung("Steuerjahr"), jahr));
        kopf.setAlignment(Pos.TOP_LEFT);
        setTop(kopf);
        spaltenAnlegen();
        filter.setValue(NUR_GEFUNDENE);
        for (ComboBox<?> c : List.of(jahr, konto, filter)) {
            c.setOnAction(e -> {
                if (!laedt) {
                    neuLaden();
                }
            });
        }
        neuLaden();
    }

    private void spaltenAnlegen() {
        TableColumn<SteuerRechnung.Zeile, String> gruppe = Formularbausteine.spalte("Gruppe", z -> z.gruppe().toString());
        TableColumn<SteuerRechnung.Zeile, String> name = Formularbausteine.spalte("Posten", z -> z.posten().toString());
        TableColumn<SteuerRechnung.Zeile, String> betrag = Formularbausteine.spalte("Betrag", z -> SteuerRechnung.euro(z.betrag()));
        TableColumn<SteuerRechnung.Zeile, String> woher = Formularbausteine.spalte("Woher", SteuerRechnung.Zeile::woher);
        posten.getColumns().add(gruppe);
        posten.getColumns().add(name);
        posten.getColumns().add(betrag);
        posten.getColumns().add(woher);
        Formularbausteine.spaltenBreiten(posten);
        Formularbausteine.rechts(betrag);
        posten.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        posten.setPlaceholder(Formularbausteine.grauerText("Noch nichts gefunden. Ordne unten Buchungen zu oder ergänze die Stammdaten."));
        posten.setPrefHeight(190);

        TableColumn<SteuerRechnung.Zuordnung, String> datum = Formularbausteine.spalte("Datum", z -> TAG.format(z.buchung().datum()));
        TableColumn<SteuerRechnung.Zuordnung, String> wer = Formularbausteine.spalte("Wer", z -> de.studienplaner.service.FinanzMuster.wer(
                z.buchung().notiz() != null && !z.buchung().notiz().isBlank() ? z.buchung().notiz() : z.buchung().rubrik()));
        TableColumn<SteuerRechnung.Zuordnung, String> bt = Formularbausteine.spalte("Betrag",
                z -> LebenRechnung.euro(z.buchung().betrag().negate(), true));
        TableColumn<SteuerRechnung.Zuordnung, SteuerRechnung.Posten> steuer = new TableColumn<>("Steuer");
        steuer.setCellValueFactory(z -> new javafx.beans.property.ReadOnlyObjectWrapper<>(z.getValue().posten()));
        // Wahl in der Zeile: gilt für alle Buchungen desselben Empfängers und künftige (lernend wie die Kategorien)
        steuer.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<SteuerRechnung.Posten> wahl = new ComboBox<>(FXCollections.observableArrayList(
                    java.util.Arrays.stream(SteuerRechnung.Posten.values()).filter(SteuerRechnung.Posten::waehlbar).toList()));

            {
                wahl.setMaxWidth(Double.MAX_VALUE);
                wahl.setOnAction(e -> {
                    SteuerRechnung.Zuordnung z = getTableRow() == null ? null : getTableRow().getItem();
                    if (z != null && wahl.getValue() != null && wahl.getValue() != z.posten()) {
                        zuordnen(z, wahl.getValue());
                    }
                });
            }

            @Override
            protected void updateItem(SteuerRechnung.Posten p, boolean leer) {
                super.updateItem(p, leer);
                SteuerRechnung.Zuordnung z = leer || getTableRow() == null ? null : getTableRow().getItem();
                if (z == null) {
                    setGraphic(null);
                    return;
                }
                wahl.setValue(p);
                wahl.setTooltip(TooltipFabrik.neu(z.gelernt() ? "Von dir zugeordnet" : p == SteuerRechnung.Posten.KEINE ? "Nicht zugeordnet"
                        : "Vorschlag der App"));
                setGraphic(wahl);
            }
        });
        buchungen.getColumns().add(datum);
        buchungen.getColumns().add(wer);
        buchungen.getColumns().add(bt);
        buchungen.getColumns().add(steuer);
        Formularbausteine.spaltenBreiten(buchungen);
        Formularbausteine.rechts(bt);
        LebenBausteine.betragFarbe(bt, z -> false);
        steuer.setPrefWidth(200);
        buchungen.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        buchungen.setPlaceholder(Formularbausteine.grauerText("Keine Ausgaben in diesem Jahr auf diesem Konto."));
    }

    void zuordnen(SteuerRechnung.Zuordnung z, SteuerRechnung.Posten p) {
        dienst.steuerZuordnen(profilId, z.buchung().id(), p);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "„" + p + "“ gemerkt für alle Buchungen dieses Empfängers.");
        javafx.application.Platform.runLater(this::neuLaden);
    }

    void neuLaden() {
        laedt = true;
        List<String> konten = dienst.konten(profilId);
        String k = konto.getValue();
        List<String> wahlKonten = konten.isEmpty() ? List.of(OHNE_KONTO) : konten;
        konto.getItems().setAll(wahlKonten);
        konto.setValue(k != null && wahlKonten.contains(k) ? k : wahlKonten.get(0));
        String gewaehltesKonto = OHNE_KONTO.equals(konto.getValue()) ? null : konto.getValue();
        Integer j = jahr.getValue();
        List<Integer> jahre = dienst.steuerJahre(profilId, gewaehltesKonto);
        jahr.getItems().setAll(jahre);
        jahr.setValue(j != null && jahre.contains(j) ? j : jahre.get(0));
        laedt = false;
        ergebnis = dienst.steuer(profilId, jahr.getValue(), gewaehltesKonto);
        List<SteuerRechnung.Zuordnung> alle = dienst.steuerBuchungen(profilId, jahr.getValue(), gewaehltesKonto);
        // 1. Antwort zuerst: drei Kacheln
        List<VBox> k3 = new ArrayList<>();
        k3.add(LebenBausteine.kachel("Über die Pauschbeträge", SteuerRechnung.euro(ergebnis.mehrAbzug()), "senkt dein Einkommen", null));
        k3.add(LebenBausteine.kachel("Erstattung etwa", ergebnis.erstattung().map(SteuerRechnung::euro).orElse("–"),
                ergebnis.erstattung().isPresent() ? "Schätzung" : "Brutto in den Stammdaten fehlt", ergebnis.erstattung().isPresent() ? "leben-plus" : null));
        k3.add(LebenBausteine.kachel("Steuerermäßigung", SteuerRechnung.euro(ergebnis.ermaessigung()), "20 % von Handwerkern und Diensten", null));
        // 2. Vergleich mit den Pauschbeträgen in je einem Satz
        Label wk = new Label("Werbungskosten " + SteuerRechnung.euro(ergebnis.werbungskosten()) + " · Pauschbetrag "
                + SteuerRechnung.euro(ergebnis.werte().arbeitnehmerPausch()) + (ergebnis.werbungskosten() > ergebnis.werte().arbeitnehmerPausch()
                ? " ▲ darüber" : " ▼ darunter (es zählt der Pauschbetrag)"));
        Label sa = new Label("Sonderausgaben " + SteuerRechnung.euro(ergebnis.sonderausgaben()) + " · Pauschbetrag "
                + SteuerRechnung.euro(ergebnis.werte().sonderausgabenPausch()));
        wk.getStyleClass().add(ergebnis.werbungskosten() > ergebnis.werte().arbeitnehmerPausch() ? "leben-plus" : "optionen-erklaerung");
        sa.getStyleClass().add("optionen-erklaerung");
        kacheln.getChildren().setAll(LebenBausteine.kachelReihe(k3));
        posten.setItems(FXCollections.observableArrayList(ergebnis.zeilen()));
        List<SteuerRechnung.Zuordnung> zeigen = NUR_GEFUNDENE.equals(filter.getValue())
                ? alle.stream().filter(z -> z.posten() != SteuerRechnung.Posten.KEINE).toList() : alle;
        buchungen.setItems(FXCollections.observableArrayList(zeigen));
        VBox zuordnenKopf = Formularbausteine.abschnittskopf("Buchungen zuordnen");
        HBox buchungKopf = new HBox(8, zuordnenKopf, filter);
        HBox.setHgrow(zuordnenKopf, Priority.ALWAYS);
        buchungKopf.setAlignment(Pos.BOTTOM_LEFT);
        VBox.setVgrow(buchungen, Priority.ALWAYS);
        VBox links = new VBox(8, kacheln, wk, sa, Formularbausteine.abschnittskopf("Was du absetzen könntest"), posten, buchungKopf, buchungen);
        setCenter(links);
        rechtsAufbauen();
        setRight(rechts);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
    }

    private void rechtsAufbauen() {
        rechts.getChildren().clear();
        rechts.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        rechts.setMinWidth(LebenBausteine.RECHTS_BREITE);
        rechts.getChildren().add(Formularbausteine.abschnittskopf("Was fehlt, um mehr zu bekommen"));
        if (ergebnis.fehlt().isEmpty()) {
            rechts.getChildren().add(Formularbausteine.grauerText("Gerade nichts."));
        }
        ergebnis.fehlt().forEach(t -> rechts.getChildren().add(tipp(t, true)));
        if (!ergebnis.hinweise().isEmpty()) {
            rechts.getChildren().add(Formularbausteine.abschnittskopf("Gut zu wissen"));
            ergebnis.hinweise().forEach(t -> rechts.getChildren().add(tipp(t, false)));
        }
        rechts.getChildren().add(Formularbausteine.abschnittskopf("Liste für die Steuererklärung"));
        VBox liste = new VBox(2);
        for (SteuerRechnung.Uebertrag u : ergebnis.liste()) {
            Label wo = new Label(u.wo());
            wo.setWrapText(true);
            wo.getStyleClass().add("optionen-erklaerung");
            Label wert = new Label(u.wert());
            wert.setMinWidth(Region.USE_PREF_SIZE);
            Region l = new Region();
            HBox.setHgrow(l, Priority.ALWAYS);
            HBox.setHgrow(wo, Priority.ALWAYS);
            liste.getChildren().add(new HBox(8, wo, l, wert));
        }
        if (ergebnis.liste().isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText("Noch leer."));
        }
        javafx.scene.control.ScrollPane rollen = new javafx.scene.control.ScrollPane(liste);
        rollen.setFitToWidth(true);
        rollen.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(rollen, Priority.ALWAYS);
        Button pdf = new Button("Als PDF speichern");
        pdf.setDisable(ergebnis.liste().isEmpty());
        pdf.setOnAction(e -> pdfSpeichern());
        javafx.scene.control.Tooltip.install(pdf, TooltipFabrik.neu("Die Liste zum Abtippen in ELSTER, ohne Namen und ohne Buchungstexte"));
        rechts.getChildren().addAll(rollen, pdf);
    }

    private static HBox tipp(String text, boolean wichtig) {
        Label zeichen = new Label(wichtig ? "!" : "i");
        zeichen.getStyleClass().add("blick-symbol");
        if (wichtig) {
            zeichen.getStyleClass().add("blick-symbol-achtung");
        }
        Label l = new Label(text);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        HBox zeile = new HBox(6, zeichen, l);
        zeile.getStyleClass().add("tipp-zeile");
        return zeile;
    }

    private void pdfSpeichern() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle("PDF speichern");
        wahl.setInitialFileName(SteuerPdf.dateiname(jahr.getValue()));
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File datei = wahl.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (datei != null) {
            pdfNach(datei.toPath());
        }
    }

    /** Schreibt das PDF nach {@code ziel}; Meldung mit „Ordner öffnen“. */
    boolean pdfNach(Path ziel) {
        Path z = ziel.getFileName().toString().toLowerCase().endsWith(".pdf") ? ziel : ziel.resolveSibling(ziel.getFileName() + ".pdf");
        try {
            de.studienplaner.service.ArbeitsstundenPdf.schreiben(z, SteuerPdf.erzeugen(jahr.getValue(), ergebnis, dienst.heute()));
        } catch (java.io.IOException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, "Das PDF ließ sich nicht speichern. Ist die Datei noch geöffnet?");
            return false;
        }
        Statusband.zeigenMitAktion(MeldungBox.Typ.ERFOLG, "„" + z.getFileName() + "“ gespeichert.", "Ordner öffnen", "Den Ordner im Explorer öffnen",
                () -> {
                    try {
                        OrdnerOeffnen.imDateimanager(OrdnerOeffnen.ordnerVon(z));
                    } catch (RuntimeException | java.io.IOException nichtGeoeffnet) {
                        Statusband.zeigen(MeldungBox.Typ.WARNUNG, "Der Ordner ließ sich nicht öffnen.");
                    }
                }, Statusband.DAUER_PDF_GESPEICHERT_MS);
        return true;
    }

    // ---------- Tests

    ComboBox<Integer> jahrFuerTest() {
        return jahr;
    }

    ComboBox<String> filterFuerTest() {
        return filter;
    }

    TableView<SteuerRechnung.Zeile> postenFuerTest() {
        return posten;
    }

    TableView<SteuerRechnung.Zuordnung> buchungenFuerTest() {
        return buchungen;
    }

    SteuerRechnung.Ergebnis ergebnisFuerTest() {
        return ergebnis;
    }
}
