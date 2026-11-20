package de.studienplaner.ui;

import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

/**
 * Die Anzeige des Lern-Timers als Stoppuhr: Zifferblatt mit zwölf Strichen, ein Ring, der in jeder Minute einmal umläuft, und die Zeit groß in
 * der Mitte; oben die Krone wie bei einer echten Stoppuhr. Läuft der Timer nicht, ist der Ring gedämpft. Farben nur in der CSS (stoppuhr-*).
 */
final class Stoppuhr extends StackPane {

    private final Arc bogen;
    private final Label zeit = new Label();

    /** @param durchmesser Größe des Zifferblatts in Pixeln */
    Stoppuhr(double durchmesser) {
        getStyleClass().add("stoppuhr");
        double r = durchmesser / 2;
        double ring = Math.max(4, durchmesser * 0.05);
        Group zeichnung = new Group();
        Rectangle krone = new Rectangle(r - durchmesser * 0.07, -durchmesser * 0.09, durchmesser * 0.14, durchmesser * 0.07);
        krone.setArcWidth(4);
        krone.setArcHeight(4);
        krone.getStyleClass().add("stoppuhr-krone");
        Circle blatt = new Circle(r, r, r);
        blatt.getStyleClass().add("stoppuhr-blatt");
        Circle spur = new Circle(r, r, r - ring);
        spur.getStyleClass().add("stoppuhr-spur");
        spur.setStrokeWidth(ring);
        bogen = new Arc(r, r, r - ring, r - ring, 90, 0);
        bogen.setType(ArcType.OPEN);
        bogen.getStyleClass().add("stoppuhr-bogen");
        bogen.setStrokeWidth(ring);
        zeichnung.getChildren().addAll(krone, blatt, spur, bogen);
        for (int i = 0; i < 12; i++) {
            double w = Math.toRadians(i * 30);
            double aussen = r - ring * 2.4;
            double innen = aussen - (i % 3 == 0 ? durchmesser * 0.07 : durchmesser * 0.035);
            Line strich = new Line(r + Math.sin(w) * innen, r - Math.cos(w) * innen, r + Math.sin(w) * aussen, r - Math.cos(w) * aussen);
            strich.getStyleClass().add(i % 3 == 0 ? "stoppuhr-strich-gross" : "stoppuhr-strich");
            zeichnung.getChildren().add(strich);
        }
        zeit.getStyleClass().add(durchmesser >= 160 ? "stoppuhr-zeit" : "stoppuhr-zeit-klein");
        getChildren().addAll(zeichnung, zeit);
        setMinSize(durchmesser, durchmesser + durchmesser * 0.09);
        setPrefSize(durchmesser, durchmesser + durchmesser * 0.09);
        setMaxSize(durchmesser, durchmesser + durchmesser * 0.09);
        setzen(0, false);
    }

    /** Zeigt die Zeit; der Ring zeigt die Sekunden der laufenden Minute. */
    void setzen(long millis, boolean laeuft) {
        zeit.setText(de.studienplaner.service.LernTimer.anzeige(millis));
        long sekunden = (millis / 1000) % 60;
        bogen.setLength(-(sekunden == 0 && millis >= 1000 ? 360 : sekunden * 6.0)); // im Uhrzeigersinn ab 12 Uhr
        bogen.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("laeuft"), laeuft);
    }

    Label zeitLabel() {
        return zeit;
    }
}
