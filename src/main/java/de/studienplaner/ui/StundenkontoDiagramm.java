package de.studienplaner.ui;

import de.studienplaner.service.KontoBalken;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Das Mini-Balkendiagramm des Stundenkontos (Differenz pro Monat): eine Nulllinie, Balken darüber (Plus, gedämpftes Grün) und darunter
 * (Minus, gedämpftes Rot), darunter die Monatskürzel; der laufende Monat ist die Prognose (heller, gestrichelter Rand). Die Werte
 * und die Skalierung kommen aus {@link KontoBalken}; Farben und Höhe aus der CSS-Datei. Jeder Balken hat einen Tooltip.
 */
final class StundenkontoDiagramm extends Pane {

    private static final double RAND = 6;
    private static final double KUERZEL_HOEHE = 16;
    private static final double BALKEN_MAX_BREITE = 36;
    private static final double MIN_HOEHE = 2;

    private final Line nullLinie = new Line();
    private final List<Rectangle> rechtecke = new ArrayList<>();
    private final List<Label> kuerzel = new ArrayList<>();
    private KontoBalken.Daten daten = new KontoBalken.Daten(List.of(), 0, 0);

    StundenkontoDiagramm() {
        getStyleClass().add("stundenkonto-diagramm");
        nullLinie.getStyleClass().add("null-linie");
    }

    /** Zeigt neue Daten. */
    void zeigen(KontoBalken.Daten neu) {
        daten = neu;
        getChildren().clear();
        rechtecke.clear();
        kuerzel.clear();
        getChildren().add(nullLinie);
        for (KontoBalken.Balken balken : neu.balken()) {
            Rectangle rechteck = new Rectangle();
            rechteck.getStyleClass().add(balken.minuten() < 0 ? "balken-minus" : "balken-plus");
            if (balken.laeuft()) {
                rechteck.getStyleClass().add("balken-laeuft");
            }
            Label name = new Label(balken.kuerzel());
            name.getStyleClass().add("balken-kuerzel");
            Tooltip tipp = new Tooltip(balken.tooltip());
            tipp.setShowDelay(Duration.millis(150));
            Tooltip.install(rechteck, tipp);
            Tooltip.install(name, tipp);
            rechtecke.add(rechteck);
            kuerzel.add(name);
            getChildren().addAll(rechteck, name);
        }
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        double breite = getWidth();
        double flaeche = Math.max(0, getHeight() - KUERZEL_HOEHE - 2 * RAND);
        double nullY = RAND + daten.nullLinie() * flaeche;
        nullLinie.setStartX(0);
        nullLinie.setEndX(breite);
        nullLinie.setStartY(nullY);
        nullLinie.setEndY(nullY);
        int anzahl = daten.balken().size();
        if (anzahl == 0) {
            return;
        }
        double slot = breite / anzahl;
        double balkenBreite = Math.min(BALKEN_MAX_BREITE, slot * 0.5);
        for (int i = 0; i < anzahl; i++) {
            KontoBalken.Balken balken = daten.balken().get(i);
            double mitte = slot * (i + 0.5);
            double hoehe = balken.minuten() == 0 ? 0 : Math.max(MIN_HOEHE, daten.hoehe(balken) * flaeche);
            Rectangle rechteck = rechtecke.get(i);
            rechteck.setX(mitte - balkenBreite / 2);
            rechteck.setWidth(balkenBreite);
            rechteck.setHeight(hoehe);
            rechteck.setY(balken.minuten() >= 0 ? nullY - hoehe : nullY);
            Label name = kuerzel.get(i);
            double namenBreite = name.prefWidth(-1);
            name.resizeRelocate(mitte - namenBreite / 2, getHeight() - KUERZEL_HOEHE, namenBreite, KUERZEL_HOEHE);
        }
    }
}
