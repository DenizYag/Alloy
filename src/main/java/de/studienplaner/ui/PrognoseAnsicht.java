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
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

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
    private final List<HBox> wertungsHinweise = new ArrayList<>();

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
        wertungsHinweiseAktualisieren();
        zielAnzeigen();
        wennTabelle.getItems().setAll(daten.offen());
        wennErgebnis();
        wertungenTabelle.getItems().setAll(wertungsZeilen());
    }

    // ---------- Notenkarte ----------

    private void karteBauen() {
        Label beschriftung = new Label("Deine Gesamtnote bisher");
        beschriftung.getStyleClass().add("karte-beschriftung");
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(6, beschriftung, abstand, InfoHinweis.symbol(PrognoseText.soWirdGerechnet(daten)));
        kopf.setAlignment(Pos.CENTER_LEFT);
        karte.getChildren().setAll(kopf);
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
        daten.hinweise().stream().filter(h -> h.startsWith("Es fehlen noch")).findFirst().ifPresent(h -> {
            Label zeile = new Label(h);
            zeile.getStyleClass().add("karte-beschriftung");
            HBox fehlend = new HBox(6, zeile, InfoHinweis.symbol(PrognoseText.FEHLENDE_CP_TIPP));
            fehlend.setAlignment(Pos.CENTER_LEFT);
            karte.getChildren().add(fehlend);
        });
    }

    // ---------- Fehlende Wertungen: ein Satz mit Knopf ----------

    private HBox wertungsHinweis() {
        HBox zeile = new HBox(10);
        zeile.setAlignment(Pos.CENTER_LEFT);
        wertungsHinweise.add(zeile);
        return zeile;
    }

    private void wertungsHinweiseAktualisieren() {
        List<String> namen = daten.ohneWertungNamen();
        for (HBox zeile : wertungsHinweise) {
            Formularbausteine.sichtbar(zeile, !namen.isEmpty());
            if (namen.isEmpty()) {
                continue;
            }
            Label satz = new Label(PrognoseText.ohneWertung(namen.size()));
            satz.getStyleClass().add("prognose-untertitel");
            Tooltip.install(satz, new Tooltip(String.join(", ", namen)));
            Button festlegen = new Button(PrognoseText.WERTUNGEN_FESTLEGEN);
            festlegen.setOnAction(event -> reiterKnoepfe[2].setSelected(true));
            zeile.getChildren().setAll(satz, festlegen);
        }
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
        VBox box = new VBox(10, wertungsHinweis(), frage, zielAuswahl, zielAntwort, zielBeispiel);
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    private void zielAnzeigen() {
        ZielEintrag gewaehlt = zielAuswahl.getValue();
        if (gewaehlt == null || !gewaehlt.waehlbar()) {
            zielAntwort.setText(PrognoseText.ZIEL_OHNE_WAHL);
            zielBeispiel.setText("");
        } else {
            Notenrechnung.Ziel ziel = service.ziel(daten, gewaehlt.stufe());
            zielAntwort.setText(PrognoseText.antwort(ziel, gewaehlt.stufe()));
            zielBeispiel.setText(PrognoseText.beispiel(ziel));
        }
        Formularbausteine.sichtbar(zielBeispiel, !zielBeispiel.getText().isEmpty());
    }

    // ---------- Reiter Was wäre wenn ----------

    private VBox wennReiter() {
        Label erklaerung = new Label(PrognoseText.WENN_ERKLAERUNG);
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

        wennTabelle.getColumns().add(Formularbausteine.warnSpalte((OffenesModul m) -> m.wertungGesetzt() ? List.of()
                : List.of(PrognoseText.WERTUNG_OHNE_TIPP)));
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

        VBox box = new VBox(8, wertungsHinweis(), oben, wennKarte, wennTabelle);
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
                box.setMaxWidth(Double.MAX_VALUE);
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
                setGraphic(box);
            }
        });
        return spalte;
    }

    private void wennErgebnis() {
        zuruecksetzen.setGrund(annahmen.isEmpty() ? "Du hast noch keine Annahme eingegeben." : null);
        PrognoseService.WasWaereWenn ergebnis = service.wasWaereWenn(daten, annahmen);
        if (ergebnis.annahmen() == 0 || ergebnis.neu().isEmpty()) {
            Label hinweis = new Label(PrognoseText.WENN_OHNE_ANNAHME);
            hinweis.getStyleClass().add("karte-satz");
            hinweis.setWrapText(true);
            wennKarte.getChildren().setAll(hinweis);
            return;
        }
        BigDecimal neu = ergebnis.neu().get();
        Label note = new Label(PrognoseText.wennNote(ergebnis.aktuell(), neu));
        note.getStyleClass().add("karte-satz");
        note.setWrapText(true);
        Label durchschnitt = new Label(PrognoseText.wennDurchschnitt(ergebnis.aktuell(), neu));
        int richtung = PrognoseText.richtung(ergebnis.aktuell(), neu);
        // ▲ besser (grün), ▼ schlechter (gedämpftes Rot), sonst grau; das Zeichen steht immer im Text.
        durchschnitt.getStyleClass().addAll("prognose-detail",
                richtung < 0 ? "konto-plus" : richtung > 0 ? "konto-minus" : "prognose-grau");
        Label basis = new Label(PrognoseText.basis(ergebnis.annahmen()));
        basis.getStyleClass().addAll("prognose-detail", "prognose-grau");
        wennKarte.getChildren().setAll(note, durchschnitt, basis);
    }

    // ---------- Reiter Wertungen (hier wird gespeichert) ----------

    private VBox wertungenReiter() {
        Label erklaerung = new Label(PrognoseText.WERTUNGEN_ERKLAERUNG);
        erklaerung.getStyleClass().add("prognose-untertitel");
        erklaerung.setWrapText(true);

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
                ComboBox<Wertung> box = zeile.bereich()
                        ? WertungAuswahl.erstellen(w -> w == null ? PrognoseText.BEREICH_NICHT_FESTGELEGT : w.getKurzname(),
                        PrognoseText.BEREICH_NICHT_FESTGELEGT_TIPP, true)
                        : WertungAuswahl.erstellen(w -> PrognoseText.modulWertung(w, zeile.vomBereich()),
                        PrognoseText.MODUL_UEBERNIMMT, true);
                box.setValue(zeile.wertung());
                box.setOnAction(event -> wertungGeaendert(zeile, box.getValue()));
                setGraphic(box);
            }
        });
        wertungenTabelle.getStyleClass().add("wertungen-tabelle");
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
        VBox box = new VBox(8, erklaerung, wertungenTabelle);
        box.setPadding(new Insets(8, 0, 0, 0));
        return box;
    }

    private List<WertungsZeile> wertungsZeilen() {
        List<WertungsZeile> zeilen = new ArrayList<>();
        for (WertungsGruppe gruppe : service.wertungenVon(studiengangId)) {
            zeilen.add(new WertungsZeile(true, gruppe.bereichId(), gruppe.name(), null, gruppe.wertung(), null));
            gruppe.module().forEach(m -> zeilen.add(new WertungsZeile(false, m.id(), m.name(), m.cp(), m.eigene(),
                    gruppe.wirksamVomBereich())));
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
