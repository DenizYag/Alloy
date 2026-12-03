package de.studienplaner.ui;

import de.studienplaner.service.Lernzeitauswertung;
import de.studienplaner.service.LernzeitText;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Supplier;

/** Runde 15 (11): Reiter „Lernzeit“ im Lern-Planer: beste Lernzeiten nach Tageszeit und Wochentag mit Vorschlag für den Wochenplan. */
final class LernzeitAnsicht extends ScrollPane {

    private final Supplier<Lernzeitauswertung.Ergebnis> quelle;
    private final VBox inhalt = new VBox(16);

    LernzeitAnsicht(Supplier<Lernzeitauswertung.Ergebnis> quelle) {
        this.quelle = quelle;
        inhalt.setPadding(new Insets(15));
        setContent(inhalt);
        setFitToWidth(true);
        laden();
    }

    void laden() {
        Lernzeitauswertung.Ergebnis e = quelle.get();
        inhalt.getChildren().clear();
        Label titel = new Label(LernzeitText.BESTE);
        titel.getStyleClass().add("ueberschrift");
        inhalt.getChildren().add(titel);
        if (e.leer()) {
            inhalt.getChildren().add(new Label(LernzeitText.NOCH_NICHTS));
            return;
        }
        Label vorschlag = new Label(LernzeitText.vorschlag(e.besterTag(), e.besteZeit()));
        vorschlag.setWrapText(true);
        inhalt.getChildren().addAll(new Label(LernzeitText.aussage(e.besterTag(), e.besteZeit())), vorschlag,
                new Label(LernzeitText.summe(e.summeMinuten())), heatmap(e),
                abschnitt(LernzeitText.TAGESZEIT, e.jeTageszeit()), abschnitt(LernzeitText.WOCHENTAG, e.jeWochentag()));
    }

    /** „Lernzeit im Semester“: ein Feld je Tag, die Tage kommen fertig aus der Auswertung. */
    private static VBox heatmap(Lernzeitauswertung.Ergebnis e) {
        Label kopf = new Label(LernzeitText.HEATMAP);
        kopf.getStyleClass().add("form-beschriftung");
        kopf.setTooltip(TooltipFabrik.geteilt(LernzeitText.HEATMAP_TIPP));
        java.util.Map<java.time.LocalDate, Integer> werte = new java.util.HashMap<>();
        e.tage().forEach(t -> werte.put(t.datum(), t.minuten()));
        VBox box = new VBox(8, kopf);
        if (!e.tage().isEmpty()) {
            box.getChildren().add(new Heatmap(werte, e.tage().get(0).datum(), e.tage().get(e.tage().size() - 1).datum(), 0,
                    (tag, minuten) -> LernzeitText.feld(tag, minuten)));
        }
        return box;
    }

    private static VBox abschnitt(String ueberschrift, List<Lernzeitauswertung.Balken> balken) {
        Label kopf = new Label(ueberschrift);
        kopf.getStyleClass().add("form-beschriftung");
        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(4);
        int zeile = 0;
        for (Lernzeitauswertung.Balken b : balken) {
            ProgressBar leiste = new ProgressBar(b.anteil());
            leiste.setPrefWidth(240);
            Label minuten = new Label(LernzeitText.minuten(b.minuten()));
            raster.add(new Label(b.name()), 0, zeile);
            raster.add(leiste, 1, zeile);
            raster.add(minuten, 2, zeile);
            GridPane.setValignment(minuten, VPos.CENTER);
            zeile++;
        }
        return new VBox(6, kopf, raster);
    }
}
