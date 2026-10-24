package de.studienplaner.ui;

import de.studienplaner.model.Herkunft;
import de.studienplaner.service.ModulFeldText;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;

/**
 * Die kleine Marke hinter einem Wert, der nicht vom Nutzer stammt: "Vorschlag" (von der App oder einem Import vorgeschlagen).
 * Eine Komponente für solche Marken, auch für spätere Bausteine:
 * Text plus abgerundeter Rahmen (CSS-Klasse {@code herkunft-marke}), nie nur Farbe; der Tooltip nennt die Quelle.
 */
final class HerkunftMarke {

    private HerkunftMarke() {
    }

    /** Die Marke "Vorschlag" mit dem Tooltip "Quelle: …". */
    static Label vorschlag(Herkunft herkunft) {
        return marke(ModulFeldText.MARKE_VORSCHLAG, ModulFeldText.markeTooltip(herkunft));
    }

    /** Die Marke für die Quelle eines Imports: "aus Handbuch", "aus Stine" oder "Vorschlag". */
    static Label quelle(Herkunft herkunft) {
        String text = switch (herkunft) {
            case PDF -> de.studienplaner.service.ImportText.MARKE_HANDBUCH;
            case STINE -> de.studienplaner.service.ImportText.MARKE_STINE;
            default -> ModulFeldText.MARKE_VORSCHLAG;
        };
        return marke(text, ModulFeldText.markeTooltip(herkunft));
    }

    private static Label marke(String text, String tooltip) {
        Label marke = new Label(text);
        marke.getStyleClass().add("herkunft-marke");
        Tooltip hinweis = TooltipFabrik.neu(tooltip);
        marke.setTooltip(hinweis);
        return marke;
    }
}
