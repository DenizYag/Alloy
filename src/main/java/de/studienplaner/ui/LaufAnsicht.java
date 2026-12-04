package de.studienplaner.ui;

import de.studienplaner.service.LaufRechnung;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LebenService.LaufZeile;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reiter „Laufen“ der Seite Sport, seit Runde 5 entschlackt: links die Antwort in einem Satz (grün schneller, orange langsamer), vier Kacheln
 * (Kilometer und Tempo der letzten 4 Wochen gegen die 4 davor, Trend, Bestzeit 3 bis 7 km), das Tempo je Lauf und eine schlanke Liste
 * (Bestzeiten fett mit ★, der ganze Vergleich im Tooltip). Rechts: Ablagefeld, „＋ Lauf eintragen“ zum Aufklappen, immer die Strecke des
 * gewählten Laufs (auf Wunsch auf einer Karte) und immer die Kilometer je Woche. Alle Zahlen kommen aus {@link LaufRechnung}.
 */
final class LaufAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter WOCHE = DateTimeFormatter.ofPattern("dd.MM.");

    private final LebenService dienst;
    private final Long profilId;
    private final DatePicker datum = new DatePicker();
    private final TextField km = new TextField();
    private final TextField zeit = new TextField();
    private final Label tempo = new Label();
    private final Label hinweis = new Label();
    private final TableView<LaufZeile> tabelle = new TableView<>();
    private final javafx.scene.control.ComboBox<de.studienplaner.service.Zeitraeume.Zeitraum> zeitraum = new javafx.scene.control.ComboBox<>();
    private boolean zeitraumLaedt;
    private final VBox links = new VBox(10);
    private final VBox wochen = new VBox();
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";
    private List<LaufRechnung.Lauf> alle = List.of();
    private Node importKnopf;
    private Klappspalte spalte;
    private Klappspalte.Abschnitt streckeAbschnitt;
    private final VBox strecke = new VBox();
    private final SchalterZelle karte = new SchalterZelle(Sprache.t("Auf der Karte zeigen", "Show on map"));

    LaufAnsicht(LebenService dienst, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Ablagefeld importieren = new Ablagefeld(Sprache.t("LÄUFE IMPORTIEREN", "IMPORT RUNS"), LifestyleImporte.LAUF_FORMATE, LifestyleImporte.LAUF_ENDUNGEN,
                this::importieren, this::importieren);
        javafx.scene.control.Tooltip.install(importieren, TooltipFabrik.neu(LifestyleImporte.LAUF_HILFE));
        importKnopf = importieren;
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(luecke, Priority.ALWAYS);
        javafx.scene.layout.HBox oben = new javafx.scene.layout.HBox(12, LebenBausteine.kopf(Sprache.t("Laufen", "Running"), LebenBausteine.keineBeratung()), luecke);
        setTop(oben);
        tabelle.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> streckeZeigen(n));
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(importieren, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        tabelleAufbauen();
        zeitraum.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(de.studienplaner.service.Zeitraeume.Zeitraum z) {
                return z == null ? "" : z.text();
            }

            @Override
            public de.studienplaner.service.Zeitraeume.Zeitraum fromString(String t) {
                return null;
            }
        });
        zeitraum.setOnAction(e -> {
            if (!zeitraumLaedt) {
                neuLaden();
            }
        });
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        km.setPromptText(Sprache.t("z. B. 5,2", "e.g. 5.2"));
        zeit.setPromptText(Sprache.t("z. B. 27:30 oder 1:02:05", "e.g. 27:30 or 1:02:05"));
        km.textProperty().addListener((o, a, n) -> pruefen());
        zeit.textProperty().addListener((o, a, n) -> pruefen());
        datum.valueProperty().addListener((o, a, n) -> pruefen());
        tempo.getStyleClass().add("leben-wert");
        hinweis.getStyleClass().add("plausi-hinweis");
        hinweis.setWrapText(true);
        Formularbausteine.sichtbar(hinweis, false);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        VBox formular = new VBox(8, KalenderFormular.feld(Sprache.t("Datum", "Date"), datum), KalenderFormular.feld(Sprache.t("Strecke (km)", "Distance (km)"), km),
                KalenderFormular.feld(Sprache.t("Zeit (Minuten:Sekunden)", "Time (minutes:seconds)"), zeit), tempo, hinweis, knoepfe);
        spalte = new Klappspalte(Sprache.t("Lauf eintragen", "Log a run"), formular);
        karte.setSelected(dienst.karteAn(profilId));
        karte.selectedProperty().addListener((o, a, n) -> {
            dienst.karteSetzen(profilId, n);
            streckeZeigen(tabelle.getSelectionModel().getSelectedItem());
        });
        javafx.scene.control.Tooltip.install(karte, TooltipFabrik.neu(Sprache.t("Karte von OpenStreetMap (lädt aus dem Internet).\nAus: nur die Linie, nichts verlässt dein Gerät.",
                "Map from OpenStreetMap (loads from the internet).\nOff: only the line, nothing leaves your device.")));
        streckeAbschnitt = spalte.abschnitt(Sprache.t("Strecke", "Route"), new VBox(6, strecke, karte), false);
        spalte.abschnitt(Sprache.t("Kilometer je Woche", "Kilometers per week"), wochen, true);
        spalte.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        spalte.setMinWidth(LebenBausteine.RECHTS_BREITE);
        return spalte;
    }

    private void tabelleAufbauen() {
        TableColumn<LaufZeile, String> d = Formularbausteine.spalte(Sprache.t("Datum", "Date"), l -> TAG.format(l.datum()));
        TableColumn<LaufZeile, String> s = Formularbausteine.spalte(Sprache.t("Strecke", "Distance"), l -> LebenRechnung.zahl(l.km(), 2) + " km");
        TableColumn<LaufZeile, String> z = Formularbausteine.spalte(Sprache.t("Zeit", "Time"), l -> LaufRechnung.zeitText(l.sekunden()));
        TableColumn<LaufZeile, String> t = Formularbausteine.spalte(Sprache.t("Tempo", "Pace"), l -> LaufRechnung.tempoText(LaufRechnung.tempo(l.lauf())));
        TableColumn<LaufZeile, String> v = Formularbausteine.spalte(Sprache.t("Vergleich", "Comparison"), l -> LaufRechnung.kurzVergleich(alle, l.lauf()));
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(s);
        tabelle.getColumns().add(z);
        tabelle.getColumns().add(t);
        tabelle.getColumns().add(v);
        tabelle.getColumns().add(Formularbausteine.<LaufZeile>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.kopfTooltip(v, LaufRechnung.aehnlichText() + Sprache.t(" ▲ schneller, ▼ langsamer; ★ ist deine Bestzeit für diese Streckenlänge."
                + " Maus auf die Zeile: der ganze Vergleich und die Zeit auf 5 km.",
                " ▲ faster, ▼ slower; ★ is your best time for this distance."
                + " Hover over the row: the full comparison and the time over 5 km."));
        double[] breiten = {100, 90, 80, 110};
        List<TableColumn<LaufZeile, String>> feste = List.of(d, s, z, t);
        for (int i = 0; i < feste.size(); i++) {
            feste.get(i).setMinWidth(breiten[i]);
            feste.get(i).setPrefWidth(breiten[i]);
            feste.get(i).setMaxWidth(breiten[i]);
        }
        v.setMinWidth(120);
        v.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                getStyleClass().removeAll("leben-plus", "leben-minus");
                if (!leer && text != null && (text.startsWith("▲") || text.startsWith("★"))) {
                    getStyleClass().add("leben-plus");
                } else if (!leer && text != null && text.startsWith("▼")) {
                    getStyleClass().add("leben-minus");
                }
            }
        });
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(x -> {
            TableRow<LaufZeile> r = new TableRow<>() {
                @Override
                protected void updateItem(LaufZeile l, boolean leer) {
                    super.updateItem(l, leer);
                    LaufRechnung.Vergleich vg = leer || l == null ? null : LaufRechnung.vergleich(alle, l.lauf());
                    pseudoClassStateChanged(BEST, vg != null && LaufRechnung.kurzVergleich(alle, l.lauf()).startsWith("★"));
                    setTooltip(vg == null ? null : TooltipFabrik.neu(LaufRechnung.vergleichText(vg) + Sprache.t("\nAuf 5 km gerechnet: ", "\nOver 5 km: ")
                            + LaufRechnung.zeitText(LaufRechnung.aufFuenfKm(l.lauf())) + " min"));
                }
            };
            r.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !r.isEmpty()) {
                    bearbeiten(r.getItem());
                } else if (e.getClickCount() == 1 && !r.isEmpty() && !Formularbausteine.aufKnopf(e.getTarget())) {
                    var zeile = r.getItem(); // Runde 13c (Master-Detail): ein einfacher Klick lädt, wenn schon ein Eintrag im Formular steht
                    if (FormularAuswahl.einzelklickLaden(bearbeitet, zeile.id(), hatAenderungen(), this::verlassenErlaubt)) {
                        bearbeiten(zeile);
                    }
                }
            });
            return r;
        });
    }

    private static final javafx.css.PseudoClass BEST = javafx.css.PseudoClass.getPseudoClass("bestzeit");

    private Optional<Double> strecke() {
        String t = km.getText() == null ? "" : km.getText().strip().replace(',', '.');
        try {
            return t.isEmpty() ? Optional.empty() : Optional.of(Double.parseDouble(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    /** Fehler am Feld (unmöglich), Hinweis vorher (ungewöhnlich), Tempo live; Speichern gesperrt bis gültig. */
    private void pruefen() {
        Optional<Double> s = strecke();
        Optional<Integer> z = LaufRechnung.zeitLesen(zeit.getText());
        boolean kmLeer = km.getText() == null || km.getText().isBlank();
        boolean zeitLeer = zeit.getText() == null || zeit.getText().isBlank();
        String fehler = kmLeer ? Sprache.t("Gib die Strecke ein.", "Enter the distance.")
                : s.isEmpty() ? Sprache.t("Die Strecke ist keine Zahl.", "The distance is not a number.")
                : zeitLeer ? Sprache.t("Gib die Zeit ein.", "Enter the time.")
                : z.isEmpty() ? Sprache.t("Die Zeit hat das Format Minuten:Sekunden, zum Beispiel 27:30.", "The time must be in minutes:seconds format, for example 27:30.")
                : LaufRechnung.fehler(s.get(), z.get()).orElse(null);
        FehlerZelle.setzen(km, !kmLeer && s.isEmpty() ? fehler : null);
        FehlerZelle.setzen(zeit, !zeitLeer && !kmLeer && s.isPresent() && fehler != null ? fehler : null);
        speichern.setFehler(fehler);
        boolean gueltig = fehler == null && datum.getValue() != null;
        tempo.setText(gueltig ? Sprache.t("Tempo: ", "Pace: ") +LaufRechnung.tempoText((int) Math.round(z.get() / s.get())) : "");
        Optional<String> h = gueltig ? LaufRechnung.hinweis(dienst.laufListe(profilId, bearbeitet), new LaufRechnung.Lauf(datum.getValue(), s.get(), z.get()))
                : Optional.empty();
        hinweis.setText(h.orElse(""));
        Formularbausteine.sichtbar(hinweis, h.isPresent());
    }

    boolean speichern() {
        pruefen();
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amFeld((Sprache.englisch() ? fehler.toLowerCase().contains("distance") : fehler.contains("Strecke")) ? km : zeit, fehler, speichern);
            return false;
        }
        try {
            dienst.laufSpeichern(profilId, bearbeitet, datum.getValue(), strecke().orElseThrow(), LaufRechnung.zeitLesen(zeit.getText()).orElseThrow());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Lauf gespeichert.");
        leeren();
        neuLaden();
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        km.clear();
        zeit.clear();
        datum.setValue(dienst.heute());
        ausgang = stand();
        pruefen();
    }

    private void bearbeiten(LaufZeile l) {
        spalte.setOffen(true);
        bearbeitet = l.id();
        datum.setValue(l.datum());
        km.setText(LebenRechnung.zahl(l.km(), 2));
        zeit.setText(LaufRechnung.zeitText(l.sekunden()));
        ausgang = stand();
        km.requestFocus();
    }

    private void loeschen(LaufZeile l) {
        if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.tagLoeschen(Sprache.t("Lauf", "Run"), TAG.format(l.datum())))) {
            dienst.laufLoeschen(l.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        return datum.getValue() + "|" + km.getText() + "|" + zeit.getText();
    }

    boolean hatAenderungen() {
        boolean leer = (km.getText() == null || km.getText().isBlank()) && (zeit.getText() == null || zeit.getText().isBlank());
        return !stand().equals(ausgang) && !(bearbeitet == null && leer);
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    /** Die Strecke des gewählten Laufs (ohne Auswahl: der neueste mit Strecke); ohne Strecke ein Satz, warum. Die Kilometer je Woche bleiben. */
    private void streckeZeigen(LaufZeile z) {
        if (streckeAbschnitt == null) {
            return;
        }
        LaufZeile lauf = z;
        List<double[]> punkte = lauf == null ? List.of() : dienst.strecke(lauf.id());
        if (lauf == null) {
            for (LaufZeile kandidat : tabelle.getItems()) {
                List<double[]> p = dienst.strecke(kandidat.id());
                if (de.studienplaner.service.KartenRechnung.istStrecke(p)) {
                    lauf = kandidat;
                    punkte = p;
                    break;
                }
            }
        }
        streckeAbschnitt.setTitel(lauf == null ? Sprache.t("Strecke", "Route") : Sprache.t("Strecke am ", "Route on ") + TAG.format(lauf.datum()));
        if (!de.studienplaner.service.KartenRechnung.istStrecke(punkte)) {
            Label leer = Formularbausteine.grauerText(lauf == null ? Sprache.t("Noch kein Lauf mit Strecke. Importierte Läufe (Strava, GPX) haben eine.",
                    "No run with a route yet. Imported runs (Strava, GPX) have one.")
                    : punkte.size() >= 2 ? Sprache.t("Keine Strecke aufgezeichnet: Alle Punkte liegen an einem Ort (Laufband oder GPS ohne Empfang).",
                    "No route recorded: all points are in one place (treadmill or no GPS signal).")
                    : Sprache.t("Dieser Lauf hat keine Strecke (von Hand eingetragen). Importiere ihn aus Strava oder als GPX, dann steht sie hier.",
                    "This run has no route (entered by hand). Import it from Strava or as GPX and the route will appear here."));
            leer.setWrapText(true);
            strecke.getChildren().setAll(leer);
            Formularbausteine.sichtbar(karte, false);
            return;
        }
        Formularbausteine.sichtbar(karte, true);
        double b = LebenBausteine.RECHTS_BREITE;
        strecke.getChildren().setAll(karte.isSelected() ? new StreckenKarte(punkte, b, 170) : new StreckenBild(punkte, b, 150));
    }

    void importieren() {
        List<java.io.File> dateien = LifestyleImporte.waehlen(this, Sprache.t("Läufe importieren", "Import runs"), Sprache.t("Strava-Export, GPX, TCX", "Strava export, GPX, TCX"), LifestyleImporte.LAUF_ENDUNGEN);
        if (!dateien.isEmpty()) {
            importieren(dateien);
        }
    }

    /** Liest die Dateien (Strava-Archiv, activities.csv mit den Spuren daneben, GPX, TCX, auch .gz) und übernimmt die Läufe. */
    void importieren(List<java.io.File> dateien) {
        // ein Strava-Archiv kann sehr groß sein: im Hintergrund; einzelne Spuren sind klein und gehen sofort
        if (dateien.stream().anyMatch(f -> f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) && importKnopf instanceof Ablagefeld feld) {
            LifestyleImporte.laeufeStarten(dienst, profilId, dateien, feld, this::neuLaden);
            return;
        }
        try {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, LifestyleImporte.laeufe(dienst, profilId, dateien));
            neuLaden();
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amKnopf(falsch.getMessage(), importKnopf);
        }
    }

    /** Das ganze Strava-Archiv (Daten herunterladen, kostenlos): activities.csv und die Spuren daraus, direkt aus der .zip gelesen. */
    static List<de.studienplaner.service.LaufImport.Gelesen> stravaArchiv(java.io.File f, java.time.ZoneId zone) throws java.io.IOException {
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(f)) {
            java.util.zip.ZipEntry csv = zip.stream().filter(z -> z.getName().toLowerCase(java.util.Locale.ROOT).endsWith("activities.csv"))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException(Sprache.t("In der .zip steht keine activities.csv aus dem Strava-Export.", "The .zip contains no activities.csv from the Strava export.")));
            String text = new String(zip.getInputStream(csv).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            // Runde 8: liegt das Archiv in einem Oberordner, stehen die Spuren neben der activities.csv
            String ordner = csv.getName().substring(0, csv.getName().lastIndexOf('/') + 1);
            return de.studienplaner.service.LaufImport.stravaCsv(text, name -> {
                java.util.zip.ZipEntry spur = zip.getEntry(name) != null ? zip.getEntry(name) : zip.getEntry(ordner + name);
                String klein = name.toLowerCase(java.util.Locale.ROOT);
                if (spur == null || spur.getSize() > 50L * 1024 * 1024
                        || !(klein.endsWith(".gpx") || klein.endsWith(".tcx") || klein.endsWith(".gpx.gz") || klein.endsWith(".tcx.gz"))) {
                    return java.util.Optional.empty();
                }
                try (java.io.InputStream roh = zip.getInputStream(spur);
                     java.io.InputStream in = klein.endsWith(".gz") ? new java.util.zip.GZIPInputStream(roh) : roh) {
                    return de.studienplaner.service.LaufImport.spur(in, zone);
                } catch (java.io.IOException | IllegalArgumentException kaputt) {
                    return java.util.Optional.empty();
                }
            }, zone);
        }
    }

    static java.util.Optional<de.studienplaner.service.LaufImport.Gelesen> spurLesen(java.io.File f, java.time.ZoneId zone) {
        if (!f.isFile() || f.length() > 50L * 1024 * 1024) {
            return java.util.Optional.empty();
        }
        String name = f.getName().toLowerCase(java.util.Locale.ROOT);
        if (!(name.endsWith(".gpx") || name.endsWith(".tcx") || name.endsWith(".gpx.gz") || name.endsWith(".tcx.gz"))) {
            return java.util.Optional.empty(); // .fit ist ein Binärformat: ohne Strecke (die CSV hat Zeit und Kilometer)
        }
        try (java.io.InputStream roh = java.nio.file.Files.newInputStream(f.toPath());
             java.io.InputStream in = name.endsWith(".gz") ? new java.util.zip.GZIPInputStream(roh) : roh) {
            return de.studienplaner.service.LaufImport.spur(in, zone);
        } catch (java.io.IOException | IllegalArgumentException kaputt) {
            return java.util.Optional.empty();
        }
    }

    void neuLaden() {
        List<LaufZeile> zeilen = dienst.laeufe(profilId);
        alle = zeilen.stream().map(LaufZeile::lauf).toList();
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        links.getChildren().clear();
        wochen.getChildren().clear();
        if (zeilen.isEmpty()) {
            spalte.setOffen(true);
            streckeZeigen(null);
            links.getChildren().add(LebenBausteine.leer(Sprache.t("Trage deine Läufe ein: Strecke und Zeit. Die Seite rechnet jeden Lauf auf 5 km um, vergleicht"
                    + " ihn mit deinem letzten ähnlich langen Lauf und zeigt, ob du in den letzten 4 Wochen schneller geworden bist.",
                    "Log your runs: distance and time. The page converts each run to 5 km, compares it"
                    + " with your last run of similar length and shows whether you got faster over the last 4 weeks."), () -> {
                        spalte.setOffen(true);
                        km.requestFocus();
                    }));
            ausgang = stand();
            return;
        }
        LocalDate heute = dienst.heute();
        LaufRechnung.Entwicklung e = LaufRechnung.entwicklung(alle, heute);
        Label satz = new Label(LaufRechnung.entwicklungText(e));
        satz.getStyleClass().addAll("lauf-antwort", e.sekJeWoche() == null ? "lauf-antwort-info" : e.sekJeWoche() < 0 ? "lauf-antwort-gut"
                : e.sekJeWoche() > 0 ? "lauf-antwort-achtung" : "lauf-antwort-info");
        satz.setWrapText(true);
        satz.setMaxWidth(Double.MAX_VALUE);
        satz.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        List<VBox> kacheln = new ArrayList<>();
        double kmDiff = e.kmJetzt() - e.kmVorher();
        kacheln.add(LebenBausteine.kachel(Sprache.t("Letzte 4 Wochen", "Last 4 weeks"), LebenRechnung.zahl(e.kmJetzt(), 1) + " km", e.laeufeJetzt() + (e.laeufeJetzt() == 1
                ? Sprache.t(" Lauf", " run") : Sprache.t(" Läufe", " runs")) + Sprache.t(" · davor ", " · before ") + LebenRechnung.zahl(e.kmVorher(), 1) + " km " + (kmDiff > 0 ? "▲" : kmDiff < 0 ? "▼" : ""),
                kmDiff > 0 ? "leben-plus" : kmDiff < 0 ? "leben-minus" : null));
        String fuenf = e.mittelJetzt() == null ? "–" : LaufRechnung.zeitText(e.mittelJetzt()) + " min";
        String fuenfZeile = e.mittelVorher() == null ? Sprache.t("davor ohne Lauf", "no run before") : Sprache.t("davor ", "before ") + LaufRechnung.zeitText(e.mittelVorher()) + " min";
        kacheln.add(LebenBausteine.kachel(Sprache.t("Auf 5 km (Schnitt)", "Over 5 km (average)"), fuenf, fuenfZeile, null));
        String trend = e.sekJeWoche() == null ? "–" : e.sekJeWoche() < 0 ? "▲ " + LebenRechnung.zahl(-e.sekJeWoche(), 1) + " s"
                : e.sekJeWoche() > 0 ? "▼ " + LebenRechnung.zahl(e.sekJeWoche(), 1) + " s" : Sprache.t("● gleich", "● unchanged");
        kacheln.add(LebenBausteine.kachel(Sprache.t("Trend je Woche", "Trend per week"), trend,
                e.sekJeWoche() == null ? Sprache.t("ab drei Läufen über zwei Wochen", "from three runs over two weeks")
                : e.sekJeWoche() < 0 ? Sprache.t("schneller je Kilometer", "faster per kilometer")
                : e.sekJeWoche() > 0 ? Sprache.t("langsamer je Kilometer", "slower per kilometer") : "",
                e.sekJeWoche() == null || e.sekJeWoche() == 0 ? null : e.sekJeWoche() < 0 ? "leben-plus" : "leben-minus"));
        Map<LaufRechnung.Klasse, LaufRechnung.Lauf> beste = LaufRechnung.bestesTempo(alle);
        LaufRechnung.Lauf best = beste.getOrDefault(LaufRechnung.Klasse.von(5), beste.values().stream().findFirst().orElse(null));
        VBox bestKachel = LebenBausteine.kachel(Sprache.t("Bestes Tempo", "Best pace"), best == null ? "–" : LaufRechnung.tempoText(LaufRechnung.tempo(best)),
                best == null ? "" : "★ " + LebenRechnung.zahl(best.km(), 1) + Sprache.t(" km am ", " km on ") + TAG.format(best.datum()), best == null ? null : "leben-plus");
        StringBuilder alleBesten = new StringBuilder(Sprache.t("Bestes Tempo je Streckenlänge:", "Best pace per distance:"));
        beste.forEach((klasse, lauf) -> alleBesten.append("\n").append(klasse.text()).append(": ").append(LaufRechnung.tempoText(LaufRechnung.tempo(lauf)))
                .append(Sprache.t(" am ", " on ")).append(TAG.format(lauf.datum())));
        javafx.scene.control.Tooltip.install(bestKachel, TooltipFabrik.neu(alleBesten.toString()));
        kacheln.add(bestKachel);
        // Runde 7: Zeitraum des Diagramms, nur Zeiträume mit Läufen
        List<de.studienplaner.service.Zeitraeume.Zeitraum> wahl = de.studienplaner.service.Zeitraeume.mitDaten(alle.stream()
                .map(LaufRechnung.Lauf::datum).toList(), heute);
        String vorher = zeitraum.getValue() == null ? null : zeitraum.getValue().text();
        zeitraumLaedt = true;
        zeitraum.getItems().setAll(wahl);
        zeitraum.setValue(wahl.stream().filter(z -> z.text().equals(vorher)).findFirst().orElse(de.studienplaner.service.Zeitraeume.vorauswahl(wahl)));
        zeitraumLaedt = false;
        de.studienplaner.service.Zeitraeume.Zeitraum gewaehlt = zeitraum.getValue();
        Map<LocalDate, Double> tempo = new LinkedHashMap<>();
        alle.stream().filter(l -> gewaehlt == null || gewaehlt.enthaelt(l.datum()))
                .forEach(l -> tempo.merge(l.datum(), LaufRechnung.tempo(l) / 60.0, Math::min)); // der schnellste Lauf eines Tages
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(Sprache.t("Tempo", "Pace"), tempo);
        javafx.scene.chart.LineChart<Number, Number> verlauf = LebenBausteine.linien("min/km", linien);
        JetztMarke.zeitraum(verlauf, heute, heute);
        ((javafx.scene.chart.NumberAxis) verlauf.getYAxis()).setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number minuten) {
                return LaufRechnung.tempoText((int) Math.round(minuten.doubleValue() * 60)).replace(" min/km", "");
            }

            @Override
            public Number fromString(String t) {
                return 0;
            }
        });
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox lesen = new HBox(8, Formularbausteine.erklaert(Formularbausteine.beschriftung(Sprache.t("Tempo je Lauf", "Pace per run")),
                Sprache.t("Fällt die Linie, wirst du schneller.", "If the line falls, you are getting faster.")),
                luecke, Formularbausteine.beschriftung(Sprache.t("Zeitraum", "Period")), zeitraum);
        lesen.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        verlauf.setMinHeight(160);
        verlauf.setPrefHeight(190);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        tabelle.setMinHeight(150);
        links.getChildren().addAll(satz, LebenBausteine.kachelReihe(kacheln), lesen, verlauf, tabelle);

        Map<String, Double> jeWoche = new LinkedHashMap<>();
        Map<String, String> wochenTipps = new LinkedHashMap<>();
        LaufRechnung.kmJeWoche(alle, heute, 6).forEach((montag, summe) -> {
            jeWoche.put(LebenRechnung.kw(montag), summe);
            wochenTipps.put(LebenRechnung.kw(montag), LebenRechnung.wochenText(montag).replace("\n", " ") + ": " + LebenRechnung.zahl(summe, 1) + " km"); // Einheit km in beiden Sprachen gleich
        });
        javafx.scene.chart.BarChart<String, Number> balken = LebenBausteine.balken("km", jeWoche);
        JetztMarke.kategorie(balken, LebenRechnung.kw(de.studienplaner.service.KalenderNavigation.wochenStart(heute)));
        LebenBausteine.balkenTexte(balken, wochenTipps);
        balken.setPrefHeight(170);
        balken.setMinHeight(140);
        wochen.getChildren().setAll(balken);
        streckeZeigen(tabelle.getSelectionModel().getSelectedItem());
        ausgang = stand();
    }

    // ---------- Tests

    TextField kmFuerTest() {
        return km;
    }

    TextField zeitFuerTest() {
        return zeit;
    }

    Label tempoFuerTest() {
        return tempo;
    }

    javafx.scene.control.ComboBox<de.studienplaner.service.Zeitraeume.Zeitraum> zeitraumFuerTest() {
        return zeitraum;
    }

    TableView<LaufZeile> tabelleFuerTest() {
        return tabelle;
    }
}
