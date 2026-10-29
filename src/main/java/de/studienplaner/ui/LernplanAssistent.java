package de.studienplaner.ui;

import de.studienplaner.service.LernfreieZeit;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanSemester;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanStatus;
import de.studienplaner.service.LernplanText;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import de.studienplaner.service.LernplanUebersicht;
import de.studienplaner.service.LernplanWochenplan;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Der Ablauf "Neuer Lernplan": 1 Module, 2 Wochenplan, 3 Speichern. Schritt 1 fragt, für welches Semester geplant wird, und zeigt je
 * Modul mit Prüfung ein Wort: Reicht, Knapp, Reicht nicht. Rechts steht das Panel des gewählten Moduls mit dem Satz, was fehlt, und EINER
 * Empfehlung als Hauptknopf (mit dem Effekt im Knopftext). Alle Zahlen und Texte kommen aus {@link LernplanService} und
 * {@link LernplanText}; die Seite rechnet nichts. Der Entwurf lebt im Speicher; Verlassen mit Änderungen fragt über den AenderungenDialog.
 */
final class LernplanAssistent extends BorderPane implements Verlassbar, de.studienplaner.service.EntwurfAblauf {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LernplanService service;
    private final Long profilId;
    private final Runnable zurueck;
    private final Consumer<Navigationsziel> navigation;
    private final BiConsumer<Long, Runnable> versuchOeffner;
    private Consumer<Long> planOeffner = id -> { };
    /** Öffnet einen Plan (Nummer) aus dem zwischengespeicherten Entwurf (Nummer, kann null sein). */
    private BiConsumer<Long, Long> planVomEntwurfOeffner = (plan, entwurf) -> { };
    // Links mit Kontext (Semester für den Planer, Reiter der Optionen); ohne Setter geht nur das Ziel an "navigation".
    private BiConsumer<Navigationsziel, Object> navigationKontext;
    private final LernplanEntwurf entwurf;
    private LernplanEntwurf ausgang;
    private final SchrittAnzeige schritte = new SchrittAnzeige(LernplanText.SCHRITTE.size(), this::geheZu);
    private final TableView<ModulErgebnis> tabelle = new TableView<>();
    private final TrackerRechts panel = new TrackerRechts();
    private final VBox schritt1 = new VBox(14);
    private final VBox lernfreiZeilen = new VBox(6);
    private final VBox ausschlussZeilen = new VBox(2);
    private Node platzhalterOhneModule;
    private Node platzhalterAlleVergeben;
    private final List<LernfreiZeile> lernfrei = new ArrayList<>();
    private final VBox inhalt = new VBox();
    private ImportFuss.Knoepfe fuss;
    private int aktuell;
    private boolean laedt;
    private boolean nameVomNutzer;
    private TextField nameFeld;
    private ComboBox<Lernstufe> zielAlle;
    private ComboBox<LernplanSemester.Wahl> semesterBox;
    private DatePicker startFeld;
    // Zwischenspeichern: null = der Ablauf kennt keine Entwürfe (zum Beispiel beim Bearbeiten eines gespeicherten Plans)
    private EntwurfSteuerung entwurfSteuerung;
    private LernplanAnalyse.Ergebnis ergebnis;
    private LernplanWochenplanAnsicht wochenplanAnsicht;
    private Node zusammenfassung;
    private TableView<UebersichtZeile> uebersicht;
    private Long gewaehltesModul;

    /** Die Frage, wenn es für das Semester schon einen Plan gibt: den bearbeiten oder einen neuen (mit den freien Modulen) anlegen. */
    enum Konflikt { BEARBEITEN, NEU, ABBRECHEN }

    interface Dialoge {
        Konflikt konflikt(String semester);
    }

    /** Der echte Dialog: drei Knöpfe, "Abbrechen" ist die Voreinstellung. */
    private static Konflikt konfliktDialog(String semester) {
        javafx.scene.control.ButtonType bearbeiten = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_BEARBEITEN,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType neu = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_NEU,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType abbrechen = new javafx.scene.control.ButtonType("Abbrechen",
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        javafx.scene.control.Alert dialog = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                LernplanText.konfliktText(semester), bearbeiten, neu, abbrechen);
        dialog.setTitle(LernplanText.KONFLIKT_TITEL);
        dialog.setHeaderText(null);
        dialog.getDialogPane().lookupButton(abbrechen).requestFocus();
        java.util.Optional<javafx.scene.control.ButtonType> antwort = dialog.showAndWait();
        return antwort.filter(a -> a == bearbeiten).map(a -> Konflikt.BEARBEITEN)
                .orElseGet(() -> antwort.filter(a -> a == neu).map(a -> Konflikt.NEU).orElse(Konflikt.ABBRECHEN));
    }

    private Dialoge dialoge = LernplanAssistent::konfliktDialog;

    LernplanAssistent(LernplanService service, Long profilId, Runnable zurueck, Consumer<Navigationsziel> navigation) {
        this(service, profilId, null, zurueck, navigation, (versuch, danach) -> { });
    }

    LernplanAssistent(LernplanService service, Long profilId, Long planId, Runnable zurueck, Consumer<Navigationsziel> navigation) {
        this(service, profilId, planId, zurueck, navigation, (versuch, danach) -> { });
    }

    /**
     * @param planId         die Nummer eines gespeicherten Plans zum Bearbeiten; null = neuer Plan
     * @param navigation     führt zu einer anderen Seite (Links in den Texten)
     * @param versuchOeffner öffnet das Formular "Prüfungsversuch bearbeiten" für einen Versuch; der Rückruf läuft nach dem Speichern
     */
    LernplanAssistent(LernplanService service, Long profilId, Long planId, Runnable zurueck, Consumer<Navigationsziel> navigation,
                      BiConsumer<Long, Runnable> versuchOeffner) {
        this.service = service;
        this.profilId = profilId;
        this.zurueck = zurueck;
        this.navigation = navigation;
        this.navigationKontext = (ziel, kontext) -> navigation.accept(ziel);
        this.versuchOeffner = versuchOeffner;
        this.entwurf = planId == null ? service.neuerEntwurf(profilId) : service.entwurfVon(planId);
        if (planId == null) {
            this.entwurf.setName(LernplanSemester.standardName(entwurf.semester()));
        } else {
            nameVomNutzer = true;
        }
        this.ausgang = entwurf.kopie();

        Label titel = Formularbausteine.ueberschrift(LernplanText.ABLAUF_TITEL);
        Label erklaerung = HilfeLink.satz(LernplanText.ABLAUF_ERKLAERUNG, "optionen-erklaerung");
        VBox text = new VBox(4, titel, erklaerung);
        text.setPadding(new Insets(4, 15, 0, 15));
        setTop(new VBox(6, schritte, text));

        panel.setMinHeight(300);
        VBox links = new VBox(6, tabelleAufbauen(), ausschlussZeilen, TabellenHinweis.doppelklick());
        HBox tabelleUndPanel = new HBox(12, links, panel);
        tabelleUndPanel.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(links, Priority.ALWAYS);
        schritt1.getChildren().addAll(einstellungen(), lernfreieZeit(), tabelleUndPanel, new VBox(2, optionenZeile(), stufenInfo()));
        schritt1.setPadding(new Insets(8, 15, 15, 15));
        inhalt.getChildren().add(schritt1);
        setCenter(inhalt);

        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            zeileEinfuegen(z.von(), z.bis(), false);
        }
        neuBerechnen();
        zeigeSchritt(0);
    }

    // ---------------------------------------------------------------- Schritte

    private void geheZu(int ziel) {
        if (ziel == aktuell || sperrGrund(ziel) != null) {
            return;
        }
        zeigeSchritt(ziel);
    }

    /** Warum ein Schritt nicht erreichbar ist (null = erreichbar). */
    private String sperrGrund(int schritt) {
        if (schritt == 0) {
            return null;
        }
        if (!hatModulMitTermin()) {
            return LernplanText.WEITER_GRUND;
        }
        if (lernfrei.stream().anyMatch(z -> !z.gueltig())) {
            return LernplanText.LERNFREI_SPERRE;
        }
        if (schritt == 2 && (entwurf.name() == null || entwurf.name().isBlank())) {
            return LernplanText.NAME_FEHLT;
        }
        return null;
    }

    private boolean hatModulMitTermin() {
        return ergebnis != null && ergebnis.module().stream().anyMatch(m -> LernplanStatus.von(m) != null);
    }

    private void zeigeSchritt(int schritt) {
        aktuell = schritt;
        inhalt.getChildren().setAll(schritt == 0 ? schritt1 : schritt == 1 ? wochenplan() : speichernSeite());
        schritteAktualisieren();
    }

    /** Schritt 2: der Vorschlag als Wochenplan im Kalenderstil (nichts ist änderbar, "Neu berechnen" rechnet mit den aktuellen Zielen). */
    private Node wochenplan() {
        LocalDate erste = LernplanWochenplan.ersteWoche(entwurf.planStart(), service.heute());
        LocalDate letzte = LernplanWochenplan.letzteWoche(erste, ergebnis.einheiten(), ergebnis.module());
        LernplanWochenplanAnsicht ansicht = new LernplanWochenplanAnsicht(ergebnis, service.anzeigeNamen(profilId),
                service.belegteTermine(profilId, erste, letzte.plusDays(6)), entwurf.lernfrei(), service.heute(), entwurf.planStart(), () -> {
                    neuBerechnen();
                    inhalt.getChildren().setAll(wochenplan());
                });
        ansicht.setPadding(new Insets(8, 15, 0, 15));
        wochenplanAnsicht = ansicht;
        VBox seite = new VBox(ansicht, optionenZeile());
        seite.setPadding(new Insets(0, 0, 15, 15));
        return seite;
    }

    /** Eine Zeile der Tabelle "Dein Plan". */
    record UebersichtZeile(String modul, String einheiten, String stunden, String intensiv, boolean summe) {
    }

    /** Schritt 3: die Tabelle "Dein Plan", ein Satz, was passiert; "Plan speichern" steht im Fuß. */
    private Node speichernSeite() {
        LernplanUebersicht u = service.uebersicht(profilId, entwurf);
        List<UebersichtZeile> zeilen = new ArrayList<>();
        for (LernplanUebersicht.Zeile z : u.zeilen()) {
            zeilen.add(new UebersichtZeile(z.modul(), String.valueOf(z.einheiten()), LernplanWochenplan.stundenText(z.minuten()),
                    LernplanText.intensivText(z.intensivAb()), false));
        }
        zeilen.add(new UebersichtZeile(LernplanText.SUMME, String.valueOf(u.einheiten()), LernplanWochenplan.stundenText(u.minuten()), "", true));
        uebersicht = uebersichtTabelle(zeilen);
        VBox box = new VBox(10, Formularbausteine.ueberschrift(LernplanText.SPEICHERN_TITEL), Formularbausteine.abschnittskopf(LernplanText.UEBERSICHT_PLAN),
                uebersicht, HilfeLink.satz(service.zusammenfassung(profilId, entwurf), "optionen-erklaerung"));
        if (entwurf.planId() != null) {
            box.getChildren().add(HilfeLink.satz(LernplanText.BEARBEITEN_HINWEIS, "optionen-erklaerung"));
        }
        box.setPadding(new Insets(8, 15, 15, 15));
        zusammenfassung = box;
        return box;
    }

    private static TableView<UebersichtZeile> uebersichtTabelle(List<UebersichtZeile> zeilen) {
        TableView<UebersichtZeile> t = new TableView<>(FXCollections.observableArrayList(zeilen));
        TableColumn<UebersichtZeile, String> modul = new TableColumn<>(LernplanText.KOPF_MODUL);
        modul.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().modul()));
        TableColumn<UebersichtZeile, String> einheiten = new TableColumn<>(LernplanText.KOPF_EINHEITEN);
        einheiten.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().einheiten()));
        TableColumn<UebersichtZeile, String> stunden = new TableColumn<>(LernplanText.KOPF_STUNDEN);
        stunden.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().stunden()));
        TableColumn<UebersichtZeile, String> intensiv = new TableColumn<>(LernplanText.KOPF_INTENSIV);
        intensiv.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue().intensiv()));
        for (TableColumn<UebersichtZeile, String> spalte : List.of(modul, einheiten, stunden, intensiv)) {
            spalte.setSortable(false);
            t.getColumns().add(spalte);
        }
        Formularbausteine.spaltenBreiten(t);
        fest(einheiten, 100);
        fest(stunden, 100);
        fest(intensiv, 150);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setRowFactory(x -> new TableRow<>() {
            @Override
            protected void updateItem(UebersichtZeile z, boolean leer) {
                super.updateItem(z, leer);
                getStyleClass().remove("lern-summe-zeile");
                if (!leer && z != null && z.summe()) {
                    getStyleClass().add("lern-summe-zeile");
                }
            }
        });
        t.setFixedCellSize(32);
        double hoehe = 34 + 32 * zeilen.size();
        t.setMinHeight(hoehe);
        t.setPrefHeight(hoehe);
        t.setMaxHeight(hoehe);
        return t;
    }

    /** Speichert und geht zurück zur Seite Lernplaner. */
    private void speichern() {
        if (speichernAusfuehren()) {
            zurueck.run();
        }
    }

    /** Speichert den Plan (mit der Rückfrage, wenn es für das Semester schon einen gibt); true = gespeichert. */
    private boolean speichernAusfuehren() {
        if (entwurf.planId() == null) {
            var vorhanden = service.planFuerSemester(profilId, entwurf.semester().nummer(), null);
            if (vorhanden.isPresent()) {
                Konflikt antwort = dialoge.konflikt(entwurf.semester().text());
                if (antwort == Konflikt.ABBRECHEN) {
                    return false;
                }
                if (antwort == Konflikt.BEARBEITEN) {
                    ausgang = entwurf.kopie(); // dieser Entwurf wird verworfen: keine Rückfrage beim Wechsel
                    planOeffner.accept(vorhanden.get().id());
                    return false;
                }
            }
        }
        try {
            service.speichern(profilId, entwurf, null);
        } catch (RuntimeException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage() == null ? "Der Lernplan konnte nicht gespeichert werden."
                    : fehler.getMessage());
            return false;
        }
        boolean bearbeitet = entwurf.planId() != null;
        ausgang = entwurf.kopie();
        if (entwurfSteuerung != null) {
            entwurfSteuerung.abgeschlossen(this);
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, bearbeitet ? LernplanText.ERFOLG_AKTUALISIERT : LernplanText.ERFOLG_GESPEICHERT);
        return true;
    }

    private void schritteAktualisieren() {
        schritte.aktualisieren(aktuell, i -> i < aktuell, this::sperrGrund, LernplanText::schrittText);
        Runnable zuruecksetzen = aktuell == 0 ? null : () -> geheZu(aktuell - 1);
        boolean letzter = aktuell == LernplanText.SCHRITTE.size() - 1;
        fuss = ImportFuss.bauen(letzter ? LernplanText.SPEICHERN : "Weiter", zuruecksetzen, letzter ? this::speichern : () -> geheZu(aktuell + 1),
                zurueck);
        ImportFuss.weiterSetzen(fuss.weiter(), letzter ? sperrGrund(aktuell) : sperrGrund(aktuell + 1));
        setBottom(fuss.fuss());
    }

    // ---------------------------------------------------------------- Einstellungen

    private Node einstellungen() {
        ComboBox<LernplanSemester.Wahl> semester = new ComboBox<>(FXCollections.observableArrayList(service.semesterOptionen(profilId)));
        semester.setConverter(new StringConverter<>() {
            @Override
            public String toString(LernplanSemester.Wahl wahl) {
                return wahl == null ? "" : wahl.text();
            }

            @Override
            public LernplanSemester.Wahl fromString(String text) {
                return null;
            }
        });
        semester.setValue(entwurf.semester());
        semester.setPrefWidth(150);
        semesterBox = semester;

        nameFeld = new TextField(entwurf.name());
        nameFeld.setPrefWidth(220);
        nameFeld.textProperty().addListener((o, alt, neu) -> {
            entwurf.setName(neu);
            if (!laedt) {
                nameVomNutzer = true;
            }
            if (fuss != null) {
                schritteAktualisieren();
            }
        });
        semester.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setSemester(neu);
                if (!nameVomNutzer) {
                    laedt = true;
                    nameFeld.setText(LernplanSemester.standardName(neu));
                    laedt = false;
                }
                gewaehltesModul = null;
                neuBerechnen();
            }
        });
        DatePicker start = datum(entwurf.planStart());
        startFeld = start;
        start.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setPlanStart(neu);
                neuBerechnen();
            }
        });
        ComboBox<Lernstufe> alle = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
        alle.setConverter(stufenConverter());
        alle.setValue(entwurf.zielStufe());
        alle.setPrefWidth(110);
        alle.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt && neu != entwurf.zielStufe()) {
                entwurf.setZielStufe(neu); // gilt für alle Zeilen; Einzeländerungen in der Tabelle bleiben danach möglich
                Platform.runLater(this::neuBerechnen);
            }
        });
        zielAlle = alle;
        return new HBox(12, feld(LernplanText.FELD_SEMESTER, LernplanText.TIPP_SEMESTER, semester),
                feld(LernplanText.FELD_NAME, LernplanText.TIPP_NAME, nameFeld),
                feld(LernplanText.FELD_PLANSTART, LernplanText.TIPP_PLANSTART, start),
                feld(LernplanText.FELD_ZIEL_ALLE, LernplanText.stufenErklaerung(), alle));
    }

    // ---------------------------------------------------------------- Lernfreie Zeit

    /** Eine Zeile "von ... bis ..." der lernfreien Zeit. */
    private final class LernfreiZeile {
        final DatePicker von = datum(null);
        final DatePicker bis = datum(null);
        final Label fehler = new Label(LernplanText.LERNFREI_FEHLER);
        final HBox box;

        LernfreiZeile(LocalDate vonTag, LocalDate bisTag) {
            KalenderFormular.datumSetzen(von, vonTag);
            KalenderFormular.datumSetzen(bis, bisTag);
            fehler.getStyleClass().add("plausi-fehler");
            Formularbausteine.sichtbar(fehler, false);
            Button weg = Formularbausteine.symbolKnopf("✕", LernplanText.ENTFERNEN, Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(event -> entfernen(this));
            box = new HBox(8, new Label(LernplanText.LERNFREI_VON), von, new Label(LernplanText.LERNFREI_BIS), bis, weg, fehler);
            box.setAlignment(Pos.CENTER_LEFT);
            box.getStyleClass().add("lern-lernfrei-zeile");
            von.valueProperty().addListener((o, alt, neu) -> {
                // "bis" folgt "von", solange es noch denselben Tag zeigt
                if (!laedt && neu != null && (bis.getValue() == null || bis.getValue().equals(alt))) {
                    laedt = true;
                    bis.setValue(neu);
                    laedt = false;
                }
                uebernehmen();
            });
            bis.valueProperty().addListener((o, alt, neu) -> uebernehmen());
        }

        LocalDate vonWert() {
            return von.getValue();
        }

        LocalDate bisWert() {
            return bis.getValue();
        }

        boolean gueltig() {
            return vonWert() != null && bisWert() != null && !bisWert().isBefore(vonWert());
        }
    }

    private Node lernfreieZeit() {
        Button neu = new Button(LernplanText.LERNFREI_NEU);
        neu.setOnAction(event -> zeileEinfuegen(entwurf.planStart(), entwurf.planStart(), true));
        VBox box = new VBox(6, Formularbausteine.erklaertesLabel(LernplanText.LERNFREI_TITEL, LernplanText.LERNFREI_TIPP), lernfreiZeilen,
                neu);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    private void zeileEinfuegen(LocalDate von, LocalDate bis, boolean uebernehmen) {
        boolean vorher = laedt;
        laedt = true;
        LernfreiZeile zeile = new LernfreiZeile(von, bis);
        laedt = vorher;
        lernfrei.add(zeile);
        lernfreiZeilen.getChildren().add(zeile.box);
        if (uebernehmen) {
            uebernehmen();
        }
    }

    private void entfernen(LernfreiZeile zeile) {
        lernfrei.remove(zeile);
        lernfreiZeilen.getChildren().remove(zeile.box);
        uebernehmen();
    }

    /** Übernimmt die gültigen Zeilen in den Entwurf (Überschneidungen werden zusammengefasst) und rechnet neu. */
    private void uebernehmen() {
        if (laedt) {
            return;
        }
        List<LernfreieZeit.Zeitraum> gueltige = new ArrayList<>();
        for (LernfreiZeile z : lernfrei) {
            boolean ok = z.gueltig() || z.vonWert() == null || z.bisWert() == null;
            z.bis.getStyleClass().remove("fehlerfeld");
            if (!ok) {
                z.bis.getStyleClass().add("fehlerfeld");
            }
            Formularbausteine.sichtbar(z.fehler, !ok);
            if (z.gueltig()) {
                gueltige.add(new LernfreieZeit.Zeitraum(z.vonWert(), z.bisWert()));
            }
        }
        entwurf.setLernfrei(gueltige);
        neuBerechnen();
    }

    private static DatePicker datum(LocalDate wert) {
        DatePicker picker = new DatePicker();
        KalenderFormular.datumFeldEinrichten(picker);
        picker.setPrefWidth(150);
        if (wert != null) {
            KalenderFormular.datumSetzen(picker, wert);
        }
        return picker;
    }

    private static VBox feld(String beschriftung, String tipp, Node feld) {
        VBox box = new VBox(3, Formularbausteine.erklaertesLabel(beschriftung, tipp), feld);
        HBox.setHgrow(box, Priority.SOMETIMES);
        return box;
    }

    // ---------------------------------------------------------------- Tabelle

    private Node tabelleAufbauen() {
        TableColumn<ModulErgebnis, List<String>> warn = Formularbausteine.warnSpalte(this::warnungen);
        TableColumn<ModulErgebnis, String> modul = text(LernplanText.KOPF_MODUL, ModulErgebnis::name);
        TableColumn<ModulErgebnis, String> lp = text(Leistungseinheit.name(), m -> String.valueOf(m.lp()));
        TableColumn<ModulErgebnis, String> pruefung = text(LernplanText.KOPF_PRUEFUNG,
                m -> m.pruefung() == null ? LernplanText.FEHLT : m.pruefung().format(TAG));
        TableColumn<ModulErgebnis, ModulErgebnis> ziel = new TableColumn<>(LernplanText.KOPF_ZIEL);
        ziel.setSortable(false);
        ziel.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        ziel.setCellFactory(s -> new TableCell<>() {
            private final ComboBox<Lernstufe> box = new ComboBox<>(FXCollections.observableArrayList(Lernstufe.values()));
            private ModulErgebnis aktuellesModul;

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
                box.valueProperty().addListener((o, alt, neu) -> {
                    if (neu != null && aktuellesModul != null && !laedt && neu != entwurf.ziel(aktuellesModul.id())) {
                        entwurf.setZiel(aktuellesModul.id(), neu);
                        // nach dem Ereignis neu rechnen: Die Tabelle wird dabei neu gefüllt
                        Platform.runLater(LernplanAssistent.this::neuBerechnen);
                    }
                });
            }

            @Override
            protected void updateItem(ModulErgebnis m, boolean leer) {
                super.updateItem(m, leer);
                aktuellesModul = leer ? null : m;
                if (leer || m == null) {
                    setGraphic(null);
                    return;
                }
                boolean vorher = laedt;
                laedt = true;
                box.setValue(entwurf.ziel(m.id()));
                laedt = vorher;
                box.setDisable(LernplanStatus.von(m) == null);
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        TableColumn<ModulErgebnis, ModulErgebnis> status = new TableColumn<>(LernplanText.KOPF_STATUS);
        status.setSortable(false);
        status.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        status.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(ModulErgebnis m, boolean leer) {
                super.updateItem(m, leer);
                getStyleClass().removeAll("lern-status-reicht", "lern-status-knapp", "lern-status-nicht");
                LernplanStatus st = leer || m == null ? null : LernplanStatus.von(m);
                if (st == null) {
                    setText(leer || m == null ? null : "–");
                    setTooltip(null);
                    return;
                }
                setText(LernplanText.statusWort(st));
                getStyleClass().add(statusKlasse(st));
                setTooltip(TooltipFabrik.neu(LernplanText.moeglich(m.zielMin(), m.gesamtMin())));
            }
        });
        tabelle.getColumns().add(warn);
        tabelle.getColumns().add(modul);
        tabelle.getColumns().add(lp);
        tabelle.getColumns().add(pruefung);
        tabelle.getColumns().add(ziel);
        tabelle.getColumns().add(status);
        Formularbausteine.spaltenBreiten(tabelle);
        fest(pruefung, 105);
        fest(ziel, 125);
        fest(status, 120);
        Formularbausteine.kopfTooltip(ziel, LernplanText.stufenErklaerung());
        tabelle.getStyleClass().add("auswahl-tabelle");
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox leer = new VBox(4, Formularbausteine.beschriftung(LernplanText.OHNE_MODULE), ohneModuleErklaerung());
        leer.setAlignment(Pos.CENTER);
        platzhalterOhneModule = leer;
        VBox vergeben = new VBox(4, Formularbausteine.beschriftung(LernplanText.ALLE_VERGEBEN));
        vergeben.setAlignment(Pos.CENTER);
        platzhalterAlleVergeben = vergeben;
        tabelle.setPlaceholder(leer);
        tabelle.setFixedCellSize(32);
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                gewaehltesModul = neu.id();
                panelZeigen();
            }
        });
        // Doppelklick: das Formular "Prüfungsversuch bearbeiten" für den Versuch dieser Zeile
        tabelle.setRowFactory(t -> {
            TableRow<ModulErgebnis> zeile = new TableRow<>();
            zeile.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !zeile.isEmpty()) {
                    versuchBearbeiten(zeile.getItem());
                }
            });
            return zeile;
        });
        return tabelle;
    }

    private static String statusKlasse(LernplanStatus st) {
        return switch (st) {
            case REICHT -> "lern-status-reicht";
            case KNAPP -> "lern-status-knapp";
            case REICHT_NICHT -> "lern-status-nicht";
        };
    }

    /** Die Warnungen einer Zeile (⚠ nur bei Problem): fehlender Termin oder fehlende Stunden. */
    private List<String> warnungen(ModulErgebnis m) {
        LernplanStatus st = LernplanStatus.von(m);
        if (m.pruefung() == null) {
            return List.of(LernplanText.TERMIN_FEHLT_HINWEIS);
        }
        if (st == null || st == LernplanStatus.REICHT) {
            return List.of();
        }
        return List.of(LernplanText.problemSatz(m.name(), m.zielMin(), m.gesamtMin(), entwurf.ziel(m.id()), st == LernplanStatus.REICHT_NICHT));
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

    private void versuchBearbeiten(ModulErgebnis m) {
        LernplanService.PruefungInfo info = service.pruefungsInfo(profilId, entwurf, m.id());
        if (info != null) {
            versuchOeffner.accept(info.versuchId(), this::neuBerechnen);
        }
    }

    // ---------------------------------------------------------------- Rechnen und Panel

    /** Rechnet neu, füllt die Tabelle und zeigt das Panel (das gewählte Modul bleibt, sonst das erste Problem-Modul, sonst das erste). */
    private void neuBerechnen() {
        ergebnis = service.analyse(profilId, entwurf);
        ausschluesseZeigen();
        boolean vorher = laedt;
        laedt = true;
        tabelle.setItems(FXCollections.observableArrayList(ergebnis.module()));
        // Die Tabelle zeigt alle Module ohne eigene Leiste: Der Seitenrahmen scrollt, nie beide.
        double hoehe = 34 + 32 * Math.max(2, ergebnis.module().size());
        tabelle.setMinHeight(hoehe);
        tabelle.setPrefHeight(hoehe);
        tabelle.setMaxHeight(hoehe);
        panel.setPrefHeight(Math.max(hoehe, 330));
        ModulErgebnis wahl = ergebnis.module().stream().filter(m -> gewaehltesModul != null && m.id() == gewaehltesModul).findFirst()
                .orElseGet(() -> ergebnis.module().stream().filter(m -> {
                    LernplanStatus st = LernplanStatus.von(m);
                    return m.pruefung() == null || st == LernplanStatus.KNAPP || st == LernplanStatus.REICHT_NICHT;
                }).findFirst().orElse(ergebnis.module().isEmpty() ? null : ergebnis.module().get(0)));
        gewaehltesModul = wahl == null ? null : wahl.id();
        if (wahl != null) {
            tabelle.getSelectionModel().select(wahl);
        }
        laedt = vorher;
        panelZeigen();
        if (fuss != null) {
            schritteAktualisieren();
        }
    }

    /** "Plane zuerst im Planer einen Prüfungsversuch ...": der Link öffnet den Planer mit dem Semester dieses Lernplans. */
    private Node ohneModuleErklaerung() {
        return VerweisText.bauenMitKontext(LernplanText.ohneModuleErklaerung(entwurf.semester().nummer()), "optionen-erklaerung",
                (ziel, kontext) -> navigationKontext.accept(ziel, kontext));
    }

    /** Ruhige Zeile mit Info-Symbol unten in Schritt 1 und 2: Wo man Lerndauer, Abstände und Tageslimit ändert (Link zu den Optionen). */
    /** "Was bedeutet Rookie, Boss und Nerd? ›" als Link; das Popover nennt dieselbe Erklärung wie das ?-Symbol der Spalte "Ziel". */
    private Node stufenInfo() {
        return HilfeLink.erstellen(LernplanText.STUFEN_FRAGE, 340,
                () -> List.of(HilfeLink.satz(LernplanText.stufenErklaerung(), "rechnen-zeile")));
    }

    private Node optionenZeile() {
        Node text = VerweisText.bauenMitKontext(LernplanText.OPTIONEN_HINWEIS, "optionen-erklaerung", (ziel, kontext) -> navigationKontext.accept(ziel, kontext));
        return InfoHinweis.zeileMitInhalt(LernplanText.OPTIONEN_HINWEIS_TOOLTIP, text);
    }

    /** Module, die schon in einem anderen Lernplan sind: ruhige Zeilen unter der Tabelle, der Plan ist ein Link zur Lernplaner-Seite. */
    private void ausschluesseZeigen() {
        List<LernplanService.Ausschluss> ausgeschlossen = service.ausschluesse(profilId, entwurf);
        ausschlussZeilen.getChildren().clear();
        for (LernplanService.Ausschluss a : ausgeschlossen) {
            ausschlussZeilen.getChildren().add(VerweisText.bauen(LernplanText.schonImPlan(a.modul(), a.plan()), "lern-hinweis",
                    () -> planAusEntwurfOeffnen(a.planId()), a.plan()));
        }
        platzhalterAlleVergeben = alleVergebenPlatzhalter(ausgeschlossen);
        Formularbausteine.sichtbar(ausschlussZeilen, !ausgeschlossen.isEmpty());
        ((VBox) platzhalterOhneModule).getChildren().set(1, ohneModuleErklaerung()); // das Semester kann sich geändert haben
        tabelle.setPlaceholder(!ausgeschlossen.isEmpty() && ergebnis.module().isEmpty() ? platzhalterAlleVergeben : platzhalterOhneModule);
    }

    /** Leerzustand, wenn alle Module schon in Plänen liegen: Link zum Planer und je Plan ein Link zum Bearbeiten. */
    private Node alleVergebenPlatzhalter(List<LernplanService.Ausschluss> ausgeschlossen) {
        TextFlow plaene = new TextFlow(new Text(LernplanText.VERGEBEN_PLAENE));
        plaene.getChildren().get(0).getStyleClass().add("lern-hinweis");
        List<Long> gesehen = new ArrayList<>();
        for (LernplanService.Ausschluss a : ausgeschlossen) {
            if (gesehen.contains(a.planId())) {
                continue;
            }
            if (!gesehen.isEmpty()) {
                Text komma = new Text(", ");
                komma.getStyleClass().add("lern-hinweis");
                plaene.getChildren().add(komma);
            }
            gesehen.add(a.planId());
            plaene.getChildren().add(HilfeLink.aktion(a.plan(), () -> VerweisText.spaeter.accept(() -> planAusEntwurfOeffnen(a.planId()))));
        }
        VBox box = new VBox(4, Formularbausteine.beschriftung(LernplanText.ALLE_VERGEBEN),
                VerweisText.bauenMitKontext(LernplanText.vergebenPlaner(entwurf.semester().nummer()), "optionen-erklaerung",
                        (ziel, kontext) -> navigationKontext.accept(ziel, kontext)), plaene);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    /**
     * Klick auf einen Plan, der Module dieses Entwurfs hält: Ein neuer Plan wird als Entwurf zwischengespeichert und der Plan zum
     * Bearbeiten geöffnet (dort führt "Zurück zum vorherigen Lernplan" zum Entwurf); sonst gilt die übliche Rückfrage beim Verlassen.
     */
    private void planAusEntwurfOeffnen(Long planId) {
        if (entwurfSteuerung != null && entwurf.planId() == null) {
            entwurfSteuerung.speichern(this);
            ausgang = entwurf.kopie(); // der Stand ist zwischengespeichert: keine Rückfrage beim Wechsel
            planVomEntwurfOeffner.accept(planId, entwurfSteuerung.geoeffnetId());
        } else if (verlassenErlaubt()) {
            planOeffner.accept(planId);
        }
    }

    /** Zeigt oben den Knopf "Zurück zum vorherigen Lernplan"; er führt (nach der Rückfrage bei Änderungen) zum Entwurf. */
    void zurueckZumEntwurfSetzen(Runnable zumEntwurf) {
        Button zurueckKnopf = new Button(LernplanText.ZURUECK_ZUM_PLAN);
        zurueckKnopf.setOnAction(event -> {
            if (verlassenErlaubt()) {
                zumEntwurf.run();
            }
        });
        ((VBox) getTop()).getChildren().add(0, zurueckKnopf);
    }

    void planVomEntwurfOeffnerSetzen(BiConsumer<Long, Long> oeffner) {
        this.planVomEntwurfOeffner = oeffner;
    }

    private ModulErgebnis gewaehlt() {
        return ergebnis == null || gewaehltesModul == null ? null
                : ergebnis.module().stream().filter(m -> m.id() == gewaehltesModul).findFirst().orElse(null);
    }

    /** Das Panel rechts: Modul, Prüfung, Lernzeit, was möglich ist, Status; bei Problem der Satz und die Empfehlung. */
    private void panelZeigen() {
        VBox box = TrackerRechts.rahmen();
        ModulErgebnis m = gewaehlt();
        if (m == null) {
            box.getChildren().add(TrackerRechts.hinweis(LernplanText.PANEL_LEER));
            panel.zeige(box);
            return;
        }
        LernplanService.PruefungInfo info = service.pruefungsInfo(profilId, entwurf, m.id());
        Label name = Formularbausteine.ueberschrift(m.name());
        name.setWrapText(true);
        HBox kopf = new HBox(8, name);
        kopf.setAlignment(Pos.CENTER_LEFT);
        if (info != null && info.bereichName() != null) {
            kopf.getChildren().add(BereichsChip.neu(info.bereichName(), info.bereichFarbe()));
        }
        box.getChildren().add(kopf);
        LernplanStatus st = LernplanStatus.von(m);
        if (info != null) {
            box.getChildren().add(TrackerRechts.zeile(LernplanText.PANEL_PRUEFUNG,
                    LernplanText.pruefungText(info.datum(), info.versuchNr(), info.resttage())));
        }
        if (st == null) {
            box.getChildren().add(VerweisText.bauen(LernplanText.TERMIN_FEHLT_LINK, "lern-hinweis", navigation));
        } else {
            Lernstufe ziel = entwurf.ziel(m.id());
            box.getChildren().add(zielZeile(ziel));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.lernzeitFuer(ziel), LernplanText.stundenGanz(m.zielMin())));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.MOEGLICH, LernplanText.moeglichStunden(m.zielMin(), m.gesamtMin())));
            box.getChildren().add(TrackerRechts.zeile(LernplanText.PANEL_STATUS, LernplanText.statusWort(st), null, statusKlasse(st), false));
            if (st == LernplanStatus.REICHT) {
                box.getChildren().add(TrackerRechts.hinweis(LernplanText.PANEL_REICHT));
            } else {
                box.getChildren().add(HilfeLink.satz(LernplanText.fehltSatz(m.zielMin(), m.gesamtMin(), ziel, st == LernplanStatus.REICHT_NICHT),
                        st == LernplanStatus.REICHT_NICHT ? "lern-danger" : "lern-hinweis"));
                List<Node> hilfe = empfehlungen(m, ziel);
                box.getChildren().addAll(hilfe);
                if (hilfe.isEmpty()) {
                    box.getChildren().add(HilfeLink.satz(st == LernplanStatus.REICHT_NICHT ? LernplanText.PRUEFE_TERMIN : LernplanText.KEINE_HILFE, "lern-hinweis"));
                }
            }
        }
        Button bearbeiten = new Button(LernplanText.VERSUCH_BEARBEITEN);
        bearbeiten.setTooltip(TooltipFabrik.neu(LernplanText.VERSUCH_BEARBEITEN_TIPP));
        bearbeiten.setDisable(info == null);
        bearbeiten.setOnAction(event -> versuchBearbeiten(m));
        PanelFuss.setzen(box, bearbeiten);
        panel.zeige(box);
    }

    /** "Ziel ?   Boss" als Text: Geändert wird die Ziel-Stufe nur in der Tabelle (je Modul) oder oben für alle Module. */
    private Node zielZeile(Lernstufe ziel) {
        return TrackerRechts.zeile(LernplanText.PANEL_ZIEL, ziel.getAnzeigename(), null, null, false, LernplanText.stufenErklaerung());
    }

    private static StringConverter<Lernstufe> stufenConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(Lernstufe stufe) {
                return stufe == null ? "" : stufe.getAnzeigename();
            }

            @Override
            public Lernstufe fromString(String text) {
                return null;
            }
        };
    }

    /** EINE Empfehlung als Hauptknopf (die mit der größten Wirkung), darunter bei Bedarf eine weitere kleiner. */
    private List<Node> empfehlungen(ModulErgebnis m, Lernstufe ziel) {
        record Moeglich(Button knopf, LernplanService.Wirkung wirkung, boolean mitHilfe) { }
        List<Moeglich> liste = new ArrayList<>();
        LernplanService.Wirkung z = service.zielWirkung(profilId, entwurf, m.id());
        if (z != null) {
            Lernstufe tiefer = ziel == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE;
            Button k = new Button(LernplanText.zielEmpfehlung(tiefer, z.nachher(), z.reicht()));
            k.setTooltip(TooltipFabrik.neu(LernplanText.wirkung(z.vorher(), z.nachher())));
            k.setOnAction(event -> {
                entwurf.setZiel(m.id(), tiefer);
                neuBerechnen();
            });
            liste.add(new Moeglich(k, z, false));
        }
        LernplanService.Wirkung t = service.intensivWirkung(profilId, entwurf, m.id());
        if (t != null) {
            Button k = new Button(LernplanText.intensivEmpfehlung(t.nachher(), t.reicht()));
            k.setTooltip(TooltipFabrik.neu(LernplanText.wirkung(t.vorher(), t.nachher())));
            k.setOnAction(event -> {
                entwurf.intensivVerlaengern();
                neuBerechnen();
            });
            liste.add(new Moeglich(k, t, true));
        }
        // beste zuerst: erst die, nach der es reicht, dann die mit der höheren Abdeckung
        liste.sort((a, b) -> a.wirkung().reicht() != b.wirkung().reicht() ? (a.wirkung().reicht() ? -1 : 1)
                : Integer.compare(b.wirkung().nachher(), a.wirkung().nachher()));
        List<Node> knoepfe = new ArrayList<>();
        for (int i = 0; i < Math.min(2, liste.size()); i++) {
            if (i == 1 && liste.get(0).wirkung().reicht()) {
                break; // die Empfehlung allein reicht
            }
            Moeglich mo = liste.get(i);
            mo.knopf().setWrapText(true);
            mo.knopf().setMaxWidth(Double.MAX_VALUE);
            if (i == 0) {
                mo.knopf().getStyleClass().add("hauptknopf");
            } else {
                mo.knopf().setText(LernplanText.WEITERE + mo.knopf().getText());
            }
            Node zeile = mo.knopf();
            if (mo.mitHilfe()) {
                HBox hbox = new HBox(6, mo.knopf(), HilfeSymbol.neu(LernplanText.INTENSIV_ERKLAERT));
                hbox.setAlignment(Pos.CENTER_LEFT);
                HBox.setHgrow(mo.knopf(), Priority.ALWAYS);
                zeile = hbox;
            }
            knoepfe.add(zeile);
        }
        return knoepfe;
    }

    // ---------------------------------------------------------------- Verlassen

    boolean hatAenderungen() {
        return entwurf.veraendert(ausgang);
    }

    /** Mit Änderungen fragt der Dialog; "Speichern" legt den Plan an (wie "Plan speichern"), "Verwerfen" verlässt die Seite. */
    @Override
    public boolean verlassenErlaubt() {
        if (entwurfSteuerung != null && entwurf.planId() == null) {
            // Neuer Plan: "Zwischenspeichern?" statt "Änderungen speichern?" (der Plan entsteht erst mit "Plan speichern")
            return entwurfSteuerung.verlassen(this, hatAenderungen(), () -> ausgang = entwurf.kopie(), () -> ausgang = entwurf.kopie());
        }
        return FormularAuswahl.pruefen(this::hatAenderungen, () -> {
            String grund = hatModulMitTermin() ? sperrGrund(2) : LernplanText.WEITER_GRUND;
            if (grund != null) {
                Statusband.zeigen(MeldungBox.Typ.FEHLER, grund);
                return false;
            }
            return speichernAusfuehren();
        }, () -> ausgang = entwurf.kopie()).weiter();
    }

    // ---------------------------------------------------------------- Entwurf (Zwischenspeichern und Weitermachen)

    void entwurfSteuerungSetzen(EntwurfSteuerung steuerung) {
        this.entwurfSteuerung = steuerung;
    }

    @Override
    public de.studienplaner.service.EntwurfService.Art art() {
        return de.studienplaner.service.EntwurfService.Art.LERNPLAN;
    }

    /** Ein Entwurf je Semester. */
    @Override
    public String schluessel() {
        return String.valueOf(entwurf.semester().nummer());
    }

    @Override
    public int schritt() {
        return aktuell;
    }

    @Override
    public int schritteGesamt() {
        return LernplanText.SCHRITTE.size();
    }

    @Override
    public String beschreibung() {
        return entwurf.name() == null || entwurf.name().isBlank() ? "Lernplan " + entwurf.semester().text() : entwurf.name().strip();
    }

    @Override
    public String entwurfAlsText() {
        return de.studienplaner.service.EntwurfJson.schreiben(entwurf.alsDaten());
    }

    /**
     * Stellt Name, Semester, Planstart, Ziele, lernfreie Zeiten und die Gegenmaßnahmen wieder her und geht in den gespeicherten Schritt.
     * Die Analyse wird mit den aktuellen Daten neu gerechnet (Module, Kalender und Prüfungen können sich geändert haben).
     */
    @Override
    public void entwurfLaden(String daten, int schritt) {
        LernplanEntwurf geladen = LernplanEntwurf.aus(de.studienplaner.service.EntwurfJson.lesen(daten, LernplanEntwurf.Daten.class));
        entwurf.uebernehmenVon(geladen);
        laedt = true;
        nameVomNutzer = true;
        nameFeld.setText(entwurf.name());
        if (semesterBox.getItems().stream().noneMatch(w -> w.equals(entwurf.semester()))) {
            semesterBox.getItems().add(entwurf.semester());
        }
        semesterBox.setValue(entwurf.semester());
        KalenderFormular.datumSetzen(startFeld, entwurf.planStart());
        zielAlle.setValue(entwurf.zielStufe());
        lernfrei.clear();
        lernfreiZeilen.getChildren().clear();
        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            zeileEinfuegen(z.von(), z.bis(), false);
        }
        laedt = false;
        gewaehltesModul = null;
        neuBerechnen();
        ausgang = entwurf.kopie();
        int ziel = Math.max(0, Math.min(schritt, schritteGesamt() - 1));
        while (ziel > 0 && sperrGrund(ziel) != null) {
            ziel--;
        }
        zeigeSchritt(ziel);
    }

    /** Womit "Bearbeiten" in der Rückfrage den vorhandenen Plan öffnet. */
    void navigationMitKontextSetzen(BiConsumer<Navigationsziel, Object> navigationKontext) {
        this.navigationKontext = navigationKontext;
    }

    void planOeffnerSetzen(Consumer<Long> planOeffner) {
        this.planOeffner = planOeffner;
    }

    // ---------------------------------------------------------------- für Tests

    SchrittAnzeige schritteFuerTest() { return schritte; }
    void dialogeFuerTest(Dialoge d) { this.dialoge = d; }
    Node zusammenfassungFuerTest() { return zusammenfassung; }
    TableView<UebersichtZeile> uebersichtFuerTest() { return uebersicht; }
    TableView<ModulErgebnis> tabelleFuerTest() { return tabelle; }
    VBox ausschlussFuerTest() { return ausschlussZeilen; }
    TrackerRechts panelFuerTest() { return panel; }
    VBox lernfreiFuerTest() { return lernfreiZeilen; }
    LernplanEntwurf entwurfFuerTest() { return entwurf; }
    LernplanAnalyse.Ergebnis ergebnisFuerTest() { return ergebnis; }
    ImportFuss.Knoepfe fussFuerTest() { return fuss; }
    int schrittFuerTest() { return aktuell; }
    LernplanWochenplanAnsicht wochenplanFuerTest() { return wochenplanAnsicht; }
    TextField nameFeldFuerTest() { return nameFeld; }
    ComboBox<Lernstufe> zielAlleFuerTest() { return zielAlle; }
    Long gewaehltFuerTest() { return gewaehltesModul; }
    void doppelklickFuerTest(ModulErgebnis m) { versuchBearbeiten(m); }
}
