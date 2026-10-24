package de.studienplaner.ui;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;

/**
 * Das kleine "?" neben einer Zeile (wiederverwendbar): eine dezente Kreisfläche in den Farben der Tokens; die einfache Erklärung
 * erscheint als Tooltip nach 0,5 s (vollständig, umbrechend). Das "?" ist von der Information ⓘ (Tipp-Zeile) getrennt.
 */
final class HilfeSymbol {

    /** So breit wird der Tooltip höchstens, bevor der Text umbricht. */
    private static final double MAX_BREITE = 320;

    private HilfeSymbol() {
    }

    static Label neu(String erklaerung) {
        Label symbol = new Label("?");
        symbol.getStyleClass().add("hilfe-symbol");
        symbol.setMinWidth(Label.USE_PREF_SIZE);
        Tooltip tipp = TooltipFabrik.neu(erklaerung);
        tipp.setWrapText(true);
        tipp.setMaxWidth(MAX_BREITE);
        symbol.setTooltip(tipp);
        return symbol;
    }
}
