package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FinanzKategorien;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.JobKategorieAuswahl;
import de.studienplaner.service.JobService;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenRechnung.Buchung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LohnAbgleich;
import de.studienplaner.service.LohnBudgetText;
import de.studienplaner.service.Sprache;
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
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reiter „Einnahmen und Ausgaben“ (Finanzen), seit Runde 5:
 * <ul>
 *   <li>oben Zeitraum (Monat, Quartal, Jahr, alles) mit ‹ ›, Filter nach Kategorie und eine Suche;</li>
 *   <li>Einnahmen, Ausgaben, Saldo des Zeitraums, Vergleich zum Schnitt (nur Monat) und die drei größten Kategorien;</li>
 *   <li>die Liste: Datum, „Wer und wofür“ (Empfänger fett, Zweck kurz, ganzer Text im Tooltip), Kategorie zum Wählen oder Eintippen und Betrag.
 *   Eine gewählte Kategorie lernt die App für den Empfänger ({@link LebenService#kategorieSetzen});</li>
 *   <li>rechts Ablagefeld, Formular und die zuletzt importierten Auszüge (Konto | Monat | wann).</li>
 * </ul>
 */
final class FinanzAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String ALLE_KONTEN = Sprache.t("Alle Konten", "All accounts");
    private static final String ALLE_KATEGORIEN = Sprache.t("Alle Kategorien", "All categories");
    private static final int AUSZUEGE = 6;

    private final LebenService dienst;
    private final Long profilId;
    private YearMonth monat;
    private final Label monatText = new Label();
    private final VBox links = new VBox(10);
    /** Alles unter der Filterzeile; nur das wird neu gebaut (die Suche behält beim Tippen den Fokus). */
    private final VBox inhalt = new VBox(10);
    private final Button zurueck = new Button("‹");
    private final Button vor = new Button("›");
    private HBox kopf;
    private final TableView<Buchung> tabelle = new TableView<>();
    private HakenSpalte<Buchung> fixSpalte;
    private final ToggleButton einnahme = new ToggleButton(AnsichtText.EINNAHME);
    private final ToggleButton ausgabe = new ToggleButton(AnsichtText.AUSGABE);
    private final DatePicker datum = new DatePicker();
    private final TextField betrag = new TextField();
    private final ComboBox<String> kategorie = new ComboBox<>();
    private final TextField notiz = new TextField();
    private final SchalterZelle monatlich = new SchalterZelle(Sprache.t("Monatlich wiederkehrend", "Repeats monthly"));
    /** P7: „Läuft bis“ (letzter Monat, optional), nur bei „Monatlich wiederkehrend“ sichtbar. */
    private final DatePicker laeuftBis = new DatePicker();
    private final ComboBox<String> konto = new ComboBox<>();
    /** Runde 15: „Job ›“ klappt die Job-Profile aus ({@link JobKategorieAuswahl}); nur mit sichtbarem Bereich Arbeit. */
    private final boolean mitJobs;
    private final List<JobService.JobName> jobs;
    private final Map<Long, String> jobNamen;
    /** Runde 15: Link „Job-Profil anlegen“, wenn es noch keins gibt; null = ohne Link. */
    private final Runnable zuJobProfilen;
    /** Runde 15: das im Formular unter „Job ›“ gewählte Job-Profil; null = keins. */
    private JobService.JobName formJob;
    private Long geladenerJob;
    private Map<Long, Long> jobJeBuchung = Map.of();
    private final ComboBox<FinanzMuster.Spanne> spanne = new ComboBox<>();
    private final ComboBox<String> filter = new ComboBox<>();
    private final TextField suche = new TextField();
    private final VBox auszuege = new VBox(4);
    private final Ablagefeld importKnopf;
    private final Button kontoWeg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Das gewählte Konto mit allen seinen Buchungen löschen", "Delete the selected account with all its entries"),
            Formularbausteine.SYMBOL_ROT);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";
    private List<String> kategorien = List.of();
    /** Während die Zellen neu befüllt werden, löst die Auswahl der Kategorie nichts aus. */
    private boolean laedt;

    FinanzAnsicht(LebenService dienst, Long profilId) {
        this(dienst, profilId, null);
    }

    FinanzAnsicht(LebenService dienst, Long profilId, Runnable zuJobProfilen) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.zuJobProfilen = zuJobProfilen;
        mitJobs = de.studienplaner.service.AppBereiche.sichtbar(de.studienplaner.service.Navigationsziel.ARBEIT_JOBPROFILE);
        jobs = mitJobs ? dienst.jobProfile(profilId) : List.of();
        jobNamen = jobs.stream().collect(java.util.stream.Collectors.toMap(JobService.JobName::id, JobService.JobName::name));
        // alte Kontoauszüge: die Seite öffnet beim Monat der neuesten Buchung (monat null: das erste neuLaden holt ihn aus finanzseite)
        setPadding(new Insets(15));
        konto.setOnAction(e -> {
            if (!laedt) {
                neuLaden();
            }
        });
        konto.setTooltip(TooltipFabrik.geteilt(Sprache.t("Zeigt nur die Buchungen dieses Kontos; neue Einträge kommen in das gewählte Konto.",
                "Shows only the entries of this account; new entries go to the selected account.")));
        // Runde 13c (P5): die Konten kommen mit dem ersten neuLaden aus der Finanzseite (kein eigenes Lesen der Buchungen)
        importKnopf = new Ablagefeld(Sprache.t("KONTOAUSZUG IMPORTIEREN", "IMPORT ACCOUNT STATEMENT"), LifestyleImporte.KONTO_FORMATE, LifestyleImporte.KONTO_ENDUNGEN, this::importieren,
                this::importierenImHintergrund);
        javafx.scene.control.Tooltip.install(importKnopf, TooltipFabrik.neu(Sprache.t("PDF oder CSV aus dem Online-Banking, auch mehrere.\nNichts kommt doppelt.",
                "PDF or CSV from online banking, several at once.\nNothing is added twice.")));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        kontoWeg.setOnAction(e -> kontoLoeschen());
        kontoWeg.disableProperty().bind(konto.valueProperty().isNull().or(konto.valueProperty().isEqualTo(ALLE_KONTEN)));
        // Runde 9: eigene Konten mit IBAN-Teil (daran erkennt der Import Umbuchungen)
        // Runde 10 (2.2): ein normaler Knopf mit Text statt eines kleinen Zahnrads
        Button konten = new Button(Symbole.EINSTELLUNGEN + Sprache.t(" Konten", " Accounts"));
        konten.setTooltip(TooltipFabrik.neu(Sprache.t("Eigene Konten und IBAN-Teil", "Your own accounts and IBAN part")));
        konten.setOnAction(e -> KontenFenster.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, this::neuLaden));
        Button budgets = new Button(AnsichtText.BUDGETS);
        budgets.setTooltip(TooltipFabrik.neu(Sprache.t("Monatsbudget je Ausgaben-Kategorie", "Monthly budget per expense category")));
        budgets.setOnAction(e -> BudgetFenster.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, this::neuLaden));
        HBox oben = new HBox(8, LebenBausteine.kopf(Sprache.t("Finanzen", "Finances"), null), luecke, konto, kontoWeg, budgets, konten);
        oben.setAlignment(Pos.TOP_LEFT);
        setTop(oben);
        setCenter(links);
        filterEinrichten();
        setRight(LebenBausteine.rechtsMitAblage(importKnopf, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        tabelleAufbauen();
        neuLaden();
    }

    private Node rechts() {
        ToggleGroup art = new ToggleGroup();
        einnahme.setToggleGroup(art);
        ausgabe.setToggleGroup(art);
        einnahme.getStyleClass().add("reiter-knopf");
        ausgabe.getStyleClass().add("reiter-knopf");
        ausgabe.setSelected(true);
        art.selectedToggleProperty().addListener((o, a, n) -> {
            if (n == null) {
                a.setSelected(true); // eine Art ist immer gewählt
            }
        });
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        betrag.setPromptText(Sprache.t("z. B. 12,50", "e.g. 12.50"));
        Formularbausteine.geldFeld(betrag); // Runde 8: „10.000,00“ beim Verlassen
        betrag.textProperty().addListener((o, a, n) -> pruefen());
        kategorie.setEditable(true);
        kategorie.setPromptText(Sprache.t("optional", "optional"));
        kategorie.setTooltip(TooltipFabrik.neu(Sprache.t("Leer: Die App schlägt eine vor. Neue einfach eintippen.",
                "Empty: the app suggests one. Just type a new one.")));
        kategorie.setMaxWidth(Double.MAX_VALUE);
        kategorie.getEditor().textProperty().addListener((o, a, n) -> pruefen());
        KategorieFarbe.auswahl(kategorie, null);
        // Runde 15: nach dem Hörer von auswahl, damit ein Profilname die Farbe von „Job“ bekommt
        kategorie.valueProperty().addListener((o, a, n) -> KategorieFarbe.setzen(kategorie, formKategorie(n)));
        kategorie.getEditor().textProperty().addListener((o, a, n) -> KategorieFarbe.setzen(kategorie, formKategorie(n)));
        kategorie.valueProperty().addListener((o, a, n) -> {
            if (!laedt && JobKategorieAuswahl.zeigtProfile(n, mitJobs)) {
                javafx.application.Platform.runLater(() -> {
                    if (kategorie.getScene() != null) {
                        formJobMenue().show(kategorie, javafx.geometry.Side.BOTTOM, 0, 0);
                    }
                });
            }
        });
        Formularbausteine.optional(notiz, Sprache.t("Wer hat bezahlt oder bekommen, wofür; danach erkennt die App wiederkehrende Zahlungen und die Kategorie.",
                "Who paid or received, and for what; the app then recognises recurring payments and the category."));
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        auszuege.setMinHeight(0);
        KalenderFormular.datumFeldEinrichten(laeuftBis);
        Formularbausteine.optional(laeuftBis, Sprache.t("Letzter Monat, in dem die Zahlung noch kommt (z. B. Abo gekündigt). Leer: ohne Ende.",
                "Last month in which the payment still comes (e.g. subscription cancelled). Empty: no end."));
        VBox bisFeld = KalenderFormular.feld(Sprache.t("Läuft bis", "Runs until"), laeuftBis);
        bisFeld.visibleProperty().bind(monatlich.selectedProperty());
        bisFeld.managedProperty().bind(monatlich.selectedProperty());
        VonBisFelder.datumsPaar(datum, laeuftBis, Sprache.t("Datum", "Date"), Sprache.t("Läuft bis", "Runs until"), monatlich::isSelected);
        VBox box = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Eintrag", "Entry")), new HBox(4, ausgabe, einnahme), KalenderFormular.feld(Sprache.t("Datum", "Date"), datum),
                KalenderFormular.feld(Sprache.t("Betrag (€)", "Amount (€)"), betrag), KalenderFormular.feld(Sprache.t("Empfänger und Zweck", "Payee and purpose"), notiz),
                KalenderFormular.feld(Sprache.t("Kategorie", "Category"), kategorie), monatlich, bisFeld, vertragHinweis(), knoepfe, Formularbausteine.abschnittskopf(Sprache.t("Zuletzt importierte Auszüge", "Recently imported statements")),
                auszuege);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return box;
    }

    /** Runde 17: Vertragsdaten gibt es nur im Reiter „Verträge“; bei monatlichen Einträgen steht hier der Hinweis darauf. */
    private Label vertragHinweis() {
        Label hinweis = new Label(de.studienplaner.service.VertragText.HINWEIS_FINANZEN);
        hinweis.setWrapText(true);
        hinweis.getStyleClass().add("optionen-erklaerung");
        hinweis.visibleProperty().bind(monatlich.selectedProperty());
        hinweis.managedProperty().bind(monatlich.selectedProperty());
        return hinweis;
    }

    /** Lohn und Gehalt: nur mit Arbeit und mindestens einem Job-Profil. */
    private boolean arbeitSichtbar() {
        return mitJobs && !jobs.isEmpty();
    }

    /** Runde 15: die Kategorie hinter dem Text im Formular (der Name des gewählten Job-Profils und „Job (ohne Profil)“ sind „Job“). */
    private String formKategorie(String text) {
        if (text == null) {
            return null;
        }
        return formJob != null && text.strip().equals(formJob.name()) ? LohnAbgleich.KATEGORIE : JobKategorieAuswahl.kategorie(text.strip());
    }

    /** Runde 15: Profil unter „Job ›“ im Formular gewählt: Kategorie „Job“ mit diesem Profil (der Text zeigt den Namen). */
    private void formJobSetzen(Long jobId) {
        formJob = jobs.stream().filter(j -> j.id().equals(jobId)).findFirst().orElse(null);
        if (formJob != null) {
            kategorie.setValue(formJob.name());
            kategorie.getEditor().setText(formJob.name());
        }
    }

    private javafx.scene.control.ContextMenu formJobMenue() {
        return jobMenue(einnahme.isSelected() && !monatlich.isSelected(), this::formJobSetzen);
    }

    /** Zeitraum, Kategorie-Filter und Suche über der Liste. */
    private void filterEinrichten() {
        spanne.getItems().setAll(FinanzMuster.Spanne.values());
        spanne.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(FinanzMuster.Spanne s) {
                return s == null ? "" : s.text();
            }

            @Override
            public FinanzMuster.Spanne fromString(String t) {
                return null;
            }
        });
        spanne.setValue(FinanzMuster.Spanne.MONAT);
        spanne.setOnAction(e -> neuLaden());
        KategorieFarbe.auswahl(filter, ALLE_KATEGORIEN);
        filter.setOnAction(e -> {
            if (!laedt) {
                neuLaden();
            }
        });
        suche.setPromptText(Sprache.t("Suchen (Empfänger, Zweck)", "Search (payee, purpose)"));
        suche.setPrefWidth(200);
        suche.textProperty().addListener((o, a, n) -> neuLaden());
        // Runde 7: die Pfeile springen nur in Zeiträume mit Buchungen (leere Monate dazwischen werden übersprungen)
        zurueck.setOnAction(e -> FinanzMuster.naechsterMitBuchungen(spanne.getValue(), monat, -1, dienst.buchungen(profilId, kontoGewaehlt()))
                .ifPresent(m -> {
                    monat = m;
                    neuLaden();
                }));
        vor.setOnAction(e -> FinanzMuster.naechsterMitBuchungen(spanne.getValue(), monat, 1, dienst.buchungen(profilId, kontoGewaehlt()))
                .ifPresent(m -> {
                    monat = m;
                    neuLaden();
                }));
        monatText.getStyleClass().add("wochenplan-titel");
        monatText.setMinWidth(150);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        kopf = new HBox(8, spanne, zurueck, monatText, vor, luecke, filter, suche);
        kopf.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(inhalt, Priority.ALWAYS);
        links.getChildren().setAll(kopf, inhalt);
    }

    private void tabelleAufbauen() {
        TableColumn<Buchung, String> d = Formularbausteine.spalte(Sprache.t("Datum", "Date"), b -> TAG.format(b.datum()));
        // Runde 9: Umbuchung und Sparen bleiben sichtbar, grau und mit ⇄ (sie zählen nirgends mit)
        TableColumn<Buchung, String> wer = Formularbausteine.spalte(Sprache.t("Wer", "Who"), b -> (FinanzKategorien.zaehlt(b) ? "" : Symbole.UMBUCHUNG + " ")
                + (b.monatlich() ? "↻ " : "") + werText(b));
        wer.setCellFactory(c -> new TextZelle(true));
        TableColumn<Buchung, String> zweck = Formularbausteine.spalte(Sprache.t("Zweck", "Purpose"), b -> FinanzMuster.zweck(text(b)));
        zweck.setCellFactory(c -> new TextZelle(false));
        TableColumn<Buchung, String> kat = Formularbausteine.spalte(Sprache.t("Kategorie", "Category"), Buchung::rubrik);
        kat.setCellFactory(c -> new KategorieZelle());
        TableColumn<Buchung, String> bt = Formularbausteine.spalte(Sprache.t("Betrag", "Amount"), b -> LebenRechnung.euro(b.einnahme() ? b.betrag() : b.betrag().negate(), true));
        LebenBausteine.betragFarbe(bt, Buchung::einnahme);
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(wer);
        tabelle.getColumns().add(zweck);
        tabelle.getColumns().add(kat);
        tabelle.getColumns().add(bt);
        // Runde 7: Haken „Fix“ = gehört zu den Fixkosten (Bündeln unter Auswertung › Fixkosten)
        // Runde 8: Der Kopf schaltet nichts (ein Klick machte alle Buchungen zu Fixkosten); Einnahmen sind nie Fixkosten (grauer Haken).
        fixSpalte = new HakenSpalte<>(Sprache.t("Fix", "Fixed"), Sprache.t("Fixkosten (bündeln: Auswertung › Fixkosten). Kategorie mit „Fix“ setzt den Haken.",
                "Fixed costs (bundle them under Analysis › Fixed costs). A category with “Fix” sets the tick."), Buchung::fix,
                Buchung::einnahme, b -> Sprache.t("Einnahmen sind keine Fixkosten.", "Income is not a fixed cost."), (b, an) -> {
                    dienst.fixSetzen(profilId, b.id(), an);
                    neuLaden();
                }, null);
        fixSpalte.spalte().setMinWidth(56);
        fixSpalte.spalte().setPrefWidth(56);
        fixSpalte.spalte().setMaxWidth(56);
        tabelle.getColumns().add(fixSpalte.spalte());
        tabelle.getColumns().add(Formularbausteine.<Buchung>aktionsSpalte(this::wechseln, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.rechts(bt);
        Formularbausteine.kopfTooltip(kat, Sprache.t("Wähle oder tippe eine. Die App lernt sie für gleiche Buchungen.", "Choose or type one. The app learns it for similar entries."));
        double[] breiten = {96, 160, 120};
        List<TableColumn<Buchung, String>> feste = List.of(d, kat, bt);
        for (int i = 0; i < feste.size(); i++) {
            feste.get(i).setMinWidth(breiten[i]);
            feste.get(i).setPrefWidth(breiten[i]);
            feste.get(i).setMaxWidth(breiten[i]);
        }
        // „Wer“ und „Zweck“ teilen sich den Rest; die anderen haben feste Breiten (sonst bleibt eine Spalte schmal und leer)
        wer.setMinWidth(150);
        zweck.setMinWidth(150);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setRowFactory(t -> {
            TableRow<Buchung> r = new TableRow<>();
            r.itemProperty().addListener((o, a, b) -> r.pseudoClassStateChanged(ZAEHLT_NICHT, b != null && !FinanzKategorien.zaehlt(b)));
            r.setOnMouseClicked(e -> {
                if (!r.isEmpty()) {
                    zeileGeklickt(r.getItem(), e.getClickCount());
                }
            });
            return r;
        });
        tabelle.setPlaceholder(new Label(AnsichtText.IN_DIESEM_ZEITRAUM_GIBT_ES));
        tabelle.setPrefHeight(220);
    }

    private static final javafx.css.PseudoClass ZAEHLT_NICHT = javafx.css.PseudoClass.getPseudoClass("zaehlt-nicht");

    /** Runde 9: Vorschläge für Umbuchungen (nicht eindeutig): orange, ein Klick bestätigt. Höchstens drei; leer = nichts. */
    private List<HBox> umbuchungVorschlaege(List<de.studienplaner.service.Umbuchungen.Paar> vorschlaege) {
        List<HBox> zeilen = new ArrayList<>();
        DateTimeFormatter tag = DateTimeFormatter.ofPattern("dd.MM.");
        for (de.studienplaner.service.Umbuchungen.Paar p : vorschlaege.stream().limit(3).toList()) {
            Label text = new Label(AnsichtText.umbuchungFrage(LebenRechnung.euro(p.rein().betrag(), false), p.raus().konto(),
                    tag.format(p.raus().datum()), p.rein().konto(), tag.format(p.rein().datum())));
            text.setWrapText(true);
            Region l = new Region();
            HBox.setHgrow(l, Priority.ALWAYS);
            Button ja = new Button(AnsichtText.IST_EINE_UMBUCHUNG);
            ja.setOnAction(e -> {
                dienst.umbuchungBestaetigen(profilId, p);
                neuLaden();
            });
            HBox z = new HBox(8, new Label(Symbole.UMBUCHUNG), text, l, ja);
            z.setAlignment(Pos.CENTER_LEFT);
            z.getStyleClass().add("vorschlag-offen");
            zeilen.add(z);
        }
        return zeilen;
    }

    /** Der ganze Text einer Buchung (Notiz, sonst Kategorie). */
    private String text(Buchung b) {
        return b.notiz() == null || b.notiz().isBlank() ? b.rubrik() : b.notiz();
    }

    /** Wer: der Name aus dem Buchungstext ({@link FinanzMuster#wer}); ohne Namen der ganze Text. */
    private String werText(Buchung b) {
        String w = FinanzMuster.wer(text(b));
        return "Ohne Namen".equals(w) ? text(b) : w;
    }

    /** Wer (fett) oder Zweck (grau); der ganze Buchungstext steht im Tooltip, Buchungsart und Nummern nur dort. */
    private final class TextZelle extends TableCell<Buchung, String> {
        private final boolean fett;

        TextZelle(boolean fett) {
            this.fett = fett;
            getStyleClass().add(fett ? "leben-wert" : "optionen-erklaerung");
        }

        @Override
        protected void updateItem(String wert, boolean leer) {
            super.updateItem(wert, leer);
            Buchung b = leer || getTableRow() == null ? null : getTableRow().getItem();
            setText(b == null ? null : wert);
            setTooltip(b == null ? null : TooltipFabrik.neu(text(b) + (b.monatlich() ? Sprache.t("\n↻ wiederholt sich jeden Monat", "\n↻ repeats every month")
                    + (b.monatlichBis() == null ? "" : Sprache.t(" bis ", " until ") + de.studienplaner.service.ArbeitRechnung.monatText(YearMonth.from(b.monatlichBis()))) : "")
                    + (FinanzKategorien.zaehlt(b) ? "" : "\n" + Symbole.UMBUCHUNG + Sprache.t(" Umbuchung oder Sparen: zählt nicht als Einnahme oder Ausgabe",
                    " Transfer or saving: does not count as income or expense"))));
        }
    }

    /** Kategorie als Auswahl in der Zeile: wählen oder neu eintippen und Enter; die App lernt sie für den Empfänger. */
    private final class KategorieZelle extends TableCell<Buchung, String> {
        private final ComboBox<String> wahl = new ComboBox<>();

        KategorieZelle() {
            wahl.setEditable(true);
            wahl.setMaxWidth(Double.MAX_VALUE);
            wahl.getStyleClass().add("kategorie-wahl");
            wahl.setOnAction(e -> {
                Buchung b = getTableRow() == null ? null : getTableRow().getItem();
                String neu = wahl.getValue();
                if (laedt || b == null || neu == null || neu.isBlank() || neu.strip().equals(anzeige(b))) {
                    return;
                }
                // Runde 15: „Job ›“ (oder „Job“ eingetippt) setzt nichts, sondern klappt die Job-Profile aus
                if (JobKategorieAuswahl.zeigtProfile(neu, mitJobs)) {
                    javafx.application.Platform.runLater(() -> {
                        zeigen(b);
                        if (wahl.getScene() != null) {
                            jobMenue(b).show(wahl, javafx.geometry.Side.BOTTOM, 0, 0);
                        }
                    });
                    return;
                }
                kategorieSetzen(b, neu.strip());
            });
        }

        @Override
        protected void updateItem(String rubrik, boolean leer) {
            super.updateItem(rubrik, leer);
            if (leer || rubrik == null) {
                setGraphic(null);
                return;
            }
            Buchung b = getTableRow() == null ? null : getTableRow().getItem();
            if (b == null) {
                setGraphic(null);
                return;
            }
            zeigen(b);
            setText(null);
            setGraphic(wahl);
        }

        /** Runde 15: Job-Buchungen zeigen den Namen des Job-Profils (Chip in der Farbe von „Job“). */
        private void zeigen(Buchung b) {
            boolean vorher = laedt;
            laedt = true;
            wahl.getItems().setAll(JobKategorieAuswahl.eintraege(kategorien, mitJobs));
            wahl.setValue(anzeige(b));
            KategorieFarbe.setzen(wahl, b.rubrik());
            laedt = vorher;
        }
    }

    /** Runde 15: der Kategorie-Text einer Buchung ({@link JobKategorieAuswahl#anzeige}). */
    private String anzeige(Buchung b) {
        return JobKategorieAuswahl.anzeige(b.rubrik(), jobJeBuchung.get(b.id()), jobNamen, mitJobs);
    }

    /** Setzt die Kategorie und meldet, wie viele weitere Buchungen dazukamen. */
    void kategorieSetzen(Buchung b, String neu) {
        try {
            int weitere = dienst.kategorieSetzen(profilId, b.id(), neu);
            String wer = FinanzMuster.wer(text(b));
            boolean ohneName = "Ohne Namen".equals(wer); // bleibt deutsch: Platzhalter aus FinanzMuster.wer, nur verglichen
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch()
                    ? "Category “" + neu + "” remembered" + (ohneName ? "." : " for " + wer + ".")
                    + (weitere == 0 ? "" : " " + weitere + (weitere == 1 ? " more entry" : " more entries") + " assigned.")
                    + " Future imports get it automatically."
                    : "Kategorie „" + neu + "“ gemerkt" + (ohneName ? "." : " für " + wer + ".")
                    + (weitere == 0 ? "" : " " + weitere + (weitere == 1 ? " weitere Buchung" : " weitere Buchungen") + " zugeordnet.")
                    + " Künftige Importe bekommen sie von selbst.");
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), tabelle);
        }
        javafx.application.Platform.runLater(this::neuLaden); // nicht mitten im Ereignis der Zelle neu aufbauen
    }

    /**
     * Runde 15: die Untereinträge von „Job ›“ an der Zelle; eine Wahl setzt Kategorie „Job“ mit dem Profil und gleicht ab (Gehalt still, Lohn mit
     * Dialog bei offenen Posten).
     */
    javafx.scene.control.ContextMenu jobMenue(Buchung b) {
        return jobMenue(b.einnahme() && !b.monatlich(), jobId -> jobAusZelle(b, jobId));
    }

    /** Runde 15: je Job-Profil ein Eintrag; ohne Profil „Noch kein Job-Profil“ und der Link zu Arbeit › Job-Profile. */
    private javafx.scene.control.ContextMenu jobMenue(boolean lohn, java.util.function.Consumer<Long> wahl) {
        javafx.scene.control.ContextMenu menue = new javafx.scene.control.ContextMenu();
        for (JobKategorieAuswahl.Unter u : JobKategorieAuswahl.unter(jobs, lohn)) {
            javafx.scene.control.MenuItem eintrag = new javafx.scene.control.MenuItem(u.text());
            eintrag.setDisable(!u.waehlbar());
            eintrag.setOnAction(e -> wahl.accept(u.jobId()));
            menue.getItems().add(eintrag);
        }
        if (jobs.isEmpty() && zuJobProfilen != null) {
            javafx.scene.control.MenuItem link = new javafx.scene.control.MenuItem(LohnBudgetText.JOB_PROFILE_OEFFNEN);
            link.setOnAction(e -> zuJobProfilen.run());
            menue.getItems().add(link);
        }
        return menue;
    }

    private void jobAusZelle(Buchung b, Long jobId) {
        Long buchungId = b.id();
        try {
            if (!JobKategorieAuswahl.istJob(b.rubrik())) {
                dienst.kategorieSetzen(profilId, buchungId, LohnAbgleich.KATEGORIE);
            }
            dienst.jobZuordnen(profilId, buchungId, jobId);
            List<String> gehalt = dienst.gehaltAbgleichen(profilId);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, LohnBudgetText.ZUGEORDNET + (gehalt.isEmpty() ? "" : " " + String.join(" ", gehalt)));
            LohnAbgleichDialog.fragen(dienst, profilId, buchungId);
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), tabelle);
        }
        javafx.application.Platform.runLater(this::neuLaden);
    }

    /**
     * Runde 13c (Master-Detail): Doppelklick lädt die Zeile ins Formular; ist schon ein Eintrag im Formular, reicht ein Klick auf eine andere
     * Zeile. Ungespeichertes fragt vorher ({@link FormularAuswahl#pruefen}).
     */
    void zeileGeklickt(Buchung b, int klicks) {
        if (klicks >= 2 || bearbeitet != null && !bearbeitet.equals(b.id())) {
            wechseln(b);
        }
    }

    private void wechseln(Buchung b) {
        if (b.id().equals(bearbeitet) || FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter()) {
            bearbeiten(b);
        }
    }

    private BigDecimal wert() {
        return wert(betrag.getText());
    }

    // P1: die gemeinsame Betrags-Regel („12.50“ sind 12,50 €); leer oder unlesbar = null
    static BigDecimal wert(String text) {
        try {
            return de.studienplaner.service.ArbeitRechnung.betragLesen(text);
        } catch (IllegalArgumentException keinBetrag) {
            return null;
        }
    }

    /** Eingetippte oder gewählte Kategorie; leer = Vorschlag der App aus Empfänger und Zweck (gelernt, Regel, sonst „Sonstiges“). */
    private String kategorieText() {
        String wert = kategorieEingabe();
        return wert == null || wert.isBlank() ? dienst.kategorieVorschlag(profilId, notiz.getText()) : formKategorie(wert);
    }

    private String kategorieEingabe() {
        String t = kategorie.getEditor().getText();
        return t == null || t.isBlank() ? kategorie.getValue() : t;
    }

    private void pruefen() {
        BigDecimal w = wert();
        String fehler = betrag.getText() == null || betrag.getText().isBlank() ? Sprache.t("Gib den Betrag ein.", "Enter the amount.")
                : w == null ? Sprache.t("Das ist kein Betrag.", "That is not an amount.")
                : w.signum() <= 0 ? Sprache.t("Der Betrag muss über 0 liegen.", "The amount must be above 0.")
                : w.stripTrailingZeros().scale() > 2 ? Sprache.t("Beträge haben höchstens zwei Nachkommastellen.", "Amounts have at most two decimal places.")
                : JobKategorieAuswahl.zeigtProfile(kategorieEingabe(), mitJobs) ? LohnBudgetText.JOB_PROFIL_WAEHLEN : null;
        FehlerZelle.setzen(betrag, betrag.getText() == null || betrag.getText().isBlank() || fehler == null ? null : fehler);
        speichern.setFehler(fehler);
    }

    boolean speichern() {
        pruefen();
        if (speichern.fehler() != null) {
            FehlerKonzept.amFeld(betrag, speichern.fehler(), speichern);
            return false;
        }
        Long id;
        List<String> gehalt = List.of();
        try {
            id = dienst.buchungSpeichern(profilId, bearbeitet, datum.getValue(), wert(), einnahme.isSelected(), kategorieText(), notiz.getText(),
                    monatlich.isSelected(), kontoGewaehlt(), VonBisFelder.datum(laeuftBis));
            // Runde 15: Job-Profil aus „Job ›“, nur wenn sich die Wahl geändert hat (sonst bleibt ein gelerntes); nur Lohn kann eins haben
            String eingabe = kategorieEingabe();
            Long gewaehlt = formJob != null && eingabe != null && eingabe.strip().equals(formJob.name()) && einnahme.isSelected()
                    && !monatlich.isSelected() ? formJob.id() : null;
            if (mitJobs && !java.util.Objects.equals(gewaehlt, geladenerJob)) {
                dienst.jobZuordnen(profilId, id, gewaehlt);
            }
            if (arbeitSichtbar()) {
                gehalt = dienst.gehaltAbgleichen(profilId);
            }
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Eintrag gespeichert.", "Entry saved.") + (gehalt.isEmpty() ? "" : " " + String.join(" ", gehalt)));
        monat = YearMonth.from(datum.getValue());
        leeren();
        neuLaden();
        if (arbeitSichtbar() && dienst.jobVon(profilId, id) != null) {
            LohnAbgleichDialog.fragen(dienst, profilId, id);
        }
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        betrag.clear();
        notiz.clear();
        kategorie.setValue(null);
        kategorie.getEditor().clear();
        monatlich.setSelected(false);
        KalenderFormular.datumSetzen(laeuftBis, null);
        geladenerJob = null;
        formJob = null;
        ausgabe.setSelected(true);
        datum.setValue(dienst.heute());
        ausgang = stand();
        pruefen();
    }

    private void bearbeiten(Buchung b) {
        dienst.buchungen(profilId).stream().filter(x -> x.id().equals(b.id())).findFirst().ifPresent(echt -> {
            bearbeitet = echt.id();
            datum.setValue(echt.datum());
            betrag.setText(echt.betrag().toPlainString().replace('.', ','));
            // Runde 15: Job-Buchungen zeigen den Namen des Job-Profils (oder „Job (ohne Profil)“)
            geladenerJob = jobJeBuchung.get(echt.id());
            formJob = jobs.stream().filter(j -> j.id().equals(geladenerJob)).findFirst().orElse(null);
            String text = anzeige(echt);
            laedt = true;
            kategorie.setValue(text);
            kategorie.getEditor().setText(text);
            laedt = false;
            notiz.setText(echt.notiz() == null ? "" : echt.notiz());
            monatlich.setSelected(echt.monatlich());
            KalenderFormular.datumSetzen(laeuftBis, echt.monatlichBis());
            (echt.einnahme() ? einnahme : ausgabe).setSelected(true);
            ausgang = stand();
        });
    }

    private void loeschen(Buchung b) {
        String wer = FinanzMuster.wer(text(b));
        String name = "Ohne Namen".equals(wer) ? b.rubrik() : wer;
        String frage = Sprache.englisch()
                ? b.monatlich() ? "Delete the recurring entry “" + name + "”? It disappears from all months."
                : "Delete entry “" + name + "” from " + TAG.format(b.datum()) + "?"
                : b.monatlich() ? "Den wiederkehrenden Eintrag „" + name + "“ löschen? Er verschwindet aus allen Monaten."
                : "Eintrag „" + name + "“ vom " + TAG.format(b.datum()) + " löschen?";
        if (Formularbausteine.bestaetigen(Sprache.t("Eintrag löschen", "Delete entry"), frage, Sprache.t("Löschen", "Delete"))) {
            dienst.buchungLoeschen(b.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        String k = kategorie.getEditor().getText() == null ? "" : kategorie.getEditor().getText();
        return datum.getValue() + "|" + betrag.getText() + "|" + k + "|" + notiz.getText() + "|" + monatlich.isSelected() + "|" + einnahme.isSelected()
                + "|" + (monatlich.isSelected() ? laeuftBis.getEditor().getText() : "");
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang) && !(bearbeitet == null && (betrag.getText() == null || betrag.getText().isBlank()));
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    /** Löscht das gewählte Konto mit allen Buchungen, nach Rückfrage mit der Zahl der Buchungen. */
    void kontoLoeschen() {
        String k = kontoGewaehlt();
        if (k == null) {
            return;
        }
        int anzahl = dienst.buchungen(profilId, k).size();
        if (Formularbausteine.bestaetigen(Sprache.t("Konto löschen", "Delete account"), Sprache.englisch()
                ? "Delete account “" + k + "” with " + anzahl + (anzahl == 1 ? " entry" : " entries") + "? This cannot be undone."
                : "Konto „" + k + "“ mit " + anzahl + (anzahl == 1 ? " Buchung" : " Buchungen")
                + " löschen? Das lässt sich nicht rückgängig machen.", Sprache.t("Löschen", "Delete"))) {
            int weg = dienst.kontoLoeschen(profilId, k);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch()
                    ? "Account “" + k + "” deleted (" + weg + (weg == 1 ? " entry)." : " entries).")
                    : "Konto „" + k + "“ gelöscht (" + weg + (weg == 1 ? " Buchung)." : " Buchungen)."));
            kontoWaehlen(ALLE_KONTEN);
            neuLaden();
        }
    }

    /** Das gewählte Konto; null = alle. */
    private String kontoGewaehlt() {
        return konto.getValue() == null || ALLE_KONTEN.equals(konto.getValue()) ? null : konto.getValue();
    }

    /** Wählt ein Konto, ohne neu zu laden (das folgende neuLaden holt die Liste der Konten). */
    private void kontoWaehlen(String name) {
        laedt = true;
        konto.setValue(name);
        laedt = false;
    }

    /** Runde 13c (P5): die Konten aus der Finanzseite; das gewählte bleibt, wenn es es noch gibt. Löst kein neuLaden aus. */
    private void kontenSetzen(List<String> konten) {
        List<String> namen = new ArrayList<>();
        namen.add(ALLE_KONTEN);
        namen.addAll(konten);
        String jetzt = konto.getValue();
        konto.getItems().setAll(namen);
        konto.setValue(jetzt != null && namen.contains(jetzt) ? jetzt : ALLE_KONTEN);
        Formularbausteine.sichtbar(konto, namen.size() > 1);
        Formularbausteine.sichtbar(kontoWeg, namen.size() > 1);
    }

    /** Kontoauszüge (PDF oder CSV, mehrere auf einmal): lesen, Konto wählen (vorhanden oder neu), übernehmen; Doppelte überspringt der Dienst. */
    void importieren() {
        List<java.io.File> dateien = LifestyleImporte.waehlen(this, Sprache.t("Kontoauszüge wählen", "Choose account statements"), Sprache.t("Kontoauszug (PDF oder CSV)", "Account statement (PDF or CSV)"),LifestyleImporte.KONTO_ENDUNGEN);
        if (!dateien.isEmpty()) {
            importierenImHintergrund(dateien);
        }
    }

    /**
     * P5: Lesen (ein PDF kann dauern) im Hintergrund, das Feld ist solange gesperrt; die Frage nach dem Konto und das Übernehmen kommen danach auf dem
     * Oberflächen-Thread.
     */
    private void importierenImHintergrund(List<java.io.File> dateien) {
        importKnopf.beschaeftigt(true);
        javafx.scene.Node seite = HintergrundArbeit.seite(this); // P7: ein Reiterwechsel in Finanzen verwirft nichts
        HintergrundArbeit.starten(HintergrundArbeit.THREAD, () -> LifestyleImporte.kontoauszugLesenFuerHintergrund(dateien), gelesen -> {
            importKnopf.beschaeftigt(false);
            if (!HintergrundArbeit.nochAufSeite(seite)) {
                // P6/P7: die ganze Seite wurde verlassen; nichts wird gefragt oder übernommen
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, de.studienplaner.service.ImportText.KONTOAUSZUG_SEITE_VERLASSEN);
                return;
            }
            if (gelesen.fehler() != null) {
                FehlerKonzept.amKnopf(gelesen.fehler(), importKnopf);
            } else {
                uebernehmen(() -> LifestyleImporte.kontoauszugUebernehmen(dienst, profilId, gelesen.ergebnis(), this::kontoFragen));
            }
        }, fehler -> {
            importKnopf.beschaeftigt(false);
            FehlerKonzept.amKnopf(de.studienplaner.service.FehlerText.KONTOAUSZUG_UNLESBAR, importKnopf);
        });
    }

    /** @param kontoWahl fragt nach dem Konto (Anzahl und Zeitraum stehen dabei); leer = abgebrochen */
    void importieren(List<java.io.File> dateien, java.util.function.Function<String, java.util.Optional<String>> kontoWahl) {
        uebernehmen(() -> LifestyleImporte.kontoauszug(dienst, profilId, dateien, kontoWahl));
    }

    private void uebernehmen(java.util.function.Supplier<java.util.Optional<LifestyleImporte.Konto>> ablauf) {
        try {
            ablauf.get().ifPresent(k -> {
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, k.meldung());
                monat = YearMonth.from(k.bis());
                spanne.setValue(FinanzMuster.Spanne.MONAT);
                kontoWaehlen(k.konto());
                neuLaden();
            });
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), importKnopf);
        }
    }

    private java.util.Optional<String> kontoFragen(String frage) {
        return LifestyleImporte.kontoFragen(dienst, profilId, kontoGewaehlt(), frage);
    }

    /** Die letzten Auszüge rechts: Konto | Monat | wann. */
    private void auszuegeZeigen() {
        auszuege.getChildren().clear();
        List<LebenService.Auszug> liste = dienst.auszuege(profilId, AUSZUEGE);
        if (liste.isEmpty()) {
            auszuege.getChildren().add(Formularbausteine.grauerText(Sprache.t("Noch kein Auszug importiert.", "No statement imported yet.")));
            return;
        }
        for (LebenService.Auszug a : liste) {
            auszuege.getChildren().add(LebenBausteine.importZeile(a.konto(), FinanzMuster.zeitraumText(a.von(), a.bis()),
                    de.studienplaner.service.ImportVerlauf.wann(a.zeit(), dienst.jetzt()), a.text() + Sprache.t("\nHochgeladen am ", "\nUploaded on ")
                    + a.zeit().format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm"))));
        }
    }

    void neuLaden() {
        LebenService.Finanzseite seite = dienst.finanzseite(profilId, kontoGewaehlt(), monat); // P5: ein Lesen der Buchungen statt drei
        monat = seite.monat();
        KategorieFarbe.zuordnen(seite.kategorieFarben());
        List<Buchung> alle = seite.buchungen();
        laedt = true;
        kontenSetzen(seite.konten());
        kategorien = seite.kategorien();
        jobJeBuchung = seite.jobJeBuchung();
        List<String> eintraege = JobKategorieAuswahl.eintraege(kategorien, mitJobs);
        if (!kategorie.getItems().equals(eintraege)) {
            String text = kategorie.getEditor().getText();
            kategorie.getItems().setAll(eintraege);
            kategorie.getEditor().setText(text);
        }
        List<String> filterListe = new ArrayList<>();
        filterListe.add(ALLE_KATEGORIEN);
        filterListe.addAll(JobKategorieAuswahl.filter(kategorien, jobs, mitJobs));
        String gefiltert = filter.getValue() != null && filterListe.contains(filter.getValue()) ? filter.getValue() : ALLE_KATEGORIEN;
        filter.getItems().setAll(filterListe);
        filter.setValue(gefiltert);
        laedt = false;
        auszuegeZeigen();
        inhalt.getChildren().clear();
        Formularbausteine.sichtbar(kopf, !alle.isEmpty());
        if (alle.isEmpty()) {
            inhalt.getChildren().add(LebenBausteine.leer(Sprache.t("Trage Einnahmen und Ausgaben ein oder ziehe einen Kontoauszug rechts auf das Feld. Die Seite"
                    + " zeigt dann je Zeitraum den Saldo, und die Kategorien lernt die App von dir.",
                    "Enter income and expenses or drag an account statement onto the field on the right. The page"
                    + " then shows the balance for each period, and the app learns the categories from you."), betrag::requestFocus));
            ausgang = stand();
            return;
        }
        FinanzMuster.Spanne sp = spanne.getValue();
        YearMonth[] bereich = FinanzMuster.bereich(sp, monat, alle);
        LebenRechnung.Monat m = FinanzMuster.zeitraum(alle, bereich[0], bereich[1]);
        zurueck.setDisable(FinanzMuster.naechsterMitBuchungen(sp, monat, -1, alle).isEmpty());
        vor.setDisable(FinanzMuster.naechsterMitBuchungen(sp, monat, 1, alle).isEmpty());
        monatText.setText(FinanzMuster.spanneText(sp, monat));

        List<VBox> kacheln = new ArrayList<>();
        // Einnahmen grün mit +, Ausgaben rot mit −, Saldo nach Vorzeichen (nie nur Farbe)
        kacheln.add(LebenBausteine.kachel(Sprache.t("Einnahmen", "Income"), "+" + LebenRechnung.euro(m.einnahmen(), false), "", null, "leben-plus"));
        String vergleich = "";
        String vergleichKlasse = null;
        FinanzMuster.Schnitt vorher = FinanzMuster.schnitt(alle, monat, 3);
        Double prozent = sp == FinanzMuster.Spanne.MONAT && vorher.monate() > 0 ? LebenRechnung.abweichungProzent(m.ausgaben(), vorher.ausgaben()) : null;
        if (prozent != null) {
            vergleich = (prozent > 0 ? "▲ +" : prozent < 0 ? "▼ −" : "± ") + LebenRechnung.zahl(Math.abs(prozent), 0) + Sprache.t(" % zum Schnitt (", " % vs. average (")
                    + LebenRechnung.euro(vorher.ausgaben(), false) + ")";
            vergleichKlasse = prozent > 5 ? "leben-minus" : prozent < -5 ? "leben-plus" : null;
        }
        kacheln.add(LebenBausteine.kachel(Sprache.t("Ausgaben", "Expenses"), (m.ausgaben().signum() > 0 ? "−" : "") + LebenRechnung.euro(m.ausgaben(), false), vergleich,
                vergleichKlasse, "leben-minus"));
        String saldoKlasse = m.saldo().signum() > 0 ? "leben-plus" : m.saldo().signum() < 0 ? "leben-minus" : null;
        kacheln.add(LebenBausteine.kachel(Sprache.t("Saldo", "Balance"), LebenRechnung.euro(m.saldo(), true),
                m.saldo().signum() >= 0 ? Sprache.t("▲ im Plus", "▲ in the black") : Sprache.t("▼ im Minus", "▼ in the red"),
                saldoKlasse, saldoKlasse));
        // Sparquote statt „Meiste Ausgaben“: ein Wert sagt, wie viel von den Einnahmen bleibt (die Kategorien stehen in Filter und Tabelle)
        Double quote = LebenRechnung.sparquote(m.einnahmen(), m.saldo());
        String quoteKlasse = quote == null || quote == 0 ? null : quote > 0 ? "leben-plus" : "leben-minus";
        VBox sparquote = LebenBausteine.kachel(Sprache.t("Sparquote", "Savings rate"), quote == null ? "–" : (quote > 0 ? "+" : quote < 0 ? "−" : "") + LebenRechnung.zahl(Math.abs(quote), 0)
                + " %", quote == null ? Sprache.t("ohne Einnahmen", "no income") : Sprache.t("der Einnahmen bleiben", "of income is left"), quoteKlasse, quoteKlasse);
        javafx.scene.control.Tooltip.install(sparquote, TooltipFabrik.neu(Sprache.t("Was von den Einnahmen übrig bleibt. Gut: 10 bis 20 %.",
                "What is left of your income. Good: 10 to 20 %.")));
        kacheln.add(sparquote);

        String f = ALLE_KATEGORIEN.equals(filter.getValue()) ? null : filter.getValue();
        String q = suche.getText() == null ? "" : suche.getText().strip().toLowerCase(Locale.GERMAN);
        List<Buchung> zeigen = m.buchungen().stream().filter(b -> JobKategorieAuswahl.passt(f, b.rubrik(), jobJeBuchung.get(b.id()), jobNamen))
                .filter(b -> q.isEmpty() || text(b).toLowerCase(Locale.GERMAN).contains(q) || b.rubrik().toLowerCase(Locale.GERMAN).contains(q))
                .sorted(java.util.Comparator.comparing(Buchung::datum)).toList();
        tabelle.setItems(FXCollections.observableArrayList(zeigen));
        fixSpalte.aktualisieren(zeigen);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        inhalt.getChildren().add(LebenBausteine.kachelReihe(kacheln));
        if (sp == FinanzMuster.Spanne.MONAT) {
            budgetZeile(seite.budgets()).ifPresent(inhalt.getChildren()::add);
        }
        inhalt.getChildren().addAll(umbuchungVorschlaege(seite.umbuchungen()));
        inhalt.getChildren().add(tabelle);
        if (f != null || !q.isEmpty()) {
            inhalt.getChildren().add(Formularbausteine.grauerText(Sprache.englisch() ? zeigen.size() + " of " + m.buchungen().size() + " entries (filtered)."
                    : zeigen.size() + " von " + m.buchungen().size() + " Buchungen (gefiltert)."));
        }
        ausgang = stand();
    }

    /**
     * Budgets des Monats in einer Zeile (alle Konten): „Essen: 230,00 € von 250,00 €“, ab 90 % „(fast erreicht)“, darüber ⚠ in Rot. Leer ohne
     * Budget; der Knopf „Budgets“ oben legt sie fest.
     */
    private java.util.Optional<javafx.scene.layout.FlowPane> budgetZeile(List<de.studienplaner.service.BudgetRechnung.Stand> stand) {
        if (stand.isEmpty()) {
            return java.util.Optional.empty();
        }
        javafx.scene.layout.FlowPane zeile = new javafx.scene.layout.FlowPane(16, 4);
        zeile.getChildren().add(Formularbausteine.beschriftung(Sprache.t("Budget", "Budget")));
        for (de.studienplaner.service.BudgetRechnung.Stand s : stand) {
            Label l = new Label(de.studienplaner.service.LohnBudgetText.budget(s));
            if (s.stufe() == de.studienplaner.service.BudgetRechnung.Stufe.UEBER) {
                l.getStyleClass().add("leben-minus");
            }
            zeile.getChildren().add(l);
        }
        budgetZeileFuerTest = zeile;
        return java.util.Optional.of(zeile);
    }

    // ---------- Tests

    private javafx.scene.layout.FlowPane budgetZeileFuerTest;

    javafx.scene.layout.FlowPane budgetZeileFuerTest() {
        return budgetZeileFuerTest;
    }

    TableView<Buchung> tabelleFuerTest() {
        return tabelle;
    }

    Long bearbeitetFuerTest() {
        return bearbeitet;
    }

    javafx.scene.control.ContextMenu formJobMenueFuerTest() {
        return formJobMenue();
    }

    ComboBox<String> filterFuerTest() {
        return filter;
    }

    ToggleButton einnahmeFuerTest() {
        return einnahme;
    }

    TextField betragFuerTest() {
        return betrag;
    }

    ComboBox<String> kategorieFuerTest() {
        return kategorie;
    }

    ComboBox<FinanzMuster.Spanne> spanneFuerTest() {
        return spanne;
    }

    TextField sucheFuerTest() {
        return suche;
    }
}
