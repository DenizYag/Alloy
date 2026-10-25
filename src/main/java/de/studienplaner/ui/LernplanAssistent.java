package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanSemester;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanStatus;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.LernplanWochenplan;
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
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Der Ablauf "Neuer Lernplan": 1 Module, 2 Wochenplan, 3 Speichern. Schritt 1 fragt, für welches Semester geplant wird (Auswahl statt
 * Freitext), und zeigt je Modul mit Prüfung ein Wort: Reicht, Knapp, Reicht nicht. Nur bei Problemen steht darunter ein Satz mit
 * höchstens zwei Knöpfen. Alle Zahlen und Texte kommen aus {@link LernplanService} und {@link LernplanText}; die Seite rechnet nichts.
 * Der Entwurf lebt im Speicher; Verlassen mit Änderungen fragt über den AenderungenDialog.
 */
final class LernplanAssistent extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LernplanService service;
    private final Long profilId;
    private final Runnable zurueck;
    private final Runnable zuKlausuren;
    private final LernplanEntwurf entwurf;
    private LernplanEntwurf ausgang;
    private final SchrittAnzeige schritte = new SchrittAnzeige(LernplanText.SCHRITTE.size(), this::geheZu);
    private final TableView<ModulErgebnis> tabelle = new TableView<>();
    private final VBox probleme = new VBox(8);
    private final VBox schritt1 = new VBox(14);
    private final VBox inhalt = new VBox();
    private ImportFuss.Knoepfe fuss;
    private int aktuell;
    private boolean laedt;
    private boolean nameVomNutzer;
    private TextField nameFeld;
    private LernplanAnalyse.Ergebnis ergebnis;
    private LernplanWochenplanAnsicht wochenplanAnsicht;
    private Node zusammenfassung;

    /** Die Frage, wenn es für das Semester schon einen Plan gibt (in Tests austauschbar). */
    enum Konflikt { ERSETZEN, ZUSAETZLICH, ABBRECHEN }

    interface Dialoge {
        Konflikt konflikt(String semester);
    }

    /** Der echte Dialog: drei Knöpfe, "Abbrechen" ist die Voreinstellung. */
    private static Konflikt konfliktDialog(String semester) {
        javafx.scene.control.ButtonType ersetzen = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_ERSETZEN,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType zusaetzlich = new javafx.scene.control.ButtonType(LernplanText.KONFLIKT_ZUSAETZLICH,
                javafx.scene.control.ButtonBar.ButtonData.OTHER);
        javafx.scene.control.ButtonType abbrechen = new javafx.scene.control.ButtonType("Abbrechen",
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        javafx.scene.control.Alert dialog = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                LernplanText.konfliktText(semester), ersetzen, zusaetzlich, abbrechen);
        dialog.setTitle(LernplanText.KONFLIKT_TITEL);
        dialog.setHeaderText(null);
        dialog.getDialogPane().lookupButton(abbrechen).requestFocus();
        java.util.Optional<javafx.scene.control.ButtonType> antwort = dialog.showAndWait();
        return antwort.filter(a -> a == ersetzen).map(a -> Konflikt.ERSETZEN)
                .orElseGet(() -> antwort.filter(a -> a == zusaetzlich).map(a -> Konflikt.ZUSAETZLICH).orElse(Konflikt.ABBRECHEN));
    }

    private Dialoge dialoge = LernplanAssistent::konfliktDialog;

    LernplanAssistent(LernplanService service, Long profilId, Runnable zurueck, Runnable zuKlausuren) {
        this(service, profilId, null, zurueck, zuKlausuren);
    }

    /** @param planId die Nummer eines gespeicherten Plans zum Bearbeiten; null = neuer Plan */
    LernplanAssistent(LernplanService service, Long profilId, Long planId, Runnable zurueck, Runnable zuKlausuren) {
        this.service = service;
        this.profilId = profilId;
        this.zurueck = zurueck;
        this.zuKlausuren = zuKlausuren;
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

        schritt1.getChildren().addAll(einstellungen(), tabelleAufbauen(), probleme);
        schritt1.setPadding(new Insets(8, 15, 15, 15));
        inhalt.getChildren().add(schritt1);
        setCenter(inhalt);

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
        java.time.LocalDate erste = LernplanWochenplan.ersteWoche(entwurf.planStart(), service.heute());
        java.time.LocalDate letzte = LernplanWochenplan.letzteWoche(erste, ergebnis.einheiten(), ergebnis.module());
        LernplanWochenplanAnsicht ansicht = new LernplanWochenplanAnsicht(ergebnis, service.anzeigeNamen(profilId),
                service.belegteTermine(profilId, erste, letzte.plusDays(6)), service.heute(), entwurf.planStart(), () -> {
                    neuBerechnen();
                    inhalt.getChildren().setAll(wochenplan());
                });
        ansicht.setPadding(new Insets(8, 15, 15, 15));
        wochenplanAnsicht = ansicht;
        return ansicht;
    }

    /** Schritt 3: ein Satz, was passiert; "Plan speichern" steht im Fuß. */
    private Node speichernSeite() {
        VBox box = new VBox(10, Formularbausteine.ueberschrift(LernplanText.SPEICHERN_TITEL),
                HilfeLink.satz(service.zusammenfassung(profilId, entwurf), "optionen-erklaerung"));
        if (entwurf.planId() != null) {
            box.getChildren().add(HilfeLink.satz(LernplanText.BEARBEITEN_HINWEIS, "optionen-erklaerung"));
        }
        box.setPadding(new Insets(8, 15, 15, 15));
        zusammenfassung = box;
        return box;
    }

    /** Speichert und geht zurück zur Seite Lernplaner. */
    private void speichern() {
        if (speichernAusfuehren()) {
            zurueck.run();
        }
    }

    /** Speichert den Plan (mit der Rückfrage, wenn es für das Semester schon einen gibt); true = gespeichert. */
    private boolean speichernAusfuehren() {
        Long ersetze = null;
        if (entwurf.planId() == null) {
            var vorhanden = service.planFuerSemester(profilId, entwurf.semester().nummer(), null);
            if (vorhanden.isPresent()) {
                Konflikt antwort = dialoge.konflikt(entwurf.semester().text());
                if (antwort == Konflikt.ABBRECHEN) {
                    return false;
                }
                ersetze = antwort == Konflikt.ERSETZEN ? vorhanden.get().id() : null;
            }
        }
        try {
            service.speichern(profilId, entwurf, ersetze);
        } catch (RuntimeException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage() == null ? "Der Lernplan konnte nicht gespeichert werden."
                    : fehler.getMessage());
            return false;
        }
        boolean bearbeitet = entwurf.planId() != null;
        ausgang = entwurf.kopie();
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
                neuBerechnen();
            }
        });
        DatePicker start = datum(entwurf.planStart());
        start.valueProperty().addListener((o, alt, neu) -> {
            if (neu != null && !laedt) {
                entwurf.setPlanStart(neu);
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

        HBox zeile = new HBox(12, feld(LernplanText.FELD_SEMESTER, LernplanText.TIPP_SEMESTER, semester),
                feld(LernplanText.FELD_NAME, LernplanText.TIPP_NAME, nameFeld),
                feld(LernplanText.FELD_PLANSTART, LernplanText.TIPP_PLANSTART, start));
        HBox pausenZeile = new HBox(12, feld(LernplanText.FELD_PAUSE_VON, LernplanText.TIPP_PAUSE, von),
                feld(LernplanText.FELD_PAUSE_BIS, LernplanText.TIPP_PAUSE, bis));
        pausenZeile.setPadding(new Insets(6, 0, 0, 0));
        TitledPane pausen = new TitledPane(LernplanText.PAUSEN_TITEL, pausenZeile);
        pausen.setExpanded(false);
        pausen.getStyleClass().add("lern-pausen");
        return new VBox(8, zeile, pausen);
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
                box.setTooltip(TooltipFabrik.neu(LernplanText.TIPP_ZIEL));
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
                getStyleClass().add(switch (st) {
                    case REICHT -> "lern-status-reicht";
                    case KNAPP -> "lern-status-knapp";
                    case REICHT_NICHT -> "lern-status-nicht";
                });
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
        tabelle.getStyleClass().add("auswahl-tabelle");
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox leer = new VBox(4, Formularbausteine.beschriftung(LernplanText.OHNE_MODULE),
                HilfeLink.satz(LernplanText.OHNE_MODULE_ERKLAERUNG, "optionen-erklaerung"));
        leer.setAlignment(javafx.geometry.Pos.CENTER);
        tabelle.setPlaceholder(leer);
        tabelle.setFixedCellSize(32);
        return tabelle;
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
        return List.of(satz(m, st));
    }

    private String satz(ModulErgebnis m, LernplanStatus st) {
        return LernplanText.problemSatz(m.name(), m.zielMin(), m.gesamtMin(), entwurf.ziel(m.id()), st == LernplanStatus.REICHT_NICHT);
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

    // ---------------------------------------------------------------- Probleme

    /** Rechnet neu und füllt Tabelle und Problemsätze. */
    private void neuBerechnen() {
        ergebnis = service.analyse(profilId, entwurf);
        boolean vorher = laedt;
        laedt = true;
        tabelle.setItems(FXCollections.observableArrayList(ergebnis.module()));
        laedt = vorher;
        // Die Tabelle zeigt alle Module ohne eigene Leiste: Der Seitenrahmen scrollt, nie beide.
        double hoehe = 34 + 32 * Math.max(2, ergebnis.module().size());
        tabelle.setMinHeight(hoehe);
        tabelle.setPrefHeight(hoehe);
        tabelle.setMaxHeight(hoehe);

        probleme.getChildren().clear();
        boolean ohneProblem = true;
        for (ModulErgebnis m : ergebnis.module()) {
            if (m.pruefung() == null) {
                probleme.getChildren().add(terminFehlt(m));
                ohneProblem = false;
                continue;
            }
            LernplanStatus st = LernplanStatus.von(m);
            if (st == LernplanStatus.KNAPP || st == LernplanStatus.REICHT_NICHT) {
                probleme.getChildren().add(problem(m, st));
                ohneProblem = false;
            }
        }
        if (ohneProblem && hatModulMitTermin()) {
            probleme.getChildren().add(HilfeLink.satz(LernplanText.ALLE_REICHEN, "lern-hinweis"));
        }
        if (fuss != null) {
            schritteAktualisieren();
        }
    }

    private Node terminFehlt(ModulErgebnis m) {
        Label satz = HilfeLink.satz(LernplanText.terminFehltZeile(m.name()), "lern-hinweis");
        FlowPane zeile = new FlowPane(8, 4, satz, HilfeLink.aktion(LernplanText.LINK_KLAUSUREN, zuKlausuren));
        zeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return zeile;
    }

    /** Ein Satz mit höchstens zwei Knöpfen: Ziel senken und mehr Tage vor der Klausur. */
    private Node problem(ModulErgebnis m, LernplanStatus st) {
        Label satz = HilfeLink.satz("⚠ " + satz(m, st), st == LernplanStatus.REICHT_NICHT ? "lern-danger" : "lern-hinweis");
        FlowPane knoepfe = new FlowPane(8, 6);
        LernplanService.Wirkung ziel = service.zielWirkung(profilId, entwurf, m.id());
        if (ziel != null) {
            Lernstufe tiefer = entwurf.ziel(m.id()) == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE;
            Button senken = new Button(LernplanText.zielSenken(tiefer));
            senken.setTooltip(TooltipFabrik.neu(LernplanText.wirkung(ziel.vorher(), ziel.nachher())));
            senken.setOnAction(event -> {
                entwurf.setZiel(m.id(), tiefer);
                neuBerechnen();
            });
            knoepfe.getChildren().add(senken);
        }
        LernplanService.Wirkung tage = service.intensivWirkung(profilId, entwurf, m.id());
        if (tage != null) {
            Button mehr = new Button(LernplanText.MEHR_TAGE);
            mehr.setTooltip(TooltipFabrik.neu(LernplanText.wirkung(tage.vorher(), tage.nachher()) + ". " + LernplanText.WIRKUNG_ALLE_MODULE));
            mehr.setOnAction(event -> {
                entwurf.intensivVerlaengern();
                neuBerechnen();
            });
            knoepfe.getChildren().add(new HBox(8, mehr, HilfeLink.erstellen(LernplanText.LINK_INTENSIV, 360,
                    () -> List.of(HilfeLink.satz(LernplanText.LINK_INTENSIV_TEXT, "optionen-erklaerung")))));
        }
        return new VBox(4, satz, knoepfe);
    }

    // ---------------------------------------------------------------- Verlassen

    boolean hatAenderungen() {
        return entwurf.veraendert(ausgang);
    }

    /** Mit Änderungen fragt der Dialog; "Speichern" legt den Plan an (wie "Plan speichern"), "Verwerfen" verlässt die Seite. */
    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(this::hatAenderungen, () -> {
            String grund = hatModulMitTermin() ? sperrGrund(2) : LernplanText.WEITER_GRUND;
            if (grund != null) {
                Statusband.zeigen(MeldungBox.Typ.FEHLER, grund);
                return false;
            }
            return speichernAusfuehren();
        }, () -> ausgang = entwurf.kopie()).weiter();
    }

    // ---------------------------------------------------------------- für Tests

    SchrittAnzeige schritteFuerTest() { return schritte; }
    void dialogeFuerTest(Dialoge d) { this.dialoge = d; }
    Node zusammenfassungFuerTest() { return zusammenfassung; }
    TableView<ModulErgebnis> tabelleFuerTest() { return tabelle; }
    VBox problemeFuerTest() { return probleme; }
    LernplanEntwurf entwurfFuerTest() { return entwurf; }
    LernplanAnalyse.Ergebnis ergebnisFuerTest() { return ergebnis; }
    ImportFuss.Knoepfe fussFuerTest() { return fuss; }
    int schrittFuerTest() { return aktuell; }
    LernplanWochenplanAnsicht wochenplanFuerTest() { return wochenplanAnsicht; }
    TextField nameFeldFuerTest() { return nameFeld; }
}
