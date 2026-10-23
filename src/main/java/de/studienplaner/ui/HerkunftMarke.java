package de.studienplaner.ui;

import de.studienplaner.model.Herkunft;
import de.studienplaner.service.ModulFeldText;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;

/**
 * Die kleine Marke hinter einem Wert, der nicht vom Nutzer stammt: "Vorschlag" (von der App oder einem Import vorgeschlagen)
 * oder "geschätzt" (von der Aufwandsrechnung geschätzt). Eine Komponente für beide Marken, auch für spätere Bausteine:
 * Text plus abgerundeter Rahmen (CSS-Klasse {@code herkunft-marke}), nie nur Farbe; der Tooltip nennt die Quelle.
 */
final class HerkunftMarke {

    private HerkunftMarke() {
    }

    /** Die Marke "Vorschlag" mit dem Tooltip "Quelle: …". */
    static Label vorschlag(Herkunft herkunft) {
        return marke(ModulFeldText.MARKE_VORSCHLAG, ModulFeldText.markeTooltip(herkunft));
    }

    /** Die Marke "geschätzt" mit einem Tooltip, der sagt, wie geschätzt wurde. */
    static Label geschaetzt(String tooltip) {
        return marke(ModulFeldText.MARKE_GESCHAETZT, tooltip);
    }

    private static Label marke(String text, String tooltip) {
        Label marke = new Label(text);
        marke.getStyleClass().add("herkunft-marke");
        Tooltip hinweis = new Tooltip(tooltip);
        hinweis.setShowDelay(Duration.millis(150));
        marke.setTooltip(hinweis);
        return marke;
    }
}
