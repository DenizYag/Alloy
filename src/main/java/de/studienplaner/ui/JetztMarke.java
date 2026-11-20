package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.chart.Axis;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;

import java.time.LocalDate;

/**
 * Markiert in einem Diagramm den aktuellen Zeitraum (heute, diese Woche, dieser Monat oder dieses Jahr, je nach Achse) als hellblaues Band
 * hinter den Linien und Balken, oben mit dem Wort „heute“ (nie nur Farbe; Runde 7: vorher „jetzt“). Eine Stelle für alle Lifestyle-Diagramme; die Farbe ist dieselbe
 * wie beim aktuellen Monat in den Einsätzen (CSS {@code -monat-aktuell-grund}). Liegt der Zeitraum außerhalb der Achse, erscheint nichts.
 */
final class JetztMarke {

    static final String TEXT = "heute";

    private JetztMarke() {
    }

    /** Für eine Zeitachse aus LebenBausteine.linien (Tage oder Monate): von bis bis einschließlich. */
    static void zeitraum(XYChart<Number, Number> diagramm, LocalDate von, LocalDate bis) {
        NumberAxis x = (NumberAxis) diagramm.getXAxis();
        DiagrammSkala.Zeitachse achse = LebenBausteine.zeitachse(diagramm);
        double links = achse.monate() ? achse.x(von) : achse.x(von) - 0.5;
        double rechts = achse.monate() ? achse.x(bis.plusDays(1)) : achse.x(bis) + 0.5;
        einrichten(diagramm, x, () -> new double[] {x.getDisplayPosition(links), x.getDisplayPosition(rechts)});
    }

    /** Für eine Monatsachse (LebenBausteine.monatsLinien): der ganze Monat. */
    static void monat(XYChart<Number, Number> diagramm, java.time.YearMonth monat) {
        NumberAxis x = (NumberAxis) diagramm.getXAxis();
        long m = LebenBausteine.monatsZahl(monat);
        einrichten(diagramm, x, () -> new double[] {x.getDisplayPosition(m - 0.5), x.getDisplayPosition(m + 0.5)});
    }

    /** Für Balken: das Band liegt hinter der Kategorie (z. B. „KW 47“). */
    static void kategorie(BarChart<String, Number> diagramm, String kategorie) {
        CategoryAxis x = (CategoryAxis) diagramm.getXAxis();
        einrichten(diagramm, x, () -> {
            if (!x.getCategories().contains(kategorie)) {
                return null;
            }
            double mitte = x.getDisplayPosition(kategorie);
            double halb = x.getCategorySpacing() / 2;
            return new double[] {mitte - halb, mitte + halb};
        });
    }

    private static void einrichten(XYChart<?, ?> diagramm, Axis<?> x, java.util.function.Supplier<double[]> grenzen) {
        Region band = new Region();
        band.getStyleClass().add("jetzt-band");
        band.setManaged(false);
        band.setMouseTransparent(true);
        Label wort = new Label(TEXT);
        wort.getStyleClass().add("jetzt-text");
        wort.setManaged(false);
        wort.setMouseTransparent(true);
        diagramm.getProperties().put(TEXT, band);
        diagramm.getStyleClass().add("mit-jetzt"); // Runde 8: Platz über der Fläche für das Wort (CSS), dort verdeckt es keine Linie
        Node flaeche = diagramm.lookup(".chart-plot-background");
        if (flaeche == null || !(flaeche.getParent() instanceof javafx.scene.Parent eltern)) {
            return;
        }
        // gleich hinter der Fläche, also unter Gitter, Linien und Balken
        javafx.collections.ObservableList<Node> kinder = eltern instanceof javafx.scene.Group g ? g.getChildren()
                : ((javafx.scene.layout.Pane) eltern).getChildren();
        kinder.add(kinder.indexOf(flaeche) + 1, band);
        kinder.add(wort);
        Runnable legen = () -> {
            double[] g = x.getWidth() <= 0 ? null : grenzen.get();
            double links = g == null ? 0 : Math.max(0, Math.min(g[0], g[1]));
            double rechts = g == null ? 0 : Math.min(x.getWidth(), Math.max(g[0], g[1]));
            boolean sichtbar = g != null && rechts > links;
            band.setVisible(sichtbar);
            wort.setVisible(sichtbar);
            if (!sichtbar) {
                return;
            }
            double breite = Math.max(4, rechts - links);
            band.resizeRelocate(flaeche.getLayoutX() + links, flaeche.getLayoutY(), breite, flaeche.getLayoutBounds().getHeight());
            wort.autosize();
            // über der Fläche statt darin: eine Linie, die oben links beginnt (Restschuld), lag sonst genau auf dem Wort
            wort.relocate(flaeche.getLayoutX() + links + (breite - wort.getWidth()) / 2, flaeche.getLayoutY() - wort.getHeight() - 1);
        };
        flaeche.boundsInParentProperty().addListener((o, a, n) -> legen.run());
        x.widthProperty().addListener((o, a, n) -> legen.run());
        legen.run();
    }

    /** Das Band (für Tests); null, wenn keines gesetzt ist. */
    static Region bandFuerTest(XYChart<?, ?> diagramm) {
        return (Region) diagramm.getProperties().get(TEXT);
    }
}
