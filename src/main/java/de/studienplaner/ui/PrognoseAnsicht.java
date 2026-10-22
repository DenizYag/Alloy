package de.studienplaner.ui;

import de.studienplaner.model.Wertung;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Notenrechnung;
import de.studienplaner.service.PrognoseDaten;
import de.studienplaner.service.PrognoseDaten.OffenesModul;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.PrognoseService.WertungsGruppe;
import de.studienplaner.service.PrognoseText;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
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
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.PopupWindow;

import java.math.BigDecimal;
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

    private static final double RECHNEN_BREITE = 360;

    static final ZielEintrag PLATZHALTER = new ZielEintrag(null, PrognoseText.ZIEL_PLATZHALTER);

    // Der gewählte Reiter bleibt bis zum Schließen der App (auch beim Verlassen der Seite).
    private static int gemerkterReiter;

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
    private final VBox wennKarte = new VBox(2);
    private final Formularbausteine.GrundKnopf zuruecksetzen = new Formularbausteine.GrundKnopf(new Button("Zurücksetzen"));

    private final TableView<WertungsZeile> wertungenTabelle = new TableView<>();

    private final ToggleButton[] reiterKnoepfe = {new ToggleButton("Zielnote"), new ToggleButton("Was wäre wenn"),
            new ToggleButton("Wertungen")};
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

        Label untertitel = new Label("Hier siehst du, wo du notenmäßig stehst und was du dafür noch brauchst.");
        untertitel.getStyleClass().add("prognose-untertitel");
        karte.getStyleClass().addAll("konto-karte", "karte-null");

        reiter[0] = zielReiter();
        reiter[1] = wennReiter();
        reiter[2] = wertungenReiter();
        ToggleGroup gruppe = new ToggleGroup();
        HBox leiste = new HBox(6);
        for (ToggleButton knopf : reiterKnoepfe) {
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
        getChildren().addAll(new VBox(2, ueberschrift("Prognose"), untertitel), karte, leiste, inhalt);
        Formularbausteine.auswahlBeiLeerklickLoeschen(this, wennTabelle);
        aktualisieren();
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
        karteBauen();
        zielAnzeigen();
        wennTabelle.getItems().setAll(daten.offen());
        wennErgebnis();
        wertungenTabelle.getItems().setAll(wertungsZeilen());
    }

    // ---------- Notenkarte ----------

    private void karteBauen() {
        Label beschriftung = new Label("Deine Gesamtnote bisher");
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
            Hyperlink link = new Hyperlink(PrognoseText.RECHNEN_LINK);
            link.getStyleClass().add("text-link");
            link.setOnAction(event -> rechnenZeigen(link));
            fuss.getChildren().add(link);
        }
        if (fuss.getChildren().size() > 1) {
            karte.getChildren().add(fuss);
        }
    }

    /** Das kleine Fenster "So wird gerechnet": vier Sätze und eine graue Zeile mit deinen Zahlen; schließt bei Klick daneben und Esc. */
    private void rechnenZeigen(Hyperlink link) {
        Popup fenster = new Popup();
        fenster.setAutoHide(true);
        fenster.setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_BOTTOM_RIGHT);
        VBox inhalt = new VBox(6);
        inhalt.getStyleClass().add("rechnen-popover");
        inhalt.setPrefWidth(RECHNEN_BREITE);
        inhalt.setMaxWidth(RECHNEN_BREITE);
        for (String satz : PrognoseText.RECHNEN_ZEILEN) {
            inhalt.getChildren().add(umbrechend(satz, "rechnen-zeile"));
        }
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
        inhalt.getChildren().addAll(linie, new VBox(0, ueberschrift, untertitel), raster);
        String hinweise = PrognoseText.rechnenHinweise(daten);
        if (!hinweise.isEmpty()) {
            inhalt.getChildren().add(umbrechend(hinweise, "rechnen-zahlen"));
        }
        fenster.getContent().add(inhalt);
        fenster.getScene().getStylesheets().setAll(link.getScene().getStylesheets());
        Bounds rand = link.localToScreen(link.getBoundsInLocal());
        fenster.show(link, rand.getMaxX(), rand.getMinY() - 4);
    }

    private static Label umbrechend(String text, String klasse) {
        Label label = new Label(text);
        label.getStyleClass().add(klasse);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    // ---------- Reiter Zielnote ----------

    private VBox zielReiter() {
        Label frage = new Label(PrognoseText.ZIEL_FRAGE);
        frage.getStyleClass().add("prognose-frage");
        zielAuswahl.getItems().add(PLATZHALTER);
        Notenrechnung.stufen().forEach(s -> zielAuswahl.getItems().add(new ZielEintrag(s, PrognoseText.stufe(s))));
        zielAuswahl.setValue(PLATZHALTER);
        zielAuswahl.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(ZielEintrag eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                getStyleClass().remove("auswahl-platzhalter");
                setText(leer || eintrag == null ? null : eintrag.text());
                setDisable(eintrag != null && !eintrag.waehlbar());
                if (eintrag != null && !eintrag.waehlbar()) {
                    getStyleClass().add("auswahl-platzhalter");
                }
            }
        });
        zielAuswahl.valueProperty().addListener((o, alt, neu) -> zielAnzeigen());
        zielAntwort.getStyleClass().add("prognose-antwort");
        zielAntwort.setWrapText(true);
        zielAntwort.setMinHeight(Region.USE_PREF_SIZE);
        zielBeispiel.getStyleClass().addAll("prognose-detail", "prognose-grau");
        VBox inhaltBox = new VBox(10, frage, zielAuswahl, zielAntwort, zielBeispiel);
        VBox.setVgrow(inhaltBox, Priority.ALWAYS);
        VBox box = new VBox(8, inhaltBox, InfoHinweis.tippZeile(PrognoseText.ZIEL_TIPP));
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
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
        HBox oben = new HBox(10, erklaerung, zuruecksetzen);
        oben.setAlignment(Pos.CENTER_LEFT);
        wennKarte.getStyleClass().addAll("konto-karte", "karte-null");

        wennTabelle.getStyleClass().add("auswahl-tabelle");
        TableColumn<OffenesModul, String> modul = spalte("Modul", OffenesModul::name);
        TableColumn<OffenesModul, Integer> cp = zahlenSpalte("CP", OffenesModul::cp);
        fest(cp, 60);
        TableColumn<OffenesModul, String> wertung = spalte("Wertung", PrognoseText::wertung);
        fest(wertung, 150);
        wennTabelle.getColumns().addAll(List.of(modul, cp, wertung, annahmeSpalte()));
        wennTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        wennTabelle.setPlaceholder(new Label("Keine offenen Module."));
        Formularbausteine.ausrichten(wennTabelle);
        VBox.setVgrow(wennTabelle, Priority.ALWAYS);

        VBox box = new VBox(8, oben, wennKarte, wennTabelle, InfoHinweis.tippZeile(PrognoseText.WENN_TIPP));
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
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
        zuruecksetzen.setGrund(annahmen.isEmpty() ? "Du hast noch keine Annahme eingegeben." : null);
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
        // Zeile 1: die Aussage mit Zeichen in der Farbe des Falls. Zeile 2: zwei Blöcke (jede Zahl genau einmal). Zeile 3: Details.
        Label aussage = new Label(PrognoseText.wennAussage(alt, neu));
        aussage.getStyleClass().addAll("karte-satz", klasse);
        Label pfeil = new Label("→");
        pfeil.getStyleClass().add("karte-wort");
        HBox bloecke = new HBox(16, wennBlock(PrognoseText.WENN_JETZT, PrognoseText.wennJetztNote(alt),
                PrognoseText.wennJetztWort(alt), PrognoseText.KLASSE_NEUTRAL), pfeil,
                wennBlock(PrognoseText.WENN_MIT_ANNAHMEN, PrognoseText.wennNeuNote(neu), PrognoseText.wennNeuWort(neu), klasse));
        bloecke.setAlignment(Pos.CENTER_LEFT);
        Label detail = new Label(PrognoseText.wennDetail(alt, neu, ergebnis.annahmen()));
        detail.getStyleClass().add("karte-beschriftung");
        wennKarte.getChildren().setAll(aussage, bloecke, detail);
    }

    /** Ein Block der Ergebniskarte: kleine graue Beschriftung, darunter die Note groß und das Wort klein (wie die Notenkarte). */
    private static VBox wennBlock(String beschriftung, String note, String wort, String klasse) {
        Label kopf = new Label(beschriftung);
        kopf.getStyleClass().add("karte-beschriftung");
        Label zahl = new Label(note);
        zahl.getStyleClass().addAll("karte-zahl", klasse);
        Label text = new Label(wort);
        text.getStyleClass().addAll("karte-wort", klasse);
        HBox zeile = new HBox(10, zahl, text);
        zeile.setAlignment(Pos.BASELINE_LEFT);
        return new VBox(2, kopf, zeile);
    }

    // ---------- Reiter Wertungen (hier wird gespeichert) ----------

    private VBox wertungenReiter() {
        TableColumn<WertungsZeile, String> name = spalte("Bereich / Modul", WertungsZeile::name);
        TableColumn<WertungsZeile, Integer> cp = zahlenSpalte("CP", WertungsZeile::cp);
        fest(cp, 60);
        TableColumn<WertungsZeile, WertungsZeile> wertung = spalte("Wertung", z -> z);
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
                        PrognoseText.MODUL_UEBERNIMMT, true)
                        : WertungAuswahl.erstellen(Wertung::getKurzname, null, false);
                box.setValue(zeile.wertung() == null && !wieBereich ? Wertung.NORMAL : zeile.wertung());
                box.setOnAction(event -> wertungGeaendert(zeile, box.getValue()));
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        wertungenTabelle.getStyleClass().addAll("wertungen-tabelle", "auswahl-tabelle");
        wertungenTabelle.getColumns().addAll(List.of(name, cp, wertung));
        wertungenTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        wertungenTabelle.setPlaceholder(new Label("Noch keine Module angelegt."));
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
        VBox box = new VBox(8, wertungenTabelle, InfoHinweis.tippZeile(PrognoseText.WERTUNGEN_TIPP));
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
