package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanText;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Der Ablauf "Neuer Lernplan", Schritt 1 "Analyse" (Stufe 1 des Lernplaners): Einstellungen des Plans, eine Tabelle je Modul mit
 * Prüfung, Lernzeit, Abdeckung und Stufen, darunter der Kapazitätsbericht mit Gegenmaßnahmen und Hinweisen. Alle Zahlen und Texte kommen
 * aus {@link LernplanService} und {@link LernplanText}; die Seite rechnet nichts. Schritt 2 und 3 sind gesperrt, gespeichert wird nichts;
 * der Entwurf lebt im Speicher. Verlassen mit Änderungen fragt über den AenderungenDialog.
 */
final class LernplanAssistent extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LernplanService service;
    private final Long profilId;
    private final LernplanEntwurf entwurf;
    private LernplanEntwurf ausgang;
    private final SchrittAnzeige schritte = new SchrittAnzeige(LernplanText.SCHRITTE.size(), i -> { });
    private final TableView<ModulErgebnis> tabelle = new TableView<>();
    private final Label aussage = new Label();
    private final FlowPane massnahmen = new FlowPane(8, 8);
    private final VBox hinweise = new VBox(4);
    private final VBox bericht = new VBox(8);
    private boolean laedt;
    private LernplanAnalyse.Ergebnis ergebnis;
    private List<Long> modulIds = List.of();

    LernplanAssistent(LernplanService service, Long profilId, Runnable zurueck) {
        this.service = service;
        this.profilId = profilId;
        this.entwurf = service.neuerEntwurf(profilId, service.semesterText(profilId));
        this.entwurf.setName("Lernplan " + entwurf.semester());
        this.ausgang = entwurf.kopie();

        schritte.aktualisieren(0, i -> false, i -> i == 0 ? null : LernplanText.SCHRITT_GESPERRT, LernplanText::schrittText);
        Label titel = Formularbausteine.ueberschrift(LernplanText.ABLAUF_TITEL);
        Label erklaerung = HilfeLink.satz(LernplanText.ABLAUF_ERKLAERUNG, "optionen-erklaerung");
        VBox kopf = new VBox(6, schritte, new VBox(4, titel, erklaerung));
        ((VBox) kopf.getChildren().get(1)).setPadding(new Insets(4, 15, 0, 15));
        setTop(kopf);

        VBox inhalt = new VBox(14, einstellungen(), tabelleAufbauen(), berichtAufbauen());
        inhalt.setPadding(new Insets(8, 15, 15, 15));
        setCenter(inhalt);

        ImportFuss.Knoepfe fuss = ImportFuss.bauen("Weiter", null, () -> { }, zurueck);
        ImportFuss.weiterSetzen(fuss.weiter(), LernplanText.SCHRITT_GESPERRT);
        setBottom(fuss.fuss());

        neuBerechnen();
    }

    // ---------------------------------------------------------------- Einstellungen

    private Node einstellungen() {
        TextField name = new TextField(entwurf.name());
        name.textProperty().addListener((o, alt, neu) -> entwurf.setName(neu));
        TextField semester = new TextField(entwurf.semester());
        semester.textProperty().addListener((o, alt, neu) -> entwurf.setSemester(neu));
        DatePicker start = datum(entwurf.planStart());
        start.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setPlanStart(neu);
                neuBerechnen();
            }
        });
        ComboBox<Lernstufe> ziel = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
        ziel.setConverter(new StringConverter<>() {
            @Override
            public String toString(Lernstufe stufe) {
                return stufe == null ? "" : stufe.getAnzeigename();
            }

            @Override
            public Lernstufe fromString(String text) {
                return null;
            }
        });
        ziel.setValue(entwurf.zielStufe());
        ziel.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setZielStufe(neu);
                neuBerechnen();
            }
        });
        DatePicker von = datum(null);
        DatePicker bis = datum(null);
        Runnable pause = () -> {
            if (!laedt) {
                entwurf.setPause(VonBisFelder.datum(von), VonBisFelder.datum(bis));
                neuBerechnen();
            }
        };
        von.valueProperty().addListener((o, alt, neu) -> pause.run());
        bis.valueProperty().addListener((o, alt, neu) -> pause.run());
        Formularbausteine.optional(von, LernplanText.TIPP_PAUSE);
        Formularbausteine.optional(bis, LernplanText.TIPP_PAUSE);

        HBox zielZeile = new HBox(8, ziel, HilfeLink.erstellen(LernplanText.LINK_STUFE, 360,
                () -> List.of(HilfeLink.satz(LernplanText.LINK_STUFE_TEXT, "optionen-erklaerung"))));
        zielZeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox zeile1 = new HBox(12, feld(LernplanText.FELD_NAME, LernplanText.TIPP_NAME, name),
                feld(LernplanText.FELD_SEMESTER, LernplanText.TIPP_SEMESTER, semester),
                feld(LernplanText.FELD_PLANSTART, LernplanText.TIPP_PLANSTART, start));
        HBox zeile2 = new HBox(12, feld(LernplanText.FELD_ZIEL, LernplanText.TIPP_ZIEL, zielZeile),
                feld(LernplanText.FELD_PAUSE_VON, LernplanText.TIPP_PAUSE, von), feld(LernplanText.FELD_PAUSE_BIS, LernplanText.TIPP_PAUSE, bis));
        return new VBox(8, zeile1, zeile2);
    }

    private static DatePicker datum(java.time.LocalDate wert) {
        DatePicker picker = new DatePicker();
        KalenderFormular.datumFeldEinrichten(picker);
        picker.setPrefWidth(150);
        if (wert != null) {
            KalenderFormular.datumSetzen(picker, wert);
        }
        return picker;
    }

    /** Beschriftung über dem Feld; Beschriftung und Feld tragen den Erklärsatz als Tooltip. */
    private static VBox feld(String beschriftung, String tipp, Node feld) {
        Label label = Formularbausteine.beschriftung(beschriftung);
        label.setTooltip(TooltipFabrik.neu(tipp));
        VBox box = new VBox(3, label, feld);
        HBox.setHgrow(box, Priority.SOMETIMES);
        return box;
    }

    // ---------------------------------------------------------------- Tabelle

    private Node tabelleAufbauen() {
        TableColumn<ModulErgebnis, List<String>> warn = Formularbausteine.warnSpalte(ModulErgebnis::warnungen);
        TableColumn<ModulErgebnis, String> modul = text(LernplanText.KOPF_MODUL, ModulErgebnis::name);
        TableColumn<ModulErgebnis, String> lp = text(Leistungseinheit.name(), m -> String.valueOf(m.lp()));
        TableColumn<ModulErgebnis, String> pruefung = text(LernplanText.KOPF_PRUEFUNG,
                m -> m.pruefung() == null ? "–" : m.pruefung().format(TAG));
        TableColumn<ModulErgebnis, String> wochen = text(LernplanText.KOPF_WOCHEN,
                m -> m.pruefung() == null ? "–" : String.valueOf(m.wochenBisPruefung()));
        TableColumn<ModulErgebnis, String> lernzeit = text(LernplanText.KOPF_LERNZEIT, m -> stunden(m.zielMin()));
        TableColumn<ModulErgebnis, String> geplant = text(LernplanText.KOPF_GEPLANT, m -> stunden(m.gesamtMin()));
        TableColumn<ModulErgebnis, String> abdeckung = text(LernplanText.KOPF_ABDECKUNG,
                m -> m.zielMin() <= 0 ? "–" : LernplanText.prozent(m.abdeckungProzent()));
        TableColumn<ModulErgebnis, String> ist = text(LernplanText.KOPF_IST, m -> LernplanText.stufe(m.istStufe()));
        TableColumn<ModulErgebnis, ModulErgebnis> ziel = new TableColumn<>(LernplanText.KOPF_ZIEL);
        ziel.setSortable(false);
        ziel.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        ziel.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<Lernstufe> box = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
            private ModulErgebnis aktuell;

            {
                box.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Lernstufe stufe) {
                        return stufe == null ? "" : stufe.getAnzeigename();
                    }

                    @Override
                    public Lernstufe fromString(String text) {
                        return null;
                    }
                });
                box.setTooltip(TooltipFabrik.neu(LernplanText.TIPP_ZIEL));
                box.valueProperty().addListener((o, alt, neu) -> {
                    if (neu != null && aktuell != null && !laedt && neu != entwurf.ziel(aktuell.id())) {
                        entwurf.setZiel(aktuell.id(), neu);
                        // nach dem Ereignis neu rechnen: Die Tabelle wird dabei neu gefüllt
                        Platform.runLater(LernplanAssistent.this::neuBerechnen);
                    }
                });
            }

            @Override
            protected void updateItem(ModulErgebnis m, boolean leer) {
                super.updateItem(m, leer);
                aktuell = leer ? null : m;
                if (leer || m == null) {
                    setGraphic(null);
                    return;
                }
                boolean vorher = laedt;
                laedt = true;
                box.setValue(entwurf.ziel(m.id()));
                laedt = vorher;
                box.setDisable(m.zustand() == LernplanAnalyse.Zustand.OHNE_LP);
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        tabelle.getColumns().add(warn);
        tabelle.getColumns().add(modul);
        tabelle.getColumns().add(lp);
        tabelle.getColumns().add(pruefung);
        tabelle.getColumns().add(wochen);
        tabelle.getColumns().add(lernzeit);
        tabelle.getColumns().add(geplant);
        tabelle.getColumns().add(abdeckung);
        tabelle.getColumns().add(ist);
        tabelle.getColumns().add(ziel);
        Formularbausteine.spaltenBreiten(tabelle);
        fest(pruefung, 95);
        fest(wochen, 75);
        fest(lernzeit, 85);
        fest(geplant, 85);
        fest(abdeckung, 100);
        fest(ist, 150);
        fest(ziel, 115);
        tabelle.getStyleClass().add("auswahl-tabelle");
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox leer = new VBox(4, Formularbausteine.beschriftung(LernplanText.OHNE_MODULE),
                HilfeLink.satz(LernplanText.OHNE_MODULE_ERKLAERUNG, "optionen-erklaerung"));
        leer.setAlignment(javafx.geometry.Pos.CENTER);
        tabelle.setPlaceholder(leer);
        tabelle.setFixedCellSize(32);
        return tabelle;
    }

    private static void fest(TableColumn<?, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private static TableColumn<ModulErgebnis, String> text(String kopf, java.util.function.Function<ModulErgebnis, String> wert) {
        TableColumn<ModulErgebnis, String> spalte = new TableColumn<>(kopf);
        spalte.setSortable(false);
        spalte.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(wert.apply(z.getValue())));
        return spalte;
    }

    private static String stunden(long minuten) {
        return Math.round(minuten / 60.0) + " h";
    }

    // ---------------------------------------------------------------- Bericht

    private Node berichtAufbauen() {
        Label titel = Formularbausteine.ueberschrift(LernplanText.BERICHT_TITEL);
        aussage.setWrapText(true);
        aussage.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Label massnahmenTitel = Formularbausteine.beschriftung(LernplanText.MASSNAHMEN_TITEL);
        massnahmenTitel.setTooltip(TooltipFabrik.neu(LernplanText.MASSNAHMEN_HINWEIS));
        HBox massnahmenKopf = new HBox(10, massnahmenTitel, HilfeLink.erstellen(LernplanText.LINK_INTENSIV, 360,
                () -> List.of(HilfeLink.satz(LernplanText.LINK_INTENSIV_TEXT, "optionen-erklaerung"))));
        massnahmenKopf.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Label hinweiseTitel = Formularbausteine.beschriftung(LernplanText.HINWEISE_TITEL);
        bericht.getChildren().addAll(titel, aussage, massnahmenKopf, massnahmen, hinweiseTitel, hinweise);
        return bericht;
    }

    /** Rechnet neu und füllt Tabelle, Aussage, Gegenmaßnahmen und Hinweise. */
    private void neuBerechnen() {
        ergebnis = service.analyse(profilId, entwurf);
        modulIds = ergebnis.module().stream().map(ModulErgebnis::id).toList();
        boolean vorher = laedt;
        laedt = true;
        tabelle.setItems(FXCollections.observableArrayList(ergebnis.module()));
        laedt = vorher;
        // Die Tabelle zeigt alle Module ohne eigene Leiste: Der Seitenrahmen scrollt, nie beide.
        double hoehe = 34 + 32 * Math.max(2, ergebnis.module().size());
        tabelle.setMinHeight(hoehe);
        tabelle.setPrefHeight(hoehe);
        tabelle.setMaxHeight(hoehe);
        aussage.setText(LernplanText.gesamtaussage(ergebnis.bericht().gesamtMin(), ergebnis.bericht().zielMin()));

        massnahmen.getChildren().clear();
        for (LernplanAnalyse.Massnahme m : ergebnis.bericht().massnahmen()) {
            Button knopf = new Button(LernplanText.massnahme(m));
            knopf.setTooltip(TooltipFabrik.neu(LernplanText.MASSNAHMEN_HINWEIS));
            knopf.setOnAction(event -> massnahmeAnwenden(m.art()));
            massnahmen.getChildren().add(knopf);
        }
        if (massnahmen.getChildren().isEmpty()) {
            massnahmen.getChildren().add(HilfeLink.satz(LernplanText.KEINE_MASSNAHME, "optionen-erklaerung"));
        }

        hinweise.getChildren().clear();
        List<Node> zeilen = new ArrayList<>();
        for (ModulErgebnis m : ergebnis.module()) {
            for (String warnung : m.warnungen()) {
                boolean danger = m.zustand() == LernplanAnalyse.Zustand.DANGER && warnung.startsWith(LernplanText.DANGER_SATZ);
                Label zeile = HilfeLink.satz((danger ? "✕ " : "● ") + m.name() + ": " + warnung, danger ? "lern-danger" : "lern-hinweis");
                zeilen.add(zeile);
            }
        }
        hinweise.getChildren().addAll(zeilen);
    }

    private void massnahmeAnwenden(LernplanAnalyse.Massnahme.Art art) {
        switch (art) {
            case INTENSIV_VERLAENGERN -> entwurf.intensivVerlaengern();
            case EINHEIT_LANG -> entwurf.einheitVerlaengern();
            case TAGESLIMIT_ERHOEHEN -> entwurf.limitErhoehen();
            case ZIEL_SENKEN -> entwurf.zieleSenken(modulIds);
        }
        neuBerechnen();
    }

    // ---------------------------------------------------------------- Verlassen

    boolean hatAenderungen() {
        return entwurf.veraendert(ausgang);
    }

    /** Gespeichert wird in diesem Ausbau nichts: "Speichern" im Dialog bleibt auf der Seite und sagt es. */
    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(this::hatAenderungen, () -> {
            Statusband.zeigen(MeldungBox.Typ.HINWEIS, LernplanText.SPEICHERN_FEHLT);
            return false;
        }, () -> ausgang = entwurf.kopie()).weiter();
    }

    // ---------------------------------------------------------------- für Tests

    SchrittAnzeige schritteFuerTest() { return schritte; }
    TableView<ModulErgebnis> tabelleFuerTest() { return tabelle; }
    Label aussageFuerTest() { return aussage; }
    FlowPane massnahmenFuerTest() { return massnahmen; }
    VBox hinweiseFuerTest() { return hinweise; }
    LernplanEntwurf entwurfFuerTest() { return entwurf; }
    LernplanAnalyse.Ergebnis ergebnisFuerTest() { return ergebnis; }
}
