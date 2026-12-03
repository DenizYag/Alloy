package de.studienplaner.ui;

import de.studienplaner.service.Lernzeitauswertung;
import de.studienplaner.service.LernzeitText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Runde 15 (10, 11): Reiter „Lernzeit“ im Lern-Planer. Oben vier Kennzahlen, dann die Heatmap über das Semester, darunter die besten
 * Lernzeiten nach Tageszeit und Wochentag und der Vorschlag für den Wochenplan. Die Rechnung steht in {@link Lernzeitauswertung}.
 */
final class LernzeitAnsicht extends ScrollPane {

    private final Supplier<Lernzeitauswertung.Ergebnis> quelle;
    private final VBox inhalt = new VBox(12);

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
        inhalt.getChildren().add(Formularbausteine.ueberschrift(LernzeitText.REITER));
        if (e.leer()) {
            Label leer = Formularbausteine.grauerText(LernzeitText.NOCH_NICHTS);
            leer.setWrapText(true);
            VBox karte = new VBox(leer);
            karte.getStyleClass().add("glas");
            inhalt.getChildren().add(karte);
            return;
        }
        HBox mitte = new HBox(12, heatmap(e), vorschlag(e));
        mitte.setFillHeight(true);
        inhalt.getChildren().addAll(kennzahlen(e), mitte, besteZeiten(e));
    }

    private static HBox kennzahlen(Lernzeitauswertung.Ergebnis e) {
        Lernzeitauswertung.Balken zeit = e.jeTageszeit().get(e.besteZeit().ordinal());
        Lernzeitauswertung.Balken tag = e.jeWochentag().get(e.besterTag().getValue() - 1);
        return new HBox(12,
                kennzahl(LernzeitText.KENNZAHL_GESAMT, LernzeitText.minuten(e.summeMinuten()), LernzeitText.lerntage(e.lerntage())),
                kennzahl(LernzeitText.KENNZAHL_SCHNITT, LernzeitText.minuten(e.schnittProLerntag()), null),
                kennzahl(LernzeitText.KENNZAHL_ZEIT, e.besteZeit().anzeige(), LernzeitText.minuten(zeit.minuten())),
                kennzahl(LernzeitText.KENNZAHL_TAG, LernzeitText.wochentag(e.besterTag()), LernzeitText.minuten(tag.minuten())));
    }

    private static VBox kennzahl(String titel, String wert, String zusatz) {
        Label t = new Label(titel);
        t.getStyleClass().add("kennzahl-titel");
        Label w = new Label(wert);
        w.getStyleClass().add("kennzahl-wert");
        VBox karte = new VBox(2, t, w);
        if (zusatz != null) {
            Label z = new Label(zusatz);
            z.getStyleClass().add("kennzahl-zusatz");
            karte.getChildren().add(z);
        }
        karte.getStyleClass().addAll("glas", "kennzahl", "kennzahl-kompakt");
        HBox.setHgrow(karte, Priority.ALWAYS);
        karte.setMaxWidth(Double.MAX_VALUE);
        karte.setPrefWidth(0);
        return karte;
    }

    /** „Lernzeit im Semester“: ein Feld je Tag, die Tage kommen fertig aus der Auswertung. */
    private static VBox heatmap(Lernzeitauswertung.Ergebnis e) {
        Label kopf = new Label(LernzeitText.HEATMAP);
        kopf.getStyleClass().add("abschnitt-titel");
        kopf.setTooltip(TooltipFabrik.geteilt(LernzeitText.HEATMAP_TIPP));
        Map<LocalDate, Integer> werte = new HashMap<>();
        e.tage().forEach(t -> werte.put(t.datum(), t.minuten()));
        VBox box = new VBox(8, kopf, new Heatmap(werte, e.tage().get(0).datum(), e.tage().get(e.tage().size() - 1).datum(), 0,
                (tag, minuten) -> LernzeitText.feld(tag, minuten)));
        box.getStyleClass().add("glas");
        box.setMinWidth(Region.USE_PREF_SIZE); // Heatmap hat feste Feldgröße, die Vorschlagskarte nimmt den Rest
        return box;
    }

    private static HBox besteZeiten(Lernzeitauswertung.Ergebnis e) {
        HBox karten = new HBox(12, karte(LernzeitText.TAGESZEIT, e.jeTageszeit()), karte(LernzeitText.WOCHENTAG, e.jeWochentag()));
        karten.setFillHeight(true);
        return karten;
    }

    private static Label titel(String text) {
        Label t = new Label(text);
        t.getStyleClass().add("abschnitt-titel");
        return t;
    }

    private static VBox karte(String ueberschrift, List<Lernzeitauswertung.Balken> balken) {
        VBox karte = new VBox(4, titel(ueberschrift));
        for (Lernzeitauswertung.Balken b : balken) {
            Label name = new Label(b.name());
            name.setMinWidth(72);
            ProgressBar leiste = new ProgressBar(b.anteil());
            leiste.getStyleClass().add("fortschritt-tuerkis");
            leiste.setMaxWidth(Double.MAX_VALUE);
            leiste.setMinWidth(80);
            Label minuten = new Label(LernzeitText.minuten(b.minuten()));
            minuten.setMinWidth(Region.USE_PREF_SIZE);
            HBox zeile = new HBox(8, name, leiste, minuten);
            zeile.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(leiste, Priority.ALWAYS);
            karte.getChildren().add(zeile);
        }
        karte.getStyleClass().addAll("glas-karte", "glas-karte-kompakt");
        HBox.setHgrow(karte, Priority.ALWAYS);
        karte.setPrefWidth(0);
        karte.setMaxWidth(Double.MAX_VALUE);
        return karte;
    }

    private static VBox vorschlag(Lernzeitauswertung.Ergebnis e) {
        Label titel = new Label(LernzeitText.VORSCHLAG_TITEL);
        titel.getStyleClass().add("hinweis-wichtig-titel");
        Label text = new Label(LernzeitText.vorschlag(e.besterTag(), e.besteZeit()));
        text.getStyleClass().add("hinweis-wichtig-text");
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE);
        VBox box = new VBox(4, titel, text);
        box.getStyleClass().add("hinweis-wichtig");
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxHeight(Double.MAX_VALUE);
        return box;
    }
}
