package de.studienplaner.ui;

import de.studienplaner.service.HeatmapStufen;
import de.studienplaner.service.LernzeitText;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Runde 15: Heatmap im Raster Wochen (Spalten) mal Wochentage (Zeilen, Montag oben, Monatsnamen oben) für eine Zahl je Tag, etwa erledigte Gewohnheiten oder
 * Lernminuten. Die Stufe 0 bis 4 rechnet {@link HeatmapStufen}; das Feld trägt die CSS-Klassen {@code heatmap-feld} und {@code heatmap-stufe-N}
 * (Farben nur dort). Tage vor {@code von} und nach {@code bis} bleiben leer. Der Tooltip kommt aus {@code tooltip(Tag, Wert)}.
 */
final class Heatmap extends VBox {

    static final double FELD = 16;
    private static final DayOfWeek[] TAGE = DayOfWeek.values();
    private final double feldGroesse;
    private final Consumer<LocalDate> klick;
    private final LocalDate heute;
    private final Map<LocalDate, Label> felder = new HashMap<>();
    private Label gewaehlt;

    /**
     * @param werte   Zahl je Tag (fehlender Tag = 0)
     * @param max     Wert für die höchste Stufe; 0 oder weniger = größter Wert in {@code werte}
     * @param tooltip Text je Feld (Tag, Wert)
     */
    Heatmap(Map<LocalDate, Integer> werte, LocalDate von, LocalDate bis, int max, BiFunction<LocalDate, Integer, String> tooltip) {
        this(werte, von, bis, max, tooltip, FELD, null);
    }

    /** Wie oben mit Feldgröße und Klick-Rückruf (Tag des angeklickten Felds im Zeitraum); {@link #waehle} markiert ein Feld. */
    Heatmap(Map<LocalDate, Integer> werte, LocalDate von, LocalDate bis, int max, BiFunction<LocalDate, Integer, String> tooltip,
            double feldGroesse, Consumer<LocalDate> klick) {
        super(8);
        this.feldGroesse = feldGroesse;
        this.klick = klick;
        this.heute = bis;
        int hoechst = max > 0 ? max : HeatmapStufen.hoechstwert(werte.values());
        LocalDate montag = von.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int wochen = (int) (ChronoUnit.WEEKS.between(montag, bis.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))) + 1;
        GridPane raster = new GridPane();
        raster.setHgap(4);
        raster.setVgap(4);
        // Zeile 0: Monate, Zeilen 1 bis 7: Wochentage (Montag oben), Spalte 0: Wochentagsnamen
        for (int d = 0; d < 7; d += 2) {
            Label name = Formularbausteine.grauerText(ZieleText.tagKurz(TAGE[d]));
            name.getStyleClass().add("heatmap-tag");
            name.setMinHeight(feldGroesse);
            name.setPrefHeight(feldGroesse);
            raster.add(name, 0, d + 1);
        }
        int letzteSpalte = -3;
        for (int w = 0; w < wochen; w++) {
            LocalDate wochenstart = montag.plusWeeks(w);
            // Monatsname über der Woche, in der ein Monat beginnt (Sonntag am 1. bis 7.); die erste Woche nur, wenn gleich danach kein Monat beginnt
            boolean neuerMonat = w == 0 ? !monatBeginnt(montag.plusWeeks(1)) && !monatBeginnt(montag.plusWeeks(2)) : monatBeginnt(wochenstart);
            if (neuerMonat && w - letzteSpalte >= 3) {
                Label monat = Formularbausteine.grauerText(LernzeitText.monatKurz(wochenstart.plusDays(6).getMonth()));
                monat.getStyleClass().add("heatmap-monat");
                monat.setMinWidth(Region.USE_PREF_SIZE);
                raster.add(monat, w + 1, 0, Math.min(3, wochen - w), 1); // am rechten Rand nicht über das Raster hinaus
                letzteSpalte = w;
            }
            for (int d = 0; d < 7; d++) {
                LocalDate tag = wochenstart.plusDays(d);
                raster.add(feld(tag, tag.isBefore(von) || tag.isAfter(bis) ? null : werte.getOrDefault(tag, 0), hoechst, tooltip), w + 1, d + 1);
            }
        }
        getChildren().addAll(raster, legende());
    }

    /** Beginnt in der Woche ab {@code wochenstart} ein Monat (der Sonntag liegt im Tag 1 bis 7)? */
    private static boolean monatBeginnt(LocalDate wochenstart) {
        return wochenstart.plusDays(6).getDayOfMonth() <= 7;
    }

    /** Ein Feld; {@code wert} null = außerhalb des Zeitraums (leer, ohne Tooltip). */
    private Label feld(LocalDate tag, Integer wert, int hoechst, BiFunction<LocalDate, Integer, String> tooltip) {
        Label feld = new Label();
        feld.setMinSize(feldGroesse, feldGroesse);
        feld.setPrefSize(feldGroesse, feldGroesse);
        feld.setMaxSize(feldGroesse, feldGroesse);
        feld.getStyleClass().add("heatmap-feld");
        if (wert != null && klick != null) { // erweiterte Fassung (Habits): Tageszahl, Heute (= letzter Tag), Monatsanfang
            if (feldGroesse >= 20) {
                feld.setText(String.valueOf(tag.getDayOfMonth()));
                feld.getStyleClass().add("heatmap-zahl");
            }
            if (tag.equals(heute)) {
                feld.getStyleClass().add("heatmap-heute");
            }
            if (tag.getDayOfMonth() == 1) {
                feld.getStyleClass().add("heatmap-monatsanfang");
            }
        }
        if (wert != null) {
            feld.getStyleClass().add(klasse(HeatmapStufen.stufe(wert, hoechst)));
            feld.setTooltip(TooltipFabrik.geteilt(tooltip.apply(tag, wert)));
            felder.put(tag, feld);
            if (klick != null) {
                feld.setCursor(Cursor.HAND);
                feld.setOnMouseClicked(e -> {
                    waehle(tag);
                    klick.accept(tag);
                });
            }
        }
        return feld;
    }

    /** Markiert das Feld dieses Tags dezent (Klasse {@code heatmap-gewaehlt}); ein Tag außerhalb des Zeitraums hebt die Markierung auf. */
    void waehle(LocalDate tag) {
        if (gewaehlt != null) {
            gewaehlt.getStyleClass().remove("heatmap-gewaehlt");
        }
        gewaehlt = felder.get(tag);
        if (gewaehlt != null) {
            gewaehlt.getStyleClass().add("heatmap-gewaehlt");
        }
    }

    static String klasse(int stufe) {
        return "heatmap-stufe-" + stufe;
    }

    /** „weniger ■ ■ ■ ■ ■ mehr“ */
    private static HBox legende() {
        HBox zeile = new HBox(4, Formularbausteine.grauerText(ZieleText.WENIGER));
        for (int s = 0; s <= HeatmapStufen.MAX_STUFE; s++) {
            Label probe = new Label();
            probe.setMinSize(FELD, FELD);
            probe.setPrefSize(FELD, FELD);
            probe.getStyleClass().addAll("heatmap-feld", klasse(s));
            zeile.getChildren().add(probe);
        }
        zeile.getChildren().add(Formularbausteine.grauerText(ZieleText.MEHR));
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }
}
