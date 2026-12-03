package de.studienplaner.ui;

import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.service.BewerbungZeile;
import de.studienplaner.service.KarriereRegeln;
import de.studienplaner.service.KarriereService;
import de.studienplaner.service.KarriereText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Runde 15: die Seite Karriere. Oben die Statistik, darunter der Tracker (Merkliste › Beworben › Gespräch › Zusage/Absage), darunter das
 * Formular für eine Bewerbung und der Lebenslauf (Kenntnisse, Sprachen, PDF). Die Seite rechnet nichts: Regeln in {@link KarriereRegeln},
 * Speichern und PDF im {@link KarriereService}, Texte in {@link KarriereText}.
 */
class KarriereAnsicht extends ScrollPane implements Verlassbar {

    private final KarriereService service;
    private final Long profilId;
    private final Label statistik = new Label();
    private final HBox spalten = new HBox(16);
    private final TextField firma = new TextField();
    private final TextField stelle = new TextField();
    private final ComboBox<BewerbungStatus> status = new ComboBox<>();
    private final DatePicker beworbenAm = new DatePicker();
    private final DatePicker frist = new DatePicker();
    private final DatePicker gespraech = new DatePicker();
    private final TextField gespraechZeit = new TextField();
    private final TextField link = new TextField();
    private final TextField notiz = new TextField();
    private final TextArea kenntnisse = new TextArea();
    private final TextArea sprachen = new TextArea();
    private final Label formTitel = Formularbausteine.ueberschrift(KarriereText.NEU);
    private final HBox formKnoepfe;
    private final Formularbausteine.GrundKnopf speichernKnopf;
    private final Button exportKnopf = new Button(KarriereText.EXPORT);
    private final Formularbausteine.GrundKnopf exportMitGrund = new Formularbausteine.GrundKnopf(exportKnopf);
    /** Austauschbar für Tests (kein echtes Explorer-Fenster). */
    OrdnerOeffnen.Weg ordnerWeg = OrdnerOeffnen::imDateimanager;
    Executor executor = HintergrundArbeit.THREAD;
    private Long bearbeiteId;
    private String ausgang = "";
    private String abschnitteAusgang = "";
    private boolean bereit;

    /** @param profilId das gewählte Profil (die Seite zeigt nur dessen Bewerbungen) */
    KarriereAnsicht(KarriereService service, Long profilId) {
        this.service = service;
        this.profilId = profilId;

        status.getItems().setAll(BewerbungStatus.values());
        status.setConverter(new StringConverter<>() {
            @Override
            public String toString(BewerbungStatus s) {
                return s == null ? "" : KarriereText.status(s);
            }

            @Override
            public BewerbungStatus fromString(String s) {
                return null;
            }
        });
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            KalenderFormular.datumFeldEinrichten(d);
        }
        Formularbausteine.optional(beworbenAm, KarriereText.BEWORBEN_TIPP);
        Formularbausteine.optional(frist, KarriereText.FRIST_TIPP);
        Formularbausteine.optional(gespraech, KarriereText.GESPRAECH_TIPP);
        Formularbausteine.optional(stelle);
        Formularbausteine.optional(link, KarriereText.LINK_TIPP);
        Formularbausteine.optional(notiz);
        Formularbausteine.uhrzeitFeldEinrichten(gespraechZeit, true);
        statistik.setTooltip(TooltipFabrik.geteilt(KarriereText.STATISTIK_TIPP));
        kenntnisse.setPrefRowCount(2);
        sprachen.setPrefRowCount(2);
        kenntnisse.setWrapText(true);
        sprachen.setWrapText(true);
        kenntnisse.setTooltip(TooltipFabrik.geteilt(KarriereText.KENNTNISSE_TIPP));
        sprachen.setTooltip(TooltipFabrik.geteilt(KarriereText.SPRACHEN_TIPP));

        formKnoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::formLeeren, null, null);
        speichernKnopf = Formularbausteine.speichernKnopf(formKnoepfe);
        exportKnopf.setOnAction(event -> exportieren());
        exportMitGrund.setHinweis(KarriereText.EXPORT_TIPP);

        GridPane raster = Formularbausteine.formularRaster();
        raster.addRow(0, Formularbausteine.beschriftung(KarriereText.FIRMA), firma);
        raster.addRow(1, Formularbausteine.beschriftung(KarriereText.STELLE), stelle);
        raster.addRow(2, Formularbausteine.beschriftung(KarriereText.STATUS), status);
        raster.addRow(3, Formularbausteine.beschriftung(KarriereText.BEWORBEN_AM), beworbenAm);
        raster.addRow(4, Formularbausteine.beschriftung(KarriereText.FRIST), frist);
        raster.addRow(5, Formularbausteine.beschriftung(KarriereText.GESPRAECH), new HBox(8, gespraech, gespraechZeit));
        raster.addRow(6, Formularbausteine.beschriftung(KarriereText.LINK), link);
        raster.addRow(7, Formularbausteine.beschriftung(KarriereText.NOTIZ), notiz);
        VBox formular = new VBox(12, formTitel, raster, formKnoepfe);

        GridPane lebenslauf = Formularbausteine.formularRaster();
        lebenslauf.addRow(0, Formularbausteine.beschriftung(KarriereText.KENNTNISSE), kenntnisse);
        lebenslauf.addRow(1, Formularbausteine.beschriftung(KarriereText.SPRACHEN), sprachen);
        Label inhalt = new Label(KarriereText.INHALT_TEXT);
        inhalt.setWrapText(true);
        inhalt.getStyleClass().add("leer-hinweis");
        VBox lebenslaufBox = new VBox(12, Formularbausteine.ueberschrift(KarriereText.LEBENSLAUF), lebenslauf, inhalt, exportMitGrund);

        statistik.getStyleClass().add("ueberschrift");
        HBox unten = new HBox(32, formular, lebenslaufBox);
        VBox seite = new VBox(16, Formularbausteine.ueberschrift(KarriereText.TITEL), statistik, spalten, unten);
        seite.setPadding(new Insets(16));
        setContent(seite);
        setFitToWidth(true);

        for (var feld : List.of(firma, stelle, link, notiz, gespraechZeit)) {
            feld.textProperty().addListener((o, a, b) -> abgleichen());
        }
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            d.valueProperty().addListener((o, a, b) -> abgleichen());
            d.getEditor().textProperty().addListener((o, a, b) -> abgleichen());
        }
        status.valueProperty().addListener((o, a, b) -> abgleichen());
        bereit = true;
        formLeeren();
        aktualisieren();
    }

    // ---------- Tracker

    /** Statistik und Spalten neu aus der Datenbank. */
    final void aktualisieren() {
        statistik.setText(KarriereText.statistik(service.stand(profilId)));
        List<BewerbungZeile> alle = service.bewerbungen(profilId);
        spalten.getChildren().clear();
        spalte(KarriereText.status(BewerbungStatus.MERKLISTE), alle, BewerbungStatus.MERKLISTE);
        spalte(KarriereText.status(BewerbungStatus.BEWORBEN), alle, BewerbungStatus.BEWORBEN);
        spalte(KarriereText.status(BewerbungStatus.GESPRAECH), alle, BewerbungStatus.GESPRAECH);
        spalte(KarriereText.ERGEBNIS, alle, BewerbungStatus.ZUSAGE, BewerbungStatus.ABSAGE);
    }

    private void spalte(String titel, List<BewerbungZeile> alle, BewerbungStatus... stati) {
        VBox spalte = new VBox(8, Formularbausteine.abschnittskopf(titel));
        spalte.setMinWidth(0);
        HBox.setHgrow(spalte, Priority.ALWAYS);
        spalte.setPrefWidth(10); // alle vier Spalten gleich breit
        List<BewerbungStatus> liste = List.of(stati);
        List<BewerbungZeile> treffer = alle.stream().filter(b -> liste.contains(b.status())).toList();
        if (treffer.isEmpty()) {
            spalte.getChildren().add(new Label(alle.isEmpty() ? KarriereText.LEER : KarriereText.SPALTE_LEER));
        }
        treffer.forEach(b -> spalte.getChildren().add(karte(b)));
        spalten.getChildren().add(spalte);
    }

    private Node karte(BewerbungZeile b) {
        Label name = new Label(b.firma());
        name.setMinWidth(0);
        HBox.setHgrow(name, Priority.ALWAYS);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox kopf = new HBox(4, name);
        kopf.setAlignment(Pos.CENTER_LEFT);
        if (KarriereRegeln.naechster(b.status()) != null) {
            Button weiter = Formularbausteine.symbolKnopf("›", KarriereText.WEITER_TIPP, Formularbausteine.SYMBOL_GRAU);
            weiter.setOnAction(e -> {
                if (verlassenErlaubt()) {
                    service.statusSetzen(b.id(), KarriereRegeln.naechster(b.status()));
                    formLeeren();
                    aktualisieren();
                }
            });
            kopf.getChildren().add(weiter);
        }
        Button bearbeiten = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, KarriereText.BEARBEITEN_TIPP, Formularbausteine.SYMBOL_GRAU);
        bearbeiten.setOnAction(e -> {
            if (verlassenErlaubt()) {
                formZeigen(b);
            }
        });
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, KarriereText.LOESCHEN_TIPP, Formularbausteine.SYMBOL_ROT);
        weg.setOnAction(e -> loeschen(b));
        kopf.getChildren().addAll(bearbeiten, weg);

        VBox karte = new VBox(4, kopf);
        karte.getStyleClass().add("karte");
        karte.setPadding(new Insets(8, 12, 8, 12));
        if (b.status() == BewerbungStatus.ABSAGE || b.status() == BewerbungStatus.ZUSAGE) {
            karte.getChildren().add(new Label(KarriereText.status(b.status())));
        }
        if (b.stelle() != null) {
            karte.getChildren().add(new Label(b.stelle()));
        }
        if (b.frist() != null && b.status() == BewerbungStatus.MERKLISTE) {
            karte.getChildren().add(new Label(KarriereText.FRIST + ": " + Datumsformat.datum(b.frist())));
        }
        if (b.gespraechDatum() != null) {
            karte.getChildren().add(new Label(KarriereText.GESPRAECH + ": " + Datumsformat.datum(b.gespraechDatum())
                    + (b.gespraechZeit() == null ? "" : " " + Datumsformat.uhrzeit(b.gespraechZeit()))));
        }
        return karte;
    }

    private void loeschen(BewerbungZeile b) {
        if (!verlassenErlaubt() || !Formularbausteine.loeschen(KarriereText.loeschenFrage(b.firma()))) {
            return;
        }
        service.loeschen(b.id());
        formLeeren();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.GELOESCHT);
    }

    // ---------- Formular

    /** Leeres Formular für eine neue Bewerbung (auch „Abbrechen“). */
    private void formLeeren() {
        formZeigen(null);
    }

    private void formZeigen(BewerbungZeile b) {
        boolean war = bereit;
        bereit = false; // beim Befüllen keine Prüfung je Feld
        bearbeiteId = b == null ? null : b.id();
        formTitel.setText(b == null ? KarriereText.NEU : KarriereText.BEARBEITEN);
        speichernKnopf.bestehend(b != null);
        firma.setText(b == null ? "" : b.firma());
        stelle.setText(b == null || b.stelle() == null ? "" : b.stelle());
        status.setValue(b == null ? BewerbungStatus.MERKLISTE : b.status());
        datumSetzen(beworbenAm, b == null ? null : b.beworbenAm());
        datumSetzen(frist, b == null ? null : b.frist());
        datumSetzen(gespraech, b == null ? null : b.gespraechDatum());
        gespraechZeit.setText(b == null || b.gespraechZeit() == null ? "" : Datumsformat.uhrzeit(b.gespraechZeit()));
        link.setText(b == null || b.link() == null ? "" : b.link());
        notiz.setText(b == null || b.notiz() == null ? "" : b.notiz());
        kenntnisse.setText(service.kenntnisse(profilId));
        sprachen.setText(service.sprachen(profilId));
        ausgang = formStand();
        abschnitteAusgang = abschnitteStand();
        bereit = war;
        abgleichen();
    }

    private static void datumSetzen(DatePicker feld, LocalDate datum) {
        feld.setValue(datum);
        feld.getEditor().setText(datum == null ? "" : Datumsformat.datum(datum));
    }

    /** Das Datum im Feld; null bei leer oder ungültig (ungültig meldet {@link #fehler()}). */
    private static LocalDate datum(DatePicker feld) {
        try {
            return Datumsformat.datumLesen(feld.getEditor().getText());
        } catch (IllegalArgumentException ungueltig) {
            return null;
        }
    }

    private String formStand() {
        return String.join("|", firma.getText(), stelle.getText(), String.valueOf(status.getValue()),
                beworbenAm.getEditor().getText(), frist.getEditor().getText(), gespraech.getEditor().getText(),
                gespraechZeit.getText(), link.getText(), notiz.getText());
    }

    private String abschnitteStand() {
        return kenntnisse.getText() + "|" + sprachen.getText();
    }

    /** Die Fehler, die das Speichern verhindern (Firma fehlt, Datum ungültig, Uhrzeit ohne Datum oder ungültig). */
    private List<Sprechblase.Ziel> fehler() {
        List<Sprechblase.Ziel> liste = new ArrayList<>();
        if (firma.getText() == null || firma.getText().isBlank()) {
            liste.add(new Sprechblase.Ziel(firma, KarriereText.FIRMA_FEHLT));
        }
        for (DatePicker d : List.of(beworbenAm, frist, gespraech)) {
            Sprechblase.Ziel ziel = FehlerKonzept.datumZiel(d);
            if (ziel != null) {
                liste.add(ziel);
            }
        }
        if (liste.stream().noneMatch(z -> z.feld() == gespraech)) {
            try {
                if (Datumsformat.uhrzeitOptional(gespraechZeit.getText()) != null && datum(gespraech) == null) {
                    liste.add(new Sprechblase.Ziel(gespraechZeit, KarriereText.UHRZEIT_OHNE_DATUM));
                }
            } catch (IllegalArgumentException ungueltig) {
                liste.add(new Sprechblase.Ziel(gespraechZeit, ungueltig.getMessage()));
            }
        }
        return liste;
    }

    private void abgleichen() {
        if (!bereit) {
            return;
        }
        List<Sprechblase.Ziel> fehler = fehler();
        FehlerKonzept.anwenden(List.of(firma, beworbenAm, frist, gespraech, gespraechZeit), fehler, speichernKnopf);
        speichernKnopf.setHinweis(fehler.isEmpty() ? null : fehler.get(0).text());
    }

    boolean hatAenderungen() {
        return !formStand().equals(ausgang) || !abschnitteStand().equals(abschnitteAusgang);
    }

    /** Speichert die Bewerbung und die Abschnitte; false = Fehler (Blase zeigt den Grund). */
    boolean speichern() {
        if (FehlerKonzept.zeigen(fehler(), speichernKnopf)) {
            return false;
        }
        try {
            LocalTime zeit = Datumsformat.uhrzeitOptional(gespraechZeit.getText());
            service.speichern(profilId, new BewerbungZeile(bearbeiteId, firma.getText(), stelle.getText(), status.getValue(), null,
                    datum(beworbenAm), datum(frist), datum(gespraech), zeit, link.getText(), notiz.getText()));
            service.abschnitteSetzen(profilId, kenntnisse.getText(), sprachen.getText());
        } catch (IllegalArgumentException zuLang) {
            FehlerKonzept.amKnopf(zuLang.getMessage(), speichernKnopf);
            return false;
        }
        formLeeren();
        aktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, KarriereText.GESPEICHERT);
        return true;
    }

    // ---------- Lebenslauf

    /** Dateidialog, dann Kenntnisse und Sprachen speichern und das PDF im Hintergrund schreiben. */
    private void exportieren() {
        try {
            service.abschnitteSetzen(profilId, kenntnisse.getText(), sprachen.getText());
        } catch (IllegalArgumentException zuLang) {
            FehlerKonzept.amKnopf(zuLang.getMessage(), exportMitGrund);
            return;
        }
        abschnitteAusgang = abschnitteStand();
        FileChooser wahl = new FileChooser();
        wahl.setTitle(KarriereText.DATEIDIALOG);
        wahl.setInitialFileName(KarriereText.DATEINAME);
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(KarriereText.PDF_DATEITYP, "*.pdf"));
        File datei = wahl.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (datei != null) {
            pdfSchreiben(datei.toPath().getFileName().toString().toLowerCase().endsWith(".pdf")
                    ? datei.toPath() : datei.toPath().resolveSibling(datei.getName() + ".pdf"));
        }
    }

    /** Erzeugt das PDF im Hintergrund und schreibt es nach {@code ziel}; Meldung am Ende. */
    void pdfSchreiben(Path ziel) {
        exportKnopf.setDisable(true);
        HintergrundArbeit.starten(executor, () -> {
            Files.write(ziel, service.lebenslaufPdf(profilId));
            return ziel;
        }, fertig -> {
            exportKnopf.setDisable(false);
            Statusband.zeigenMitAktion(MeldungBox.Typ.ERFOLG, KarriereText.gespeichert(fertig.getFileName().toString()),
                    KarriereText.ORDNER_OEFFNEN, KarriereText.ORDNER_OEFFNEN_TIPP, () -> ordnerOeffnen(fertig),
                    Statusband.DAUER_PDF_GESPEICHERT_MS);
        }, fehler -> {
            exportKnopf.setDisable(false);
            FehlerKonzept.amKnopf(KarriereText.NICHT_GESPEICHERT, exportMitGrund);
        });
    }

    private void ordnerOeffnen(Path pfad) {
        Path ordner = OrdnerOeffnen.ordnerVon(pfad);
        HintergrundArbeit.starten(executor, () -> {
            ordnerWeg.oeffnen(ordner);
            return ordner;
        }, geoeffnet -> { }, fehler -> FehlerKonzept.amKnopf(KarriereText.ordnerNichtGeoeffnet(ordner.toString()), exportMitGrund));
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::formLeeren).weiter();
    }
}
