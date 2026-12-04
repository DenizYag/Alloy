package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.ArbeitsstundenText;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.NotenPdf;
import de.studienplaner.service.NotenPdfText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Notenrechnung;
import de.studienplaner.service.PrognoseDaten;
import de.studienplaner.service.PrognoseDaten.OffenesModul;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.PrognoseService.WertungsGruppe;
import de.studienplaner.service.PrognoseText;
import javafx.application.Platform;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import javafx.stage.FileChooser;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static de.studienplaner.ui.Formularbausteine.spalte;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;
import static de.studienplaner.ui.Formularbausteine.zahlenSpalte;

/**
 * Die Seite Prognose: oben die Notenkarte, darunter drei Reiter. "Zielnote" (was brauche ich noch?), "Was wäre wenn" (Noten
 * ausprobieren, nichts wird gespeichert) und "Wertungen" (hier wird sofort gespeichert). Proberechnung und Speichern stehen in
 * getrennten Reitern und mischen sich nie. Hier wird nichts berechnet: Zahlen und Sätze kommen aus {@link PrognoseService},
 * {@link Notenrechnung} und {@link PrognoseText}; Farben und Größen stehen in studienplaner.css. Der gewählte Reiter bleibt bis
 * zum Schließen der App erhalten.
 */
final class PrognoseAnsicht extends VBox {

    /** Eintrag der Zielnote: der Platzhalter ({@code stufe} null) ist grau und nicht wählbar. */
    record ZielEintrag(BigDecimal stufe, String text) {
        boolean waehlbar() {
            return stufe != null;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /** Eintrag der Annahme-Note: "–" (keine Annahme, {@code note} null) oder eine der zehn Stufen. */
    record NotenWahl(BigDecimal note, String text) {
        @Override
        public String toString() {
            return text;
        }
    }

    /** Eine Zeile im Reiter "Wertungen": ein Bereich (Gruppenkopf) oder eines seiner Module. */
    record WertungsZeile(boolean bereich, Long id, String name, Integer cp, Wertung wertung, Wertung vomBereich) {
    }

    private static final double RECHNEN_BREITE = 440;

    static final ZielEintrag PLATZHALTER = new ZielEintrag(null, PrognoseText.ZIEL_PLATZHALTER);

    // Der gewählte Reiter bleibt bis zum Schließen der App (auch beim Verlassen der Seite).
    private static int gemerkterReiter;
    // Der gewählte Filter in "Was wäre wenn" bleibt ebenfalls bis zum Schließen der App.
    private static PrognoseService.Filter gemerkterFilter = PrognoseService.Filter.OFFEN;

    private final PrognoseService service;
    private final ModulService modulService;
    private final ModulbereichService modulbereichService;
    private final Long studiengangId;
    private PrognoseDaten daten;
    // Nur im Speicher: Modul-Id -> angenommene Note.
    private final Map<Long, BigDecimal> annahmen = new HashMap<>();
    private final List<NotenWahl> notenWahl;

    private final VBox karte = new VBox(2);
    private final VBox inhalt = new VBox();

    private final ComboBox<ZielEintrag> zielAuswahl = new ComboBox<>();
    private final Label zielAntwort = new Label();
    private final Label zielBeispiel = new Label();

    private final TableView<OffenesModul> wennTabelle = new TableView<>();
    private final ComboBox<FilterEintrag> filterAuswahl = new ComboBox<>();
    private boolean aktualisiert; // true, solange der Code den Filter selbst einstellt (kein Umschalten durch den Nutzer)
    private final VBox wennKarte = new VBox(2);
    private final Formularbausteine.GrundKnopf pdfKnopf = new Formularbausteine.GrundKnopf(new Button(NotenPdfText.KNOPF));
    private final Formularbausteine.GrundKnopf zuruecksetzen = new Formularbausteine.GrundKnopf(new Button(FensterText.ZURUECKSETZEN));

    private final TableView<WertungsZeile> wertungenTabelle = new TableView<>();

    private final ToggleButton[] reiterKnoepfe = {new ToggleButton(AnsichtText.ZIELNOTE), new ToggleButton(AnsichtText.WAS_WAERE_WENN),
            new ToggleButton(AnsichtText.WERTUNGEN)};
    private final VBox[] reiter = new VBox[3];

    PrognoseAnsicht(PrognoseService service, ModulService modulService, ModulbereichService modulbereichService,
                    Long studiengangId) {
        super(10);
        this.service = service;
        this.modulService = modulService;
        this.modulbereichService = modulbereichService;
        this.studiengangId = studiengangId;
        this.daten = service.datenVon(studiengangId);
        List<NotenWahl> liste = new ArrayList<>();
        liste.add(new NotenWahl(null, "–"));
        Notenrechnung.stufen().forEach(s -> liste.add(new NotenWahl(s, PrognoseText.stufe(s))));
        this.notenWahl = List.copyOf(liste);

        Label untertitel = new Label(AnsichtText.HIER_SIEHST_DU_WO_DU);
        untertitel.getStyleClass().add("prognose-untertitel");
        karte.getStyleClass().addAll("konto-karte", "karte-null");

        reiter[0] = zielReiter();
        reiter[1] = wennReiter();
        reiter[2] = wertungenReiter();
        ToggleGroup gruppe = new ToggleGroup();
        HBox leiste = new HBox(6);
        for (ToggleButton knopf : reiterKnoepfe) {
            knopf.getStyleClass().add("reiter-knopf"); // Pille wie die Schnellnavigation (CSS)
            knopf.setToggleGroup(gruppe);
            leiste.getChildren().add(knopf);
        }
        // Ein Reiter bleibt immer gewählt: Ein Klick auf den aktiven Knopf macht nichts.
        gruppe.selectedToggleProperty().addListener((o, alt, neu) -> {
            if (neu == null) {
                alt.setSelected(true);
                return;
            }
            reiterZeigen(java.util.Arrays.asList(reiterKnoepfe).indexOf(neu));
        });
        VBox.setVgrow(inhalt, Priority.ALWAYS);

        setPadding(new Insets(15));
        pdfKnopf.knopf().setOnAction(e -> pdfSpeichern());
        Region kopfAbstand = new Region();
        HBox.setHgrow(kopfAbstand, Priority.ALWAYS);
        HBox kopfZeile = new HBox(10, new VBox(2, ueberschrift(Sprache.t("Prognose", "Forecast")), untertitel), kopfAbstand, pdfKnopf);
        kopfZeile.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(kopfZeile, karte, leiste, inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, wennTabelle);
        aktualisieren();
        zielStartwertSetzen();
        reiterKnoepfe[gemerkterReiter].setSelected(true);
        reiterZeigen(gemerkterReiter);
    }

    /** Wählt einen Reiter (0 Zielnote, 1 Was wäre wenn, 2 Wertungen); für den Smoke-Test. */
    void reiterWaehlen(int index) {
        reiterKnoepfe[index].setSelected(true);
    }

    private void reiterZeigen(int index) {
        gemerkterReiter = index;
        inhalt.getChildren().setAll(reiter[index]);
        VBox.setVgrow(reiter[index], Priority.ALWAYS);
    }

    /** Liest alles neu (nach einer Änderung der Wertungen) und baut Karte und Reiter neu auf; Annahmen und Zielnote bleiben. */
    private void aktualisieren() {
        daten = service.datenVon(studiengangId);
        pdfKnopf.setGrund(daten.moduleMitNote() > 0 ? null : NotenPdfText.KNOPF_GRUND);
        if (daten.moduleMitNote() > 0) {
            pdfKnopf.setHinweis(NotenPdfText.KNOPF_TIPP);
        }
        karteBauen();
        zielAnzeigen();
        filterAktualisieren();
        wennErgebnis();
        wertungenTabelle.getItems().setAll(wertungsZeilen());
    }

    /** Dateidialog, dann das PDF im Hintergrund erzeugen; Meldung am Ende. Rechnen tut der Service, hier wird nur weitergereicht. */
    private void pdfSpeichern() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle(NotenPdfText.DATEIDIALOG_TITEL);
        wahl.setInitialFileName(NotenPdfText.DATEINAME);
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(ArbeitsstundenText.PDF_DATEITYP, "*.pdf"));
        File datei = wahl.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (datei == null) {
            return;
        }
        Path ziel = datei.toPath();
        if (!ziel.getFileName().toString().toLowerCase().endsWith(".pdf")) {
            ziel = ziel.resolveSibling(ziel.getFileName() + ".pdf");
        }
        Path zielDatei = ziel;
        NotenPdf.Kopf kopf = new NotenPdf.Kopf(service.profilName(studiengangId), LocalDate.now(),
                service.aktuelleGesamtnote(daten).orElse(null), daten.lpMitNote());
        List<ModulZeile> module = modulService.alleModule(studiengangId);
        pdfKnopf.knopf().setDisable(true);
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> {
            NotenPdf.schreiben(zielDatei, NotenPdf.erzeugen(kopf, module));
            return zielDatei;
        }, fertig -> {
            pdfKnopf.knopf().setDisable(false);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, NotenPdfText.gespeichert(fertig.getFileName().toString()));
        }, fehler -> {
            pdfKnopf.knopf().setDisable(false);
            FehlerKonzept.amKnopf(NotenPdfText.NICHT_GESPEICHERT, pdfKnopf);
        });
    }

    // ---------- Notenkarte ----------

    private void karteBauen() {
        Label beschriftung = new Label(AnsichtText.DEINE_GESAMTNOTE_BISHER);
        beschriftung.getStyleClass().add("karte-beschriftung");
        karte.getChildren().setAll(beschriftung);
        Optional<BigDecimal> durchschnitt = service.aktuelleGesamtnote(daten);
        if (durchschnitt.isEmpty()) {
            Label leer = new Label(PrognoseText.KEINE_NOTE);
            leer.getStyleClass().add("karte-satz");
            leer.setWrapText(true);
            karte.getChildren().add(leer);
        } else {
            Label zahl = new Label(PrognoseText.note(durchschnitt.get()));
            zahl.getStyleClass().add("karte-zahl");
            Label wort = new Label(PrognoseText.praedikat(durchschnitt.get()));
            wort.getStyleClass().add("karte-wort");
            HBox zahlZeile = new HBox(10, zahl, wort);
            zahlZeile.setAlignment(Pos.BASELINE_LEFT);
            Label klein = new Label(PrognoseText.kartenzeile(durchschnitt.get(), daten.moduleMitNote(), daten.lpMitNote()));
            klein.getStyleClass().add("karte-beschriftung");
            klein.setWrapText(true);
            karte.getChildren().addAll(zahlZeile, klein);
        }
        // Fußzeile: links (grau, kurz) was noch nicht angelegt ist, rechts der Textlink mit der Rechnung.
        HBox fuss = new HBox(10);
        fuss.setAlignment(Pos.BOTTOM_LEFT);
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        if (daten.fehlendeCp() > 0) {
            Label fehlend = new Label(PrognoseText.fehlendeCp(daten.fehlendeCp()));
            fehlend.getStyleClass().add("karte-beschriftung");
            fehlend.setWrapText(true);
            fuss.getChildren().add(fehlend);
        }
        fuss.getChildren().add(abstand);
        if (durchschnitt.isPresent()) {
            Hyperlink link = HilfeLink.erstellen(PrognoseText.RECHNEN_LINK, RECHNEN_BREITE, this::rechnenInhalt);
            fuss.getChildren().add(link);
        }
        if (fuss.getChildren().size() > 1) {
            karte.getChildren().add(fuss);
        }
    }

    /** Das kleine Fenster "So wird gerechnet": vier Sätze und eine graue Zeile mit deinen Zahlen; schließt bei Klick daneben und Esc. */
    private List<Node> rechnenInhalt() {
        List<Node> inhalt = new ArrayList<>();
        for (String satz : PrognoseText.rechnenZeilen()) {
            inhalt.add(HilfeLink.satz(satz, "rechnen-zeile"));
        }
        // Notenstufen-Tabelle: zwei Spalten (links 1,0 bis 2,3, rechts 2,7 bis 4,0 und "darüber"), Werte aus der Rechnung.
        List<PrognoseText.StufenZeile> stufen = PrognoseText.stufenTabelle();
        int haelfte = (stufen.size() + 1) / 2;
        GridPane tabelle = new GridPane();
        tabelle.setHgap(8);
        tabelle.setVgap(2);
        for (int i = 0; i < stufen.size(); i++) {
            Label bis = new Label(stufen.get(i).bis() + " →");
            bis.getStyleClass().add("rechnen-profil-text");
            Label note = new Label(stufen.get(i).note());
            note.getStyleClass().add("rechnen-stufe-note");
            GridPane.setHalignment(note, HPos.RIGHT);
            int spalte = i < haelfte ? 0 : 3;
            tabelle.add(bis, spalte, i % haelfte);
            tabelle.add(note, spalte + 1, i % haelfte);
        }
        ColumnConstraints luecke = new ColumnConstraints(24);
        tabelle.getColumnConstraints().setAll(new ColumnConstraints(), new ColumnConstraints(), luecke,
                new ColumnConstraints(), new ColumnConstraints());
        inhalt.add(tabelle);
        // Eigener Block: abgesetzt durch eine Linie, Überschrift "Deine Wertungen", Zahlen farbig und rechtsbündig.
        Region linie = new Region();
        linie.getStyleClass().add("abschnittskopf-linie");
        linie.setMinHeight(1);
        linie.setPrefHeight(1);
        linie.setMaxHeight(1);
        Label ueberschrift = new Label(PrognoseText.PROFIL_UEBERSCHRIFT.toUpperCase());
        ueberschrift.getStyleClass().add("abschnittskopf-text");
        Label untertitel = new Label(PrognoseText.PROFIL_UNTERTITEL);
        untertitel.getStyleClass().add("rechnen-zahlen");
        GridPane raster = new GridPane();
        raster.setHgap(16);
        raster.setVgap(2);
        ColumnConstraints links = new ColumnConstraints();
        links.setHgrow(Priority.ALWAYS);
        ColumnConstraints rechts = new ColumnConstraints();
        rechts.setHalignment(HPos.RIGHT);
        raster.getColumnConstraints().setAll(links, rechts);
        int reihe = 0;
        for (PrognoseText.ProfilZeile zeile : PrognoseText.rechnenProfil(daten)) {
            Label beschriftung = new Label(zeile.beschriftung());
            Label wert = new Label(zeile.wert());
            beschriftung.getStyleClass().add("rechnen-profil-text");
            wert.getStyleClass().add("rechnen-profil-wert");
            if (zeile.leer()) { // 0 CP bleibt sichtbar, aber gedimmt
                beschriftung.getStyleClass().add("rechnen-gedimmt");
                wert.getStyleClass().add("rechnen-gedimmt");
            }
            raster.addRow(reihe++, beschriftung, wert);
        }
        inhalt.addAll(List.of(linie, new VBox(0, ueberschrift, untertitel), raster));
        String hinweise = PrognoseText.rechnenHinweise(daten);
        if (!hinweise.isEmpty()) {
            inhalt.add(HilfeLink.satz(hinweise, "rechnen-zahlen"));
        }
        return inhalt;
    }

    // ---------- Reiter Zielnote ----------

    private VBox zielReiter() {
        Label frage = new Label(PrognoseText.ZIEL_FRAGE);
        frage.getStyleClass().add("prognose-frage");
        zielAuswahl.setId("ziel-auswahl"); // nur zum Wiederfinden (Tests)
        zielAuswahl.getItems().add(PLATZHALTER);
        Notenrechnung.stufen().forEach(s -> zielAuswahl.getItems().add(new ZielEintrag(s, PrognoseText.stufe(s))));
        zielAuswahl.setValue(PLATZHALTER);
        zielAuswahl.setCellFactory(liste -> Formularbausteine.platzhalterZelle(ZielEintrag::text, eintrag -> !eintrag.waehlbar(), false));
        zielAuswahl.setButtonCell(Formularbausteine.platzhalterZelle(ZielEintrag::text, eintrag -> !eintrag.waehlbar(), true));
        zielAuswahl.valueProperty().addListener((o, alt, neu) -> {
            zielAnzeigen();
            if (!startwertLaeuft && neu != null && neu.waehlbar()) {
                service.zielnoteMerken(studiengangId, neu.stufe()); // Runde 14 (B8): für den Notenbedarf im Modul-Panel
            }
        });
        zielAntwort.getStyleClass().add("prognose-antwort");
        zielAntwort.setWrapText(true);
        zielAntwort.setMinHeight(Region.USE_PREF_SIZE);
        zielBeispiel.getStyleClass().addAll("prognose-detail", "prognose-grau");
        Label jeModul = new Label(PrognoseText.ZIEL_JE_MODUL); // Runde 15: wo der Notenbedarf je Modul steht
        jeModul.getStyleClass().addAll("prognose-detail", "prognose-grau");
        jeModul.setWrapText(true);
        jeModul.setMinHeight(Region.USE_PREF_SIZE);
        VBox inhaltBox = new VBox(10, frage, zielAuswahl, zielAntwort, zielBeispiel, jeModul);
        VBox.setVgrow(inhaltBox, Priority.ALWAYS);
        VBox box = new VBox(8, inhaltBox, InfoHinweis.tippZeile(PrognoseText.ZIEL_TIPP));
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    /** Runde 14 (B8): der Startwert wird nicht gemerkt, nur eine Wahl des Nutzers. */
    private boolean startwertLaeuft;

    /**
     * Startwert der Zielnote: die zuletzt hier gewählte (Runde 14, DATEN_ZIELNOTE), sonst die Wunschnote des Profils (nur wenn sie auf einer Stufe
     * liegt; sonst bleibt der Platzhalter). Eine Wahl hier ändert das Profil nicht.
     */
    private void zielStartwertSetzen() {
        startwertLaeuft = true;
        try {
            startwertWaehlen();
        } finally {
            startwertLaeuft = false;
        }
    }

    private void startwertWaehlen() {
        BigDecimal wunsch = service.zielnote(studiengangId, daten).orElse(null); // Runde 15: dieselbe Regel wie der Notenbedarf je Modul
        zielAuswahl.getItems().stream().filter(e -> e.waehlbar() && wunsch != null && e.stufe().compareTo(wunsch) == 0)
                .findFirst().ifPresent(zielAuswahl::setValue);
    }

    /** Ohne gewählte Zielnote steht unter dem Dropdown nichts (keine zweite Aufforderung). */
    private void zielAnzeigen() {
        ZielEintrag gewaehlt = zielAuswahl.getValue();
        zielAntwort.getStyleClass().removeAll(PrognoseText.KLASSE_GUT, PrognoseText.KLASSE_SCHLECHT, PrognoseText.KLASSE_NEUTRAL);
        if (gewaehlt == null || !gewaehlt.waehlbar()) {
            zielAntwort.setText("");
            zielBeispiel.setText("");
        } else {
            Notenrechnung.Ziel ziel = service.ziel(daten, gewaehlt.stufe());
            zielAntwort.setText(PrognoseText.antwort(ziel, gewaehlt.stufe()));
            zielAntwort.getStyleClass().add(PrognoseText.antwortKlasse(ziel));
            zielBeispiel.setText(PrognoseText.beispiel(ziel));
        }
        Formularbausteine.sichtbar(zielAntwort, !zielAntwort.getText().isEmpty());
        Formularbausteine.sichtbar(zielBeispiel, !zielBeispiel.getText().isEmpty());
    }

    // ---------- Reiter Was wäre wenn ----------

    private VBox wennReiter() {
        Label erklaerung = new Label(PrognoseText.WENN_AUFFORDERUNG);
        erklaerung.getStyleClass().add("prognose-untertitel");
        erklaerung.setWrapText(true);
        erklaerung.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(erklaerung, Priority.ALWAYS);
        zuruecksetzen.knopf().setOnAction(event -> {
            annahmen.clear();
            wennTabelle.refresh();
            wennErgebnis();
        });
        Label anzeigen = new Label(PrognoseText.ANZEIGEN);
        anzeigen.getStyleClass().add("prognose-untertitel");
        filterAuswahl.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(FilterEintrag eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                setText(leer || eintrag == null ? null : eintrag.text());
                setDisable(eintrag != null && !eintrag.waehlbar());
                setTooltip(eintrag != null && !eintrag.waehlbar() ? TooltipFabrik.geteilt(PrognoseText.FILTER_SEMESTER_TIPP) : null);
            }
        });
        filterAuswahl.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !aktualisiert) {
                gemerkterFilter = neu.filter();
                wennTabelleFuellen();
                wennErgebnis();
            }
        });
        HBox filterZeile = new HBox(8, anzeigen, filterAuswahl, new Region(), zuruecksetzen);
        HBox.setHgrow(filterZeile.getChildren().get(2), Priority.ALWAYS);
        filterZeile.setAlignment(Pos.CENTER_LEFT);
        wennKarte.getStyleClass().addAll("konto-karte", "karte-null");

        wennTabelle.getStyleClass().add("auswahl-tabelle");
        TableColumn<OffenesModul, ModulAnzeige> modul = ModulZelle.spalte(Sprache.t("Modul", "Module"), modulService.anzeigeNamen(studiengangId), OffenesModul::id, OffenesModul::name);
        TableColumn<OffenesModul, Integer> cp = zahlenSpalte(Leistungseinheit.name(), OffenesModul::cp);
        fest(cp, 60);
        TableColumn<OffenesModul, String> wertung = spalte(Sprache.t("Wertung", "Weighting"), PrognoseText::wertung);
        fest(wertung, 150);
        wennTabelle.getColumns().addAll(List.of(modul, cp, wertung, annahmeSpalte()));
        wennTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(wennTabelle);
        VBox.setVgrow(wennTabelle, Priority.ALWAYS);

        VBox box = new VBox(8, erklaerung, wennKarte, filterZeile, wennTabelle, InfoHinweis.tippZeile(PrognoseText.WENN_TIPP));
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    // ---------- Filter "Anzeigen:" ----------

    /** Ein Eintrag des Filters; "Aktuelles Semester" ist ausgegraut, wenn der Planer dort keine offenen Module hat. */
    record FilterEintrag(PrognoseService.Filter filter, String text, boolean waehlbar) {
        @Override
        public String toString() {
            return text;
        }
    }

    /** Baut die Einträge neu (Semestername und Verfügbarkeit kommen aus dem Planer) und stellt die gemerkte Wahl ein. */
    private void filterAktualisieren() {
        aktualisiert = true;
        boolean semesterMoeglich = PrognoseService.semesterFilterMoeglich(daten);
        FilterEintrag offen = new FilterEintrag(PrognoseService.Filter.OFFEN, PrognoseText.FILTER_OFFEN, true);
        FilterEintrag semester = new FilterEintrag(PrognoseService.Filter.SEMESTER,
                PrognoseText.filterSemester(daten.semesterName()), semesterMoeglich);
        filterAuswahl.getItems().setAll(offen, semester);
        filterAuswahl.setValue(PrognoseService.wirksam(daten, gemerkterFilter) == PrognoseService.Filter.SEMESTER ? semester : offen);
        aktualisiert = false;
        wennTabelleFuellen();
    }

    /** Der Filter, der gilt (mit Rückfall auf "Offene Module"). */
    private PrognoseService.Filter filter() {
        return PrognoseService.wirksam(daten, gemerkterFilter);
    }

    private void wennTabelleFuellen() {
        wennTabelle.getItems().setAll(PrognoseService.sichtbar(daten, filter()));
        wennTabelle.setPlaceholder(new Label(filter() == PrognoseService.Filter.SEMESTER
                ? PrognoseText.KEINE_OFFENEN_SEMESTER : PrognoseText.KEINE_OFFENEN));
    }

    private static void fest(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private TableColumn<OffenesModul, OffenesModul> annahmeSpalte() {
        TableColumn<OffenesModul, OffenesModul> spalte = spalte(PrognoseText.ANNAHME_SPALTE, m -> m);
        spalte.setSortable(false);
        fest(spalte, 230);
        spalte.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<NotenWahl> box = new ComboBox<>();

            {
                box.getItems().setAll(notenWahl);
            }

            @Override
            protected void updateItem(OffenesModul modul, boolean leer) {
                super.updateItem(modul, leer);
                box.setOnAction(null);
                if (leer || modul == null) {
                    setGraphic(null);
                    return;
                }
                BigDecimal aktuell = annahmen.get(modul.id());
                box.setValue(notenWahl.stream()
                        .filter(w -> aktuell == null ? w.note() == null : w.note() != null && w.note().compareTo(aktuell) == 0)
                        .findFirst().orElse(notenWahl.get(0)));
                box.setOnAction(event -> {
                    NotenWahl gewaehlt = box.getValue();
                    if (gewaehlt == null || gewaehlt.note() == null) {
                        annahmen.remove(modul.id());
                    } else {
                        annahmen.put(modul.id(), gewaehlt.note());
                    }
                    wennErgebnis();
                });
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        return spalte;
    }

    /** Die Ergebniskarte gibt es erst, wenn mindestens eine Annahme gesetzt ist; "Zurücksetzen" lässt sie wieder verschwinden. */
    private void wennErgebnis() {
        zuruecksetzen.setGrund(annahmen.isEmpty() ? Sprache.t("Du hast noch keine Annahme eingegeben.", "You have not entered an assumption yet.") : null);
        PrognoseService.WasWaereWenn ergebnis = service.wasWaereWenn(daten, annahmen);
        boolean zeigen = ergebnis.annahmen() > 0 && ergebnis.neu().isPresent();
        Formularbausteine.sichtbar(wennKarte, zeigen);
        if (!zeigen) {
            wennKarte.getChildren().clear();
            return;
        }
        BigDecimal neu = ergebnis.neu().get();
        Optional<BigDecimal> alt = ergebnis.aktuell();
        String klasse = PrognoseText.wennKlasse(alt, neu);
        // Rangfolge: Aussage > Ergebnis > Ausgangswert > Detailzeile (Größen in der CSS-Datei, Klassen wenn-*).
        Label aussage = new Label(PrognoseText.wennAussage(alt, neu));
        aussage.getStyleClass().addAll("wenn-aussage", klasse);

        // Zwei Blöcke in einem Raster: Beschriftungen oben, die Notenzeile (Grundlinie) mit dem Pfeil in der Mitte.
        GridPane bloecke = new GridPane();
        bloecke.setHgap(16);
        bloecke.setVgap(4);
        RowConstraints kopfReihe = new RowConstraints();
        RowConstraints noteReihe = new RowConstraints();
        noteReihe.setValignment(VPos.BASELINE);
        bloecke.getRowConstraints().setAll(kopfReihe, noteReihe);
        bloecke.add(wennBeschriftung(PrognoseText.WENN_JETZT), 0, 0);
        bloecke.add(wennBeschriftung(PrognoseText.WENN_MIT_ANNAHMEN), 2, 0);
        bloecke.add(wennNote(PrognoseText.wennJetztNote(alt), PrognoseText.wennJetztWort(alt), "wenn-jetzt"), 0, 1);
        Label pfeil = new Label("→");
        pfeil.getStyleClass().add("wenn-pfeil");
        bloecke.add(pfeil, 1, 1);
        bloecke.add(wennNote(PrognoseText.wennNeuNote(neu), PrognoseText.wennNeuWort(neu), "wenn-neu", klasse), 2, 1);

        int imAnderen = PrognoseService.davonImAnderenFilter(daten, filter(), annahmen);
        Label detail = new Label(PrognoseText.wennDetail(alt, neu, ergebnis.annahmen(), imAnderen));
        detail.getStyleClass().add("wenn-detail");
        wennKarte.getChildren().setAll(aussage, bloecke, detail);
    }

    private static Label wennBeschriftung(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("wenn-beschriftung");
        return label;
    }

    /** Notenzeile eines Blocks: die Note groß, das Wort klein daneben, beide an der Grundlinie. */
    private static HBox wennNote(String note, String wort, String block, String... farbe) {
        Label zahl = new Label(note);
        zahl.getStyleClass().add(block + "-zahl");
        Label text = new Label(wort);
        text.getStyleClass().add(block + "-wort");
        for (String klasse : farbe) {
            zahl.getStyleClass().add(klasse);
            text.getStyleClass().add(klasse);
        }
        HBox zeile = new HBox(8, zahl, text);
        zeile.setAlignment(Pos.BASELINE_LEFT);
        return zeile;
    }

    // ---------- Reiter Wertungen (hier wird gespeichert) ----------

    private VBox wertungenReiter() {
        TableColumn<WertungsZeile, String> name = spalte(Sprache.t("Bereich / Modul", "Area / module"), WertungsZeile::name);
        TableColumn<WertungsZeile, Integer> cp = zahlenSpalte(Leistungseinheit.name(), WertungsZeile::cp);
        fest(cp, 60);
        TableColumn<WertungsZeile, WertungsZeile> wertung = spalte(Sprache.t("Wertung", "Weighting"), z -> z);
        wertung.setSortable(false);
        fest(wertung, 300);
        wertung.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(WertungsZeile zeile, boolean leer) {
                super.updateItem(zeile, leer);
                // "Ohne Bereich" hat keine eigene Wertung: nur der Name.
                if (leer || zeile == null || zeile.bereich() && zeile.id() == null) {
                    setGraphic(null);
                    return;
                }
                // Ein Bereich und ein Modul ohne Bereich haben immer eine Wertung; nur ein Modul in einem Bereich kann
                // "Wie der Bereich" wählen.
                boolean wieBereich = !zeile.bereich() && zeile.vomBereich() != null;
                ComboBox<Wertung> box = wieBereich
                        ? WertungAuswahl.erstellen(w -> PrognoseText.modulWertung(w, zeile.vomBereich()),
                        de.studienplaner.service.WertungsHilfe.WIE_BEREICH_TIPP, true)
                        : WertungAuswahl.erstellen(Wertung::getKurzname, null, false);
                box.setValue(zeile.wertung() == null && !wieBereich ? Wertung.NORMAL : zeile.wertung());
                box.setOnAction(event -> wertungGeaendert(zeile, box.getValue()));
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        wertungenTabelle.getStyleClass().addAll("wertungen-tabelle", "auswahl-tabelle");
        Formularbausteine.nutzerTextMitTooltip(name); // lange Namen werden gekürzt, der Tooltip zeigt sie ganz
        wertungenTabelle.getColumns().addAll(List.of(name, cp, wertung));
        wertungenTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        wertungenTabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_MODULE_ANGELEGT));
        wertungenTabelle.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(WertungsZeile zeile, boolean leer) {
                super.updateItem(zeile, leer);
                getStyleClass().removeAll("bereich-zeile", "modul-zeile");
                if (!leer && zeile != null) {
                    getStyleClass().add(zeile.bereich() ? "bereich-zeile" : "modul-zeile");
                }
            }
        });
        Formularbausteine.ausrichten(wertungenTabelle);
        VBox.setVgrow(wertungenTabelle, Priority.ALWAYS);
        VBox box = new VBox(8, wertungenTabelle, InfoHinweis.tippZeile(PrognoseText.WERTUNGEN_TIPP),
                WertungsHilfeLink.erstellen(false));
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    private List<WertungsZeile> wertungsZeilen() {
        List<WertungsZeile> zeilen = new ArrayList<>();
        for (WertungsGruppe gruppe : service.wertungenVon(studiengangId)) {
            zeilen.add(new WertungsZeile(true, gruppe.bereichId(), gruppe.name(), null, gruppe.wertung(), null));
            // vomBereich null = Modul ohne Bereich (kein "Wie der Bereich")
            gruppe.module().forEach(m -> zeilen.add(new WertungsZeile(false, m.id(), m.name(), m.cp(), m.eigene(),
                    gruppe.bereichId() == null ? null : gruppe.wirksamVomBereich())));
        }
        return zeilen;
    }

    /** Speichert sofort über die Services; danach rechnen Karte und Reiter neu. */
    private void wertungGeaendert(WertungsZeile zeile, Wertung neu) {
        if (Objects.equals(zeile.wertung(), neu)) {
            return;
        }
        try {
            if (zeile.bereich()) {
                if (zeile.id() == null) {
                    return; // "Ohne Bereich" hat keine eigene Wertung
                }
                modulbereichService.wertungSetzen(zeile.id(), neu);
            } else {
                modulService.wertungSetzen(zeile.id(), neu);
            }
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, PrognoseText.WERTUNG_GESPEICHERT);
        } catch (RuntimeException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
        }
        // Später: Das Dropdown, das gerade ausgelöst hat, darf nicht mitten im Ereignis ersetzt werden.
        Platform.runLater(this::aktualisieren);
    }
}
