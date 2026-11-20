package de.studienplaner.ui;

import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;

import java.util.List;

/**
 * Die Strecke eines Laufs als Linie (ohne Online-Karte, damit kein Ort das Gerät verlässt): Breite/Länge flach abgebildet (Länge mit dem Kosinus
 * der Breite gestaucht, damit die Form stimmt), in die Fläche eingepasst; Start als gefüllter Punkt, Ziel als Ring.
 */
final class StreckenBild extends Pane {

    StreckenBild(List<double[]> punkte, double breite, double hoehe) {
        getStyleClass().add("strecke-flaeche");
        setMinSize(breite, hoehe);
        setPrefSize(breite, hoehe);
        setMaxSize(breite, hoehe);
        if (punkte.size() < 2) {
            return;
        }
        double mitteBreite = punkte.stream().mapToDouble(p -> p[0]).average().orElse(0);
        double stauchen = Math.cos(Math.toRadians(mitteBreite));
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double[] p : punkte) {
            double x = p[1] * stauchen;
            double y = -p[0];
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        double rand = 12;
        double massstab = Math.min((breite - 2 * rand) / Math.max(1e-9, maxX - minX), (hoehe - 2 * rand) / Math.max(1e-9, maxY - minY));
        double versatzX = (breite - (maxX - minX) * massstab) / 2;
        double versatzY = (hoehe - (maxY - minY) * massstab) / 2;
        Polyline linie = new Polyline();
        linie.getStyleClass().add("strecke-linie");
        for (double[] p : punkte) {
            linie.getPoints().addAll(versatzX + (p[1] * stauchen - minX) * massstab, versatzY + (-p[0] - minY) * massstab);
        }
        List<Double> xy = linie.getPoints();
        Circle start = new Circle(xy.get(0), xy.get(1), 5);
        start.getStyleClass().add("strecke-start");
        Circle ziel = new Circle(xy.get(xy.size() - 2), xy.get(xy.size() - 1), 5);
        ziel.getStyleClass().add("strecke-ziel");
        getChildren().addAll(linie, start, ziel);
    }
}
