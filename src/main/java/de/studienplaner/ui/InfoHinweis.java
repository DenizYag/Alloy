package de.studienplaner.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Shear;
import javafx.stage.Popup;
import javafx.util.Duration;

/**
 * Das einheitliche Info-Symbol "ⓘ" der App (blauer Kreis mit weißem, schräg gestelltem "i") und die Hinweiszeile mit
 * diesem Symbol. Das ⓘ steht nur in der Tipp-Zeile unter einer Tabelle ({@link #tippZeile}) und beim Zitat des Tages.
 * <p>
 * Der Text erscheint nach 150 ms als Tooltip (30 s sichtbar, Umbruch bei etwa 320 px). Ein Klick zeigt ihn zusätzlich
 * in einem kleinen Fenster, das sich schließt, sobald die Maus es verlässt.
 */
final class InfoHinweis {

    static final String BLAU = "#1976D2";
    static final double GROESSE = 18;
    static final double TEXT_BREITE = 320;

    private InfoHinweis() {
    }

    /** Das Symbol (18 px) mit Tooltip und Klick-Fenster. */
    static Node symbol(String text) {
        return symbol(text, true);
    }

    /** In einer Hinweiszeile steht der Text schon daneben: dort ohne Tooltip und Klick-Fenster. */
    private static Node symbol(String text, boolean mitText) {
        Circle kreis = new Circle(GROESSE / 2, Color.web(BLAU));
        // Ein "i" als Form (Punkt und Strich), 18 x 18, leicht schräg.
        SVGPath i = new SVGPath();
        i.setContent("M9 3.6 a1.3 1.3 0 1 0 0.01 0z M7.4 7.2 h3 v6.4 h1.1 v1.3 h-4.6 v-1.3 h1.1 v-5.1 h-0.6 z");
        i.setFill(Color.WHITE);
        i.getTransforms().add(new Shear(-0.18, 0, 9, 9));
        StackPane feld = new StackPane(kreis, i);
        feld.setMinSize(GROESSE, GROESSE);
        feld.setPrefSize(GROESSE, GROESSE);
        feld.setMaxSize(GROESSE, GROESSE);
        if (!mitText) {
            return feld;
        }
        feld.setCursor(Cursor.HAND);

        Tooltip tipp = new Tooltip(text);
        tipp.setShowDelay(Duration.millis(150));
        tipp.setShowDuration(Duration.seconds(30));
        tipp.setHideDelay(Duration.ZERO);
        tipp.setWrapText(true);
        tipp.setMaxWidth(TEXT_BREITE);
        Tooltip.install(feld, tipp);

        Popup fenster = new Popup();
        fenster.setAutoHide(true);
        Label inhalt = new Label(text);
        inhalt.setWrapText(true);
        inhalt.setMaxWidth(TEXT_BREITE);
        inhalt.setPadding(new Insets(8, 10, 8, 10));
        inhalt.setStyle("-fx-background-color: white; -fx-border-color: " + BLAU + "; -fx-border-radius: 4;"
                + " -fx-background-radius: 4; -fx-text-fill: #212121; -fx-font-size: 12px;");
        fenster.getContent().add(inhalt);
        // Das Fenster schließt, wenn die Maus es verlässt.
        inhalt.setOnMouseExited(e -> fenster.hide());
        feld.setOnMouseClicked(e -> {
            if (fenster.isShowing()) {
                fenster.hide();
            } else if (feld.getScene() != null) {
                var rand = feld.localToScreen(0, GROESSE + 2);
                if (rand != null) {
                    tipp.hide();
                    fenster.show(feld, rand.getX(), rand.getY());
                }
            }
            e.consume();
        });
        return feld;
    }

    /** Hinweiszeile: Symbol links, Text (12 px, #616161) daneben, bricht um und füllt die Breite. */
    static HBox zeile(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 12px; -fx-text-fill: #616161;");
        label.setMaxWidth(Double.MAX_VALUE);
        label.setMinHeight(Region.USE_PREF_SIZE); // nie mit "…" abgeschnitten: die Höhe folgt dem umgebrochenen Text
        HBox.setHgrow(label, Priority.ALWAYS);
        HBox zeile = new HBox(8, symbol(text, false), label);
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.setMaxWidth(Double.MAX_VALUE);
        return zeile;
    }

    /** Die Tipp-Zeile unter einer Tabelle: umbrechender Text in fester Höhe für zwei Zeilen (verschiebt nichts). */
    static HBox tippZeile(String text) {
        HBox zeile = zeile(text);
        zeile.setMinHeight(HOEHE_TIPP);
        zeile.setPrefHeight(HOEHE_TIPP);
        zeile.setMaxHeight(HOEHE_TIPP);
        return zeile;
    }


    /** Tooltip der Hilfe-Zeilen: nach 200 ms, lange sichtbar, höchstens 380 px breit, bricht um. */
    private static Tooltip hilfeTooltip(String text) {
        Tooltip tipp = new Tooltip(text);
        tipp.setShowDelay(Duration.millis(200));
        tipp.setShowDuration(Duration.minutes(2));
        tipp.setHideDelay(Duration.ZERO);
        tipp.setWrapText(true);
        tipp.setMaxWidth(380);
        return tipp;
    }

    /** Hinweiszeile in einem Formular (Umbruch, Höhe nach Text) mit einem Tooltip auf der ganzen Zeile. */
    static HBox hilfeZeile(String text, String tooltip) {
        HBox zeile = zeile(text);
        Tooltip.install(zeile, hilfeTooltip(tooltip));
        return zeile;
    }

    /** Tipp-Zeile unter einer Tabelle (feste Höhe) mit einem Tooltip auf der ganzen Zeile. */
    static HBox tippZeile(String text, String tooltip) {
        HBox zeile = tippZeile(text);
        Tooltip.install(zeile, hilfeTooltip(tooltip));
        return zeile;
    }
    private static final double HOEHE_TIPP = 40;
}
