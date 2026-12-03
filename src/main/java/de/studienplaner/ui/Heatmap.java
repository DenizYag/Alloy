package de.studienplaner.ui;

import de.studienplaner.service.HeatmapStufen;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Runde 15: Heatmap im Raster Wochen (Spalten) mal Wochentage (Zeilen, Montag oben) für eine Zahl je Tag, etwa erledigte Gewohnheiten oder
 * Lernminuten. Die Stufe 0 bis 4 rechnet {@link HeatmapStufen}; das Feld trägt die CSS-Klassen {@code heatmap-feld} und {@code heatmap-stufe-N}
 * (Farben nur dort). Tage vor {@code von} und nach {@code bis} bleiben leer. Der Tooltip kommt aus {@code tooltip(Tag, Wert)}.
 */
final class Heatmap extends VBox {

    static final double FELD = 16;
    private static final DayOfWeek[] TAGE = DayOfWeek.values();

    /**
     * @param werte   Zahl je Tag (fehlender Tag = 0)
     * @param max     Wert für die höchste Stufe; 0 oder weniger = größter Wert in {@code werte}
     * @param tooltip Text je Feld (Tag, Wert)
     */
    Heatmap(Map<LocalDate, Integer> werte, LocalDate von, LocalDate bis, int max, BiFunction<LocalDate, Integer, String> tooltip) {
        super(8);
        int hoechst = max > 0 ? max : HeatmapStufen.hoechstwert(werte.values());
        LocalDate montag = von.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int wochen = (int) (ChronoUnit.WEEKS.between(montag, bis.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))) + 1;
        GridPane raster = new GridPane();
        raster.setHgap(4);
        raster.setVgap(4);
        for (int d = 0; d < 7; d++) {
            if (d % 2 == 0) {
                Label name = Formularbausteine.grauerText(ZieleText.tagKurz(TAGE[d]));
                raster.add(name, 0, d);
            }
        }
        for (int w = 0; w < wochen; w++) {
            for (int d = 0; d < 7; d++) {
                LocalDate tag = montag.plusDays(7L * w + d);
                raster.add(feld(tag, tag.isBefore(von) || tag.isAfter(bis) ? null : werte.getOrDefault(tag, 0), hoechst, tooltip), w + 1, d);
            }
        }
        getChildren().addAll(raster, legende());
    }

    /** Ein Feld; {@code wert} null = außerhalb des Zeitraums (leer, ohne Tooltip). */
    private static Label feld(LocalDate tag, Integer wert, int hoechst, BiFunction<LocalDate, Integer, String> tooltip) {
        Label feld = new Label();
        feld.setMinSize(FELD, FELD);
        feld.setPrefSize(FELD, FELD);
        feld.setMaxSize(FELD, FELD);
        feld.getStyleClass().add("heatmap-feld");
        if (wert != null) {
            feld.getStyleClass().add(klasse(HeatmapStufen.stufe(wert, hoechst)));
            feld.setTooltip(TooltipFabrik.geteilt(tooltip.apply(tag, wert)));
        }
        return feld;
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
