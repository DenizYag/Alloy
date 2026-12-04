package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.FinanzPrognose;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.VermoegenTipps;
import de.studienplaner.service.LebenService.PlanZeile;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finanz-Prognose (Seite Finanzen), eine Ansicht für zwei Reiter: „Kredite“ und „Vermögensaufbau“. Seit Runde 5 knapp: oben drei Kacheln mit
 * der Antwort, beim Zusatzbetrag ein grüner Satz (was er bringt), „So rechnet die App“ nur auf Klick, ein Diagramm mit Zeiger. Rechts
 * „＋ Kredit/Sparplan anlegen“ zum Aufklappen; darunter Wunschtermin (Monat und Jahr) bzw. „Infos zu deiner Situation“. Im Vermögensaufbau wählt
 * man den Zeitraum (1 bis 40 Jahre); das Diagramm zeigt Vermögen und Eingezahltes, der Abstand ist der Ertrag. Alle Zahlen kommen aus
 * {@link FinanzPrognose}; die Seite rechnet nichts.
 */
final class FinanzPrognoseAnsicht extends BorderPane implements Verlassbar {

    static final String HINWEIS = Sprache.t("Eine Rechnung, keine Anlageberatung. Zins und Rendite bleiben in der Rechnung gleich; Steuern und Gebühren fehlen.",
            "A calculation, not investment advice. Interest and return stay the same in the calculation; taxes and fees are missing.");
    static final String HINWEIS_SPAREN = Sprache.t("Eine Rechnung, keine Anlageberatung. Rendite bleibt in der Rechnung gleich; Kosten nur, wenn du sie einträgst;"
            + " Steuern fehlen.", "A calculation, not investment advice. The return stays the same in the calculation; costs only if you enter them;"
            + " taxes are missing.");
    /** Namen der Linien im Vermögens-Diagramm; Legende und Linien-Map müssen dieselben Texte nutzen. */
    private static final String VERMOEGEN = Sprache.t("Vermögen", "Wealth");
    private static final String EINGEZAHLT = Sprache.t("Eingezahlt", "Paid in");

    private final LebenService dienst;
    private final Long profilId;
    private final boolean kredit;
    private final TextField name = new TextField();
    private final TextField betrag = new TextField();
    private final TextField start = new TextField();
    /** Runde 15 (13): bis wann das Sparziel erreicht sein soll (optional). */
    private final javafx.scene.control.DatePicker zielDatum = new javafx.scene.control.DatePicker();
    private final TextField zins = new TextField();
    private final TextField monatlich = new TextField();
    private final TextField kaufkosten = new TextField();
    private final TextField laufend = new TextField();
    private final TextField extra = new TextField();
    private final Label live = new Label();
    private final javafx.scene.control.ComboBox<FinanzPrognose.Anlageart> anlage = new javafx.scene.control.ComboBox<>();
    private final Label anlageHinweis = new Label();
    private final TextField frueher = new TextField();
    private final javafx.scene.control.ComboBox<Integer> frueherMonate = new javafx.scene.control.ComboBox<>();
    private final Label schaetzText = new Label();
    private final javafx.scene.control.ComboBox<PlanZeile> zielKredit = new javafx.scene.control.ComboBox<>();
    private final javafx.scene.control.ComboBox<java.time.Month> zielMonat = new javafx.scene.control.ComboBox<>();
    private final javafx.scene.control.ComboBox<Integer> zielJahr = new javafx.scene.control.ComboBox<>();
    private final javafx.scene.control.ComboBox<FinanzPrognose.Horizont> horizont = new javafx.scene.control.ComboBox<>();
    private Klappspalte spalte;
    private final Label zielText = new Label();
    private final VBox zielBox = new VBox(6);
    private final VBox tippBox = new VBox(6);
    /** Runde 7: hat jeder gewählte Sparplan ein erreichbares Ziel? (dann ist „Zielbetrag erreicht“ wählbar) */
    private boolean zielMoeglich;
    private boolean horizontLaedt;
    /** Runde 6: für welche Kredite gerechnet wird (alle oder einer) und die Empfehlung aus den Kontodaten dazu. */
    private final javafx.scene.control.ComboBox<String> kreditWahl = new javafx.scene.control.ComboBox<>();
    static final String ALLE_KREDITE = Sprache.t("Alle Kredite", "All loans");
    private final VBox empfehlungBox = new VBox(6);
    /** Runde 6, Vermögensaufbau: welche Sparpläne gerechnet werden und welches Girokonto „Infos zu deiner Situation“ nimmt. */
    private final javafx.scene.control.ComboBox<String> planWahl = new javafx.scene.control.ComboBox<>();
    private final javafx.scene.control.ComboBox<String> kontoWahl = new javafx.scene.control.ComboBox<>();
    static final String ALLE_PLAENE = Sprache.t("Alle Sparpläne", "All savings plans");
    static final String ALLE_KONTEN = Sprache.t("Alle Konten", "All accounts");
    private final TableView<PlanZeile> tabelle = new TableView<>();
    private final VBox links = new VBox(10);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";

    /** @param kredit true = Reiter Kredite, false = Reiter Vermögensaufbau */
    FinanzPrognoseAnsicht(LebenService dienst, Long profilId, boolean kredit) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.kredit = kredit;
        setPadding(new Insets(15));
        Label hinweis = Formularbausteine.grauerText(HINWEIS);
        hinweis.setWrapText(true);
        if (!kredit) {
            hinweis.setText(HINWEIS_SPAREN);
        } else {
            dienst.bafoegDarlehenText(profilId).ifPresent(t -> hinweis.setText(HINWEIS + " " + t)); // Runde 10 (4.6)
        }
        setTop(LebenBausteine.kopf(kredit ? Sprache.t("Kredite", "Loans") : Sprache.t("Vermögensaufbau", "Wealth building"), hinweis));
        setCenter(links);
        if (kredit) {
            setRight(rechts());
        } else {
            depotFeld = new Ablagefeld(Sprache.t("DEPOT IMPORTIEREN", "IMPORT PORTFOLIO"), Sprache.t("Trade Republic: Transaktionsexport (CSV)", "Trade Republic: transaction export (CSV)"),
                    List.of(".csv", ".txt"), this::depotWaehlen,
                    dateien -> depotImportieren(dateien.get(0)));
            javafx.scene.control.Tooltip.install(depotFeld, TooltipFabrik.neu(Sprache.englisch()
                    ? "Trade Republic: Profile › Statements › Transaction export (CSV).\nBecomes the savings plan “" + LebenService.DEPOT_PLAN + "”, nothing twice."
                    : "Trade Republic: Profil › Kontoauszüge › Transaktionsexport (CSV).\nWird"
                    + " zum Sparplan „" + LebenService.DEPOT_PLAN + "“, nichts doppelt."));
            setRight(LebenBausteine.rechtsMitAblage(depotFeld, rechts()));
        }
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        tabelleAufbauen();
        neuLaden();
    }

    private String art() {
        return kredit ? LebenService.KREDIT : LebenService.SPARPLAN;
    }

    private Node rechts() {
        name.setPromptText(kredit ? Sprache.t("z. B. Studienkredit", "e.g. Student loan") : Sprache.t("z. B. Laptop oder Depot", "e.g. Laptop or portfolio"));
        betrag.setPromptText(kredit ? Sprache.t("z. B. 8.000", "e.g. 8,000") : Sprache.t("leer = kein Ziel", "empty = no goal"));
        start.setPromptText(Sprache.t("z. B. 500", "e.g. 500"));
        zins.setPromptText(kredit ? Sprache.t("z. B. 4,5", "e.g. 4.5") : Sprache.t("0 = ohne Zinsen", "0 = no interest"));
        monatlich.setPromptText(Sprache.t("z. B. 150", "e.g. 150"));
        for (TextField f : List.of(name, betrag, start, zins, monatlich, kaufkosten, laufend)) {
            f.textProperty().addListener((o, a, n) -> pruefen());
        }
        kaufkosten.setPromptText("0");
        laufend.setPromptText("0");
        // Runde 8: Geldfelder zeigen beim Verlassen „10.000,00“
        List.of(betrag, start, monatlich, kaufkosten, extra, frueher).forEach(Formularbausteine::geldFeld);
        live.setWrapText(true);
        live.getStyleClass().add("leben-wert");
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        VBox box = new VBox(8, KalenderFormular.feld(Sprache.t("Name", "Name"), name));
        if (kredit) {
            box.getChildren().addAll(KalenderFormular.feld(Sprache.t("Restschuld (€)", "Remaining debt (€)"), betrag),
                    KalenderFormular.feld(Sprache.t("Sollzins (% im Jahr)", "Interest rate (% per year)"), zins),
                    zinsSchaetzer(), KalenderFormular.feld(Sprache.t("Rate im Monat (€), Zinsen und Tilgung", "Payment per month (€), interest and repayment"), monatlich));
        } else {
            anlage.getItems().setAll(FinanzPrognose.Anlageart.values());
            anlage.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(FinanzPrognose.Anlageart a) {
                    return a == null ? "" : a.text();
                }

                @Override
                public FinanzPrognose.Anlageart fromString(String t) {
                    return null;
                }
            });
            Formularbausteine.platzhalterAuswahl(anlage, Sprache.t("Wie legst du an?", "How do you invest?"));
            anlage.setMaxWidth(Double.MAX_VALUE);
            anlage.valueProperty().addListener((o, alt, neu) -> anlageGewaehlt(alt, neu));
            anlageHinweis.setWrapText(true);
            anlageHinweis.getStyleClass().add("optionen-erklaerung");
            Formularbausteine.sichtbar(anlageHinweis, false);
            KalenderFormular.datumFeldEinrichten(zielDatum);
            Formularbausteine.optional(zielDatum, de.studienplaner.service.SparzielText.DATUM_HILFE);
            box.getChildren().addAll(KalenderFormular.feld(Sprache.t("Zielbetrag (€), leer = reiner Vermögensaufbau", "Target amount (€), empty = pure wealth building"), betrag),
                    KalenderFormular.feld(de.studienplaner.service.SparzielText.DATUM_FELD, zielDatum),
                    KalenderFormular.feld(Sprache.t("Anlageart", "Investment type"), anlage), anlageHinweis,
                    KalenderFormular.feld(Sprache.t("Schon vorhanden (€)", "Already saved (€)"), start),
                    paar(KalenderFormular.feld(Sprache.t("Sparrate im Monat (€)", "Savings per month (€)"), monatlich),
                            KalenderFormular.feld(Sprache.t("Rendite (% im Jahr)", "Return (% per year)"), zins)), kostenZeile());
        }
        box.getChildren().addAll(live, knoepfe);
        spalte = new Klappspalte(kredit ? Sprache.t("Kredit anlegen", "Add loan") : Sprache.t("Sparplan anlegen", "Add savings plan"), box);
        if (kredit) {
            spalte.abschnitt(Sprache.t("Empfehlung", "Recommendation"), empfehlungBox, false); // Runde 7: Wunschtermin gleich darunter, nicht am unteren Rand
            spalte.abschnitt(Sprache.t("Wunschtermin", "Target date"), zielBox, false); // „Schuldenfrei bis“ füllt krediteZeigen, sobald es Kredite gibt
        } else {
            // die Hinweise aus deinen Zahlen: groß, solange das Formular zu ist; sie scrollen in sich (nichts wird abgeschnitten)
            javafx.scene.control.ScrollPane rollen = new javafx.scene.control.ScrollPane(tippBox);
            rollen.setFitToWidth(true);
            rollen.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
            rollen.getStyleClass().addAll("edge-to-edge", "klapp-rollen");
            rollen.setMinHeight(120);
            spalte.abschnitt(Sprache.t("Infos zu deiner Situation", "Info on your situation"), rollen, true);
        }
        spalte.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        spalte.setMinWidth(LebenBausteine.RECHTS_BREITE);
        return spalte;
    }

    private Ablagefeld depotFeld;

    /**
     * Zwei Felder nebeneinander, genau gleich breit (spart Höhe in der rechten Spalte). Runde 8: ein Raster mit zwei Spalten zu je 50 %
     * statt einer HBox, damit die zweite Spalte („Rendite“) in jedem Paar an derselben Stelle beginnt, egal wie lang die Beschriftung ist.
     */
    private static javafx.scene.layout.GridPane paar(Node links, Node rechts) {
        javafx.scene.layout.GridPane zeile = new javafx.scene.layout.GridPane();
        zeile.setHgap(8);
        for (int i = 0; i < 2; i++) {
            javafx.scene.layout.ColumnConstraints c = new javafx.scene.layout.ColumnConstraints();
            c.setPercentWidth(50);
            c.setHgrow(Priority.ALWAYS);
            zeile.getColumnConstraints().add(c);
        }
        zeile.addRow(0, links, rechts);
        for (Node n : List.of(links, rechts)) {
            if (n instanceof javafx.scene.layout.Region r) {
                r.setMinWidth(0);
                r.setMaxWidth(Double.MAX_VALUE);
            }
        }
        return zeile;
    }

    private void depotWaehlen() {
        List<java.io.File> d = LifestyleImporte.waehlen(this, Sprache.t("Depot-Export wählen", "Choose portfolio export"), Sprache.t("Transaktionsexport (CSV)", "Transaction export (CSV)"),List.of(".csv", ".txt"));
        if (!d.isEmpty()) {
            depotImportieren(d.get(0));
        }
    }

    /** Liest den Depot-Export und bringt den Sparplan „Trade Republic“ auf den Stand; die Datei wird nicht gespeichert. */
    void depotImportieren(java.io.File datei) {
        try {
            if (datei.length() > 20L * 1024 * 1024) {
                throw new IllegalArgumentException(Sprache.t("Die Datei ist größer als 20 MB.", "The file is larger than 20 MB."));
            }
            de.studienplaner.service.DepotImport.Ergebnis e = de.studienplaner.service.DepotImport.lesen(
                    de.studienplaner.service.NotizDatei.text(java.nio.file.Files.readAllBytes(datei.toPath())));
            boolean neu = dienst.depotUebernehmen(profilId, e);
            // P6: die Meldung nennt keine Beträge (Finanzdaten); sie stehen in der Seite
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch()
                    ? "Savings plan “" + LebenService.DEPOT_PLAN + "” " + (neu ? "created" : "updated") + " (" + e.kaeufe() + " purchases)."
                    : "Sparplan „" + LebenService.DEPOT_PLAN + "“ " + (neu ? "angelegt" : "aktualisiert") + " ("
                    + e.kaeufe() + " Käufe).");
            neuLaden();
        } catch (java.io.IOException nichtLesbar) {
            FehlerKonzept.amKnopf(Sprache.t("Die Datei ließ sich nicht lesen.", "The file could not be read."), depotFeld);
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), depotFeld);
        }
    }

    /** Kosten nebeneinander (spart Höhe): je Kauf in Euro und laufend in Prozent; beide schlägt die Anlageart vor. */
    private Node kostenZeile() {
        javafx.scene.layout.GridPane zeile = paar(KalenderFormular.feld(Sprache.t("Kosten je Kauf (€)", "Cost per purchase (€)"), kaufkosten),
                KalenderFormular.feld(Sprache.t("Kosten im Jahr (%)", "Cost per year (%)"), laufend));
        javafx.scene.control.Tooltip.install(zeile, TooltipFabrik.neu(Sprache.t("Je Kauf: Ordergebühr je Sparrate.\nIm Jahr: z. B."
                + " TER eines ETF; mindert die Rendite.", "Per purchase: order fee per savings instalment.\nPer year: e.g."
                + " TER of an ETF; reduces the return.")));
        return zeile;
    }

    /** Die Rendite folgt der Anlageart, solange man sie nicht selbst geändert hat (leer oder noch der Vorschlag der alten Art). */
    private void anlageGewaehlt(FinanzPrognose.Anlageart alt, FinanzPrognose.Anlageart neu) {
        Optional<Double> jetzt = zahl(zins.getText());
        if (neu != null && (leer(zins) || alt != null && jetzt.isPresent() && jetzt.get() == alt.rendite())) {
            zins.setText(feld(neu.rendite()));
        }
        // die Kosten folgen ebenso, solange sie leer sind oder noch der Vorschlag der alten Art
        Optional<Double> k = zahl(kaufkosten.getText());
        if (neu != null && (leer(kaufkosten) || alt != null && k.isPresent() && k.get() == alt.kaufkosten())) {
            kaufkosten.setText(feld(neu.kaufkosten()));
        }
        Optional<Double> l = zahl(laufend.getText());
        if (neu != null && (leer(laufend) || alt != null && l.isPresent() && l.get() == alt.laufendeKosten())) {
            laufend.setText(feld(neu.laufendeKosten()));
        }
        Optional<String> h = neu == null ? Optional.empty() : neu.hinweis();
        anlageHinweis.setText(h.orElse(""));
        Formularbausteine.sichtbar(anlageHinweis, h.isPresent());
        pruefen();
    }

    /** „Zins unbekannt?“: aus der Restschuld vor einiger Zeit, der Restschuld jetzt und der Rate (FinanzPrognose.zinsSchaetzen). */
    private Node zinsSchaetzer() {
        javafx.scene.control.Hyperlink link = HilfeLink.aktion(Sprache.t("Zins unbekannt? Aus früherer Restschuld schätzen", "Interest rate unknown? Estimate from an earlier remaining debt"), () -> { });
        frueher.setPromptText("€");
        frueher.setPrefColumnCount(7);
        frueherMonate.getItems().setAll(3, 6, 12, 24);
        frueherMonate.setValue(12);
        frueherMonate.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer m) {
                return m == null ? "" : Sprache.englisch() ? m + " months ago" : "vor " + m + " Monaten";
            }

            @Override
            public Integer fromString(String t) {
                return null;
            }
        });
        javafx.scene.control.Button rechnen = new javafx.scene.control.Button(AnsichtText.SCHAETZEN);
        rechnen.setOnAction(e -> zinsSchaetzen());
        schaetzText.setWrapText(true);
        schaetzText.getStyleClass().add("optionen-erklaerung");
        HBox zeile = new HBox(6, frueherMonate, frueher, rechnen);
        zeile.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(4, Formularbausteine.beschriftung(Sprache.t("Restschuld damals", "Remaining debt then")), zeile, schaetzText);
        Formularbausteine.sichtbar(panel, false);
        link.setOnAction(e -> Formularbausteine.sichtbar(panel, !panel.isVisible()));
        return new VBox(2, link, panel);
    }

    void zinsSchaetzen() {
        Optional<Double> jetzt = zahl(betrag.getText());
        Optional<Double> damals = zahl(frueher.getText());
        Optional<Double> rate = zahl(monatlich.getText());
        if (jetzt.isEmpty() || damals.isEmpty() || rate.isEmpty()) {
            schaetzText.setText(Sprache.t("Trag Restschuld jetzt, Rate und die Restschuld damals ein.", "Enter the remaining debt now, the payment and the remaining debt then."));
            return;
        }
        Optional<Double> z = FinanzPrognose.zinsSchaetzen(damals.get(), jetzt.get(), rate.get(), frueherMonate.getValue());
        if (z.isPresent()) {
            zins.setText(feld(z.get()));
            schaetzText.setText(Sprache.englisch() ? "Estimated: about " + LebenRechnung.zahl(z.get(), 2) + " % per year (now entered above)."
                    : "Geschätzt: etwa " + LebenRechnung.zahl(z.get(), 2) + " % im Jahr (steht jetzt oben).");
        } else {
            schaetzText.setText(Sprache.t("Die Werte passen zu keinem Zins zwischen 0 und 60 %. Prüf Restschuld und Rate.",
                    "The values fit no interest rate between 0 and 60 %. Check the remaining debt and payment."));
        }
    }

    /** Hinweise aus deinen eigenen Zahlen (Kontoauszüge, Sparpläne, Kredite); keine allgemeinen Tipps ({@link VermoegenTipps}). */
    private void fuerDich(List<PlanZeile> zeilen) {
        // welches Girokonto: alle oder eines (Konten aus den Kontoauszügen); ohne Konten keine Auswahl
        List<String> konten = dienst.konten(profilId);
        auswahlFuellen(kontoWahl, ALLE_KONTEN, konten);
        String konto = ALLE_KONTEN.equals(kontoWahl.getValue()) ? null : kontoWahl.getValue();
        List<VermoegenTipps.Tipp> tipps = dienst.vermoegenTipps(profilId, konto, zeilen);
        VBox box = tippBox;
        box.getChildren().clear();
        if (!konten.isEmpty()) {
            kontoWahl.setMaxWidth(Double.MAX_VALUE);
            box.getChildren().add(new VBox(4, Formularbausteine.beschriftung(Sprache.t("Aus welchem Konto", "From which account")), kontoWahl));
        }
        if (tipps.isEmpty()) {
            box.getChildren().add(Formularbausteine.grauerText(Sprache.t("Gerade nichts. Mit Kontoauszügen und Krediten werden die Hinweise genauer.",
                    "Nothing right now. With account statements and loans the hints get more precise.")));
        }
        // Runde 7: ein Stil für alle; die Wichtigkeit zeigen die Zeichen (!!, !, i), nicht die Farbe. Runde 8: dieselben runden Zeichen wie in
        // „Auf einen Blick“ (das kleine „ℹ“ war schwer zu erkennen)
        for (VermoegenTipps.Tipp t : tipps) {
            Label zeichen = new Label(t.zeichen());
            zeichen.getStyleClass().add("blick-symbol");
            if (t.warnung()) {
                zeichen.getStyleClass().add("blick-symbol-achtung");
            }
            javafx.scene.control.Tooltip.install(zeichen, TooltipFabrik.neu(t.stufe() >= 2 ? Sprache.t("Wichtig", "Important") : t.warnung() ? Sprache.t("Achtung", "Caution") : Sprache.t("Info", "Info")));
            Label l = new Label(t.text());
            l.setWrapText(true);
            l.setMaxWidth(Double.MAX_VALUE);
            HBox zeile = new HBox(6, zeichen, l);
            zeile.getStyleClass().add("tipp-zeile");
            box.getChildren().add(zeile);
        }
    }

    /** „Schuldenfrei bis“: die Rate, mit der der gewählte Kredit bis zu diesem Monat getilgt ist. */
    private Node schuldenfreiBis(List<PlanZeile> zeilen) {
        zielKredit.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(PlanZeile p) {
                return p == null ? "" : p.name();
            }

            @Override
            public PlanZeile fromString(String t) {
                return null;
            }
        });
        Long vorher = zielKredit.getValue() == null ? null : zielKredit.getValue().id();
        zielKredit.getItems().setAll(zeilen);
        zielKredit.setValue(zeilen.stream().filter(z -> z.id().equals(vorher)).findFirst().orElse(zeilen.get(0)));
        if (zielMonat.getItems().isEmpty()) {
            zielMonat.getItems().setAll(java.time.Month.values());
            zielMonat.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(java.time.Month m) {
                    return m == null ? "" : m.getDisplayName(java.time.format.TextStyle.FULL, de.studienplaner.service.Sprache.locale());
                }

                @Override
                public java.time.Month fromString(String t) {
                    return null;
                }
            });
            int jetzt = dienst.heute().getYear();
            for (int j = jetzt; j <= jetzt + 40; j++) {
                zielJahr.getItems().add(j);
            }
            LocalDate inEinemJahr = dienst.heute().plusYears(1);
            zielMonat.setValue(inEinemJahr.getMonth());
            zielJahr.setValue(inEinemJahr.getYear());
            zielMonat.valueProperty().addListener((o, a, n) -> zielRechnen());
            zielJahr.valueProperty().addListener((o, a, n) -> zielRechnen());
        }
        zielKredit.setOnAction(e -> zielRechnen());
        zielText.setWrapText(true);
        HBox wahl = new HBox(8, zielKredit, zielMonat, zielJahr);
        wahl.setAlignment(Pos.CENTER_LEFT);
        VBox zeile = new VBox(4, Formularbausteine.erklaertesLabel(Sprache.t("Schuldenfrei bis", "Debt-free by"),
                Sprache.t("Wähle einen Kredit und den Monat, bis zu dem er getilgt sein soll; die App rechnet die nötige Rate.",
                        "Choose a loan and the month by which it should be repaid; the app calculates the payment needed.")), wahl);
        zielRechnen();
        return zeile; // der Satz dazu steht unter der Zeile (zielText)
    }

    void zielRechnen() {
        PlanZeile k = zielKredit.getValue();
        if (k == null || zielMonat.getValue() == null || zielJahr.getValue() == null) {
            zielText.setText("");
            return;
        }
        java.time.YearMonth bis = java.time.YearMonth.of(zielJahr.getValue(), zielMonat.getValue());
        int monate = (int) java.time.temporal.ChronoUnit.MONTHS.between(java.time.YearMonth.from(dienst.heute()), bis);
        Optional<Double> rate = FinanzPrognose.rateFuer(k.betrag() == null ? 0 : k.betrag(), k.zinsProzent(), monate);
        if (rate.isEmpty()) {
            zielText.setText(Sprache.t("Wähle einen Monat nach diesem.", "Choose a month after this one."));
            return;
        }
        double mehr = rate.get() - k.monatlich();
        zielText.setText(Sprache.englisch()
                ? "For that you need " + FinanzPrognose.euro(rate.get()) + " per month"
                + (mehr > 0.005 ? ", " + FinanzPrognose.euro(mehr) + " more than now." : mehr < -0.005 ? "; your payment is already enough." : ".")
                : "Dafür brauchst du " + FinanzPrognose.euro(rate.get()) + " im Monat"
                + (mehr > 0.005 ? ", " + FinanzPrognose.euro(mehr) + " mehr als jetzt." : mehr < -0.005 ? "; deine Rate reicht schon." : "."));
    }

    private void tabelleAufbauen() {
        TableColumn<PlanZeile, String> n = Formularbausteine.spalte(Sprache.t("Name", "Name"), PlanZeile::name);
        TableColumn<PlanZeile, String> b = Formularbausteine.spalte(kredit ? Sprache.t("Restschuld", "Remaining debt") : Sprache.t("Ziel", "Goal"),
                p -> p.betrag() == null ? "–" : FinanzPrognose.euro(p.betrag()));
        TableColumn<PlanZeile, String> z = Formularbausteine.spalte(kredit ? Sprache.t("Zins", "Interest") : Sprache.t("Rendite", "Return"),
                p -> LebenRechnung.zahl(p.zinsProzent(), 2) + " %");
        TableColumn<PlanZeile, String> m = Formularbausteine.spalte(kredit ? Sprache.t("Rate", "Payment") : Sprache.t("Sparrate", "Savings rate"),
                p -> FinanzPrognose.euro(p.monatlich()));
        TableColumn<PlanZeile, String> e = Formularbausteine.spalte(kredit ? Sprache.t("Mit deinen Raten", "With your payments") : Sprache.t("Ergebnis", "Result"),
                this::ergebnis);
        tabelle.getColumns().add(n);
        tabelle.getColumns().add(b);
        tabelle.getColumns().add(z);
        tabelle.getColumns().add(m);
        tabelle.getColumns().add(e);
        tabelle.getColumns().add(Formularbausteine.<PlanZeile>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        double[] breiten = {130, 100, 70, 90};
        List<TableColumn<PlanZeile, String>> feste = List.of(n, b, z, m);
        for (int i = 0; i < feste.size(); i++) {
            feste.get(i).setMinWidth(breiten[i]);
            feste.get(i).setPrefWidth(breiten[i]);
            feste.get(i).setMaxWidth(breiten[i]);
        }
        e.setMinWidth(300);
        e.setMaxWidth(Double.MAX_VALUE); // spaltenBreiten macht "Ergebnis" sonst fest (Notenspalte anderer Tabellen)
        Formularbausteine.nutzerTextMitTooltip(n);
        // Ergebnis ganz lesbar: der Text bricht um, die Zeile wird so hoch wie nötig (kein "…")
        tabelle.getStyleClass().add("tabelle-umbruch");
        e.setCellFactory(s -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setWrapText(true);
                setPrefHeight(javafx.scene.control.Control.USE_COMPUTED_SIZE);
            }
        });
        // Alle anderen Spalten sind fest, so bekommt "Ergebnis" den ganzen freien Platz.
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setRowFactory(x -> {
            TableRow<PlanZeile> r = new TableRow<>();
            r.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !r.isEmpty()) {
                    bearbeiten(r.getItem());
                }
            });
            return r;
        });
    }

    /** Die Antwort je Zeile: wann der Kredit getilgt bzw. das Ziel erreicht ist, sonst das Vermögen nach 1, 5 und 10 Jahren. */
    String ergebnis(PlanZeile p) {
        LocalDate heute = dienst.heute();
        if (kredit) {
            FinanzPrognose.Tilgung t = FinanzPrognose.tilgen(p.kredit());
            return Sprache.t("Getilgt ", "Repaid ") + FinanzPrognose.dauerIn(t.monate()) + " (" + FinanzPrognose.monatText(heute, t.monate())
                    + Sprache.t("), Zinsen ", "), interest ") + FinanzPrognose.euro(t.zinsen());
        }
        Optional<de.studienplaner.service.SparzielRechnung.Stand> ziel = dienst.sparziel(profilId, p.id());
        if (ziel.isPresent()) {
            return de.studienplaner.service.SparzielText.zeile(ziel.get(), dienst.planZielDatum(p.id()).orElseThrow());
        }
        if (p.betrag() == null) {
            return Sprache.t("Nach 1 Jahr ", "After 1 year ") + FinanzPrognose.euro(FinanzPrognose.kapitalNach(p.sparplan(), 1))
                    + Sprache.t(", 5 Jahren ", ", 5 years ")
                    + FinanzPrognose.euro(FinanzPrognose.kapitalNach(p.sparplan(), 5)) + Sprache.t(", 10 Jahren ", ", 10 years ")
                    + FinanzPrognose.euro(FinanzPrognose.kapitalNach(p.sparplan(), 10));
        }
        FinanzPrognose.Sparergebnis s = FinanzPrognose.sparen(p.sparplan(), 0);
        return s.monate().map(mon -> Sprache.t("Erreicht ", "Reached ") + FinanzPrognose.dauerIn(mon) + " (" + FinanzPrognose.monatText(heute, mon)
                + Sprache.t("), davon Ertrag ", "), of which return ") + FinanzPrognose.euro(s.ertrag()))
                .orElse(Sprache.t("In 100 Jahren nicht erreichbar. Erhöhe die Sparrate.", "Not reachable within 100 years. Increase the savings rate."));
    }

    /** Liest "8.000", "8000,50" oder "4,5"; leer bei leerem oder unlesbarem Text. */
    static Optional<Double> zahl(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String t = text.strip().replace(" ", "").replace("€", "").replace("%", "");
        if (t.contains(",")) {
            t = t.replace(".", "").replace(',', '.');
        } else if (t.matches("\\d{1,3}(\\.\\d{3})+")) {
            t = t.replace(".", "");
        }
        try {
            return Optional.of(Double.parseDouble(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    private static boolean leer(TextField f) {
        return f.getText() == null || f.getText().isBlank();
    }

    /** Der Grund, warum noch nicht gespeichert werden kann (null = alles da), dazu der Satz mit Zins und Tilgung des ersten Monats. */
    private void pruefen() {
        String fehler = null;
        TextField falsch = null;
        Optional<Double> b = zahl(betrag.getText());
        Optional<Double> s = zahl(start.getText());
        Optional<Double> z = zahl(zins.getText());
        Optional<Double> m = zahl(monatlich.getText());
        if (leer(name)) {
            fehler = Sprache.t("Gib einen Namen an.", "Enter a name.");
        } else if (kredit && leer(betrag)) {
            fehler = Sprache.t("Gib die Restschuld an.", "Enter the remaining debt.");
        } else if (!leer(betrag) && b.isEmpty()) {
            fehler = Sprache.t("Der Betrag ist keine Zahl.", "The amount is not a number.");
            falsch = betrag;
        } else if (!leer(start) && s.isEmpty()) {
            fehler = Sprache.t("Das Startkapital ist keine Zahl.", "The starting capital is not a number.");
            falsch = start;
        } else if (!leer(zins) && z.isEmpty()) {
            fehler = Sprache.t("Der Zins ist keine Zahl.", "The interest rate is not a number.");
            falsch = zins;
        } else if (kredit && leer(monatlich)) {
            fehler = Sprache.t("Gib die monatliche Rate an.", "Enter the monthly payment.");
        } else if (!leer(monatlich) && m.isEmpty()) {
            fehler = Sprache.t("Der monatliche Betrag ist keine Zahl.", "The monthly amount is not a number.");
            falsch = monatlich;
        } else if (!kredit && (!leer(kaufkosten) && zahl(kaufkosten.getText()).isEmpty() || !leer(laufend) && zahl(laufend.getText()).isEmpty())) {
            fehler = Sprache.t("Die Kosten sind keine Zahl.", "The costs are not a number.");
            falsch = !leer(kaufkosten) && zahl(kaufkosten.getText()).isEmpty() ? kaufkosten : laufend;
        } else {
            fehler = (kredit ? FinanzPrognose.kreditFehler(b.orElse(0.0), z.orElse(0.0), m.orElse(0.0))
                    : FinanzPrognose.sparFehler(b.orElse(null), s.orElse(0.0), z.orElse(0.0), m.orElse(0.0))
                    .or(() -> FinanzPrognose.kostenFehler(zahl(kaufkosten.getText()).orElse(0.0), zahl(laufend.getText()).orElse(0.0), m.orElse(0.0))))
                    .orElse(null);
        }
        for (TextField f : List.of(betrag, start, zins, monatlich, kaufkosten, laufend)) {
            FehlerZelle.setzen(f, f == falsch ? fehler : null);
        }
        speichern.setFehler(fehler);
        if (kredit && fehler == null) {
            FinanzPrognose.Kredit k = new FinanzPrognose.Kredit("", b.get(), z.orElse(0.0), m.get());
            live.setText(Sprache.englisch()
                    ? "In the first month: " + FinanzPrognose.euro(k.zinsenImMonat()) + " interest, " + FinanzPrognose.euro(k.tilgungImMonat()) + " repayment."
                    : "Im ersten Monat: " + FinanzPrognose.euro(k.zinsenImMonat()) + " Zinsen, " + FinanzPrognose.euro(k.tilgungImMonat()) + " Tilgung.");
        } else {
            live.setText("");
        }
    }

    boolean speichern() {
        pruefen();
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        try {
            Long id = dienst.planSpeichern(profilId, bearbeitet, art(), name.getText(), zahl(betrag.getText()).orElse(null), zahl(start.getText()).orElse(0.0),
                    zahl(zins.getText()).orElse(0.0), zahl(monatlich.getText()).orElse(0.0), kredit ? null : anlage.getValue(),
                    zahl(kaufkosten.getText()).orElse(0.0), zahl(laufend.getText()).orElse(0.0));
            if (!kredit) {
                dienst.planZielDatumSetzen(id, leer(betrag) ? null : VonBisFelder.datum(zielDatum)); // ohne Zielbetrag kein Datum
            }
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, kredit ? Sprache.t("Kredit gespeichert.", "Loan saved.") : Sprache.t("Sparplan gespeichert.", "Savings plan saved."));
        leeren();
        spalte.setOffen(false); // die Hinweise darunter sind wieder ganz zu sehen
        neuLaden();
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        for (TextField f : List.of(name, betrag, start, zins, monatlich, frueher, kaufkosten, laufend)) {
            f.clear();
        }
        anlage.setValue(null);
        KalenderFormular.datumSetzen(zielDatum, null);
        schaetzText.setText("");
        ausgang = stand();
        pruefen();
    }

    /** Runde 7: mit Tausenderpunkt („10.000,00“); {@link #zahl} liest das wieder. */
    private static String feld(double wert) {
        return LebenRechnung.euro(java.math.BigDecimal.valueOf(wert).setScale(2, java.math.RoundingMode.HALF_UP), false).replace(" €", "").strip();
    }

    private void bearbeiten(PlanZeile p) {
        spalte.setOffen(true);
        bearbeitet = p.id();
        name.setText(p.name());
        betrag.setText(p.betrag() == null ? "" : feld(p.betrag()));
        start.setText(feld(p.startkapital()));
        zins.setText(feld(p.zinsProzent()));
        monatlich.setText(feld(p.monatlich()));
        anlage.setValue(p.anlageart());
        zins.setText(feld(p.zinsProzent())); // die Art setzt sonst ihren Vorschlag
        kaufkosten.setText(kredit ? "" : feld(p.kaufkosten()));
        laufend.setText(kredit ? "" : feld(p.laufendeKosten()));
        KalenderFormular.datumSetzen(zielDatum, kredit ? null : dienst.planZielDatum(p.id()).orElse(null));
        ausgang = stand();
        name.requestFocus();
    }

    private void loeschen(PlanZeile p) {
        if (Formularbausteine.loeschen((kredit ? Sprache.t("Kredit ", "Loan ") : Sprache.t("Sparplan ", "Savings plan ")) + de.studienplaner.service.RueckfrageText.nameLoeschen(p.name()))) {
            dienst.planLoeschen(p.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        return String.join("|", name.getText(), betrag.getText(), start.getText(), zins.getText(), monatlich.getText(), String.valueOf(anlage.getValue()),
                kaufkosten.getText(), laufend.getText(), zielDatum.getEditor().getText());
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang) && !(bearbeitet == null && stand().replace("|", "").replace("null", "").isBlank());
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    void neuLaden() {
        List<PlanZeile> zeilen = dienst.plaene(profilId, art());
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        tabelle.refresh();
        links.getChildren().clear();
        zielBox.getChildren().clear();
        tippBox.getChildren().clear();
        if (zeilen.isEmpty()) {
            spalte.setOffen(true);
            if (!kredit) {
                fuerDich(zeilen);
            }
            links.getChildren().add(LebenBausteine.leer(kredit
                    ? Sprache.t("Trage deine Kredite ein: Restschuld, Sollzins und Rate. Die Seite zeigt, wann jeder getilgt ist, wie viel Zinsen du zahlst und"
                    + " was ein Zusatzbetrag im Monat bringt.", "Enter your loans: remaining debt, interest rate and payment. The page shows when each is repaid, how much interest you pay and"
                    + " what an extra amount per month achieves.")
                    : Sprache.t("Lege einen Sparplan an. Mit Zielbetrag siehst du, wann du dir etwas leisten kannst; ohne Ziel, wie dein Vermögen wächst.",
                    "Add a savings plan. With a target amount you see when you can afford something; without a goal, how your wealth grows."),
                    () -> {
                        spalte.setOffen(true);
                        name.requestFocus();
                    }));
            ausgang = stand();
            return;
        }
        if (kredit) {
            krediteZeigen(zeilen);
        } else {
            sparplaeneZeigen(zeilen);
        }
        VBox.setVgrow(tabelle, Priority.NEVER); // das Diagramm bekommt den freien Platz
        tabelle.setMinHeight(140);
        tabelle.setPrefHeight(150);
        links.getChildren().add(tabelle);
        ausgang = stand();
    }

    /**
     * Kredite in einfachen Worten: oben die Antwort (wann schuldenfrei, wie viel Zinsen), dann der Zusatzbetrag mit dem Weg, den das Geld nimmt
     * ({@link FinanzPrognose#zusatzWeg}), und ein Diagramm mit der Restschuld aller Kredite zusammen, ohne und mit Zusatz. Jede Linie endet, wenn
     * sie 0 erreicht; die Achse zeigt Jahre.
     */
    private void krediteZeigen(List<PlanZeile> alleZeilen) {
        LocalDate heute = dienst.heute();
        // Auswahl: alle Kredite oder einer; Kacheln, Satz, Diagramm und Empfehlung rechnen für die Auswahl
        String gewaehlt = kreditWahl.getValue();
        List<String> wahl = new ArrayList<>();
        wahl.add(ALLE_KREDITE);
        alleZeilen.forEach(z -> wahl.add(z.name()));
        kreditWahl.setOnAction(null);
        kreditWahl.getItems().setAll(wahl);
        kreditWahl.setValue(wahl.contains(gewaehlt) ? gewaehlt : ALLE_KREDITE);
        kreditWahl.setOnAction(e -> neuLaden());
        List<PlanZeile> zeilen = ALLE_KREDITE.equals(kreditWahl.getValue()) ? alleZeilen
                : alleZeilen.stream().filter(z -> z.name().equals(kreditWahl.getValue())).toList();
        List<FinanzPrognose.Kredit> kredite = zeilen.stream().map(PlanZeile::kredit).toList();
        double zusatz = dienst.kreditExtra(profilId);
        FinanzPrognose.Gesamt ohne = FinanzPrognose.tilgen(kredite, 0);
        FinanzPrognose.Gesamt mit = zusatz > 0 ? FinanzPrognose.tilgen(kredite, zusatz) : null;
        FinanzPrognose.KreditSummen summen = FinanzPrognose.summen(kredite);
        double raten = summen.raten();
        double zinsenJetzt = summen.zinsenImMonat();
        boolean nie = ohne.monate() >= FinanzPrognose.MAX_MONATE;
        double rest = summen.restschuld();
        List<VBox> kacheln = new ArrayList<>();
        kacheln.add(LebenBausteine.kachel(Sprache.t("Schuldenfrei", "Debt-free"), nie ? Sprache.t("nie", "never") : FinanzPrognose.monatText(heute, ohne.monate()),
                nie ? Sprache.t("Die Raten decken die Zinsen nicht.", "The payments do not cover the interest.")
                : FinanzPrognose.dauerIn(ohne.monate()) + Sprache.t(", ohne Änderung", ", without changes"), nie ? "leben-minus" : null));
        kacheln.add(LebenBausteine.kachel(Sprache.t("Restschuld heute", "Remaining debt today"), FinanzPrognose.euro(rest),
                kredite.size() == 1 ? Sprache.t("1 Kredit", "1 loan") : kredite.size() + Sprache.t(" Kredite", " loans"),
                null));
        kacheln.add(LebenBausteine.kachel(Sprache.t("Zinsen bis dahin", "Interest until then"), nie ? "–" : FinanzPrognose.euro(ohne.zinsen()),
                Sprache.englisch() ? "now " + FinanzPrognose.euro(zinsenJetzt) + " of " + FinanzPrognose.euro(raten) + " payment per month"
                : "jetzt " + FinanzPrognose.euro(zinsenJetzt) + " von " + FinanzPrognose.euro(raten) + " Rate im Monat", null));

        extra.setText(zusatz == 0 ? "" : feld(zusatz));
        extra.setPromptText(Sprache.t("z. B. 100", "e.g. 100"));
        extra.setPrefWidth(120);
        extra.setOnAction(e -> extraSpeichern());
        extra.focusedProperty().addListener((o, a, fokus) -> {
            if (!fokus) {
                extraSpeichern();
            }
        });
        HBox zusatzZeile = new HBox(8, Formularbausteine.erklaertesLabel(Sprache.t("Was wäre, wenn ich im Monat mehr zahle? (€)", "What if I pay more per month? (€)"),
                Sprache.t("Zusätzlich zu den Raten, jeden Monat.", "On top of the payments, every month.")), extra);
        zusatzZeile.setAlignment(Pos.CENTER_LEFT);
        VBox satz = new VBox(4);
        satz.getStyleClass().addAll("lauf-antwort", "kredit-zeilen", mit == null ? "lauf-antwort-info" : "lauf-antwort-gut");
        satz.setMinHeight(Region.USE_PREF_SIZE); // nie abgeschnitten: lieber wird das Diagramm kleiner
        if (mit == null) {
            Label leer = new Label(AnsichtText.TRAG_EINEN_BETRAG_EIN_DANN);
            leer.setWrapText(true);
            satz.getChildren().add(leer);
        } else {
            // Runde 9 (E1): Ergebnis zuerst, je Aussage eine Zeile, Zahlen hervorgehoben; der Monat ohne Zusatz rot (dazu das Wort „erst“)
            List<List<String>> satzZeilen = FinanzPrognose.extraZeilen(ohne, mit, zusatz, heute);
            for (int z = 0; z < satzZeilen.size(); z++) {
                javafx.scene.text.TextFlow zeile = new javafx.scene.text.TextFlow();
                List<String> teile = satzZeilen.get(z);
                for (int i = 0; i < teile.size(); i++) {
                    javafx.scene.text.Text t = new javafx.scene.text.Text(teile.get(i));
                    t.getStyleClass().add(i % 2 == 0 ? "satz-text" : z == 2 ? "text-minus" : "satz-zahl");
                    zeile.getChildren().add(t);
                }
                zeile.getStyleClass().add(z == 0 ? "satz-ergebnis" : "satz-zeile");
                zeile.setMinHeight(Region.USE_PREF_SIZE);
                satz.getChildren().add(zeile);
            }
        }
        VBox weg = new VBox(2);
        javafx.scene.control.Hyperlink wie = HilfeLink.aktion(Sprache.t("So rechnet die App ▸", "How the app calculates ▸"), () -> { });
        if (mit != null) {
            int nr = 1;
            for (String schritt : FinanzPrognose.zusatzWeg(kredite, zusatz, heute)) {
                Label l = new Label(nr++ + ". " + schritt);
                l.setWrapText(true);
                l.getStyleClass().add("optionen-erklaerung");
                weg.getChildren().add(l);
            }
        }
        Formularbausteine.sichtbar(weg, false);
        Formularbausteine.sichtbar(wie, mit != null);
        wie.setOnAction(e -> {
            Formularbausteine.sichtbar(weg, !weg.isVisible());
            wie.setText(weg.isVisible() ? Sprache.t("So rechnet die App ▾", "How the app calculates ▾") : Sprache.t("So rechnet die App ▸", "How the app calculates ▸"));
        });
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        LocalDate achsenEnde = heute.plusMonths(Math.max(ohne.verlauf().size(), mit == null ? 0 : mit.verlauf().size()) - 1L);
        linien.put(Sprache.t("Restschuld mit deinen Raten", "Remaining debt with your payments"), punkte(ohne.verlauf(), heute, achsenEnde));
        if (mit != null) {
            linien.put(Sprache.englisch() ? "With " + FinanzPrognose.euro(zusatz) + " more per month" : "Mit " + FinanzPrognose.euro(zusatz) + " mehr im Monat",
                    punkte(mit.verlauf(), heute, achsenEnde));
        }
        javafx.scene.chart.LineChart<Number, Number> verlauf = LebenBausteine.linien(Sprache.t("Restschuld (€)", "Remaining debt (€)"), linien, false);
        // Runde 7: ein Satz je Punkt mit Monat und Jahr („Mai 2034: 1.529,40 € Restschuld“) statt nur dem Jahr
        List<Map<LocalDate, Double>> werteJeLinie = new ArrayList<>(linien.values());
        for (int i = 0; i < werteJeLinie.size(); i++) {
            Map<LocalDate, Double> werte = werteJeLinie.get(i);
            LebenBausteine.punktTexte(verlauf, i, tag -> werte.containsKey(tag) ? MONAT_JAHR.format(tag) + ": " + FinanzPrognose.euro(werte.get(tag))
                    + Sprache.t(" Restschuld", " remaining debt") : null);
        }
        verlauf.setLegendVisible(false); // eigene Legende darüber, die nie verschwindet
        Node legende = LebenBausteine.legende(Sprache.t("Restschuld aller Kredite zusammen:", "Remaining debt of all loans combined:"), new ArrayList<>(linien.keySet()));
        VBox.setVgrow(verlauf, Priority.ALWAYS);
        verlauf.setMinHeight(90); // Runde 8: Platz für die zweite Zeile im grünen Feld
        verlauf.setPrefHeight(200);
        Node ziel = schuldenfreiBis(alleZeilen);
        HBox wahlZeile = new HBox(8, Formularbausteine.beschriftung(Sprache.t("Rechnen für", "Calculate for")), kreditWahl);
        wahlZeile.setAlignment(Pos.CENTER_LEFT);
        JetztMarke.zeitraum(verlauf, heute.withDayOfMonth(1), heute.withDayOfMonth(heute.lengthOfMonth())); // der laufende Monat
        links.getChildren().addAll(wahlZeile, LebenBausteine.kachelReihe(kacheln), zusatzZeile, satz, wie, weg, legende, verlauf);
        zielBox.getChildren().setAll(ziel, zielText);
        empfehlungZeigen(kredite);
    }

    /** Rechts: wie viel nach den Kontodaten zusätzlich ginge und was es bringt ({@link de.studienplaner.service.KreditEmpfehlung}). */
    private void empfehlungZeigen(List<FinanzPrognose.Kredit> kredite) {
        Optional<de.studienplaner.service.KreditEmpfehlung.Ergebnis> e = de.studienplaner.service.KreditEmpfehlung.rechnen(
                de.studienplaner.service.FinanzMuster.schnitt(dienst.buchungen(profilId), java.time.YearMonth.from(dienst.heute()), 3), kredite);
        if (e.isEmpty()) {
            Label ohne = Formularbausteine.grauerText(Sprache.t("Importiere Kontoauszüge (Finanzen › Einnahmen und Ausgaben), dann schlägt die App vor, wie"
                    + " viel du im Monat zusätzlich tilgen könntest.", "Import account statements (Finances › Income and expenses), then the app suggests how"
                    + " much extra you could repay each month."));
            ohne.setWrapText(true);
            empfehlungBox.getChildren().setAll(ohne);
            return;
        }
        Label satz = new Label(de.studienplaner.service.KreditEmpfehlung.satz(e.get(), dienst.heute(),
                ALLE_KREDITE.equals(kreditWahl.getValue()) ? null : kreditWahl.getValue()));
        satz.setWrapText(true);
        satz.getStyleClass().addAll("lauf-antwort", e.get().betrag() > 0 ? "lauf-antwort-gut" : "lauf-antwort-info");
        satz.setMinHeight(Region.USE_PREF_SIZE);
        javafx.scene.control.Tooltip.install(satz, TooltipFabrik.neu(de.studienplaner.service.KreditEmpfehlung.rechenweg(e.get())));
        empfehlungBox.getChildren().setAll(satz);
        if (e.get().betrag() > 0) {
            javafx.scene.control.Hyperlink rechnen = HilfeLink.aktion(Sprache.t("Links mit diesem Betrag rechnen", "Calculate on the left with this amount"), () -> {
                extra.setText(feld(e.get().betrag()));
                extraSpeichern();
            });
            empfehlungBox.getChildren().add(rechnen);
        }
    }

    javafx.scene.control.ComboBox<String> kreditWahlFuerTest() {
        return kreditWahl;
    }

    javafx.scene.control.ComboBox<FinanzPrognose.Horizont> horizontFuerTest() {
        return horizont;
    }

    javafx.scene.control.ComboBox<String> planWahlFuerTest() {
        return planWahl;
    }

    javafx.scene.control.ComboBox<String> kontoWahlFuerTest() {
        return kontoWahl;
    }

    VBox empfehlungFuerTest() {
        return empfehlungBox;
    }

    private void extraSpeichern() {
        Optional<Double> wert = zahl(extra.getText());
        if (!leer(extra) && wert.isEmpty()) {
            FehlerZelle.setzen(extra, "Der Zusatzbetrag ist keine Zahl.");
            return;
        }
        double neu = wert.orElse(0.0);
        if (neu == dienst.kreditExtra(profilId)) {
            return;
        }
        try {
            dienst.kreditExtraSetzen(profilId, neu);
            FehlerZelle.setzen(extra, null);
            neuLaden();
        } catch (IllegalArgumentException falsch) {
            FehlerZelle.setzen(extra, falsch.getMessage());
        }
    }

    /** Füllt eine Auswahl „alle oder einer“ neu und behält die Wahl, wenn es sie noch gibt; ein Wechsel lädt neu. */
    private void auswahlFuellen(javafx.scene.control.ComboBox<String> box, String alle, List<String> namen) {
        String vorher = box.getValue();
        List<String> wahl = new ArrayList<>();
        wahl.add(alle);
        wahl.addAll(namen);
        box.setOnAction(null);
        box.getItems().setAll(wahl);
        box.setValue(wahl.contains(vorher) ? vorher : alle);
        box.setOnAction(e -> neuLaden());
    }

    private void sparplaeneZeigen(List<PlanZeile> alleZeilen) {
        LocalDate heute = dienst.heute();
        auswahlFuellen(planWahl, ALLE_PLAENE, alleZeilen.stream().map(PlanZeile::name).toList());
        List<PlanZeile> zeilen = ALLE_PLAENE.equals(planWahl.getValue()) ? alleZeilen
                : alleZeilen.stream().filter(z -> z.name().equals(planWahl.getValue())).toList();
        List<FinanzPrognose.Sparplan> plaene = zeilen.stream().map(PlanZeile::sparplan).toList();
        if (horizont.getItems().isEmpty()) {
            horizont.getItems().setAll(FinanzPrognose.Horizont.values());
            horizont.setConverter(new javafx.util.StringConverter<>() {
                @Override
                public String toString(FinanzPrognose.Horizont h) {
                    return h == null ? "" : h.text();
                }

                @Override
                public FinanzPrognose.Horizont fromString(String t) {
                    return null;
                }
            });
            horizont.setValue(FinanzPrognose.Horizont.ZEHN_JAHRE);
            horizont.valueProperty().addListener((o, a, n) -> {
                if (!horizontLaedt) {
                    neuLaden();
                }
            });
            // Runde 7: „Zielbetrag erreicht“ ist grau, solange nicht jeder gewählte Sparplan ein erreichbares Ziel hat
            horizont.setCellFactory(l -> new javafx.scene.control.ListCell<>() {
                @Override
                protected void updateItem(FinanzPrognose.Horizont h, boolean leer) {
                    super.updateItem(h, leer);
                    setText(leer || h == null ? null : h.text());
                    setDisable(h == FinanzPrognose.Horizont.ZIEL && !zielMoeglich);
                }
            });
        }
        // Runde 7: mit Ziel zeigt die Seite von selbst, wann es erreicht ist; ohne Ziel gibt es die Wahl nicht
        java.util.OptionalInt bisZiel = FinanzPrognose.monateBisZiel(plaene);
        horizontLaedt = true;
        if (bisZiel.isPresent() && !zielMoeglich) {
            horizont.setValue(FinanzPrognose.Horizont.ZIEL);
        } else if (bisZiel.isEmpty() && horizont.getValue() == FinanzPrognose.Horizont.ZIEL) {
            horizont.setValue(FinanzPrognose.Horizont.ZEHN_JAHRE);
        }
        zielMoeglich = bisZiel.isPresent();
        horizontLaedt = false;
        FinanzPrognose.Horizont h = horizont.getValue();
        boolean bisZumZiel = h == FinanzPrognose.Horizont.ZIEL;
        List<FinanzPrognose.Stand> verlaufDaten = bisZumZiel ? FinanzPrognose.verlaufBisZiel(plaene, bisZiel.getAsInt())
                : FinanzPrognose.verlauf(plaene, h);
        FinanzPrognose.Stand ende = verlaufDaten.get(verlaufDaten.size() - 1);
        List<VBox> kacheln = new ArrayList<>();
        VBox heuteKachel = LebenBausteine.kachel(Sprache.t("Heute", "Today"), FinanzPrognose.euro(verlaufDaten.get(0).vermoegen()),
                zeilen.size() == 1 ? Sprache.t("1 Sparplan", "1 savings plan") : zeilen.size() + Sprache.t(" Sparpläne", " savings plans"), null);
        javafx.scene.control.Tooltip.install(heuteKachel, TooltipFabrik.neu(Sprache.t("„Schon vorhanden“ der gewählten Sparpläne (ohne Girokonto).",
                "“Already saved” of the selected savings plans (without current account).")));
        kacheln.add(heuteKachel);
        kacheln.add(LebenBausteine.kachel(Sprache.t("Sparrate", "Savings rate"), FinanzPrognose.euro(FinanzPrognose.sparrate(plaene)),
                Sprache.t("im Monat", "per month"), null));
        double zielSumme = FinanzPrognose.zielSumme(plaene);
        if (bisZumZiel) {
            kacheln.add(LebenBausteine.kachel(Sprache.t("Ziel erreicht", "Goal reached"), FinanzPrognose.monatText(heute, bisZiel.getAsInt()),
                    FinanzPrognose.dauerIn(bisZiel.getAsInt()) + " · " + FinanzPrognose.euro(zielSumme), "leben-plus"));
        } else {
            kacheln.add(LebenBausteine.kachel(Sprache.englisch() ? "In " + (h.jahre() == 1 ? "1 year" : h.jahre() + " years")
                    : "In " + (h.jahre() == 1 ? "1 Jahr" : h.jahre() + " Jahren"), FinanzPrognose.euro(ende.vermoegen()),
                    Sprache.englisch() ? "▲ of which " + FinanzPrognose.euro(ende.ertrag()) + " return"
                    : "▲ davon " + FinanzPrognose.euro(ende.ertrag()) + " Ertrag", "leben-plus"));
        }
        // Runde 9 (A3): Punkte wie bei den Krediten auf den Achsenstrichen, dazu Start und Ende (dieselbe Stelle: punkte)
        List<FinanzPrognose.Stand> monatlich = FinanzPrognose.verlaufMonatlich(plaene, ende.monat());
        Map<String, Map<LocalDate, Double>> linien = vermoegenLinien(plaene, ende.monat(), heute);
        Map<LocalDate, FinanzPrognose.Stand> jeTag = new LinkedHashMap<>();
        java.time.YearMonth start = java.time.YearMonth.from(heute);
        for (LocalDate tag : linien.get(VERMOEGEN).keySet()) {
            jeTag.put(tag, monatlich.get((int) java.time.temporal.ChronoUnit.MONTHS.between(start, java.time.YearMonth.from(tag))));
        }
        // Runde 7: das Ziel als gerade Linie (ohne Punkte), wenn es eines gibt
        if (bisZiel.isPresent()) { // nur wenn jeder gewählte Plan ein Ziel hat, sonst wäre die Summe irreführend
            Map<LocalDate, Double> ziel = new LinkedHashMap<>();
            ziel.put(heute.plusMonths(verlaufDaten.get(0).monat()), zielSumme);
            ziel.put(heute.plusMonths(ende.monat()), zielSumme);
            linien.put(Sprache.t("Ziel", "Goal"), ziel);
        }
        javafx.scene.chart.LineChart<Number, Number> verlauf = LebenBausteine.linien("€", linien, true);
        verlauf.getStyleClass().add("vermoegen-diagramm"); // Neon-Rot für „Vermögen“ (Linie und Punkte, siehe CSS); Runde 8: „Eingezahlt“ gestrichelt, ohne Rendite liegt sie sonst genau auf „Vermögen“
        verlauf.setLegendVisible(false);
        // der aktuelle Zeitraum nach der Achse: bis 1 Jahr der laufende Monat, sonst das laufende Jahr
        JetztMarke.zeitraum(verlauf, heute.withDayOfMonth(1), heute.withDayOfMonth(heute.lengthOfMonth()));
        LebenBausteine.punktTexte(verlauf, 0, tag -> {
            FinanzPrognose.Stand st = jeTag.get(tag);
            return st == null ? null : MONAT_JAHR.format(tag) + "\n" + VERMOEGEN + ": "
                    + FinanzPrognose.euro(st.vermoegen()) + "\n" + EINGEZAHLT + ": " + FinanzPrognose.euro(st.eingezahlt())
                    + Sprache.t("\nErtrag: ", "\nReturn: ") + FinanzPrognose.euro(st.ertrag());
        });
        LebenBausteine.punktTexte(verlauf, 1, tag -> null);
        verlauf.setMinHeight(160);
        verlauf.setPrefHeight(240);
        VBox.setVgrow(verlauf, Priority.ALWAYS);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        List<String> legende = new ArrayList<>(List.of(VERMOEGEN, EINGEZAHLT));
        if (bisZiel.isPresent()) {
            legende.add(Sprache.t("Ziel ", "Goal ") + FinanzPrognose.euro(zielSumme));
        }
        HBox legendeBox = LebenBausteine.legende(null, legende, Map.of(EINGEZAHLT, Sprache.t("Der Abstand zur roten Linie ist der Ertrag.", "The gap to the red line is the return.")),
                java.util.Set.of(EINGEZAHLT));
        legendeBox.getStyleClass().add("vermoegen-legende"); // „Vermögen“ in Neon-Rot wie die Linie
        HBox kopf = new HBox(12, legendeBox, luecke,
                Formularbausteine.beschriftung(Sprache.t("Zeitraum", "Period")), horizont);
        kopf.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.Node zinseszins = Formularbausteine.erklaert(Formularbausteine.beschriftung(Sprache.t("Warum wird die Linie steiler?", "Why does the line get steeper?")),
                Sprache.t("Zinseszins: Der Ertrag bringt selbst wieder Ertrag.", "Compound interest: the return earns a return itself."));
        HBox wahlZeile = new HBox(8, Formularbausteine.beschriftung(Sprache.t("Rechnen mit", "Calculate with")), planWahl);
        wahlZeile.setAlignment(Pos.CENTER_LEFT);
        links.getChildren().addAll(wahlZeile, LebenBausteine.kachelReihe(kacheln), kopf, zinseszins, verlauf);
        fuerDich(alleZeilen);
    }

    private static final DateTimeFormatter MONAT_JAHR = DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale());

    /**
     * Die monatliche Restschuld als Datum → Wert: heute, jeder Strich der Achse (Monats- bzw. Jahresanfang) und das Ende (der Monat, in dem
     * sie 0 erreicht); danach gibt es keine Punkte mehr.
     */

    /** Runde 9: die Linien „Vermögen“ und „Eingezahlt“ mit denselben Punkten wie die Restschuld ({@link #punkte}). */
    static Map<String, Map<LocalDate, Double>> vermoegenLinien(List<FinanzPrognose.Sparplan> plaene, int monate, LocalDate heute) {
        List<FinanzPrognose.Stand> monatlich = FinanzPrognose.verlaufMonatlich(plaene, monate);
        LocalDate ende = heute.plusMonths(monate);
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(VERMOEGEN, punkte(monatlich.stream().map(FinanzPrognose.Stand::vermoegen).toList(), heute, ende));
        linien.put(EINGEZAHLT, punkte(monatlich.stream().map(FinanzPrognose.Stand::eingezahlt).toList(), heute, ende));
        return linien;
    }

    static Map<LocalDate, Double> punkte(List<Double> monatlich, LocalDate heute, LocalDate achsenEnde) {
        // Runde 8: Punkte auf den Strichen der Achse (Monats- oder Jahresanfang) statt an „heute + n Monate“, dazu Start und Ende.
        // achsenEnde = Ende der längsten Linie: beide Linien nutzen dieselben Striche.
        Map<LocalDate, Double> punkte = new LinkedHashMap<>();
        LocalDate ende = heute.plusMonths(monatlich.size() - 1L);
        punkte.put(heute, monatlich.get(0));
        LocalDate letzter = achsenEnde.isAfter(ende) ? achsenEnde : ende;
        DiagrammSkala.Zeitachse achse = DiagrammSkala.zeitachse(heute, letzter);
        java.time.YearMonth start = java.time.YearMonth.from(heute);
        long schritt = achse.monate() ? (long) achse.bereich().schritt() : 1;
        for (long m = LebenBausteine.monatsZahl(start) + 1; m <= LebenBausteine.monatsZahl(java.time.YearMonth.from(ende)); m++) {
            if (Math.floorMod(m, schritt) != 0) {
                continue;
            }
            LocalDate tag = LebenBausteine.monatAus(m).atDay(1);
            punkte.put(tag, monatlich.get((int) (m - LebenBausteine.monatsZahl(start))));
        }
        punkte.put(ende, monatlich.get(monatlich.size() - 1));
        return punkte;
    }

    // ---------- Tests

    TextField feldFuerTest(String welches) {
        return switch (welches) {
            case "name" -> name;
            case "betrag" -> betrag;
            case "start" -> start;
            case "zins" -> zins;
            case "extra" -> extra;
            default -> monatlich;
        };
    }

    Label liveFuerTest() {
        return live;
    }

    TableView<PlanZeile> tabelleFuerTest() {
        return tabelle;
    }

    void extraSpeichernFuerTest() {
        extraSpeichern();
    }
}
