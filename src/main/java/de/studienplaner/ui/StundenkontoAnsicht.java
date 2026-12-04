package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.BuchungZeile;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.KontoBalken;
import de.studienplaner.service.StandardDatum;
import de.studienplaner.service.StundenkontoAuswahl;
import de.studienplaner.service.StundenkontoAuswahl.Eintrag;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.Stundenkonto.Monat;
import de.studienplaner.service.WarnFeld;
import de.studienplaner.service.Warnung;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;
import static de.studienplaner.ui.Formularbausteine.aktionsSpalte;
import static de.studienplaner.ui.Formularbausteine.spalte;

/**
 * Der Tab "Stundenkonto" der Seite Arbeit (Familie "Formular teilt Platz mit rechter Seite", rechts 320 px):
 * <ul>
 *   <li>Oben die Auswahl des Job-Profils (nur Job-Profile mit vereinbarten Stunden pro Woche; der erste Eintrag ist der
 *       nicht wählbare Platzhalter "Wähle ein Job-Profil", die Wahl bleibt bis zum Schließen der App) und "Buchung hinzufügen".
 *       Ohne Wahl steht nur der Hinweis; danach erscheinen Karte, Diagramm und Tabelle.</li>
 *   <li>Die Statuskarte ({@link StundenkontoKarte}) und darunter das Mini-Balkendiagramm ({@link StundenkontoDiagramm}).</li>
 *   <li>Die Tabelle der Monate in fünf fachlichen Spalten (⚠ zuerst, dann Monat | Vereinbart | Angerechnet | Differenz | Stand),
 *       der laufende Monat oben ("Oktober 2026 (läuft)", Prognose inklusive der geplanten Einsätze), danach die
 *       abgeschlossenen Monate, neueste zuerst. Der laufende Monat ist beim Öffnen vorgewählt; rechts stehen nur die Buchungen
 *       des gewählten Monats (Datum, Grund, Stunden, Kommentar, ✎, ✕) und der Knopf "Buchung hinzufügen".</li>
 *   <li>Unter der Tabelle zwei Tipp-Zeilen mit ⓘ.</li>
 *   <li>Ohne ein Job-Profil mit vereinbarten Stunden steht mittig eine Erklärung mit dem Knopf "Job-Profil einrichten".</li>
 * </ul>
 * Das Bearbeiten einer Buchung hängt an der Auswahl des Monats (FormularAuswahl): ein anderer Monat oder aufgehobene Auswahl
 * beendet es, bei Änderungen erst die Rückfrage "Änderungen speichern?". Alle Zahlen kommen fertig aus dem JobService.
 */
final class StundenkontoAnsicht extends HBox {

    private final JobService service;
    private final Long studiengangId;
    private final Runnable jobProfilEinrichten;

    private final ComboBox<Eintrag> jobAuswahl = new ComboBox<>();
    private final Button buchungKnopf = new Button(AnsichtText.BUCHUNG_HINZUFUEGEN);
    private final VBox kopfzeile = new VBox(8);
    private final StundenkontoDiagramm diagramm = new StundenkontoDiagramm();
    private final VBox kontoBereich = new VBox(10);
    private final VBox platzhalter = new VBox();
    private final TableView<Monat> tabelle = new TableView<>();
    private final TrackerRechts rechts = new TrackerRechts();
    private final VBox links = new VBox(10);
    private final VBox leer = new VBox(12);

    private Stundenkonto.Ergebnis konto;
    // Das offene Formular (neue oder bearbeitete Buchung) und der Monat, an dem es hängt (null = Neu ohne Monat).
    private TrackerFormular formular;
    private YearMonth formularMonat;
    // true, solange das Programm selbst die Auswahl der Tabelle ändert (der Listener soll dann nichts tun).
    private boolean ignoriere;

    /** @param jobProfilEinrichten "Job-Profil einrichten": wechselt in den Tab "Job-Profile" */
    StundenkontoAnsicht(JobService service, Long studiengangId, Runnable jobProfilEinrichten) {
        super(10);
        this.service = service;
        this.studiengangId = studiengangId;
        this.jobProfilEinrichten = jobProfilEinrichten;

        jobAuswahl.setConverter(new StringConverter<>() {
            @Override
            public String toString(Eintrag wahl) {
                return wahl == null ? "" : wahl.name();
            }

            @Override
            public Eintrag fromString(String text) {
                return null;
            }
        });
        // Der Platzhalter "Wähle ein Job-Profil" steht oben, ist grau und nicht wählbar.
        jobAuswahl.setCellFactory(liste -> platzhalterZelle());
        jobAuswahl.setButtonCell(platzhalterZelle());
        jobAuswahl.setPrefWidth(220);
        jobAuswahl.valueProperty().addListener((o, alt, neu) -> jobGeaendert(alt, neu));
        buchungKnopf.setOnAction(event -> buchungHinzufuegen());
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox leiste = new HBox(10, new Label(AnsichtText.JOB_PROFIL), jobAuswahl, abstand, buchungKnopf);
        leiste.setAlignment(Pos.CENTER_LEFT);

        tabelleEinrichten();
        tabelle.getStyleClass().add("stundenkonto-tabelle");
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        // Zwei Tipp-Zeilen mit ⓘ unter der Tabelle (wie bei den anderen Tabellen), nie mitten darüber.
        VBox tipps = new VBox(2, InfoHinweis.tippZeile(Sprache.t("Stundenkonto = alle gearbeiteten Stunden minus alle vereinbarten Stunden, "
                + "seit dem Start des Jobs.", "Hour balance = all hours worked minus all agreed hours, "
                + "since the start of the job.")), InfoHinweis.tippZeile(StundenkontoBlock.HINWEIS));
        kontoBereich.getChildren().addAll(kopfzeile, tabelle, tipps);
        VBox.setVgrow(kontoBereich, Priority.ALWAYS);
        Label platzhalterText = new Label(AnsichtText.WAEHLE_EIN_JOB_PROFIL_UM);
        platzhalterText.getStyleClass().add("leer-hinweis");
        platzhalter.getChildren().add(platzhalterText);
        platzhalter.setAlignment(Pos.CENTER);
        VBox.setVgrow(platzhalter, Priority.ALWAYS);
        links.getChildren().addAll(leiste, platzhalter);
        HBox.setHgrow(links, Priority.ALWAYS);

        Label erklaerung = new Label(AnsichtText.KEIN_STUNDENKONTO);
        erklaerung.setWrapText(true);
        erklaerung.setMaxWidth(420);
        erklaerung.getStyleClass().add("leer-hinweis");
        Button einrichten = new Button(AnsichtText.JOB_PROFIL_EINRICHTEN);
        einrichten.setOnAction(event -> jobProfilEinrichten.run());
        leer.setAlignment(Pos.CENTER);
        leer.getChildren().addAll(erklaerung, einrichten);
        HBox.setHgrow(leer, Priority.ALWAYS);
        aktualisieren();
    }

    /** Zelle der Auswahl: der Platzhalter ist grau, kursiv und nicht wählbar. */
    private static ListCell<Eintrag> platzhalterZelle() {
        return Formularbausteine.platzhalterZelle(Eintrag::name, eintrag -> !eintrag.waehlbar(), false);
    }

    // ---------- Tabelle der Monate ----------

    private static void fest(TableColumn<Monat, ?> spalte, double breite) {
        spalte.setMinWidth(breite);
        spalte.setPrefWidth(breite);
        spalte.setMaxWidth(breite);
    }

    private static List<Warnung> warnungen(Monat m) {
        String text = Stundenkonto.warnung(m);
        return text == null ? List.of() : List.of(new Warnung(WarnFeld.IST, text));
    }

    /** Eine Zelle mit Text; Saldo und Konto bekommen Vorzeichen und Farbe, der laufende Monat "≈" und einen Tooltip. */
    private static final String MONAT_LAEUFT = Sprache.t("Prognose bis Monatsende, inklusive der geplanten Einsätze.", "Forecast until month end, including the planned shifts.");

    /** Ein Wert mit Vorzeichen und Farbe in einer Zelle ("+2,50 h" gedämpft grün, "−3,00 h" gedämpft rot, 0 neutral). */
    private TableColumn<Monat, Monat> vorzeichenSpalte(String titel, String kopfHinweis,
                                                       java.util.function.Function<Monat, Integer> wert, double breite) {
        TableColumn<Monat, Monat> spalte = spalte(titel, m -> m);
        fest(spalte, breite);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Monat m, boolean leerZelle) {
                super.updateItem(m, leerZelle);
                getStyleClass().removeAll("konto-plus", "konto-minus", "konto-null");
                setTooltip(null);
                if (leerZelle || m == null) {
                    setText(null);
                    return;
                }
                int minuten = wert.apply(m);
                setText(Stundenkonto.vorzeichenText(minuten));
                getStyleClass().add(switch (Stundenkonto.vorzeichen(minuten)) {
                    case PLUS -> "konto-plus";
                    case MINUS -> "konto-minus";
                    case NULL -> "konto-null";
                });
                if (m.laufend()) {
                    setTooltip(TooltipFabrik.geteilt(MONAT_LAEUFT));
                }
            }
        });
        spalte.getProperties().put("ausrichtung", "rechts");
        Formularbausteine.kopfTooltip(spalte, kopfHinweis);
        return spalte;
    }

    /** Vereinbart = das Soll des Monats; im ersten und letzten Monat der Beschäftigung steht der graue Zusatz "anteilig". */
    private TableColumn<Monat, Monat> vereinbartSpalte() {
        TableColumn<Monat, Monat> spalte = spalte(Sprache.t("Vereinbart", "Agreed"), m -> m);
        fest(spalte, 130);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Monat m, boolean leerZelle) {
                super.updateItem(m, leerZelle);
                setTooltip(null);
                setGraphic(null);
                if (leerZelle || m == null) {
                    setText(null);
                    return;
                }
                setText(Stundenkonto.stundenText(m.sollMinuten()));
                if (m.anteil() != null) {
                    Label zusatz = new Label(AnsichtText.ANTEILIG);
                    zusatz.getStyleClass().add("zusatz");
                    setGraphic(zusatz);
                    setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
                    setGraphicTextGap(4);
                    setTooltip(TooltipFabrik.geteilt(m.anteil().text()));
                } else {
                    setContentDisplay(javafx.scene.control.ContentDisplay.TEXT_ONLY);
                }
            }
        });
        spalte.getProperties().put("ausrichtung", "rechts");
        Formularbausteine.kopfTooltip(spalte, Sprache.t("Vereinbart = vereinbarte Stunden pro Woche × Wochen pro Monat; im ersten und "
                + "letzten Monat anteilig nach Tagen", "Agreed = agreed hours per week × weeks per month; in the first and "
                + "last month pro rata by days"));
        return spalte;
    }

    /**
     * Angerechnet = gearbeitete Stunden + Gutschriften. Im laufenden Monat zählen die geplanten Einsätze bis Monatsende dazu
     * (kleiner grauer Zusatz "inkl. 5,93 h geplant"); der Tooltip zeigt die Aufteilung.
     */
    private TableColumn<Monat, Monat> angerechnetSpalte() {
        TableColumn<Monat, Monat> spalte = spalte(Sprache.t("Angerechnet", "Credited"), m -> m);
        fest(spalte, 210);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Monat m, boolean leerZelle) {
                super.updateItem(m, leerZelle);
                setTooltip(null);
                setGraphic(null);
                if (leerZelle || m == null) {
                    setText(null);
                    return;
                }
                setText(Stundenkonto.stundenText(m.angerechnetMinuten()));
                setTooltip(TooltipFabrik.geteilt(m.angerechnetText()));
                if (m.laufend()) {
                    Label zusatz = new Label(AnsichtText.inklGeplant(Stundenkonto.stundenText(m.geplantMinuten())));
                    zusatz.getStyleClass().add("zusatz");
                    setGraphic(zusatz);
                    setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
                    setGraphicTextGap(4);
                } else {
                    setContentDisplay(javafx.scene.control.ContentDisplay.TEXT_ONLY);
                }
            }
        });
        spalte.getProperties().put("ausrichtung", "rechts");
        Formularbausteine.kopfTooltip(spalte, Sprache.t("Angerechnet = gearbeitete Stunden + Gutschriften (Buchungen und Krank-Einsätze); "
                + "im laufenden Monat dazu die geplanten Einsätze bis Monatsende", "Credited = hours worked + credits (entries and sick shifts); "
                + "in the current month plus the planned shifts until month end"));
        return spalte;
    }

    private void tabelleEinrichten() {
        tabelle.getColumns().add(Formularbausteine.warnSpalteMitFeld(StundenkontoAnsicht::warnungen));
        TableColumn<Monat, Monat> monat = spalte(Sprache.t("Monat", "Month"), m -> m);
        monat.setMinWidth(150);
        monat.setPrefWidth(190);
        monat.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Monat m, boolean leerZelle) {
                super.updateItem(m, leerZelle);
                setTooltip(null);
                getStyleClass().remove("monat-laeuft");
                if (leerZelle || m == null) {
                    setText(null);
                    return;
                }
                setText(ArbeitRechnung.monatText(m.monat()) + (m.laufend() ? Sprache.t(" (läuft)", " (ongoing)") : ""));
                if (m.laufend()) {
                    getStyleClass().add("monat-laeuft");
                }
                if (m.laufend()) {
                    setTooltip(TooltipFabrik.geteilt(MONAT_LAEUFT));
                }
            }
        });
        tabelle.getColumns().add(monat);
        tabelle.getColumns().add(vereinbartSpalte());
        tabelle.getColumns().add(angerechnetSpalte());
        tabelle.getColumns().add(vorzeichenSpalte(Sprache.t("Differenz", "Difference"),
                Sprache.t("Differenz = Angerechnet − Vereinbart", "Difference = Credited − Agreed"),
                Monat::differenzMinuten, 105));
        tabelle.getColumns().add(vorzeichenSpalte(Sprache.t("Stand", "Balance"), Sprache.t("Stand = Startsaldo + alle Differenzen bis einschließlich dieses "
                + "Monats; im laufenden Monat der voraussichtliche Stand zum Monatsende", "Balance = opening balance + all differences up to and including this "
                + "month; in the current month the expected balance at month end"), Monat::kontoMinuten, 105));
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(tabelle);
        Formularbausteine.warnFelder(tabelle, StundenkontoAnsicht::warnungen);
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEIN_MONAT_SEIT_DEM));
        tabelle.setRowFactory(t -> {
            TableRow<Monat> zeile = new TableRow<>();
            Formularbausteine.warnZeile(zeile, m -> warnungen(m).stream().map(Warnung::text).toList());
            return zeile;
        });
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> auswahlGeaendert(neu));
    }

    // ---------- Laden ----------

    private Long gewaehlterJob() {
        Eintrag wahl = jobAuswahl.getValue();
        return wahl == null ? null : wahl.id();
    }

    private YearMonth gewaehlterMonat() {
        Monat m = tabelle.getSelectionModel().getSelectedItem();
        return m == null ? null : m.monat();
    }

    /** Lädt Job-Profile und Konto neu; Job-Profil und Monat bleiben gewählt, solange es sie noch gibt. */
    void aktualisieren() {
        Long vorher = gewaehlterJob();
        YearMonth vorherMonat = gewaehlterMonat();
        List<JobZeile> jobs = service.jobsListe(studiengangId).stream().filter(JobZeile::hatStundenkonto).toList();
        ignoriere = true;
        try {
            jobAuswahl.getItems().setAll(StundenkontoAuswahl.eintraege(
                    jobs.stream().map(j -> new Eintrag(j.id(), j.name())).toList()));
            // Die bisherige Wahl bleibt; sonst die gemerkte (auch nach einem Wechsel des Tabs), sonst der Platzhalter
            Eintrag neueWahl = vorher == null ? StundenkontoAuswahl.start(studiengangId, jobAuswahl.getItems())
                    : jobAuswahl.getItems().stream().filter(w -> vorher.equals(w.id())).findFirst()
                    .orElse(StundenkontoAuswahl.PLATZHALTER);
            jobAuswahl.setValue(neueWahl);
            kontoLaden(vorherMonat);
        } finally {
            ignoriere = false;
        }
        getChildren().setAll(jobs.isEmpty() ? List.<Node>of(leer) : List.<Node>of(links, rechts));
        kopfAktualisieren();
        if (formular == null) {
            rechtsAktualisieren();
        }
    }

    /** Wählt ein Job-Profil ("Zum Stundenkonto ›" im Tab Job-Profile). */
    void jobWaehlen(Long jobId) {
        aktualisieren();
        jobAuswahl.getItems().stream().filter(w -> jobId.equals(w.id())).findFirst().ifPresent(jobAuswahl::setValue);
    }

    private void kontoLaden(YearMonth auswahl) {
        Long jobId = gewaehlterJob();
        konto = jobId == null ? null : service.stundenkonto(jobId);
        tabelle.getItems().setAll(konto == null ? List.of() : konto.monate());
        tabelle.getSelectionModel().clearSelection();
        if (auswahl != null) {
            tabelle.getItems().stream().filter(m -> m.monat().equals(auswahl)).findFirst()
                    .ifPresent(tabelle.getSelectionModel()::select);
        }
        // Ohne bisherige Wahl ist der laufende Monat vorgewählt (sonst der neueste): Das rechte Feld ist nie leer.
        if (tabelle.getSelectionModel().isEmpty() && !tabelle.getItems().isEmpty()) {
            tabelle.getSelectionModel().select(0);
        }
    }

    /** Das Job-Profil wurde gewechselt: Ein offenes Formular fragt vorher bei Änderungen; sonst lädt das Konto. */
    private void jobGeaendert(Eintrag alt, Eintrag neu) {
        if (ignoriere) {
            return;
        }
        if (formular != null && !aenderungenOk()) {
            ignoriere = true;
            jobAuswahl.setValue(alt);
            ignoriere = false;
            return;
        }
        formular = null;
        formularMonat = null;
        StundenkontoAuswahl.merken(studiengangId, neu);
        ignoriere = true;
        try {
            kontoLaden(null);
        } finally {
            ignoriere = false;
        }
        kopfAktualisieren();
        rechtsAktualisieren();
    }

    // ---------- Kopfzeile ----------

    private void kopfAktualisieren() {
        kopfzeile.getChildren().clear();
        buchungKnopf.setDisable(konto == null);
        // Ohne gewähltes Job-Profil steht nur der ruhige Hinweis; Karte, Diagramm und Tabelle erscheinen erst nach der Wahl.
        links.getChildren().set(1, konto == null ? platzhalter : kontoBereich);
        if (konto == null) {
            return;
        }
        diagramm.zeigen(KontoBalken.berechnen(konto.monate()));
        kopfzeile.getChildren().addAll(new StundenkontoKarte(konto, YearMonth.from(service.heute())), diagramm);
    }

    // ---------- Rechtes Feld ----------

    /** Ohne Formular: ohne Auswahl der Hinweis, mit Auswahl die Buchungen des Monats. */
    private void rechtsAktualisieren() {
        VBox box = TrackerRechts.rahmen();
        YearMonth monat = gewaehlterMonat();
        if (gewaehlterJob() == null) {
            box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Wähle zuerst ein Job-Profil.", "Choose a job profile first.")));
            rechts.zeige(box);
            return;
        }
        if (monat == null) {
            // Noch kein Monat seit dem Beginn der Beschäftigung
            box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Sobald es einen Monat gibt, stehen hier seine Buchungen.", "As soon as there is a month, its entries appear here.")));
            rechts.zeige(box);
            return;
        }
        VBox erster = abschnittskopf(Sprache.t("Buchungen · ", "Entries · ") +ArbeitRechnung.monatText(monat));
        erster.setPadding(new Insets(0, 0, 6, 0));
        box.getChildren().add(erster);
        List<BuchungZeile> buchungen = service.buchungen(gewaehlterJob(), monat);
        if (buchungen.isEmpty()) {
            box.getChildren().add(TrackerRechts.hinweis(Sprache.t("In diesem Monat gibt es keine Buchungen.", "There are no entries in this month.")));
        } else {
            box.getChildren().add(buchungsTabelle(buchungen));
        }
        box.getChildren().add(TrackerRechts.hinweis(Sprache.t("Urlaub, Krank und Feiertag sind Gutschriften; Sonstiges darf auch ein Abzug sein.",
                "Vacation, sick leave and public holidays are credits; Other may also be a deduction.")));
        PanelFuss.setzen(box, PanelFuss.knopf(Sprache.t("Buchung hinzufügen", "Add entry"),this::buchungHinzufuegen));
        rechts.zeige(box);
    }

    private TableView<BuchungZeile> buchungsTabelle(List<BuchungZeile> buchungen) {
        TableView<BuchungZeile> liste = new TableView<>();
        TableColumn<BuchungZeile, String> datum = spalte(Sprache.t("Datum", "Date"), b -> String.format("%02d.%02d.", b.datum().getDayOfMonth(),
                b.datum().getMonthValue()));
        datum.setMinWidth(52);
        datum.setPrefWidth(52);
        datum.setMaxWidth(52);
        TableColumn<BuchungZeile, String> grund = spalte(Sprache.t("Grund", "Reason"), b ->b.grund().getAnzeigename());
        grund.setMinWidth(64);
        grund.setPrefWidth(64);
        grund.setMaxWidth(64);
        TableColumn<BuchungZeile, BuchungZeile> stunden = spalte(Sprache.t("Stunden", "Hours"), b -> b);
        stunden.setMinWidth(74);
        stunden.setPrefWidth(74);
        stunden.setMaxWidth(74);
        stunden.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(BuchungZeile b, boolean leerZelle) {
                super.updateItem(b, leerZelle);
                getStyleClass().removeAll("konto-plus", "konto-minus", "konto-null");
                setText(leerZelle || b == null ? null : b.stundenText());
                if (!leerZelle && b != null) {
                    getStyleClass().add(switch (Stundenkonto.vorzeichen(Stundenkonto.minuten(b.stunden()))) {
                        case PLUS -> "konto-plus";
                        case MINUS -> "konto-minus";
                        case NULL -> "konto-null";
                    });
                }
            }
        });
        TableColumn<BuchungZeile, String> kommentar = spalte(Sprache.t("Kommentar", "Comment"), b ->Formularbausteine.leerAlsStrich(b.kommentar()));
        kommentar.setMinWidth(40);
        kommentar.setPrefWidth(60);
        Formularbausteine.textMitTooltip(kommentar);
        liste.getColumns().addAll(List.of(datum, grund, stunden, kommentar));
        liste.getColumns().add(aktionsSpalte(this::buchungBearbeiten, this::buchungLoeschen));
        liste.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Formularbausteine.ausrichten(liste);
        liste.getItems().setAll(buchungen);
        liste.setRowFactory(t -> {
            TableRow<BuchungZeile> zeile = new TableRow<>();
            zeile.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !zeile.isEmpty()) {
                    buchungBearbeiten(zeile.getItem());
                }
            });
            return zeile;
        });
        liste.setPrefHeight(34 + 26 * Math.min(8, buchungen.size()));
        liste.setMinHeight(liste.getPrefHeight());
        liste.setMaxHeight(liste.getPrefHeight());
        return liste;
    }

    // ---------- Auswahl und Formular ----------

    private boolean aenderungenOk() {
        if (formular == null || !formular.hatAenderungen()) {
            return true;
        }
        return FormularAuswahl.speichernOderBleiben(formular::speichern);
    }

    /**
     * Die Auswahl der Tabelle hat sich geändert. Das Formular hängt am Monat (FormularAuswahl): ein anderer Monat oder eine
     * aufgehobene Auswahl beendet es, bei ungespeicherten Änderungen erst nach der Frage "Änderungen speichern?". Ein Formular
     * ohne Monat (Neu ohne Auswahl) bleibt bei einem Leerklick offen.
     */
    private void auswahlGeaendert(Monat neu) {
        if (ignoriere) {
            return;
        }
        YearMonth neuerMonat = neu == null ? null : neu.monat();
        FormularAuswahl.Folge folge = FormularAuswahl.folge(formular != null, formularMonat, neuerMonat,
                formular != null && formular.hatAenderungen());
        switch (folge) {
            case NICHTS -> {
                if (formular == null) {
                    rechtsAktualisieren();
                }
            }
            case ZURUECKSETZEN -> formularSchliessen();
            case FRAGEN -> {
                if (FormularAuswahl.speichernOderBleiben(formular::speichern)) {
                    formularSchliessen();
                } else {
                    YearMonth zurueck = formularMonat;
                    Platform.runLater(() -> auswahlSetzen(zurueck));
                }
            }
        }
    }

    private void auswahlSetzen(YearMonth monat) {
        ignoriere = true;
        try {
            tabelle.getSelectionModel().clearSelection();
            if (monat != null) {
                tabelle.getItems().stream().filter(m -> m.monat().equals(monat)).findFirst()
                        .ifPresent(tabelle.getSelectionModel()::select);
            }
        } finally {
            ignoriere = false;
        }
    }

    private void formularSchliessen() {
        formular = null;
        formularMonat = null;
        rechtsAktualisieren();
    }

    private void formularZeigen(BuchungZeile buchung) {
        Long jobId = gewaehlterJob();
        Eintrag wahl = jobAuswahl.getValue();
        if (jobId == null || wahl == null) {
            return;
        }
        YearMonth monat = gewaehlterMonat();
        BuchungFormular neu = new BuchungFormular(service, jobId, wahl.name(), buchung,
                StandardDatum.buchungImMonat(monat, service.heute()), this::nachSpeichern, this::abbrechen,
                () -> buchungLoeschen(buchung));
        neu.setPadding(new Insets(10));
        formular = neu;
        formularMonat = monat;
        rechts.zeige(neu);
    }

    /** "Buchung hinzufügen": das Formular im rechten Feld (Datum heute, bei gewähltem Monat ein Tag dieses Monats). */
    private void buchungHinzufuegen() {
        if (formular != null && !aenderungenOk()) {
            return;
        }
        formularZeigen(null);
    }

    /** ✎ und Doppelklick auf eine Buchung. */
    private void buchungBearbeiten(BuchungZeile buchung) {
        if (formular != null && Objects.equals(formular.bearbeiteteEintragId(), buchung.id())) {
            return; // dieselbe Buchung, die schon bearbeitet wird: nichts wird neu geladen
        }
        if (formular != null && !aenderungenOk()) {
            return;
        }
        formularZeigen(buchung);
    }

    /** Abbrechen führt immer zurück zur Liste des Monats. */
    private void abbrechen() {
        formularSchliessen();
    }

    /** Die Buchung ist gespeichert: Tabelle und Konto laden sofort neu; der Monat der Buchung ist gewählt. */
    private void nachSpeichern(String text) {
        BuchungFormular gespeichert = (BuchungFormular) formular;
        formular = null;
        formularMonat = null;
        YearMonth monat = gespeichert == null ? gewaehlterMonat() : gespeichert.gespeicherterMonat();
        ignoriere = true;
        try {
            kontoLaden(monat != null ? monat : gewaehlterMonat());
        } finally {
            ignoriere = false;
        }
        kopfAktualisieren();
        rechtsAktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, text);
    }

    /** ✕ in der Liste und "Buchung löschen" im Formular: nach Rückfrage (Standard "Abbrechen"). */
    private void buchungLoeschen(BuchungZeile buchung) {
        if (buchung == null || !Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.buchungLoeschen(buchung.grund().getAnzeigename(),
                buchung.stundenText(), Datumsformat.datum(buchung.datum())))) {
            return;
        }
        try {
            service.buchungLoeschen(buchung.id());
        } catch (IllegalArgumentException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.getMessage());
            return;
        }
        formular = null;
        formularMonat = null;
        YearMonth monat = gewaehlterMonat();
        ignoriere = true;
        try {
            kontoLaden(monat);
        } finally {
            ignoriere = false;
        }
        kopfAktualisieren();
        rechtsAktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Buchung gelöscht.", "Entry deleted."));
    }

    /** Darf die Ansicht verlassen werden? Bei ungespeicherten Änderungen fragt sie "Änderungen speichern?". */
    boolean verlassenOk() {
        if (!aenderungenOk()) {
            return false;
        }
        formular = null;
        formularMonat = null;
        return true;
    }

    /** Das gewählte Job-Profil (für den Wechsel aus anderen Tabs). */
    Long jobId() {
        return gewaehlterJob();
    }
}
