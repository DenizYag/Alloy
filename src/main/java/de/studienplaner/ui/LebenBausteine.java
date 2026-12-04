package de.studienplaner.ui;

import de.studienplaner.service.Sprache;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gemeinsame Bausteine der Seiten im Bereich Leben: Leerzustand mit Erklärung und „Ersten Eintrag anlegen“, der Hinweis „Keine medizinische
 * Beratung“, Linien- und Balkendiagramm (Farben nur in der CSS-Datei, Klasse {@code leben-diagramm}) und die Statistik-Karte (Name links, Wert
 * rechts).
 */
final class LebenBausteine {

    static final String KEINE_BERATUNG = Sprache.t("Keine medizinische Beratung. Die Werte dienen nur deinem Überblick.",
            "Not medical advice. The values are for your overview only.");
    static final String ERSTER_EINTRAG = Symbole.HINZUFUEGEN + Sprache.t(" Ersten Eintrag anlegen", " Add first entry"); //Runde 9: Symbol im Leerzustand
    static final double RECHTS_BREITE = 340;
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");

    private LebenBausteine() {
    }

    static Label keineBeratung() {
        Label l = Formularbausteine.grauerText(KEINE_BERATUNG);
        l.setWrapText(true);
        return l;
    }

    /** Leerer Zustand: kurzer Satz, was die Seite zeigt, und der Knopf zum ersten Eintrag. */
    static VBox leer(String erklaerung, Runnable ersterEintrag) {
        Label text = new Label(erklaerung);
        text.setWrapText(true);
        text.setMaxWidth(480);
        Button knopf = new Button(ERSTER_EINTRAG);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> ersterEintrag.run());
        VBox box = new VBox(12, text, knopf);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(40));
        return box;
    }

    /**
     * Ein Liniendiagramm über die Zeit (Name → Werte je Tag), nur Tage mit Wert. Die x-Achse ist eine echte Zeitachse
     * ({@link DiagrammSkala#zeitachse}): bis zwei Monate in Tagen, darüber Striche genau am Monatsanfang (oder Jahresanfang); jeder Punkt
     * steht an seinem Tag. Der Zeigertext nennt immer das ganze Datum.
     */
    static LineChart<Number, Number> linien(String achseY, Map<String, Map<LocalDate, Double>> linien) {
        return linien(achseY, linien, true);
    }

    /** Wie oben, wahlweise ohne sichtbare Punkte (viele Werte, z. B. eine Prognose über Jahre). */
    static LineChart<Number, Number> linien(String achseY, Map<String, Map<LocalDate, Double>> linien, boolean punkte) {
        return linien(achseY, linien, punkte, List.of());
    }

    /** Runde 12: wie oben; die Zeitachse reicht mindestens über {@code rahmen} (z. B. den gewählten Zeitraum bis heute). */
    static LineChart<Number, Number> linien(String achseY, Map<String, Map<LocalDate, Double>> linien, boolean punkte, List<LocalDate> rahmen) {
        java.util.TreeSet<LocalDate> tage = new java.util.TreeSet<>(rahmen);
        linien.values().forEach(m -> tage.addAll(m.keySet()));
        LocalDate erster = tage.isEmpty() ? LocalDate.of(2026, 1, 1) : tage.first();
        DiagrammSkala.Zeitachse achse = DiagrammSkala.zeitachse(erster, tage.isEmpty() ? erster.plusDays(1) : tage.last());
        DiagrammSkala.Bereich zeit = achse.bereich();
        NumberAxis x = new NumberAxis(zeit.unten(), zeit.oben(), zeit.schritt());
        x.setMinorTickVisible(false);
        x.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number zahl) {
                if (!achse.monate() && zahl.doubleValue() == zeit.oben() && DiagrammSkala.grenzeZuNah(zeit)) {
                    return "";
                }
                return achse.strich(zahl.doubleValue());
            }

            @Override
            public Number fromString(String text) {
                return 0;
            }
        });
        Map<String, Map<Double, Double>> zahlen = new LinkedHashMap<>();
        linien.forEach((name, werte) -> {
            Map<Double, Double> m = new LinkedHashMap<>();
            werte.forEach((tag, wert) -> m.put(achse.x(tag), wert));
            zahlen.put(name, m);
        });
        DateTimeFormatter datum = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        LineChart<Number, Number> diagramm = aufbauen(achseY, zahlen, x, punkte, zahl -> datum.format(achse.tag(zahl)));
        diagramm.getProperties().put(DiagrammSkala.Zeitachse.class, achse);
        return diagramm;
    }

    /**
     * So sieht ein Bündel überall aus (Auswertung, Fixkosten-Fenster): Name unterstrichen (Runde 10: kein Zeichen mehr), kleine graue Marke
     * „Bündel · 2 Posten“. Was drin steckt, zeigt das Hovern über die Zeile ({@code FinanzFix.hover}).
     */
    static HBox buendelEtikett(de.studienplaner.service.FinanzFix.Buendel b) {
        Label name = new Label(b.anzeige());
        name.getStyleClass().add("buendel-name");
        name.setMinWidth(Region.USE_PREF_SIZE); // Wichtiges nie abgeschnitten
        Label marke = new Label(b.marke());
        marke.getStyleClass().add("buendel-marke");
        marke.setMinWidth(Region.USE_PREF_SIZE);
        HBox etikett = new HBox(4, name, marke);
        etikett.setAlignment(Pos.CENTER_LEFT);
        return etikett;
    }

    /** Die Zeitachse eines Diagramms aus {@link #linien}; null bei anderen Diagrammen. */
    static DiagrammSkala.Zeitachse zeitachse(javafx.scene.chart.XYChart<?, ?> diagramm) {
        return (DiagrammSkala.Zeitachse) diagramm.getProperties().get(DiagrammSkala.Zeitachse.class);
    }

    /** Laufender Monat (Jahr · 12 + Monat − 1): die x-Werte von {@link #monatsLinien}. */
    static long monatsZahl(java.time.YearMonth m) {
        return m.getYear() * 12L + m.getMonthValue() - 1;
    }

    static java.time.YearMonth monatAus(long zahl) {
        return java.time.YearMonth.of((int) Math.floorDiv(zahl, 12), (int) Math.floorMod(zahl, 12) + 1);
    }

    private static final DateTimeFormatter MONAT_KURZ = DateTimeFormatter.ofPattern("MMM yy", Sprache.locale());

    /**
     * Runde 6: ein Liniendiagramm über Monate. Jeder Strich der x-Achse steht genau auf einem Monat mit Punkt (bei mehr als zwölf Monaten
     * jeder zweite oder dritte), links und rechts ein Strich Luft, damit kein Punkt halb abgeschnitten ist.
     */
    static LineChart<Number, Number> monatsLinien(String achseY, Map<String, Map<java.time.YearMonth, Double>> linien) {
        java.util.TreeSet<Long> monate = new java.util.TreeSet<>();
        Map<String, Map<Double, Double>> zahlen = new LinkedHashMap<>();
        linien.forEach((name, werte) -> {
            Map<Double, Double> m = new LinkedHashMap<>();
            werte.forEach((monat, wert) -> {
                m.put((double) monatsZahl(monat), wert);
                monate.add(monatsZahl(monat));
            });
            zahlen.put(name, m);
        });
        long von = monate.isEmpty() ? 0 : monate.first();
        long bis = monate.isEmpty() ? 1 : monate.last();
        int schritt = (int) Math.max(1, Math.ceil((bis - von) / 12.0));
        long unten = von - schritt;
        long oben = unten + (long) Math.ceil((bis + 1 - unten) / (double) schritt) * schritt;
        NumberAxis x = new NumberAxis(unten, oben, schritt);
        x.setMinorTickVisible(false);
        x.setTickLabelFormatter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Number zahl) {
                long z = Math.round(zahl.doubleValue());
                return z < von || z > bis ? "" : MONAT_KURZ.format(monatAus(z)).replace(".", "");
            }

            @Override
            public Number fromString(String text) {
                return 0;
            }
        });
        DateTimeFormatter lang = DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale());
        return aufbauen(achseY, zahlen, x, true, zahl -> lang.format(monatAus(Math.round(zahl))));
    }

    /** Der gemeinsame Teil beider Diagramme: Werte-Achse mit Luft, Linien, Punkte mit Zeigertext, Ende markiert. */
    private static LineChart<Number, Number> aufbauen(String achseY, Map<String, Map<Double, Double>> linien, NumberAxis x, boolean punkte,
                                                      java.util.function.DoubleFunction<String> wann) {
        double min = linien.values().stream().flatMap(m -> m.values().stream()).mapToDouble(Double::doubleValue).min().orElse(0);
        double max = linien.values().stream().flatMap(m -> m.values().stream()).mapToDouble(Double::doubleValue).max().orElse(1);
        DiagrammSkala.Bereich werte = DiagrammSkala.werte(min, max);
        NumberAxis y = new NumberAxis(werte.unten(), werte.oben(), werte.schritt());
        y.setLabel(achseY);
        y.setMinorTickVisible(false);
        LineChart<Number, Number> diagramm = new LineChart<>(x, y);
        diagramm.getStyleClass().add("leben-diagramm");
        diagramm.setAnimated(false);
        // Punkte immer (sie tragen den Tooltip); bei vielen Werten oder ohne Punkte-Wunsch unsichtbar, bis die Maus darüber ist
        diagramm.setCreateSymbols(true);
        if (!punkte || linien.values().stream().mapToInt(Map::size).max().orElse(0) > 40) {
            diagramm.getStyleClass().add("leben-diagramm-dicht");
        }
        diagramm.setVerticalGridLinesVisible(false);
        diagramm.setAlternativeRowFillVisible(false);
        diagramm.setLegendVisible(linien.size() > 1);
        for (Map.Entry<String, Map<Double, Double>> linie : linien.entrySet()) {
            XYChart.Series<Number, Number> reihe = new XYChart.Series<>();
            reihe.setName(linie.getKey());
            new java.util.TreeMap<>(linie.getValue()).forEach((zahl, wert) -> reihe.getData().add(new XYChart.Data<>(zahl, wert)));
            diagramm.getData().add(reihe);
            // eine gleichbleibende Linie (Ziel) ist eine Linie, keine Messung: ohne Punkte
            boolean konstant = linie.getValue().values().stream().distinct().count() == 1 && linie.getValue().size() > 1;
            for (XYChart.Data<Number, Number> punkt : reihe.getData()) {
                if (konstant && punkt.getNode() != null) {
                    punkt.getNode().setVisible(false);
                    continue; // eine Ziellinie zählt für den Zeiger nicht
                }
                punktTooltip(punkt, linie.getKey(), y, wann);
            }
        }
        // das Ende jeder Linie ist markiert (z. B. wo die Restschuld 0 erreicht). Erst nach der letzten Linie: JavaFX setzt beim Hinzufügen
        // einer Linie die CSS-Klassen der Punkte aller früheren Linien neu (Runde 7: bei zwei Linien fehlte so das Ende der ersten)
        for (XYChart.Series<Number, Number> reihe : diagramm.getData()) {
            boolean konstant = reihe.getData().stream().map(d -> d.getYValue().doubleValue()).distinct().count() == 1 && reihe.getData().size() > 1;
            if (!konstant && !reihe.getData().isEmpty() && reihe.getData().getLast().getNode() != null) {
                reihe.getData().getLast().getNode().getStyleClass().add("linien-ende");
            }
        }
        diagramm.setMinHeight(240);
        // Runde 6: Punkte am Rand (z. B. Restschuld 0 am Ende) ganz zeigen statt halb abgeschnitten: die Fläche schneidet nicht mehr ab
        javafx.scene.Node inhalt = diagramm.lookup(".plot-content");
        if (inhalt != null && inhalt.getParent() != null) {
            inhalt.getParent().setClip(null);
        }
        DiagrammZeiger.einrichten(diagramm);
        return diagramm;
    }

    /** Eine Legende über dem Diagramm, immer sichtbar (die eingebaute verschwindet, wenn es eng wird): Farbstrich und Name je Linie. */
    static javafx.scene.layout.HBox legende(String titel, List<String> namen) {
        return legende(titel, namen, Map.of(), java.util.Set.of());
    }

    /** Wie oben; {@code tipps} je Name ein kurzer Tooltip, {@code gestrichelt} zeigt den Strich gestrichelt (wie die Linie). */
    static javafx.scene.layout.HBox legende(String titel, List<String> namen, Map<String, String> tipps, java.util.Set<String> gestrichelt) {
        javafx.scene.layout.HBox zeile = new javafx.scene.layout.HBox(16);
        zeile.setAlignment(Pos.CENTER_LEFT);
        if (titel != null) {
            Label t = new Label(titel);
            t.getStyleClass().add("leben-wert");
            zeile.getChildren().add(t);
        }
        for (int i = 0; i < namen.size(); i++) {
            Label strich = new Label(gestrichelt.contains(namen.get(i)) ? "╍╍" : "━━");
            strich.getStyleClass().add("legende-" + i);
            Label name = new Label(namen.get(i));
            name.getStyleClass().add("optionen-erklaerung");
            javafx.scene.layout.HBox eintrag = new javafx.scene.layout.HBox(6, strich, name);
            eintrag.setAlignment(Pos.CENTER_LEFT);
            if (tipps.containsKey(namen.get(i))) {
                javafx.scene.control.Tooltip.install(eintrag, TooltipFabrik.neu(tipps.get(namen.get(i))));
            }
            zeile.getChildren().add(eintrag);
        }
        return zeile;
    }

    /** Wie {@link #punktTexte} für {@link #monatsLinien}: {@code text} bekommt den Monat; null nimmt dem Punkt den Text (der Zeiger überspringt ihn). */
    static void monatsTexte(LineChart<Number, Number> diagramm, int linie, java.util.function.Function<java.time.YearMonth, String> text) {
        if (linie >= diagramm.getData().size()) {
            return;
        }
        for (XYChart.Data<Number, Number> punkt : diagramm.getData().get(linie).getData()) {
            String t = text.apply(monatAus(Math.round(punkt.getXValue().doubleValue())));
            if (punkt.getNode() == null) {
                continue;
            }
            if (t == null) {
                punkt.getNode().getProperties().remove(DiagrammZeiger.TEXT);
            } else {
                punkt.getNode().getProperties().put(DiagrammZeiger.TEXT, (java.util.function.Supplier<String>) () -> t);
            }
        }
    }

    /** Eigener Text für die Punkte einer Linie (z. B. mit dem schwersten Satz); {@code text} bekommt den Tag, null = Standardtext bleibt. */
    static void punktTexte(LineChart<Number, Number> diagramm, int linie, java.util.function.Function<LocalDate, String> text) {
        if (linie >= diagramm.getData().size()) {
            return;
        }
        for (XYChart.Data<Number, Number> punkt : diagramm.getData().get(linie).getData()) {
            String t = text.apply(zeitachse(diagramm).tag(punkt.getXValue().doubleValue()));
            if (t != null && punkt.getNode() != null) {
                punkt.getNode().getProperties().put(DiagrammZeiger.TEXT, (java.util.function.Supplier<String>) () -> t);
            }
        }
    }

    /**
     * Text für den Zeiger ({@link DiagrammZeiger}): Datum, Linie und Wert, erst beim Zeigen gebildet (die Achse darf ihre Schreibweise auch
     * nachträglich bekommen). Ein eigener Tooltip je Punkt entfällt: die Maus muss den Punkt nicht treffen.
     */
    private static void punktTooltip(XYChart.Data<Number, Number> punkt, String linie, NumberAxis y, java.util.function.DoubleFunction<String> datum) {
        if (punkt.getNode() != null) {
            punkt.getNode().getProperties().put(DiagrammZeiger.TEXT, (java.util.function.Supplier<String>) () -> punktText(punkt, linie, y, datum));
        }
    }

    /** Zeigertext eines Punkts (für Tests). */
    static String zeigerText(XYChart.Data<Number, Number> punkt) {
        Object t = punkt.getNode() == null ? null : punkt.getNode().getProperties().get(DiagrammZeiger.TEXT);
        return t instanceof java.util.function.Supplier<?> s ? String.valueOf(s.get()) : null;
    }

    private static String punktText(XYChart.Data<Number, Number> punkt, String linie, NumberAxis y, java.util.function.DoubleFunction<String> datum) {
        double wert = punkt.getYValue().doubleValue();
        boolean eigeneSchreibweise = y.getTickLabelFormatter() != null && !(y.getTickLabelFormatter() instanceof NumberAxis.DefaultFormatter);
        String zahl = eigeneSchreibweise ? y.getTickLabelFormatter().toString(wert) : de.studienplaner.service.LebenRechnung.zahl(wert, wert % 1 == 0 ? 0 : 1)
                + (y.getLabel() == null ? "" : " " + y.getLabel());
        return datum.apply(punkt.getXValue().doubleValue()) + "\n" + linie + ": " + zahl;
    }

    /** Ein runder Abstand der Striche in Tagen (wie {@link DiagrammSkala#tagSchritt}). */
    static double schritt(long spanneTage) {
        return DiagrammSkala.tagSchritt(spanneTage);
    }

    /** Ein Balkendiagramm (Name → Wert), in der gegebenen Reihenfolge. */
    static BarChart<String, Number> balken(String achseY, Map<String, ? extends Number> werte) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        y.setLabel(achseY);
        BarChart<String, Number> diagramm = new BarChart<>(x, y);
        diagramm.getStyleClass().add("leben-diagramm");
        diagramm.setAnimated(false);
        diagramm.setLegendVisible(false);
        XYChart.Series<String, Number> reihe = new XYChart.Series<>();
        new LinkedHashMap<>(werte).forEach((k, v) -> reihe.getData().add(new XYChart.Data<>(k, v)));
        diagramm.getData().add(reihe);
        // Balken höchstens 40 px breit, egal wie breit das Diagramm ist (sonst wirken wenige Balken wie Blöcke)
        int anzahl = Math.max(1, werte.size());
        diagramm.setCategoryGap(Math.max(12, 48 - 4 * werte.size()));
        diagramm.widthProperty().addListener((o, a, b) -> diagramm.setCategoryGap(Math.max(12, b.doubleValue() * 0.85 / anzahl - 40)));
        diagramm.setVerticalGridLinesVisible(false);
        for (XYChart.Data<String, Number> balken : reihe.getData()) {
            if (balken.getNode() != null) {
                javafx.scene.control.Tooltip.install(balken.getNode(), TooltipFabrik.neu(balken.getXValue() + ": "
                        + (balken.getYValue() instanceof Integer ? balken.getYValue().toString()
                        : de.studienplaner.service.LebenRechnung.zahl(balken.getYValue().doubleValue(), 1)) + " " + achseY));
            }
        }
        // Zählen (Trainingstage): nur ganze Zahlen auf der Achse, kein „0,25 Tage“
        if (werte.values().stream().allMatch(v -> v instanceof Integer)) {
            int hoechst = werte.values().stream().mapToInt(Number::intValue).max().orElse(0);
            y.setAutoRanging(false);
            y.setLowerBound(0);
            y.setUpperBound(Math.max(1, hoechst + (hoechst >= 5 ? 1 : 0)));
            y.setTickUnit(Math.max(1, Math.ceil(hoechst / 5.0)));
            y.setMinorTickVisible(false);
        }
        diagramm.setMinHeight(200);
        return diagramm;
    }

    /** Eine Kennzahl-Kachel: Titel, großer Wert, darunter eine Zeile (optional mit Stilklasse, z. B. leben-plus für ▲). */
    static VBox kachel(String titel, String wert, String zeile, String zeileKlasse) {
        return kachel(titel, wert, zeile, zeileKlasse, null);
    }

    /** Wie oben; {@code wertKlasse} färbt auch den großen Wert (z. B. Einnahmen grün, Ausgaben rot; das Vorzeichen steht immer dabei). */
    static VBox kachel(String titel, String wert, String zeile, String zeileKlasse, String wertKlasse) {
        Label t = new Label(titel.toUpperCase(Sprache.locale()));
        t.getStyleClass().add("lifestyle-karte-titel");
        Label w = new Label(wert);
        w.getStyleClass().add("lifestyle-karte-wert");
        if (wertKlasse != null) {
            w.getStyleClass().add(wertKlasse);
        }
        Label z = new Label(zeile);
        z.getStyleClass().add("lifestyle-karte-zeile");
        if (zeileKlasse != null) {
            z.getStyleClass().add(zeileKlasse);
        }
        z.setWrapText(true);
        z.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        VBox box = new VBox(2, t, w, z);
        box.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        box.getStyleClass().add("lifestyle-karte");
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        GridPane.setFillHeight(box, true);
        return box;
    }

    /** Die Stilklasse zur Bewertung einer Veränderung: grün (gut), rot (schlecht), sonst grau. */
    static String tendenzKlasse(de.studienplaner.service.LifestyleKennzahlen.Tendenz t) {
        return switch (t) {
            case GUT -> "leben-plus";
            case SCHLECHT -> "leben-minus";
            case NEUTRAL -> null;
        };
    }

    /**
     * Eine Zeile „Zuletzt importiert“ (Übersicht und Finanzseite gleich): Titel | Zeitraum, rechts wann; die Zahlen nur im Tooltip.
     * @param zeitraum null = keiner bekannt
     */
    static javafx.scene.layout.HBox importZeile(String titel, String zeitraum, String wann, String tooltip) {
        Label name = new Label(titel);
        name.getStyleClass().add("leben-wert");
        name.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        Label w = Formularbausteine.grauerText(wann);
        w.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        javafx.scene.layout.HBox zeile = zeitraum == null ? new javafx.scene.layout.HBox(8, name, luecke, w)
                : new javafx.scene.layout.HBox(8, name, new Label("|"), new Label(zeitraum), luecke, w);
        zeile.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.control.Tooltip.install(zeile, TooltipFabrik.neu(tooltip));
        return zeile;
    }

    /** Kacheln nebeneinander, gleich breit. */
    static GridPane kachelReihe(List<? extends Node> kacheln) {
        GridPane raster = new GridPane();
        raster.setHgap(12);
        for (int i = 0; i < kacheln.size(); i++) {
            javafx.scene.layout.ColumnConstraints c = new javafx.scene.layout.ColumnConstraints();
            c.setPercentWidth(100.0 / kacheln.size());
            raster.getColumnConstraints().add(c);
            raster.add(kacheln.get(i), i, 0);
        }
        return raster;
    }

    /** Eigene Tooltip-Texte je Balken (Name der Kategorie → Text), z. B. mit Sätzen und Trainingstagen. */
    static void balkenTexte(BarChart<String, Number> diagramm, Map<String, String> texte) {
        for (XYChart.Series<String, Number> reihe : diagramm.getData()) {
            for (XYChart.Data<String, Number> balken : reihe.getData()) {
                String t = texte.get(balken.getXValue());
                if (t != null && balken.getNode() != null) {
                    javafx.scene.control.Tooltip.install(balken.getNode(), TooltipFabrik.neu(t));
                }
            }
        }
    }

    /** Statistik: je Zeile Name links, Wert rechts (fett); optional eine Stilklasse für den Wert (Farbe nur in der CSS-Datei). */
    static GridPane statistik(List<String[]> zeilen) {
        GridPane raster = new GridPane();
        raster.setHgap(16);
        raster.setVgap(6);
        raster.getStyleClass().add("leben-statistik");
        int i = 0;
        for (String[] z : zeilen) {
            Label name = new Label(z[0]);
            Label wert = new Label(z[1]);
            wert.getStyleClass().add("leben-wert");
            if (z.length > 2 && z[2] != null) {
                wert.getStyleClass().add(z[2]);
            }
            raster.addRow(i++, name, wert);
        }
        return raster;
    }

    /** "+1,2 kg ▲" / "−0,5 kg ▼" / "±0,0 kg" mit Klasse für die Farbe (nie nur Farbe). */
    static String[] veraenderung(String name, Double wert, String einheit) {
        if (wert == null) {
            return new String[] {name, "–", null};
        }
        String zahl = de.studienplaner.service.LebenRechnung.zahl(Math.abs(wert), 1);
        if (wert > 0) {
            return new String[] {name, "+" + zahl + " " + einheit + " ▲", "leben-plus"};
        }
        if (wert < 0) {
            return new String[] {name, "−" + zahl + " " + einheit + " ▼", "leben-minus"};
        }
        return new String[] {name, "±" + zahl + " " + einheit, null};
    }

    /** Beträge in Tabellen: Einnahme grün mit +, Ausgabe gedämpft rot mit − (nie nur Farbe). */
    static <S> void betragFarbe(javafx.scene.control.TableColumn<S, String> spalte, java.util.function.Predicate<S> einnahme) {
        spalte.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                getStyleClass().removeAll("leben-plus", "leben-minus");
                S zeile = leer || getTableRow() == null ? null : getTableRow().getItem();
                setText(leer ? null : text);
                if (zeile != null) {
                    getStyleClass().add(einnahme.test(zeile) ? "leben-plus" : "leben-minus");
                }
            }
        });
    }

    /** Rechte Spalte einer Lifestyle-Seite: oben das Ablagefeld für den Import, darunter das Formular (es wächst nach unten). */
    static VBox rechtsMitAblage(Ablagefeld ablage, Node rechts) {
        ablage.breit();
        VBox spalte = new VBox(8, ablage, rechts);
        VBox.setVgrow(rechts, javafx.scene.layout.Priority.ALWAYS);
        spalte.setPrefWidth(RECHTS_BREITE);
        spalte.setMinWidth(RECHTS_BREITE);
        spalte.setMaxWidth(RECHTS_BREITE);
        return spalte;
    }

    /** Seitenkopf: Titel und darunter der Hinweis (bei Gesundheitsseiten „Keine medizinische Beratung“). */
    static VBox kopf(String titel, Node hinweis) {
        VBox kopf = new VBox(4, Formularbausteine.ueberschrift(titel));
        if (hinweis != null) {
            kopf.getChildren().add(hinweis);
        }
        kopf.setPadding(new Insets(0, 0, 10, 0));
        return kopf;
    }
}
