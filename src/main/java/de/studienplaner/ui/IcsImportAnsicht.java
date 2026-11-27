package de.studienplaner.ui;

import de.studienplaner.service.EntwurfJson;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.IcsDatei;
import de.studienplaner.service.IcsDateiListe;
import de.studienplaner.service.IcsDateiListe.Datei;
import de.studienplaner.service.IcsEntwurf;
import de.studienplaner.service.IcsImportService;
import de.studienplaner.service.IcsParser;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.IcsVorschau;
import de.studienplaner.service.IcsVorschau.Fehlend;
import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.IcsVorschau.Status;
import de.studienplaner.service.IcsVorschau.Zeile;
import de.studienplaner.service.ImportFehler;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import de.studienplaner.service.ModulErkennung;
import de.studienplaner.service.EntwurfAblauf;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Der Kalender-Import (ICS) in drei Stufen wie der Klausur-Termin-Import: 1 Dateien (bis 12, Quelle je Datei erkannt, Anleitung zum Einklappen), 2 Vorschau
 * (eine Zeile je Serie über alle Dateien), 3 Ergebnis. Die Oberfläche rechnet nichts: Lesen machen {@link IcsDatei} und {@link IcsParser} im Hintergrund (jede
 * Datei einzeln), die Liste {@link IcsDateiListe}, die Zeilen, ihren Status und das Lernen beim Wählen eines Moduls die {@link IcsVorschau}, Speichern der
 * {@link IcsImportService} (alles oder nichts). Keine Datei wird aufbewahrt; der Entwurf kennt nur Pfade, Haken und Zuordnungen.
 */
final class IcsImportAnsicht extends BorderPane implements Verlassbar, EntwurfAblauf {

    private static final DateTimeFormatter KURZ = DateTimeFormatter.ofPattern("dd.MM.yy");
    private static final String[] TAGE = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
    /** Der zuletzt benutzte Ordner dieser Sitzung (der Dateidialog startet dort). */
    private static File letzterOrdner;

    private final IcsImportService dienst;
    private final Long profilId;
    private final Runnable zurueck;
    private final Executor executor;

    private int schritt;
    private boolean fertig;
    private final IcsDateiListe liste = new IcsDateiListe();
    private boolean mitVergangenen;
    private IcsVorschau.Plan plan;
    private List<ModulWahl> module = List.of();
    private final Set<Long> loeschen = new HashSet<>();
    private IcsEntwurf wiederherstellen;
    private Runnable klausurImportOeffnen; // null = kein Link (Bereich Studium aus)

    private final SchrittAnzeige schritte = new SchrittAnzeige(3, this::klick);
    private ImportFuss.Knoepfe fuss;
    private final TableView<Datei> dateiTabelle = new TableView<>();
    private final TitledPane anleitung = new TitledPane();
    private final Button hinzuOben = new Button(IcsText.DATEIEN_HINZU);
    private boolean warLeer = true;
    private final TableView<Zeile> tabelle = new TableView<>();
    private final TableView<Fehlend> fehltTabelle = new TableView<>();
    private HakenSpalte<Zeile> haken;
    private HakenSpalte<Fehlend> fehltHaken;
    private final VBox hinweisVorschau = new VBox(6);
    private final Label ohneModulHinweis = new Label();
    private EntwurfSteuerung entwurfSteuerung;
    private String gespeicherterStand = "";

    IcsImportAnsicht(IcsImportService dienst, Long profilId, Runnable zurueck) {
        this(dienst, profilId, zurueck, HintergrundArbeit.THREAD);
    }

    /** Mit eigenem Ausführer (Tests). */
    IcsImportAnsicht(IcsImportService dienst, Long profilId, Runnable zurueck, Executor executor) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.zurueck = zurueck;
        this.executor = executor;
        getStyleClass().add("import-seite");
        hinzuOben.setOnAction(event -> dateiDialog());
        anleitungBauen();
        dateiTabelleBauen();
        setTop(schritte);
        dateiSchritt();
    }

    void klausurImportOeffnerSetzen(Runnable oeffnen) {
        this.klausurImportOeffnen = oeffnen;
    }

    void entwurfSteuerungSetzen(EntwurfSteuerung steuerung) {
        this.entwurfSteuerung = steuerung;
    }

    // ---------- Stufe 1: Dateien ----------

    private static Label text(String inhalt) {
        Label label = new Label(inhalt);
        label.getStyleClass().add("optionen-erklaerung");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private Label hinweisKasten(String inhalt) {
        Label kasten = text(inhalt);
        kasten.getStyleClass().add("import-warnung");
        kasten.setMaxWidth(Double.MAX_VALUE);
        return kasten;
    }

    private void klick(int ziel) {
        if (ziel == 0 && schritt == 1) {
            dateiSchritt();
        } else if (ziel == 1 && schritt == 0 && dateiGrund() == null) {
            vorschauSchritt();
        }
    }

    private void schritteAktualisieren() {
        schritte.aktualisieren(schritt, i -> i < schritt || fertig && i < 2,
                i -> i == 0 && schritt == 1 || i == 1 && schritt == 0 && dateiGrund() == null ? null : IcsText.GRUND_KEINE_DATEI,
                (i, ok) -> (ok ? "✓ " : "") + new String[] {IcsText.SCHRITT_DATEI, IcsText.SCHRITT_VORSCHAU, IcsText.SCHRITT_ERGEBNIS}[i]);
    }

    private void anleitungBauen() {
        Label stine = text(IcsText.ANLEITUNG_STINE);
        Label moodle = text(IcsText.ANLEITUNG_MOODLE);
        Label monat = text(IcsText.ANLEITUNG_MONAT);
        VBox inhalt = new VBox(6, stine, moodle, monat);
        anleitung.setText(IcsText.ANLEITUNG_TITEL);
        anleitung.setContent(inhalt);
        anleitung.setExpanded(true);
        anleitung.setAnimated(false);
        anleitung.getStyleClass().add("ics-anleitung");
    }

    private void dateiSchritt() {
        schritt = 0;
        fuss = ImportFuss.bauen(IcsText.WEITER, null, this::vorschauSchritt, zurueck);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Label erklaerung = text(IcsText.ERKLAERUNG);
        HBox oben = new HBox(12, erklaerung, luecke, hinzuOben);
        oben.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift(IcsText.TITEL), oben, anleitung, dateiTabelle, text(IcsText.DATENSCHUTZ));
        VBox.setVgrow(dateiTabelle, Priority.ALWAYS);
        inhalt.setPadding(new Insets(15));
        ziehenErlauben(inhalt);
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(fuss.fuss());
        setCenter(seite);
        listeAktualisieren();
    }

    /**
     * Ziehen von Dateien auf die Fläche: nur Dateien mit der Endung .ics, keine Ordner; sie gehen denselben Weg wie der Dialog (gelesen, nie ausgeführt). Alles
     * andere nimmt die Fläche nicht an.
     */
    private void ziehenErlauben(Region flaeche) {
        flaeche.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles() && nurIcs(event.getDragboard().getFiles())) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        flaeche.setOnDragDropped(event -> {
            boolean ok = event.getDragboard().hasFiles() && nurIcs(event.getDragboard().getFiles());
            if (ok) {
                dateienGewaehlt(event.getDragboard().getFiles().stream().map(File::toPath).toList());
            }
            event.setDropCompleted(ok);
            event.consume();
        });
    }

    /** Nur reguläre Dateien mit der Endung .ics (keine Ordner). */
    static boolean nurIcs(List<File> dateien) {
        return !dateien.isEmpty() && dateien.stream().allMatch(f -> f.isFile() && IcsDatei.istIcs(f.toPath()));
    }

    private void dateiDialog() {
        FileChooser wahl = new FileChooser();
        wahl.getExtensionFilters().add(new FileChooser.ExtensionFilter(IcsText.DATEI_FILTER, "*.ics"));
        if (letzterOrdner != null && letzterOrdner.isDirectory()) {
            wahl.setInitialDirectory(letzterOrdner);
        }
        List<File> gewaehlt = wahl.showOpenMultipleDialog(getScene() == null ? null : getScene().getWindow());
        if (gewaehlt != null && !gewaehlt.isEmpty()) {
            letzterOrdner = gewaehlt.get(0).getParentFile();
            dateienGewaehlt(gewaehlt.stream().map(File::toPath).toList());
        }
    }

    /** Eine Datei wurde gewählt (Test): Sie kommt in die Liste und wird im Hintergrund gelesen. */
    void dateiGewaehlt(Path pfad) {
        dateienGewaehlt(List.of(pfad));
    }

    /** Dateien wurden gewählt (Dialog, Ziehen, Test): jede kommt als Zeile in die Liste und wird einzeln im Hintergrund gelesen. */
    void dateienGewaehlt(List<Path> pfade) {
        for (Path pfad : pfade) {
            Datei d = liste.hinzufuegen(pfad);
            if (d == null) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, IcsText.SCHON_IN_LISTE);
            } else if (!liste.ueberGrenze(d)) {
                lesen(d, null);
            }
        }
        listeAktualisieren();
    }

    /** Liest eine Datei im Hintergrund; die Liste bleibt bedienbar. @param entwurf die Angaben aus dem Entwurf (Änderung merken, Quelle), sonst null */
    private void lesen(Datei d, IcsEntwurf.DateiDaten entwurf) {
        LocalDate heute = dienst.heute();
        HintergrundArbeit.starten(executor, () -> {
            IcsDatei.Inhalt inhalt = IcsDatei.einlesen(d.pfad);
            return new Object[] {inhalt, IcsParser.lesen(inhalt.text(), heute)};
        }, ergebnis -> {
            if (liste.gelesen(d, (IcsDatei.Inhalt) ergebnis[0], (IcsParser.Ergebnis) ergebnis[1]) == IcsDateiListe.Hinzu.SCHON_IN_LISTE) {
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, IcsText.SCHON_IN_LISTE);
            } else if (entwurf != null) {
                if (!IcsDateiListe.unveraendert(d, entwurf)) {
                    liste.hinweis(d, IcsText.ENTWURF_DATEI_GEAENDERT);
                }
                if (d.quelleWaehlbar() && Quelle.von(entwurf.quelle()) != null) {
                    liste.quelleWaehlen(d, Quelle.von(entwurf.quelle()));
                }
            }
            listeAktualisieren();
        }, grund -> {
            liste.fehler(d, grund instanceof ImportFehler ? grund.getMessage() : IcsText.NICHT_GELESEN);
            listeAktualisieren();
        });
    }

    /** Warum "Weiter" noch nicht geht; null = es geht. */
    private String dateiGrund() {
        if (liste.dateien().isEmpty()) {
            return IcsText.GRUND_KEINE_DATEI;
        }
        if (liste.liestNoch()) {
            return IcsText.GRUND_LIEST;
        }
        return liste.weiterMoeglich() ? null : IcsText.GRUND_KEINE_OK;
    }

    private void listeAktualisieren() {
        boolean leer = liste.dateien().isEmpty();
        if (leer != warLeer) {
            anleitung.setExpanded(leer); // offen, solange die Liste leer ist; danach eingeklappt (der Nutzer kann sie öffnen)
            warLeer = leer;
        }
        hinzuOben.setVisible(!leer); // leer: der Knopf steht im Leerzustand der Liste
        hinzuOben.setManaged(!leer);
        dateiTabelle.getItems().setAll(liste.dateien());
        dateiTabelle.refresh();
        if (schritt == 0 && fuss != null) {
            ImportFuss.weiterSetzen(fuss.weiter(), dateiGrund());
            schritteAktualisieren();
        }
        if (wiederherstellen != null && schritt == 0 && !liste.liestNoch() && liste.weiterMoeglich()) {
            vorschauSchritt();
        }
    }

    // ---------- Dateiliste ----------

    private static final double TEXT_SCHRIFT = 14;

    /** Der kleine Spaltenkopf (CSS spalte-kopf-klein: 11 px, fett wie jeder Tabellenkopf). */
    private static final javafx.scene.text.Font KOPF_KLEIN = javafx.scene.text.Font.font(null, javafx.scene.text.FontWeight.BOLD, 11);

    private static double textBreite(String text) {
        return textBreite(text, javafx.scene.text.Font.font(TEXT_SCHRIFT));
    }

    private static double textBreite(String text, javafx.scene.text.Font schrift) {
        javafx.scene.text.Text t = new javafx.scene.text.Text(text);
        t.setFont(schrift);
        return Math.ceil(t.getLayoutBounds().getWidth());
    }

    /** Die Breiten der festen Spalten der Dateiliste (Pixel); nur "Datei" wächst. */
    static final class DateiBreiten {
        static double erkannt() {
            return Math.max(textBreite(IcsText.QUELLE_PLATZHALTER) + 48, textBreite(IcsText.KOPF_ERKANNT) + 20);
        }

        static double zeitraum() {
            return Math.max(textBreite("28.12.2026–03.01.2027"), textBreite("September 2026")) + 20;
        }

        static double termine() {
            return textBreite("5000 (5000 vergangen)") + 20;
        }

        static double status() {
            double breit = 0;
            for (String s : List.of(IcsText.DATEI_LIEST, IcsText.DATEI_OK, IcsText.DATEI_HINWEIS, IcsText.QUELLE_PLATZHALTER, IcsText.DATEI_FEHLER)) {
                breit = Math.max(breit, textBreite(s));
            }
            return breit + 40;
        }

        static double entfernen() {
            return 44;
        }
    }

    private void dateiTabelleBauen() {
        dateiTabelle.setFixedCellSize(40);
        dateiTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Button hinzuLeer = new Button(IcsText.DATEIEN_HINZU);
        hinzuLeer.getStyleClass().add("hauptknopf");
        hinzuLeer.setOnAction(event -> dateiDialog());
        Label leerText = new Label(IcsText.LEER_LISTE);
        leerText.getStyleClass().add("leer-hinweis");
        leerText.setWrapText(true);
        VBox leer = new VBox(12, leerText, hinzuLeer);
        leer.setAlignment(Pos.CENTER);
        leer.setMaxWidth(420);
        dateiTabelle.setPlaceholder(leer);

        TableColumn<Datei, Datei> name = spalte(IcsText.KOPF_DATEI, 200);
        name.setMaxWidth(Double.MAX_VALUE);
        name.setCellFactory(sp -> new TableCell<>() {
            private final Label zeilen = zweiZeilen();

            @Override
            protected void updateItem(Datei d, boolean leer) {
                super.updateItem(d, leer);
                setText(null);
                if (leer || d == null) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                zeilen.setText(d.name());
                double breite = Math.max(40, getTableColumn().getWidth() - 14);
                zeilen.setPrefWidth(breite);
                zeilen.setMaxWidth(breite);
                setGraphic(zeilen);
                setTooltip(TooltipFabrik.neu(d.pfad.toString()));
            }
        });
        TableColumn<Datei, Datei> erkannt = spalte(IcsText.KOPF_ERKANNT, DateiBreiten.erkannt());
        erkannt.setCellFactory(sp -> new TableCell<>() {
            private final Label chip = new Label();
            private final ComboBox<Quelle> wahl = new ComboBox<>();
            private boolean fuellt;

            {
                chip.getStyleClass().add("ics-quelle-chip");
                wahl.getItems().setAll(Quelle.values());
                wahl.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Quelle q) {
                        return q == null ? "" : q.anzeige();
                    }

                    @Override
                    public Quelle fromString(String t) {
                        return null;
                    }
                });
                Formularbausteine.platzhalterAuswahl(wahl, IcsText.QUELLE_PLATZHALTER);
                wahl.setTooltip(TooltipFabrik.geteilt(IcsText.QUELLE_TIPP));
                wahl.valueProperty().addListener((o, a, b) -> {
                    Datei d = getItem();
                    if (!fuellt && d != null && b != null) {
                        liste.quelleWaehlen(d, b);
                        javafx.application.Platform.runLater(IcsImportAnsicht.this::listeAktualisieren);
                    }
                });
            }

            @Override
            protected void updateItem(Datei d, boolean leer) {
                super.updateItem(d, leer);
                setText(null);
                setAlignment(Pos.CENTER_LEFT);
                if (leer || d == null || d.ergebnis() == null) {
                    setGraphic(null);
                    return;
                }
                if (d.quelleWaehlbar()) {
                    fuellt = true;
                    wahl.setValue(d.gewaehlt());
                    fuellt = false;
                    setGraphic(wahl);
                } else {
                    chip.setText(d.quelle().anzeige());
                    setGraphic(chip);
                }
            }
        });
        TableColumn<Datei, Datei> zeitraum = textSpalte(IcsText.KOPF_ZEITRAUM, DateiBreiten.zeitraum(), IcsDateiListe::zeitraum, null);
        TableColumn<Datei, Datei> termine = textSpalte(IcsText.KOPF_TERMINE, DateiBreiten.termine(), d -> IcsDateiListe.termine(d, dienst.heute()), null);
        TableColumn<Datei, Datei> status = spalte(IcsText.KOPF_STATUS, DateiBreiten.status());
        status.setCellFactory(sp -> new TableCell<>() {
            private final Label wert = new Label();
            private final Button fehler = new Button(IcsText.DATEI_FEHLER);

            {
                fehler.getStyleClass().add("knopf-unvollstaendig");
                fehler.setOnAction(event -> {
                    Datei d = getItem();
                    if (d != null) {
                        FehlerKonzept.amKnopf(IcsDateiListe.grund(d), fehler);
                    }
                });
            }

            @Override
            protected void updateItem(Datei d, boolean leer) {
                super.updateItem(d, leer);
                setText(null);
                setTooltip(null);
                setAlignment(Pos.CENTER_LEFT);
                if (leer || d == null) {
                    setGraphic(null);
                    return;
                }
                if (d.zustand() == IcsDateiListe.Zustand.FEHLER) {
                    setGraphic(fehler);
                    return;
                }
                wert.setText(IcsDateiListe.status(d));
                wert.setTooltip(TooltipFabrik.neu(IcsDateiListe.grund(d)));
                setGraphic(wert);
            }
        });
        TableColumn<Datei, Datei> entfernen = spalte("", DateiBreiten.entfernen());
        entfernen.setCellFactory(sp -> new TableCell<>() {
            private final Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, IcsText.ENTFERNEN_TIPP, "aktion-loeschen");

            {
                weg.setOnAction(event -> {
                    Datei d = getItem();
                    if (d != null) {
                        liste.entfernen(d);
                        listeAktualisieren();
                    }
                });
            }

            @Override
            protected void updateItem(Datei d, boolean leer) {
                super.updateItem(d, leer);
                setText(null);
                setAlignment(Pos.CENTER);
                setGraphic(leer || d == null ? null : weg);
            }
        });
        dateiTabelle.getColumns().addAll(List.of(name, erkannt, zeitraum, termine, status, entfernen));
        TabellenAufbau.ordnen(dateiTabelle);
    }

    /** Eine Zelle mit bis zu zwei Zeilen (Titel, Ort); darüber still abgeschnitten, der volle Text im Tooltip; leerer Text = leere Zelle. */
    private static TableCell<Zeile, Zeile> zweiZeilenZelle(Function<Zeile, String> text) {
        return new TableCell<>() {
            private final Label zeilen = zweiZeilen();

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                setText(null);
                String t = leer || z == null ? null : text.apply(z);
                if (t == null || t.isBlank()) {
                    setGraphic(null);
                    setTooltip(null);
                    return;
                }
                zeilen.setText(t);
                double breite = Math.max(40, getTableColumn().getWidth() - 14);
                zeilen.setPrefWidth(breite);
                zeilen.setMaxWidth(breite);
                setGraphic(zeilen);
                setTooltip(TooltipFabrik.geteilt(t));
            }
        };
    }

    private static Label zweiZeilen() {
        // Ein Label als Grafik bricht um (eine Zelle bricht nie selbst um); darüber hinaus wird abgeschnitten (nie "…"), der volle Text steht im Tooltip.
        Label zeilen = new Label();
        zeilen.setWrapText(true);
        zeilen.setEllipsisString("");
        zeilen.setMinHeight(36); // feste Höhe für zwei Zeilen: die Zelle misst den Umbruch nicht selbst
        zeilen.setPrefHeight(36);
        zeilen.setMaxHeight(36);
        return zeilen;
    }

    // ---------- Stufe 2: Vorschau ----------

    /** Das Ergebnis der Rechnung im Hintergrund: die Zeilen der Vorschau und die Module zur Auswahl. */
    private record Rechnung(IcsVorschau.Plan plan, List<ModulWahl> module) {
    }

    private boolean rechnet;
    private int rechenLauf;

    private void vorschauSchritt() {
        if (dateiGrund() != null || rechnet) {
            return;
        }
        IcsEntwurf entwurf = wiederherstellen;
        wiederherstellen = null;
        rechnen(entwurf == null ? Map.of() : daten(entwurf.zeilen()), entwurf == null ? null : new HashSet<>(entwurf.loeschen()), () -> gespeicherterStand = "");
    }

    private static Map<String, IcsEntwurf.ZeileDaten> daten(List<IcsEntwurf.ZeileDaten> liste) {
        Map<String, IcsEntwurf.ZeileDaten> karte = new HashMap<>();
        if (liste != null) {
            liste.forEach(d -> karte.put(d.schluessel(), d));
        }
        return karte;
    }

    private Map<String, IcsEntwurf.ZeileDaten> auswahlMerken() {
        Map<String, IcsEntwurf.ZeileDaten> karte = new HashMap<>();
        if (plan != null) {
            plan.zeilen().forEach(z -> karte.put(z.schluessel(), new IcsEntwurf.ZeileDaten(z.schluessel(), z.gewaehlt, z.modulId, z.keinModul, z.blockiert,
                    z.herkunft == ModulErkennung.Herkunft.GEWAEHLT)));
        }
        return karte;
    }

    /**
     * Rechnet die Vorschau im Hintergrund ({@link HintergrundArbeit}: Bestand lesen, Zeilen bilden; der FX-Thread bleibt frei) und legt danach frühere Haken und
     * Zuordnungen (nach Schlüssel) wieder darüber.
     *
     * @param loeschVorher die vorgemerkten Löschungen aus einem Entwurf; null = die bisherigen bleiben (soweit es sie noch gibt)
     */
    private void rechnen(Map<String, IcsEntwurf.ZeileDaten> vorher, Set<Long> loeschVorher, Runnable danach) {
        boolean mit = mitVergangenen;
        List<IcsVorschau.Teil> teile = liste.teile();
        rechnet = true;
        int dieser = ++rechenLauf;
        if (fuss != null) {
            ImportFuss.weiterSetzen(fuss.weiter(), IcsText.GRUND_RECHNET);
        }
        HintergrundArbeit.starten(executor, () -> new Rechnung(dienst.vorschau(profilId, teile, mit), dienst.module(profilId)), r -> {
            if (dieser != rechenLauf) {
                return;
            }
            rechnet = false;
            plan = r.plan();
            module = r.module();
            if (loeschVorher != null) {
                loeschen.clear();
                loeschen.addAll(loeschVorher);
            }
            auswahlAnwenden(vorher);
            vorschauZeigen();
            danach.run();
        }, fehler -> {
            rechnet = false;
            if (fuss != null) {
                FehlerKonzept.amKnopf(IcsText.NICHT_GELESEN, fuss.weiter());
            }
        });
    }

    /** Frühere Wahl wieder darüberlegen: eine eigene Wahl des Moduls geht wie beim Wählen über {@link IcsVorschau#waehlen} (gleiche Zeilen bekommen sie mit). */
    private void auswahlAnwenden(Map<String, IcsEntwurf.ZeileDaten> vorher) {
        Set<Long> idsDerModule = new HashSet<>();
        module.forEach(m -> idsDerModule.add(m.id()));
        for (Zeile z : plan.zeilen()) {
            IcsEntwurf.ZeileDaten d = vorher.get(z.schluessel());
            if (d == null) {
                continue;
            }
            if (d.keinModul()) {
                IcsVorschau.waehlen(plan, z, null, true);
            } else if (d.modulGewaehlt() && d.modulId() != null && idsDerModule.contains(d.modulId())) {
                IcsVorschau.waehlen(plan, z, d.modulId(), false);
            }
        }
        for (Zeile z : plan.zeilen()) {
            IcsEntwurf.ZeileDaten d = vorher.get(z.schluessel());
            if (d != null) {
                z.gewaehlt = d.gewaehlt() && z.waehlbar();
                z.blockiert = z.quelle == Quelle.STINE && d.blockiert();
            }
        }
        Set<Long> moeglich = new HashSet<>();
        plan.fehlend().forEach(f -> moeglich.add(f.id()));
        loeschen.retainAll(moeglich);
    }

    private void vorschauZeigen() {
        schritt = 1;
        tabelleBauen();
        fehltBauen();
        fuss = ImportFuss.bauen(IcsText.UEBERNEHMEN, this::dateiSchritt, this::uebernehmen, zurueck);
        // EINE kompakte Zeile: Dateien, Quellen mit Monaten, ausgeblendete vergangene; rechts der Schalter
        Label kopf = text(liste.kopfzeile(plan.vergangen(), mitVergangenen));
        SchalterZelle einbeziehen = new SchalterZelle(IcsText.VERGANGENE_EINBEZIEHEN);
        einbeziehen.setTooltip(TooltipFabrik.geteilt(IcsText.VERGANGENE_TIPP));
        einbeziehen.setSelected(mitVergangenen);
        einbeziehen.selectedProperty().addListener((o, a, b) -> {
            Map<String, IcsEntwurf.ZeileDaten> merken = auswahlMerken();
            mitVergangenen = b;
            rechnen(merken, null, () -> { });
        });
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox obenZeile = new HBox(10, kopf, abstand, einbeziehen);
        obenZeile.setAlignment(Pos.CENTER_LEFT);
        hinweisVorschauFuellen();
        VBox inhalt = new VBox(8, Formularbausteine.ueberschrift(IcsText.TITEL), obenZeile, hinweisVorschau, ohneModulHinweis, tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        if (!plan.fehlend().isEmpty()) {
            inhalt.getChildren().add(fehltBox());
        }
        inhalt.setPadding(new Insets(15));
        BorderPane seite = new BorderPane(inhalt);
        seite.setBottom(fuss.fuss());
        setCenter(seite);
        ohneModulHinweis.getStyleClass().setAll("label", "import-warnung");
        ohneModulHinweis.setWrapText(true);
        ohneModulHinweis.setMinHeight(Region.USE_PREF_SIZE);
        neuBerechnen();
    }

    private void hinweisVorschauFuellen() {
        hinweisVorschau.getChildren().clear();
        long pruefungen = plan.zeilen().stream().filter(z -> z.status == Status.PRUEFUNG).mapToInt(Zeile::anzahl).sum();
        if (pruefungen > 0) {
            hinweisVorschau.getChildren().add(hinweisKasten(IcsText.pruefungHinweis((int) pruefungen)));
            if (klausurImportOeffnen != null) { // null: Bereich Studium aus, kein toter Link
                Hyperlink link = new Hyperlink(IcsText.PRUEFUNG_HINWEIS_LINK);
                link.setOnAction(event -> klausurImportOeffnen.run());
                hinweisVorschau.getChildren().add(link);
            }
        }
        hinweisVorschau.setManaged(!hinweisVorschau.getChildren().isEmpty());
        hinweisVorschau.setVisible(!hinweisVorschau.getChildren().isEmpty());
    }

    private VBox fehltBox() {
        Label titel = Formularbausteine.beschriftung(IcsText.fehltGruppe(plan.fehlend().size()));
        VBox box = new VBox(4, titel, text(IcsText.FEHLT_ERKLAERUNG), fehltTabelle);
        fehltTabelle.setPrefHeight(34 * Math.min(4, plan.fehlend().size()) + 40);
        fehltTabelle.setMinHeight(fehltTabelle.getPrefHeight());
        fehltTabelle.setMaxHeight(fehltTabelle.getPrefHeight());
        return box;
    }

    /** Alle Haken und Texte neu rechnen (Haken, Warnungen, Weiter-Grund). */
    private void neuBerechnen() {
        tabelle.refresh();
        haken.aktualisieren(plan.zeilen());
        fehltHaken.aktualisieren(plan.fehlend());
        int ohne = (int) plan.zeilen().stream().filter(z -> z.gewaehlt && z.modulId == null).count(); // Zeilen, wie der Hinweis sagt (nicht Termine)
        ohneModulHinweis.setText(ohne > 0 ? IcsText.ohneModul(ohne) : "");
        ohneModulHinweis.setVisible(ohne > 0);
        ohneModulHinweis.setManaged(ohne > 0);
        boolean etwas = plan.zeilen().stream().anyMatch(z -> z.gewaehlt) || !loeschen.isEmpty();
        ImportFuss.weiterSetzen(fuss.weiter(), etwas ? null : IcsText.GRUND_NICHTS);
        schritteAktualisieren();
    }

    // ---------- Tabelle ----------

    private static <T> TableColumn<T, T> spalte(String kopf, double breite) {
        TableColumn<T, T> s = new TableColumn<>(kopf);
        s.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(z.getValue()));
        s.setMinWidth(breite);
        s.setPrefWidth(breite);
        s.setMaxWidth(breite);
        s.setReorderable(false);
        s.setSortable(false);
        return s;
    }

    /** Eine Textspalte fester Breite: nie "…" (abgeschnitten wird still, der volle Text steht im Tooltip). */
    private static <T> TableColumn<T, T> textSpalte(String kopf, double breite, Function<T, String> text, Function<T, String> tipp) {
        TableColumn<T, T> s = spalte(kopf, breite);
        s.setCellFactory(sp -> new TableCell<>() {
            @Override
            protected void updateItem(T z, boolean leer) {
                super.updateItem(z, leer);
                setAlignment(Pos.CENTER_LEFT);
                setTextOverrun(javafx.scene.control.OverrunStyle.CLIP);
                setText(leer || z == null ? null : text.apply(z));
                String t = leer || z == null || tipp == null ? null : tipp.apply(z);
                setTooltip(t == null || t.isBlank() ? null : TooltipFabrik.geteilt(t));
            }
        });
        return s;
    }

    static String datumText(Zeile z) {
        LocalDate von = z.ersterTag();
        LocalDate bis = z.letzterTag();
        String tag = TAGE[von.getDayOfWeek().getValue() - 1] + " " + von.format(KURZ);
        return von.equals(bis) ? tag : tag + " – " + bis.format(KURZ);
    }

    static String zeitText(Zeile z) {
        if (z.ganztaegig) {
            return z.quelle == Quelle.MOODLE ? "23:59" : IcsText.GANZTAEGIG;
        }
        return z.bis == null ? String.valueOf(z.von) : z.von + "–" + z.bis;
    }

    /** Die Breiten aller festen Spalten (Pixel); nur "Titel" wächst. */
    static final class Breiten {
        static double art() {
            return Math.max(textBreite("Lehrveranstaltung"), textBreite(IcsText.KOPF_ART)) + 20;
        }
        static double modul() {
            return 120;
        }
        static double datum() {
            return textBreite("Mo 16.11.26 – 15.02.27") + 20;
        }
        static double zeit() {
            return textBreite("00:00–00:00") + 20;
        }
        /** Ort bricht in zwei Zeilen um (darüber still abgeschnitten, voller Ort im Tooltip); so bleibt dem Titel 160 (Block C4b, bei 1280 gemessen). */
        static double ort() {
            return 88;
        }
        static double termine() {
            return Math.max(textBreite(IcsText.KOPF_TERMINE), textBreite("5000")) + 20;
        }
        /**
         * "Anwesenheitspflicht" im kleinen Kopf plus das "?" (kopfTooltip) und 8 px Rand; die Zelle ist nur ein Haken. Bei 1280 gemessen: Text 105, "?" 14,
         * Spalte 135; den Rest bekommt der Titel (Block C4, G1).
         */
        static double anwesenheit() {
            return textBreite(IcsText.ANWESENHEIT, KOPF_KLEIN) + 8 + Formularbausteine.HILFE_PLATZ;
        }

        /** Mindestbreite des Titels: zwei Zeilen für die Titel aus Stine und Moodle (Block C, wieder seit C4b). */
        static final double TITEL_MIN = 160;
        static double status() {
            double breit = 0;
            for (Status s : Status.values()) {
                breit = Math.max(breit, textBreite(IcsText.statusKurz(s)));
            }
            return Math.max(breit, textBreite(IcsText.KOPF_STATUS)) + 24;
        }

        static double summe() {
            return art() + modul() + datum() + zeit() + ort() + termine() + anwesenheit() + status();
        }
    }

    private void tabelleBauen() {
        tabelle.getColumns().clear();
        tabelle.getItems().setAll(plan.zeilen());
        tabelle.setFixedCellSize(40); // Raster aus 8: zwei Zeilen Titel passen hinein
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        haken = new HakenSpalte<>(IcsText.KOPF_HAKEN, IcsText.KOPF_HAKEN_TIPP, z -> z.gewaehlt, z -> !z.waehlbar(),
                z -> z.waehlbar() ? null : IcsText.statusLang(Status.REGEL), (z, an) -> {
                    z.gewaehlt = an;
                    neuBerechnen();
                }, an -> {
                    for (Zeile z : plan.zeilen()) {
                        if (z.waehlbar()) {
                            z.gewaehlt = an;
                        }
                    }
                    neuBerechnen();
                });
        haken.leertasteInstallieren(tabelle);
        TableColumn<Zeile, List<String>> warn = Formularbausteine.warnSpalte(z -> {
            List<String> texte = new ArrayList<>();
            if (z.gewaehlt && z.modulId == null) {
                texte.add(z.modulMehrdeutig ? IcsText.MODUL_MEHRDEUTIG : IcsText.OHNE_MODUL);
            }
            if (z.begrenzt) {
                texte.add(IcsText.SERIE_BEGRENZT);
            }
            return texte;
        });
        TableColumn<Zeile, Zeile> titel = spalte(IcsText.KOPF_TITEL, Breiten.TITEL_MIN);
        titel.setMaxWidth(Double.MAX_VALUE);
        titel.setCellFactory(sp -> zweiZeilenZelle(z -> z.titel));
        TableColumn<Zeile, Zeile> ort = spalte(IcsText.KOPF_ORT, Breiten.ort());
        ort.setCellFactory(sp -> zweiZeilenZelle(z -> z.ort));
        tabelle.getColumns().addAll(List.of(haken.spalte(), warn,
                textSpalte(IcsText.KOPF_ART, Breiten.art(), z -> z.art().getAnzeigename(), z -> IcsText.quelleImTooltip(z.quelle.anzeige())), titel, modulSpalte(),
                textSpalte(IcsText.KOPF_DATUM, Breiten.datum(), IcsImportAnsicht::datumText, null),
                textSpalte(IcsText.KOPF_ZEIT, Breiten.zeit(), IcsImportAnsicht::zeitText, null),
                ort,
                textSpalte(IcsText.KOPF_TERMINE, Breiten.termine(), z -> String.valueOf(z.anzahl()), null),
                anwesenheitSpalte(), statusSpalte()));
        for (TableColumn<Zeile, ?> s : tabelle.getColumns()) {
            s.setSortable(false);
        }
        TabellenAufbau.ordnen(tabelle);
    }

    private TableColumn<Zeile, Zeile> statusSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(IcsText.KOPF_STATUS, Breiten.status());
        s.setCellFactory(sp -> new TableCell<>() {
            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                setAlignment(Pos.CENTER_LEFT);
                setText(leer || z == null ? null : IcsText.statusKurz(z.status));
                setTooltip(leer || z == null ? null : TooltipFabrik.geteilt(IcsText.statusLang(z)));
            }
        });
        return s;
    }

    /** Spalte "Anwesenheitspflicht" (intern "blockiert"): ein Haken je Lehrveranstaltung, Standard aus; Moodle-Fristen zeigen "–". */
    private TableColumn<Zeile, Zeile> anwesenheitSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(IcsText.ANWESENHEIT, Breiten.anwesenheit() - Formularbausteine.HILFE_PLATZ);
        Formularbausteine.kopfTooltip(s, IcsText.ANWESENHEIT_ERKLAERUNG); // "?" wie in den Optionen; die Spalte wird um seinen Platz breiter
        s.getStyleClass().add("spalte-kopf-klein");
        s.setCellFactory(sp -> new TableCell<>() {
            private final CheckBox haken = new CheckBox();
            private boolean fuellt;

            {
                setAlignment(Pos.CENTER);
                haken.selectedProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (fuellt || z == null) {
                        return;
                    }
                    z.blockiert = b;
                    haken.setTooltip(TooltipFabrik.geteilt(IcsText.anwesenheitTipp(b)));
                    if (z.waehlbar()) {
                        z.gewaehlt = true; // eine geänderte Zeile wird übernommen (sonst bliebe die Änderung wirkungslos)
                    }
                    javafx.application.Platform.runLater(IcsImportAnsicht.this::neuBerechnen);
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    setText(null);
                    setTooltip(null);
                    return;
                }
                if (z.quelle == Quelle.MOODLE) { // eine Frist hat keine Dauer
                    setGraphic(null);
                    setText("–");
                    setTooltip(TooltipFabrik.geteilt(IcsText.ANWESENHEIT_FRIST));
                    return;
                }
                setText(null);
                fuellt = true;
                haken.setSelected(z.blockiert);
                fuellt = false;
                haken.setTooltip(TooltipFabrik.geteilt(IcsText.anwesenheitTipp(z.blockiert)));
                setGraphic(haken);
                setTooltip(null);
            }
        });
        return s;
    }

    /**
     * Ein Modul für eine Zeile wählen (Liste, "Keinem Modul", ein neu angelegtes Modul): Alle Zeilen mit gleichem Schlüssel bekommen es sofort mit
     * ({@link IcsVorschau#waehlen}); gespeichert und gelernt wird erst beim Übernehmen.
     */
    void modulWaehlen(Zeile z, Long modulId, boolean keinem) {
        IcsVorschau.waehlen(plan, z, modulId, keinem);
        neuBerechnen();
    }

    /** "Neues Modul anlegen": Felder leer (nie mit dem Titel des Termins vorbelegt); das neue Modul gilt dann für diese und alle gleichen Zeilen. */
    void neuesModulFuer(Zeile z) {
        Long id = ModulSchnellAnlegen.zeigen(null, null, (name, kuerzel, punkte) -> dienst.modulAnlegen(profilId, name, kuerzel, punkte));
        if (id == null) {
            tabelle.refresh();
            return;
        }
        module = dienst.module(profilId);
        modulWaehlen(z, id, false);
    }

    private TableColumn<Zeile, Zeile> modulSpalte() {
        TableColumn<Zeile, Zeile> s = spalte(IcsText.KOPF_MODUL, Breiten.modul());
        ModulWahl neu = new ModulWahl(-1L, IcsText.MODUL_NEU, null, null);
        ModulWahl keinem = new ModulWahl(-2L, IcsText.MODUL_KEINEM, null, null);
        s.setCellFactory(sp -> new TableCell<>() {
            private final ComboBox<ModulWahl> box = new ComboBox<>();
            private boolean fuellt;

            {
                Formularbausteine.zellenAuswahl(this, box);
                box.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(ModulWahl m) {
                        return m == null ? "" : m.kurz();
                    }

                    @Override
                    public ModulWahl fromString(String t) {
                        return null;
                    }
                });
                box.setCellFactory(l -> modulZelle(false));
                box.setButtonCell(modulZelle(true));
                box.valueProperty().addListener((o, a, b) -> {
                    Zeile z = getItem();
                    if (fuellt || z == null || b == null || b.id() == null) {
                        return;
                    }
                    if (b == neu) {
                        javafx.application.Platform.runLater(() -> neuesModulFuer(z));
                    } else if (b == keinem) {
                        javafx.application.Platform.runLater(() -> modulWaehlen(z, null, true));
                    } else {
                        javafx.application.Platform.runLater(() -> modulWaehlen(z, b.id(), false));
                    }
                });
            }

            @Override
            protected void updateItem(Zeile z, boolean leer) {
                super.updateItem(z, leer);
                if (leer || z == null) {
                    setGraphic(null);
                    return;
                }
                fuellt = true;
                ModulWahl gewaehlt = module.stream().filter(m -> m.id().equals(z.modulId)).findFirst().orElse(null);
                // Ohne Vorgabe steht ein grauer, nicht wählbarer Platzhalter ganz oben (auch bei mehreren Treffern: nie raten); "Mehrere Module passen" zeigen
                // der orange Rand, das ⚠ und der Tooltip (im Feld hätte der Satz keinen Platz)
                ModulWahl platzhalter = gewaehlt == null && !z.keinModul ? new ModulWahl(null, IcsText.MODUL_PLATZHALTER, null, null) : null;
                List<ModulWahl> liste = new ArrayList<>();
                if (platzhalter != null) {
                    liste.add(platzhalter);
                }
                liste.addAll(module);
                liste.add(keinem);
                liste.add(neu);
                box.getItems().setAll(liste);
                box.setValue(gewaehlt != null ? gewaehlt : z.keinModul ? keinem : platzhalter);
                fuellt = false;
                String herkunft = IcsText.herkunft(z.herkunft);
                String ohne = z.modulMehrdeutig ? IcsText.MODUL_MEHRDEUTIG + "\n" + IcsText.KOPF_MODUL_TIPP : IcsText.KOPF_MODUL_TIPP;
                box.setTooltip(TooltipFabrik.neu(gewaehlt == null ? ohne : herkunft == null ? gewaehlt.name() : gewaehlt.name() + "\n" + herkunft));
                box.getStyleClass().remove("ics-mehrdeutig");
                if (z.modulMehrdeutig && gewaehlt == null) {
                    box.getStyleClass().add("ics-mehrdeutig");
                }
                Formularbausteine.zellenAuswahl(this, box);
            }
        });
        return s;
    }

    private static ListCell<ModulWahl> modulZelle(boolean knopf) {
        ListCell<ModulWahl> zelle = Formularbausteine.platzhalterZelle(m -> m.id() == null ? m.name() : m.kurz(), m -> m.id() == null, knopf);
        zelle.itemProperty().addListener((o, a, m) -> zelle.setTooltip(m == null || m.id() == null || m.id() < 0 ? null : TooltipFabrik.geteilt(m.name())));
        return zelle;
    }

    // ---------- Fehlt in der Datei ----------

    private void fehltBauen() {
        fehltTabelle.getColumns().clear();
        fehltTabelle.getItems().setAll(plan.fehlend());
        fehltTabelle.setFixedCellSize(34);
        fehltTabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        fehltHaken = new HakenSpalte<>(IcsText.LOESCHEN_JA, null, f -> loeschen.contains(f.id()), f -> false, f -> null, (f, an) -> {
            if (an) {
                loeschen.add(f.id());
            } else {
                loeschen.remove(f.id());
            }
            neuBerechnen();
        }, an -> {
            for (Fehlend f : plan.fehlend()) {
                if (an) {
                    loeschen.add(f.id());
                } else {
                    loeschen.remove(f.id());
                }
            }
            neuBerechnen();
        });
        TableColumn<Fehlend, Fehlend> titel = textSpalte(IcsText.KOPF_TITEL, 160, f -> f.titel(), f -> f.titel());
        titel.setMaxWidth(Double.MAX_VALUE);
        fehltTabelle.getColumns().addAll(List.of(fehltHaken.spalte(), titel,
                textSpalte(IcsText.KOPF_DATUM, Breiten.datum(), f -> TAGE[f.datum().getDayOfWeek().getValue() - 1] + " " + f.datum().format(KURZ), null),
                textSpalte(IcsText.KOPF_ZEIT, Breiten.zeit(), f -> f.ganztaegig() ? IcsText.GANZTAEGIG : f.beginn().toString(), null)));
        for (TableColumn<Fehlend, ?> s : fehltTabelle.getColumns()) {
            s.setSortable(false);
        }
    }

    // ---------- Übernehmen ----------

    /** Die Frage vor dem Löschen (Titel, Text, Ja, Nein); in Tests ersetzbar. */
    static Function<String[], Boolean> loeschFrage = t -> Formularbausteine.bestaetigen(de.studienplaner.service.DialogFrage.kurz(t[0], t[1]), t[2], t[3], true);

    private void uebernehmen() {
        if (!loeschen.isEmpty()) {
            List<String> zeilen = new ArrayList<>();
            for (Fehlend f : plan.fehlend()) {
                if (loeschen.contains(f.id())) {
                    zeilen.add(IcsText.format(f.datum()) + " " + (f.ganztaegig() ? IcsText.GANZTAEGIG : f.beginn()) + "  " + f.titel());
                }
            }
            if (!loeschFrage.apply(new String[] {IcsText.loeschenTitel(zeilen.size()), IcsText.loeschenFrage(zeilen), IcsText.LOESCHEN_JA, IcsText.LOESCHEN_NEIN})) {
                return;
            }
        }
        try {
            ergebnisZeigen(dienst.uebernehmen(profilId, plan, new HashSet<>(loeschen)));
        } catch (IllegalArgumentException fehler) {
            FehlerKonzept.amKnopf(fehler.getMessage(), fuss == null ? null : fuss.weiter());
        }
    }

    private void ergebnisZeigen(IcsImportService.Zusammenfassung z) {
        schritt = 2;
        fertig = true;
        if (entwurfSteuerung != null) {
            entwurfSteuerung.abgeschlossen(this);
        }
        Button kalender = new Button(IcsText.ZUM_KALENDER);
        kalender.getStyleClass().add("hauptknopf");
        kalender.setOnAction(event -> zurueck.run());
        String ergebnis = IcsText.ergebnis(z.neu(), z.aktualisiert(), z.geloescht(), z.uebersprungen());
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(IcsText.TITEL), text(ergebnis), kalender);
        inhalt.setPadding(new Insets(15));
        setCenter(inhalt);
        schritteAktualisieren();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, ergebnis);
    }

    // ---------- Entwurf ----------

    @Override
    public boolean verlassenErlaubt() {
        if (fertig || schritt != 1 || entwurfSteuerung == null) {
            return true;
        }
        return entwurfSteuerung.verlassen(this, !entwurfAlsText().equals(gespeicherterStand), () -> gespeicherterStand = entwurfAlsText(), () -> { });
    }

    @Override
    public EntwurfService.Art art() {
        return EntwurfService.Art.ICS_IMPORT;
    }

    @Override
    public int schritt() {
        return schritt;
    }

    @Override
    public int schritteGesamt() {
        return 3;
    }

    @Override
    public String beschreibung() {
        return IcsText.TITEL;
    }

    @Override
    public String entwurfAlsText() {
        List<IcsEntwurf.ZeileDaten> zeilen = plan == null ? List.of() : new ArrayList<>(auswahlMerken().values());
        return EntwurfJson.schreiben(new IcsEntwurf(null, 0, 0, null, mitVergangenen, zeilen, new ArrayList<>(loeschen), liste.entwurf()));
    }

    /**
     * Fortsetzen: Jede Datei wird neu gelesen. Fehlt eine, steht der Hinweis an genau dieser Zeile (Fehler), die anderen laufen weiter; hat sich eine geändert,
     * steht dort ein Hinweis. Sind alle gelesen und ist eine brauchbar, geht es mit Haken und Zuordnungen in die Vorschau.
     */
    @Override
    public void entwurfLaden(String daten, int ziel) {
        IcsEntwurf e = EntwurfJson.lesen(daten, IcsEntwurf.class);
        mitVergangenen = e.mitVergangenen();
        wiederherstellen = e;
        for (IcsEntwurf.DateiDaten dd : e.alleDateien()) {
            Path pfad = Path.of(dd.pfad());
            Datei d = liste.hinzufuegen(pfad);
            if (d == null || liste.ueberGrenze(d)) {
                continue;
            }
            if (!Files.isRegularFile(pfad)) {
                liste.fehler(d, IcsText.ENTWURF_DATEI_FEHLT);
            } else {
                lesen(d, dd);
            }
        }
        if (schritt == 0) {
            listeAktualisieren(); // mit einem sofortigen Ausführer kann die Vorschau schon stehen
        }
        gespeicherterStand = "";
    }

    // ---------- Für Tests ----------

    TableView<Zeile> tabelle() {
        return tabelle;
    }

    TableView<Fehlend> fehltTabelle() {
        return fehltTabelle;
    }

    TableView<Datei> dateiTabelle() {
        return dateiTabelle;
    }

    TitledPane anleitung() {
        return anleitung;
    }

    IcsDateiListe dateienFuerTest() {
        return liste;
    }

    IcsVorschau.Plan plan() {
        return plan;
    }

    ImportFuss.Knoepfe fuss() {
        return fuss;
    }

    void weiter() {
        vorschauSchritt();
    }

    void uebernehmenFuerTest() {
        uebernehmen();
    }

    void neuBerechnenFuerTest() {
        neuBerechnen();
    }

    Set<Long> loeschenFuerTest() {
        return loeschen;
    }

    void vergangeneSetzen(boolean mit) {
        Map<String, IcsEntwurf.ZeileDaten> merken = auswahlMerken();
        mitVergangenen = mit;
        rechnen(merken, null, () -> { });
    }

    /** Steht die Vorschau (Stufe 2) bereit und rechnet nichts mehr? */
    boolean vorschauBereit() {
        return !rechnet && schritt == 1 && plan != null;
    }
}
