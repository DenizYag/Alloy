package de.studienplaner.ui;

import de.studienplaner.service.FinanzKategorien;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenRechnung.Buchung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LohnAbgleich;
import de.studienplaner.service.LohnBudgetText;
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
    private static final String ALLE_KONTEN = "Alle Konten";
    private static final String ALLE_KATEGORIEN = "Alle Kategorien";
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
    private final ToggleButton einnahme = new ToggleButton("Einnahme");
    private final ToggleButton ausgabe = new ToggleButton("Ausgabe");
    private final DatePicker datum = new DatePicker();
    private final TextField betrag = new TextField();
    private final ComboBox<String> kategorie = new ComboBox<>();
    private final TextField notiz = new TextField();
    private final SchalterZelle monatlich = new SchalterZelle("Monatlich wiederkehrend");
    /** P7: „Läuft bis“ (letzter Monat, optional), nur bei „Monatlich wiederkehrend“ sichtbar. */
    private final DatePicker laeuftBis = new DatePicker();
    private final ComboBox<String> konto = new ComboBox<>();
    /** Runde 13b: das Job-Profil einer Lohn-Einnahme (nur bei Einnahme, Kategorie „Job“ und sichtbarem Bereich Arbeit). */
    record JobWahl(Long id, String name) { }
    private static final JobWahl KEIN_JOB = new JobWahl(null, LohnBudgetText.KEIN_JOB);
    private final ComboBox<JobWahl> job = new ComboBox<>();
    private VBox jobFeld;
    private Long geladenerJob;
    private final ComboBox<FinanzMuster.Spanne> spanne = new ComboBox<>();
    private final ComboBox<String> filter = new ComboBox<>();
    private final TextField suche = new TextField();
    private final VBox auszuege = new VBox(4);
    private final Ablagefeld importKnopf;
    private final Button kontoWeg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, "Das gewählte Konto mit allen seinen Buchungen löschen",
            Formularbausteine.SYMBOL_ROT);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";
    private List<String> kategorien = List.of();
    /** Während die Zellen neu befüllt werden, löst die Auswahl der Kategorie nichts aus. */
    private boolean laedt;

    FinanzAnsicht(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        // alte Kontoauszüge: die Seite öffnet beim Monat der neuesten Buchung (monat null: das erste neuLaden holt ihn aus finanzseite)
        setPadding(new Insets(15));
        konto.setOnAction(e -> {
            if (!laedt) {
                neuLaden();
            }
        });
        konto.setTooltip(TooltipFabrik.geteilt("Zeigt nur die Buchungen dieses Kontos; neue Einträge kommen in das gewählte Konto."));
        // Runde 13c (P5): die Konten kommen mit dem ersten neuLaden aus der Finanzseite (kein eigenes Lesen der Buchungen)
        importKnopf = new Ablagefeld("KONTOAUSZUG IMPORTIEREN", LifestyleImporte.KONTO_FORMATE, LifestyleImporte.KONTO_ENDUNGEN, this::importieren,
                this::importierenImHintergrund);
        javafx.scene.control.Tooltip.install(importKnopf, TooltipFabrik.neu("PDF oder CSV aus dem Online-Banking, auch mehrere.\nNichts kommt doppelt."));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        kontoWeg.setOnAction(e -> kontoLoeschen());
        kontoWeg.disableProperty().bind(konto.valueProperty().isNull().or(konto.valueProperty().isEqualTo(ALLE_KONTEN)));
        // Runde 9: eigene Konten mit IBAN-Teil (daran erkennt der Import Umbuchungen)
        // Runde 10 (2.2): ein normaler Knopf mit Text statt eines kleinen Zahnrads
        Button konten = new Button(Symbole.EINSTELLUNGEN + " Konten");
        konten.setTooltip(TooltipFabrik.neu("Eigene Konten und IBAN-Teil"));
        konten.setOnAction(e -> KontenFenster.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, this::neuLaden));
        Button budgets = new Button("Budgets");
        budgets.setTooltip(TooltipFabrik.neu("Monatsbudget je Ausgaben-Kategorie"));
        budgets.setOnAction(e -> BudgetFenster.zeigen(getScene() == null ? null : getScene().getWindow(), dienst, profilId, this::neuLaden));
        HBox oben = new HBox(8, LebenBausteine.kopf("Finanzen", null), luecke, konto, kontoWeg, budgets, konten);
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
        betrag.setPromptText("z. B. 12,50");
        Formularbausteine.geldFeld(betrag); // Runde 8: „10.000,00“ beim Verlassen
        betrag.textProperty().addListener((o, a, n) -> pruefen());
        kategorie.setEditable(true);
        kategorie.setPromptText("optional");
        kategorie.setTooltip(TooltipFabrik.neu("Leer: Die App schlägt eine vor. Neue einfach eintippen."));
        kategorie.setMaxWidth(Double.MAX_VALUE);
        kategorie.getEditor().textProperty().addListener((o, a, n) -> pruefen());
        KategorieFarbe.auswahl(kategorie, null);
        kategorie.getEditor().textProperty().addListener((o, a, n) -> KategorieFarbe.setzen(kategorie, n));
        Formularbausteine.optional(notiz, "Wer hat bezahlt oder bekommen, wofür; danach erkennt die App wiederkehrende Zahlungen und die Kategorie.");
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        auszuege.setMinHeight(0);
        KalenderFormular.datumFeldEinrichten(laeuftBis);
        Formularbausteine.optional(laeuftBis, "Letzter Monat, in dem die Zahlung noch kommt (z. B. Abo gekündigt). Leer: ohne Ende.");
        jobFeldEinrichten();
        VBox bisFeld = KalenderFormular.feld("Läuft bis", laeuftBis);
        bisFeld.visibleProperty().bind(monatlich.selectedProperty());
        bisFeld.managedProperty().bind(monatlich.selectedProperty());
        VonBisFelder.datumsPaar(datum, laeuftBis, "Datum", "Läuft bis", monatlich::isSelected);
        VBox box = new VBox(8, Formularbausteine.abschnittskopf("Eintrag"), new HBox(4, ausgabe, einnahme), KalenderFormular.feld("Datum", datum),
                KalenderFormular.feld("Betrag (€)", betrag), KalenderFormular.feld("Empfänger und Zweck", notiz),
                KalenderFormular.feld("Kategorie", kategorie), jobFeld, monatlich, bisFeld, knoepfe, Formularbausteine.abschnittskopf("Zuletzt importierte Auszüge"),
                auszuege);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return box;
    }

    private void jobFeldEinrichten() {
        job.getItems().add(KEIN_JOB);
        dienst.jobProfile(profilId).forEach(j -> job.getItems().add(new JobWahl(j.id(), j.name())));
        job.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(JobWahl w) {
                return w == null ? "" : w.name();
            }

            @Override
            public JobWahl fromString(String t) {
                return null;
            }
        });
        job.setValue(KEIN_JOB);
        job.setMaxWidth(Double.MAX_VALUE);
        job.setTooltip(TooltipFabrik.neu(LohnBudgetText.JOB_PROFIL_TIPP));
        jobFeld = KalenderFormular.feld(LohnBudgetText.JOB_PROFIL, job);
        kategorie.getEditor().textProperty().addListener((o, a, n) -> jobFeldAktualisieren());
        kategorie.valueProperty().addListener((o, a, n) -> jobFeldAktualisieren());
        // Runde 13c: „Job“ aus der Liste gewählt: gleich die Auswahl des Job-Profils öffnen (nur nach einer Wahl des Nutzers, nie beim Laden)
        kategorie.setOnHidden(e -> {
            if (jobFeld.isVisible() && job.getValue() == KEIN_JOB && job.getScene() != null) {
                javafx.application.Platform.runLater(job::show);
            }
        });
        einnahme.selectedProperty().addListener((o, a, n) -> jobFeldAktualisieren());
        monatlich.selectedProperty().addListener((o, a, n) -> jobFeldAktualisieren());
        jobFeldAktualisieren();
    }

    /** Querverbindung zur Arbeit nur, wenn der Bereich sichtbar ist und es Job-Profile gibt. */
    private boolean arbeitSichtbar() {
        return de.studienplaner.service.AppBereiche.sichtbar(de.studienplaner.service.Navigationsziel.ARBEIT_EINSAETZE) && job.getItems().size() > 1;
    }

    private void jobFeldAktualisieren() {
        String k = kategorie.getEditor().getText() == null || kategorie.getEditor().getText().isBlank() ? kategorie.getValue()
                : kategorie.getEditor().getText();
        Formularbausteine.sichtbar(jobFeld, arbeitSichtbar() && einnahme.isSelected() && !monatlich.isSelected() && k != null
                && LohnAbgleich.KATEGORIE.equalsIgnoreCase(k.strip()));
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
        suche.setPromptText("Suchen (Empfänger, Zweck)");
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
        TableColumn<Buchung, String> d = Formularbausteine.spalte("Datum", b -> TAG.format(b.datum()));
        // Runde 9: Umbuchung und Sparen bleiben sichtbar, grau und mit ⇄ (sie zählen nirgends mit)
        TableColumn<Buchung, String> wer = Formularbausteine.spalte("Wer", b -> (FinanzKategorien.zaehlt(b) ? "" : Symbole.UMBUCHUNG + " ")
                + (b.monatlich() ? "↻ " : "") + werText(b));
        wer.setCellFactory(c -> new TextZelle(true));
        TableColumn<Buchung, String> zweck = Formularbausteine.spalte("Zweck", b -> FinanzMuster.zweck(text(b)));
        zweck.setCellFactory(c -> new TextZelle(false));
        TableColumn<Buchung, String> kat = Formularbausteine.spalte("Kategorie", Buchung::rubrik);
        kat.setCellFactory(c -> new KategorieZelle());
        TableColumn<Buchung, String> bt = Formularbausteine.spalte("Betrag", b -> LebenRechnung.euro(b.einnahme() ? b.betrag() : b.betrag().negate(), true));
        LebenBausteine.betragFarbe(bt, Buchung::einnahme);
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(wer);
        tabelle.getColumns().add(zweck);
        tabelle.getColumns().add(kat);
        tabelle.getColumns().add(bt);
        // Runde 7: Haken „Fix“ = gehört zu den Fixkosten (Bündeln unter Auswertung › Fixkosten)
        // Runde 8: Der Kopf schaltet nichts (ein Klick machte alle Buchungen zu Fixkosten); Einnahmen sind nie Fixkosten (grauer Haken).
        fixSpalte = new HakenSpalte<>("Fix", "Fixkosten (bündeln: Auswertung › Fixkosten). Kategorie mit „Fix“ setzt den Haken.", Buchung::fix,
                Buchung::einnahme, b -> "Einnahmen sind keine Fixkosten.", (b, an) -> {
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
        Formularbausteine.kopfTooltip(kat, "Wähle oder tippe eine. Die App lernt sie für gleiche Buchungen.");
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
        tabelle.setPlaceholder(new Label("In diesem Zeitraum gibt es keine Einträge."));
        tabelle.setPrefHeight(220);
    }

    private static final javafx.css.PseudoClass ZAEHLT_NICHT = javafx.css.PseudoClass.getPseudoClass("zaehlt-nicht");

    /** Runde 9: Vorschläge für Umbuchungen (nicht eindeutig): orange, ein Klick bestätigt. Höchstens drei; leer = nichts. */
    private List<HBox> umbuchungVorschlaege(List<de.studienplaner.service.Umbuchungen.Paar> vorschlaege) {
        List<HBox> zeilen = new ArrayList<>();
        DateTimeFormatter tag = DateTimeFormatter.ofPattern("dd.MM.");
        for (de.studienplaner.service.Umbuchungen.Paar p : vorschlaege.stream().limit(3).toList()) {
            Label text = new Label("Umbuchung? " + LebenRechnung.euro(p.rein().betrag(), false) + " von „" + p.raus().konto() + "“ ("
                    + tag.format(p.raus().datum()) + ") an „" + p.rein().konto() + "“ (" + tag.format(p.rein().datum()) + ")");
            text.setWrapText(true);
            Region l = new Region();
            HBox.setHgrow(l, Priority.ALWAYS);
            Button ja = new Button("Ist eine Umbuchung");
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
            setTooltip(b == null ? null : TooltipFabrik.neu(text(b) + (b.monatlich() ? "\n↻ wiederholt sich jeden Monat"
                    + (b.monatlichBis() == null ? "" : " bis " + de.studienplaner.service.ArbeitRechnung.monatText(YearMonth.from(b.monatlichBis()))) : "")
                    + (FinanzKategorien.zaehlt(b) ? "" : "\n" + Symbole.UMBUCHUNG + " Umbuchung oder Sparen: zählt nicht als Einnahme oder Ausgabe")));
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
                if (laedt || b == null || neu == null || neu.isBlank() || neu.strip().equals(b.rubrik())) {
                    return;
                }
                kategorieSetzen(b, neu.strip());
                // Runde 13c: Einnahme wird „Job“: gleich an der Zelle das Job-Profil wählen
                if (b.einnahme() && !b.monatlich() && LohnAbgleich.KATEGORIE.equalsIgnoreCase(neu.strip()) && arbeitSichtbar()) {
                    jobMenue(b.id()).show(wahl, javafx.geometry.Side.BOTTOM, 0, 0);
                }
            });
        }

        @Override
        protected void updateItem(String rubrik, boolean leer) {
            super.updateItem(rubrik, leer);
            if (leer || rubrik == null) {
                setGraphic(null);
                return;
            }
            boolean vorher = laedt;
            laedt = true;
            wahl.getItems().setAll(kategorien);
            wahl.setValue(rubrik);
            KategorieFarbe.setzen(wahl, rubrik);
            laedt = vorher;
            setText(null);
            setGraphic(wahl);
        }
    }

    /** Setzt die Kategorie und meldet, wie viele weitere Buchungen dazukamen. */
    void kategorieSetzen(Buchung b, String neu) {
        try {
            int weitere = dienst.kategorieSetzen(profilId, b.id(), neu);
            String wer = FinanzMuster.wer(text(b));
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Kategorie „" + neu + "“ gemerkt" + ("Ohne Namen".equals(wer) ? "." : " für " + wer + ".")
                    + (weitere == 0 ? "" : " " + weitere + (weitere == 1 ? " weitere Buchung" : " weitere Buchungen") + " zugeordnet.")
                    + " Künftige Importe bekommen sie von selbst.");
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), tabelle);
        }
        javafx.application.Platform.runLater(this::neuLaden); // nicht mitten im Ereignis der Zelle neu aufbauen
    }

    /** Runde 13c: die Job-Profile als kleine Auswahl an der Zelle; eine Wahl ordnet zu und gleicht ab (Gehalt still, Lohn mit Dialog bei offenen Posten). */
    javafx.scene.control.ContextMenu jobMenue(Long buchungId) {
        javafx.scene.control.ContextMenu menue = new javafx.scene.control.ContextMenu();
        job.getItems().stream().filter(w -> w.id() != null).forEach(w -> {
            javafx.scene.control.MenuItem eintrag = new javafx.scene.control.MenuItem(w.name());
            eintrag.setOnAction(e -> jobAusZelle(buchungId, w.id()));
            menue.getItems().add(eintrag);
        });
        return menue;
    }

    private void jobAusZelle(Long buchungId, Long jobId) {
        try {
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
        String t = kategorie.getEditor().getText();
        String wert = t == null || t.isBlank() ? kategorie.getValue() : t;
        return wert == null || wert.isBlank() ? dienst.kategorieVorschlag(profilId, notiz.getText()) : wert;
    }

    private void pruefen() {
        BigDecimal w = wert();
        String fehler = betrag.getText() == null || betrag.getText().isBlank() ? "Gib den Betrag ein."
                : w == null ? "Das ist kein Betrag."
                : w.signum() <= 0 ? "Der Betrag muss über 0 liegen."
                : w.stripTrailingZeros().scale() > 2 ? "Beträge haben höchstens zwei Nachkommastellen." : null;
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
            // Runde 13b: Job-Profil nur, wenn das Feld zu sehen ist und sich die Wahl geändert hat (sonst bleibt ein gelerntes)
            Long gewaehlt = job.getValue() == null ? null : job.getValue().id();
            if (jobFeld.isVisible() && !java.util.Objects.equals(gewaehlt, geladenerJob)) {
                dienst.jobZuordnen(profilId, id, gewaehlt);
            }
            if (arbeitSichtbar()) {
                gehalt = dienst.gehaltAbgleichen(profilId);
            }
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Eintrag gespeichert." + (gehalt.isEmpty() ? "" : " " + String.join(" ", gehalt)));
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
        job.setValue(KEIN_JOB);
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
            kategorie.setValue(echt.rubrik());
            kategorie.getEditor().setText(echt.rubrik());
            notiz.setText(echt.notiz() == null ? "" : echt.notiz());
            monatlich.setSelected(echt.monatlich());
            KalenderFormular.datumSetzen(laeuftBis, echt.monatlichBis());
            (echt.einnahme() ? einnahme : ausgabe).setSelected(true);
            geladenerJob = dienst.jobVon(profilId, echt.id());
            job.setValue(job.getItems().stream().filter(w -> java.util.Objects.equals(w.id(), geladenerJob)).findFirst().orElse(KEIN_JOB));
            ausgang = stand();
        });
    }

    private void loeschen(Buchung b) {
        String wer = FinanzMuster.wer(text(b));
        String name = "Ohne Namen".equals(wer) ? b.rubrik() : wer;
        String frage = b.monatlich() ? "Den wiederkehrenden Eintrag „" + name + "“ löschen? Er verschwindet aus allen Monaten."
                : "Eintrag „" + name + "“ vom " + TAG.format(b.datum()) + " löschen?";
        if (Formularbausteine.bestaetigen("Eintrag löschen", frage, "Löschen")) {
            dienst.buchungLoeschen(b.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        String k = kategorie.getEditor().getText() == null ? "" : kategorie.getEditor().getText();
        return datum.getValue() + "|" + betrag.getText() + "|" + k + "|" + notiz.getText() + "|" + monatlich.isSelected() + "|" + einnahme.isSelected()
                + "|" + (monatlich.isSelected() ? laeuftBis.getEditor().getText() : "")
                + "|" + (jobFeld != null && jobFeld.isVisible() && job.getValue() != null ? job.getValue().id() : "");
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
        if (Formularbausteine.bestaetigen("Konto löschen", "Konto „" + k + "“ mit " + anzahl + (anzahl == 1 ? " Buchung" : " Buchungen")
                + " löschen? Das lässt sich nicht rückgängig machen.", "Löschen")) {
            int weg = dienst.kontoLoeschen(profilId, k);
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Konto „" + k + "“ gelöscht (" + weg + (weg == 1 ? " Buchung)." : " Buchungen)."));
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
        List<java.io.File> dateien = LifestyleImporte.waehlen(this, "Kontoauszüge wählen", "Kontoauszug (PDF oder CSV)", LifestyleImporte.KONTO_ENDUNGEN);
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
            auszuege.getChildren().add(Formularbausteine.grauerText("Noch kein Auszug importiert."));
            return;
        }
        for (LebenService.Auszug a : liste) {
            auszuege.getChildren().add(LebenBausteine.importZeile(a.konto(), FinanzMuster.zeitraumText(a.von(), a.bis()),
                    de.studienplaner.service.ImportVerlauf.wann(a.zeit(), dienst.jetzt()), a.text() + "\nHochgeladen am "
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
        if (!kategorie.getItems().equals(kategorien)) {
            String text = kategorie.getEditor().getText();
            kategorie.getItems().setAll(kategorien);
            kategorie.getEditor().setText(text);
        }
        List<String> filterListe = new ArrayList<>();
        filterListe.add(ALLE_KATEGORIEN);
        filterListe.addAll(kategorien);
        String gefiltert = filter.getValue() != null && filterListe.contains(filter.getValue()) ? filter.getValue() : ALLE_KATEGORIEN;
        filter.getItems().setAll(filterListe);
        filter.setValue(gefiltert);
        laedt = false;
        auszuegeZeigen();
        inhalt.getChildren().clear();
        Formularbausteine.sichtbar(kopf, !alle.isEmpty());
        if (alle.isEmpty()) {
            inhalt.getChildren().add(LebenBausteine.leer("Trage Einnahmen und Ausgaben ein oder ziehe einen Kontoauszug rechts auf das Feld. Die Seite"
                    + " zeigt dann je Zeitraum den Saldo, und die Kategorien lernt die App von dir.", betrag::requestFocus));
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
        kacheln.add(LebenBausteine.kachel("Einnahmen", "+" + LebenRechnung.euro(m.einnahmen(), false), "", null, "leben-plus"));
        String vergleich = "";
        String vergleichKlasse = null;
        FinanzMuster.Schnitt vorher = FinanzMuster.schnitt(alle, monat, 3);
        Double prozent = sp == FinanzMuster.Spanne.MONAT && vorher.monate() > 0 ? LebenRechnung.abweichungProzent(m.ausgaben(), vorher.ausgaben()) : null;
        if (prozent != null) {
            vergleich = (prozent > 0 ? "▲ +" : prozent < 0 ? "▼ −" : "± ") + LebenRechnung.zahl(Math.abs(prozent), 0) + " % zum Schnitt ("
                    + LebenRechnung.euro(vorher.ausgaben(), false) + ")";
            vergleichKlasse = prozent > 5 ? "leben-minus" : prozent < -5 ? "leben-plus" : null;
        }
        kacheln.add(LebenBausteine.kachel("Ausgaben", (m.ausgaben().signum() > 0 ? "−" : "") + LebenRechnung.euro(m.ausgaben(), false), vergleich,
                vergleichKlasse, "leben-minus"));
        String saldoKlasse = m.saldo().signum() > 0 ? "leben-plus" : m.saldo().signum() < 0 ? "leben-minus" : null;
        kacheln.add(LebenBausteine.kachel("Saldo", LebenRechnung.euro(m.saldo(), true), m.saldo().signum() >= 0 ? "▲ im Plus" : "▼ im Minus",
                saldoKlasse, saldoKlasse));
        // Sparquote statt „Meiste Ausgaben“: ein Wert sagt, wie viel von den Einnahmen bleibt (die Kategorien stehen in Filter und Tabelle)
        Double quote = LebenRechnung.sparquote(m.einnahmen(), m.saldo());
        String quoteKlasse = quote == null || quote == 0 ? null : quote > 0 ? "leben-plus" : "leben-minus";
        VBox sparquote = LebenBausteine.kachel("Sparquote", quote == null ? "–" : (quote > 0 ? "+" : quote < 0 ? "−" : "") + LebenRechnung.zahl(Math.abs(quote), 0)
                + " %", quote == null ? "ohne Einnahmen" : "der Einnahmen bleiben", quoteKlasse, quoteKlasse);
        javafx.scene.control.Tooltip.install(sparquote, TooltipFabrik.neu("Was von den Einnahmen übrig bleibt. Gut: 10 bis 20 %."));
        kacheln.add(sparquote);

        String f = ALLE_KATEGORIEN.equals(filter.getValue()) ? null : filter.getValue();
        String q = suche.getText() == null ? "" : suche.getText().strip().toLowerCase(Locale.GERMAN);
        List<Buchung> zeigen = m.buchungen().stream().filter(b -> f == null || f.equals(b.rubrik()))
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
            inhalt.getChildren().add(Formularbausteine.grauerText(zeigen.size() + " von " + m.buchungen().size() + " Buchungen (gefiltert)."));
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
        zeile.getChildren().add(Formularbausteine.beschriftung("Budget"));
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

    ComboBox<JobWahl> jobFuerTest() {
        return job;
    }

    VBox jobFeldFuerTest() {
        return jobFeld;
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
