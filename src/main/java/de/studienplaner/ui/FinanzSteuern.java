package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.SteuerPdf;
import de.studienplaner.service.SteuerRechnung;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reiter „Steuern“ (Lifestyle › Finanzen). Runde 9 (G2) entschlackt, fünf Blöcke, Ergebnis zuerst:
 * <ol>
 *   <li>Kacheln: Erstattung etwa, Mehr als pauschal (Erklärung im Tooltip), Steuerermäßigung nur, wenn es eine gibt.</li>
 *   <li>Rechts: Was du tun kannst (neutral, kein rotes „!“), darunter „Gut zu wissen“ eingeklappt.</li>
 *   <li>Was du absetzen könntest: alle Zeilen ohne Abschneiden; die Begründung eines Postens im Tooltip.</li>
 *   <li>Buchungen zuordnen: je Empfänger und Posten eine Zeile, aufklappbar; Vorschläge orange (ein Klick bestätigt), bestätigte grün.</li>
 *   <li>Rechts: Liste für die Steuererklärung, je Zeile kurzer Name und Wert (Anlage und Zeile im Tooltip); das PDF bleibt ausführlich.</li>
 * </ol>
 * Die Seite rechnet nichts: {@link SteuerRechnung} über {@link LebenService#steuer}.
 */
final class FinanzSteuern extends BorderPane {

    static final String NUR_GEFUNDENE = Sprache.t("Nur zugeordnete", "Assigned only");
    static final String ALLE = Sprache.t("Alle Ausgaben", "All expenses");
    static final String OHNE_KONTO = Sprache.t("Ohne Konto", "No account");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LebenService dienst;
    private final Long profilId;
    private final ComboBox<Integer> jahr = new ComboBox<>();
    private final ComboBox<String> konto = new ComboBox<>();
    private final ComboBox<String> filter = new ComboBox<>(FXCollections.observableArrayList(NUR_GEFUNDENE, ALLE));
    private final TableView<SteuerRechnung.Zeile> posten = new TableView<>();
    private final VBox gruppenListe = new VBox(4);
    private final VBox kacheln = new VBox();
    private final VBox rechts = new VBox(8);
    private final Set<String> offen = new HashSet<>();
    private boolean hinweiseOffen;
    private boolean laedt;
    private SteuerRechnung.Ergebnis ergebnis;
    private List<SteuerRechnung.Zuordnung> gezeigt = List.of();

    FinanzSteuern(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Label warnung = new Label(AnsichtText.SCHAETZUNG_KEINE_STEUERBERATUNG_PRUEFE_ALLES);
        warnung.getStyleClass().add("lifestyle-warnung");
        warnung.setWrapText(true);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(12, LebenBausteine.kopf(Sprache.t("Steuern", "Taxes"), warnung), luecke, new VBox(4, Formularbausteine.beschriftung(Sprache.t("Konto", "Account")), konto),
                new VBox(4, Formularbausteine.beschriftung(Sprache.t("Steuerjahr", "Tax year")), jahr));
        kopf.setAlignment(Pos.TOP_LEFT);
        setTop(kopf);
        spaltenAnlegen();
        filter.setValue(NUR_GEFUNDENE);
        for (ComboBox<?> c : List.of(jahr, konto, filter)) {
            c.setOnAction(e -> {
                if (!laedt) {
                    neuLaden();
                }
            });
        }
        neuLaden();
    }

    private void spaltenAnlegen() {
        TableColumn<SteuerRechnung.Zeile, String> name = Formularbausteine.spalte(Sprache.t("Posten", "Item"), z -> z.posten().toString());
        name.setCellFactory(s -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                SteuerRechnung.Zeile z = leer || getTableRow() == null ? null : getTableRow().getItem();
                setText(leer ? null : text);
                setTooltip(z == null || z.posten().grund().isEmpty() ? null : TooltipFabrik.neu(z.posten().grund()));
            }
        });
        TableColumn<SteuerRechnung.Zeile, String> gruppe = Formularbausteine.spalte(Sprache.t("Gruppe", "Group"), z -> z.gruppe().toString());
        TableColumn<SteuerRechnung.Zeile, String> betrag = Formularbausteine.spalte(Sprache.t("Betrag", "Amount"), z -> SteuerRechnung.euro(z.betrag()));
        TableColumn<SteuerRechnung.Zeile, String> woher = Formularbausteine.spalte(Sprache.t("Woher", "Source"), SteuerRechnung.Zeile::woher);
        posten.getColumns().add(name);
        posten.getColumns().add(gruppe);
        posten.getColumns().add(betrag);
        posten.getColumns().add(woher);
        Formularbausteine.spaltenBreiten(posten);
        Formularbausteine.rechts(betrag);
        posten.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        posten.getStyleClass().add("steuer-posten");
        posten.setPlaceholder(Formularbausteine.grauerText(Sprache.t("Noch nichts gefunden. Ordne unten Buchungen zu oder ergänze die Stammdaten.",
                "Nothing found yet. Assign entries below or complete your personal details.")));
    }

    void zuordnen(SteuerRechnung.Zuordnung z, SteuerRechnung.Posten p) {
        dienst.steuerZuordnen(profilId, z.buchung().id(), p);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.englisch() ? "“" + p + "” remembered for all entries of this payee."
                : "„" + p + "“ gemerkt für alle Buchungen dieses Empfängers.");
        javafx.application.Platform.runLater(this::neuLaden);
    }

    void neuLaden() {
        laedt = true;
        List<String> konten = dienst.konten(profilId);
        String k = konto.getValue();
        List<String> wahlKonten = konten.isEmpty() ? List.of(OHNE_KONTO) : konten;
        konto.getItems().setAll(wahlKonten);
        konto.setValue(k != null && wahlKonten.contains(k) ? k : wahlKonten.get(0));
        String gewaehltesKonto = OHNE_KONTO.equals(konto.getValue()) ? null : konto.getValue();
        Integer j = jahr.getValue();
        List<Integer> jahre = dienst.steuerJahre(profilId, gewaehltesKonto);
        jahr.getItems().setAll(jahre);
        jahr.setValue(j != null && jahre.contains(j) ? j : jahre.get(0));
        laedt = false;
        ergebnis = dienst.steuer(profilId, jahr.getValue(), gewaehltesKonto);
        List<SteuerRechnung.Zuordnung> alle = dienst.steuerBuchungen(profilId, jahr.getValue(), gewaehltesKonto);
        // 1. Ergebnis zuerst
        List<VBox> k3 = new ArrayList<>();
        k3.add(LebenBausteine.kachel(Sprache.t("Erstattung etwa", "Refund approx."), ergebnis.erstattung().map(SteuerRechnung::euro).orElse("–"),
                ergebnis.erstattung().isPresent() ? Sprache.t("Schätzung", "Estimate") : Sprache.t("Brutto fehlt (Stammdaten)", "Gross missing (personal details)"),
                ergebnis.erstattung().isPresent() ? "leben-plus" : null));
        VBox mehr = LebenBausteine.kachel(Sprache.t("Mehr als pauschal", "More than flat-rate"), SteuerRechnung.euro(ergebnis.mehrAbzug()),
                Sprache.t("senkt dein Einkommen", "lowers your income"), null);
        javafx.scene.control.Tooltip.install(mehr, TooltipFabrik.neu(Sprache.englisch()
                ? "What your receipts add beyond the flat-rate allowances everyone gets anyway. Income-related expenses "
                + SteuerRechnung.euro(ergebnis.werbungskosten()) + " (flat " + SteuerRechnung.euro(ergebnis.werte().arbeitnehmerPausch())
                + "), special expenses " + SteuerRechnung.euro(ergebnis.sonderausgaben())
                + " (flat " + SteuerRechnung.euro(ergebnis.werte().sonderausgabenPausch()) + ")."
                : "Was deine Belege über die Pauschbeträge hinaus bringen, die jeder ohnehin"
                + " bekommt. Werbungskosten " + SteuerRechnung.euro(ergebnis.werbungskosten()) + " (pauschal "
                + SteuerRechnung.euro(ergebnis.werte().arbeitnehmerPausch()) + "), Sonderausgaben " + SteuerRechnung.euro(ergebnis.sonderausgaben())
                + " (pauschal " + SteuerRechnung.euro(ergebnis.werte().sonderausgabenPausch()) + ")."));
        k3.add(mehr);
        if (ergebnis.ermaessigung() > 0) {
            k3.add(LebenBausteine.kachel(Sprache.t("Steuerermäßigung", "Tax reduction"), SteuerRechnung.euro(ergebnis.ermaessigung()),
                    Sprache.t("20 % von Handwerkern und Diensten", "20 % of tradespeople and services"), null));
        }
        kacheln.getChildren().setAll(LebenBausteine.kachelReihe(k3));
        // 3. was zählt, ohne Abschneiden (so hoch wie die Zeilen)
        posten.setItems(FXCollections.observableArrayList(ergebnis.zeilen()));
        posten.setPrefHeight(Math.max(2, ergebnis.zeilen().size() + 1) * ZEILE + 4);
        posten.setMinHeight(posten.getPrefHeight());
        // 4. Buchungen je Empfänger und Posten
        gezeigt = NUR_GEFUNDENE.equals(filter.getValue()) ? alle.stream().filter(z -> z.posten() != SteuerRechnung.Posten.KEINE).toList() : alle;
        gruppenZeigen(alle.isEmpty());
        VBox zuordnenKopf = Formularbausteine.abschnittskopf(Sprache.t("Buchungen zuordnen", "Assign entries"));
        HBox buchungKopf = new HBox(8, zuordnenKopf, filter);
        HBox.setHgrow(zuordnenKopf, Priority.ALWAYS);
        buchungKopf.setAlignment(Pos.BOTTOM_LEFT);
        ScrollPane rollen = new ScrollPane(gruppenListe);
        rollen.setFitToWidth(true);
        rollen.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(rollen, Priority.ALWAYS);
        VBox links = new VBox(8, kacheln, Formularbausteine.abschnittskopf(Sprache.t("Was du absetzen könntest", "What you could deduct")), posten, buchungKopf, rollen);
        setCenter(links);
        rechtsAufbauen();
        setRight(rechts);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
    }

    /** Zeilenhöhe der Tabelle (wie in der CSS, .steuer-posten -fx-fixed-cell-size). */
    private static final double ZEILE = 32;

    private void gruppenZeigen(boolean ohneAusgaben) {
        gruppenListe.getChildren().clear();
        if (gezeigt.isEmpty()) {
            if (ohneAusgaben) {
                gruppenListe.getChildren().add(Formularbausteine.grauerText(Sprache.t("Keine Ausgaben in diesem Jahr auf diesem Konto.", "No expenses this year on this account.")));
            } else {
                Button alleZeigen = new Button(AnsichtText.ALLE_ZEIGEN);
                alleZeigen.setOnAction(e -> filter.setValue(ALLE));
                HBox leer = new HBox(8, Formularbausteine.grauerText(Sprache.englisch() ? "Nothing assigned (filter “" + NUR_GEFUNDENE + "”)."
                        : "Nichts zugeordnet (Filter „" + NUR_GEFUNDENE + "“)."), alleZeigen);
                leer.setAlignment(Pos.CENTER_LEFT);
                gruppenListe.getChildren().add(leer);
            }
            return;
        }
        for (SteuerRechnung.Empfaengergruppe g : SteuerRechnung.gruppen(gezeigt)) {
            gruppenListe.getChildren().add(gruppenZeile(g));
        }
    }

    private VBox gruppenZeile(SteuerRechnung.Empfaengergruppe g) {
        String schluessel = g.schluessel() + "|" + g.posten();
        boolean auf = offen.contains(schluessel);
        Button klappen = Formularbausteine.symbolKnopf(auf ? "▾" : "▸", auf ? Sprache.t("Buchungen zuklappen", "Collapse entries") : Sprache.t("Einzelne Buchungen zeigen", "Show single entries"), "symbol-knopf");
        klappen.setOnAction(e -> {
            if (!offen.remove(schluessel)) {
                offen.add(schluessel);
            }
            gruppenZeigen(false);
        });
        Label text = new Label(g.text());
        text.setMinWidth(Region.USE_PREF_SIZE);
        Region l = new Region();
        HBox.setHgrow(l, Priority.ALWAYS);
        ComboBox<SteuerRechnung.Posten> wahl = new ComboBox<>(FXCollections.observableArrayList(
                java.util.Arrays.stream(SteuerRechnung.Posten.values()).filter(SteuerRechnung.Posten::waehlbar).toList()));
        wahl.setValue(g.posten());
        wahl.setOnAction(e -> {
            if (wahl.getValue() != null && wahl.getValue() != g.posten()) {
                zuordnen(g.buchungen().get(0), wahl.getValue());
            }
        });
        HBox kopf = new HBox(8, klappen, text, l, wahl);
        kopf.setAlignment(Pos.CENTER_LEFT);
        if (g.gelernt()) {
            Label ok = new Label(Symbole.ERLEDIGT + Sprache.t(" bestätigt", " confirmed"));
            ok.getStyleClass().add("leben-plus");
            kopf.getChildren().add(ok);
        } else if (g.posten() != SteuerRechnung.Posten.KEINE) {
            Button ja = new Button(Symbole.ERLEDIGT + Sprache.t(" Vorschlag", " Suggestion"));
            ja.getStyleClass().add("vorschlag-knopf");
            javafx.scene.control.Tooltip.install(ja, TooltipFabrik.neu(Sprache.t("Vorschlag der App. Klick bestätigt ihn; die App merkt sich den Empfänger.",
                    "Suggestion from the app. A click confirms it; the app remembers the payee.")));
            ja.setOnAction(e -> zuordnen(g.buchungen().get(0), g.posten()));
            kopf.getChildren().add(ja);
        }
        VBox box = new VBox(2, kopf);
        box.getStyleClass().add(g.gelernt() ? "steuer-gruppe-ok" : g.posten() != SteuerRechnung.Posten.KEINE ? "steuer-gruppe-vorschlag" : "steuer-gruppe");
        if (auf) {
            for (SteuerRechnung.Zuordnung z : g.buchungen()) {
                Label b = new Label(TAG.format(z.buchung().datum()) + " · " + LebenRechnung.euro(z.buchung().betrag().negate(), true));
                b.getStyleClass().add("buendel-posten");
                box.getChildren().add(b);
            }
        }
        return box;
    }

    private void rechtsAufbauen() {
        rechts.getChildren().clear();
        rechts.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        rechts.setMinWidth(LebenBausteine.RECHTS_BREITE);
        // 2. was du tun kannst (offen = orange, kein Fehler), Gut zu wissen eingeklappt
        rechts.getChildren().add(Formularbausteine.abschnittskopf(Sprache.t("Was du tun kannst", "What you can do")));
        if (ergebnis.fehlt().isEmpty()) {
            rechts.getChildren().add(Formularbausteine.grauerText(Sprache.t("Gerade nichts.", "Nothing right now.")));
        }
        ergebnis.fehlt().forEach(t -> rechts.getChildren().add(tipp(t, true)));
        if (!ergebnis.hinweise().isEmpty()) {
            Hyperlink gut = HilfeLink.aktion(Sprache.t("Gut zu wissen (", "Good to know (") +ergebnis.hinweise().size() + ") " + (hinweiseOffen ? "▾" : "▸"), () -> { });
            gut.setOnAction(e -> {
                hinweiseOffen = !hinweiseOffen;
                rechtsAufbauen();
            });
            rechts.getChildren().add(gut);
            if (hinweiseOffen) {
                ergebnis.hinweise().forEach(t -> rechts.getChildren().add(tipp(t, false)));
            }
        }
        // 5. die Liste: kurzer Name und Wert, die amtliche Bezeichnung im Tooltip
        rechts.getChildren().add(Formularbausteine.abschnittskopf(Sprache.t("Liste für die Steuererklärung", "List for the tax return")));
        VBox liste = new VBox(2);
        for (SteuerRechnung.Uebertrag u : ergebnis.liste()) {
            Label wo = new Label(u.kurz());
            Label wert = new Label(u.wert());
            wert.setMinWidth(Region.USE_PREF_SIZE);
            Region l = new Region();
            HBox.setHgrow(l, Priority.ALWAYS);
            HBox zeile = new HBox(8, wo, l, wert);
            javafx.scene.control.Tooltip.install(zeile, TooltipFabrik.neu(u.wo()));
            liste.getChildren().add(zeile);
        }
        if (ergebnis.liste().isEmpty()) {
            liste.getChildren().add(Formularbausteine.grauerText(Sprache.t("Noch leer.", "Still empty.")));
        }
        ScrollPane rollen = new ScrollPane(liste);
        rollen.setFitToWidth(true);
        rollen.getStyleClass().add("edge-to-edge");
        VBox.setVgrow(rollen, Priority.ALWAYS);
        Button pdf = new Button(AnsichtText.ALS_PDF_SPEICHERN);
        pdf.setDisable(ergebnis.liste().isEmpty());
        pdf.setOnAction(e -> pdfSpeichern());
        javafx.scene.control.Tooltip.install(pdf, TooltipFabrik.neu(Sprache.t("Die ausführliche Liste zum Abtippen in ELSTER, ohne Namen und ohne Buchungstexte",
                "The detailed list to type into ELSTER, without names and without entry texts")));
        rechts.getChildren().addAll(rollen, pdf);
    }

    /** Ein Tipp: offen = orange „→“ (etwas zu tun, kein Fehler), sonst blau „i“. Nie nur Farbe. */
    private static HBox tipp(String text, boolean offen) {
        Label zeichen = new Label(offen ? "→" : "i");
        zeichen.getStyleClass().add("blick-symbol");
        if (offen) {
            zeichen.getStyleClass().add("blick-symbol-offen");
        }
        Label l = new Label(text);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        HBox zeile = new HBox(6, zeichen, l);
        zeile.getStyleClass().add("tipp-zeile");
        return zeile;
    }

    private void pdfSpeichern() {
        FileChooser wahl = new FileChooser();
        wahl.setTitle(Sprache.t("PDF speichern", "Save PDF"));
        wahl.setInitialFileName(SteuerPdf.dateiname(jahr.getValue()));
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File datei = wahl.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (datei != null) {
            pdfNach(datei.toPath());
        }
    }

    /** Schreibt das PDF nach {@code ziel}; Meldung mit „Ordner öffnen“. */
    boolean pdfNach(Path ziel) {
        Path z = ziel.getFileName().toString().toLowerCase().endsWith(".pdf") ? ziel : ziel.resolveSibling(ziel.getFileName() + ".pdf");
        try {
            de.studienplaner.service.ArbeitsstundenPdf.schreiben(z, SteuerPdf.erzeugen(jahr.getValue(), ergebnis, dienst.heute()));
        } catch (java.io.IOException fehler) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, Sprache.t("Das PDF ließ sich nicht speichern. Ist die Datei noch geöffnet?",
                    "The PDF could not be saved. Is the file still open?"));
            return false;
        }
        Statusband.zeigenMitAktion(MeldungBox.Typ.ERFOLG,
                Sprache.englisch() ? "“" + z.getFileName() + "” saved." : "„" + z.getFileName() + "“ gespeichert.",
                Sprache.t("Ordner öffnen", "Open folder"), Sprache.t("Den Ordner im Explorer öffnen", "Open the folder in Explorer"),
                () -> {
                    try {
                        OrdnerOeffnen.imDateimanager(OrdnerOeffnen.ordnerVon(z));
                    } catch (RuntimeException | java.io.IOException nichtGeoeffnet) {
                        Statusband.zeigen(MeldungBox.Typ.WARNUNG, Sprache.t("Der Ordner ließ sich nicht öffnen.", "The folder could not be opened."));
                    }
                }, Statusband.DAUER_PDF_GESPEICHERT_MS);
        return true;
    }

    // ---------- Tests

    /** Die gezeigten Buchungen (vor dem Gruppieren). */
    record Buchungsliste(List<SteuerRechnung.Zuordnung> alle) {
        List<SteuerRechnung.Zuordnung> getItems() {
            return alle;
        }
    }

    ComboBox<Integer> jahrFuerTest() {
        return jahr;
    }

    ComboBox<String> filterFuerTest() {
        return filter;
    }

    TableView<SteuerRechnung.Zeile> postenFuerTest() {
        return posten;
    }

    Buchungsliste buchungenFuerTest() {
        return new Buchungsliste(gezeigt);
    }

    VBox gruppenFuerTest() {
        return gruppenListe;
    }

    SteuerRechnung.Ergebnis ergebnisFuerTest() {
        return ergebnis;
    }
}
