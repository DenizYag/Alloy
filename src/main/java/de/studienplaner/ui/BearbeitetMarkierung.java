package de.studienplaner.ui;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.ColorInput;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.paint.Color;

/**
 * Die Kennzeichnung des bearbeiteten Eintrags im Kalender, mit allen Farben und Breiten an EINER Stelle:
 * innen eine helle Füllung (#FFE082, etwa 45 % Deckkraft, die Eintragsfarbe und die Schrift bleiben erkennbar), darum ein
 * 3 px breiter Rand in #EF6C00. Ist der Eintrag zugleich ausgewählt, kommen außen 2 px Weiß und 2 px Blau (#1976D2) dazu.
 * Alles ist ein Effekt am Knoten (kein Border, kein Padding), nichts verschiebt sich.
 */
final class BearbeitetMarkierung {

    static final String RAND_FARBE = "#EF6C00";
    static final int RAND_BREITE = 3;
    static final String FUELLUNG_FARBE = "#FFE082";
    static final double FUELLUNG_DECKKRAFT = 0.45;
    static final int AUSWAHL_ABSTAND = 2;
    static final int AUSWAHL_BREITE = 2;
    static final String AUSWAHL_FARBE = "#1976D2";

    private static final String EIGENSCHAFT = "bearbeitetMarkierung";

    private BearbeitetMarkierung() {
    }

    /** Stil für Listenzellen (Tagesliste, Anstehend): 3 px Rand, darüber die helle Füllung, Hintergrundebenen. */
    static String listenStil(String grundFarbe) {
        return "-fx-background-color: " + RAND_FARBE + ", " + grundFarbe + ", " + fuellungCss() + ";"
                + " -fx-background-insets: 0, " + RAND_BREITE + ", " + RAND_BREITE + ";";
    }

    static String fuellungCss() {
        Color c = Color.web(FUELLUNG_FARBE);
        return "rgba(" + (int) Math.round(c.getRed() * 255) + "," + (int) Math.round(c.getGreen() * 255) + ","
                + (int) Math.round(c.getBlue() * 255) + "," + FUELLUNG_DECKKRAFT + ")";
    }

    /**
     * Setzt oder entfernt die Kennzeichnung an einem Knoten.
     *
     * @param bearbeitet der Knoten gehört zum bearbeiteten Eintrag
     * @param gewaehlt   das Vorkommen ist zugleich ausgewählt (dann liegt der blaue Rand außen)
     */
    static void anwenden(Node knoten, boolean bearbeitet, boolean gewaehlt) {
        Object alt = knoten.getProperties().remove(EIGENSCHAFT);
        if (alt instanceof javafx.beans.value.ChangeListener<?> hoerer) {
            @SuppressWarnings("unchecked")
            javafx.beans.value.ChangeListener<Bounds> typisiert = (javafx.beans.value.ChangeListener<Bounds>) hoerer;
            knoten.layoutBoundsProperty().removeListener(typisiert);
        }
        if (!bearbeitet) {
            knoten.setEffect(null);
            return;
        }
        // Die Füllung deckt die Fläche des Knotens; sie folgt seiner Größe.
        javafx.beans.value.ChangeListener<Bounds> folgen = (o, a, b) -> knoten.setEffect(effekt(b, gewaehlt));
        knoten.layoutBoundsProperty().addListener(folgen);
        knoten.getProperties().put(EIGENSCHAFT, folgen);
        knoten.setEffect(effekt(knoten.getLayoutBounds(), gewaehlt));
    }

    private static Effect effekt(Bounds b, boolean gewaehlt) {
        Color fuellung = Color.web(FUELLUNG_FARBE, FUELLUNG_DECKKRAFT);
        Blend mitFuellung = new Blend(BlendMode.SRC_ATOP);
        mitFuellung.setTopInput(new ColorInput(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight(), fuellung));
        DropShadow rand = schatten(Color.web(RAND_FARBE), RAND_BREITE, mitFuellung);
        if (!gewaehlt) {
            return rand;
        }
        DropShadow weiss = schatten(Color.WHITE, AUSWAHL_ABSTAND, rand);
        return schatten(Color.web(AUSWAHL_FARBE), AUSWAHL_BREITE, weiss);
    }

    private static DropShadow schatten(Color farbe, int breite, Effect eingang) {
        DropShadow s = new DropShadow(BlurType.ONE_PASS_BOX, farbe, breite, 1.0, 0, 0);
        s.setInput(eingang);
        return s;
    }
}
