package de.studienplaner.ui;

import de.studienplaner.service.BereichsFarbe;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

/**
 * Die Zeile "Farbe" im Bereichsformular: ein rundes Farbfeld je Palettenfarbe. Genau eines ist gewählt (Haken und
 * dicker Rand, nie nur Farbe); der Tooltip nennt den Namen der Farbe.
 */
final class BereichsFarbWahl extends FlowPane {

    private final ToggleGroup gruppe = new ToggleGroup();

    BereichsFarbWahl() {
        super(6, 6); // bricht bei schmalem Panel in eine zweite Reihe um
        for (BereichsFarbe farbe : BereichsFarbe.values()) {
            ToggleButton feld = new ToggleButton();
            feld.getStyleClass().addAll("farbfeld", farbe.cssKlasse());
            feld.setUserData(farbe.name());
            feld.setToggleGroup(gruppe);
            feld.setTooltip(TooltipFabrik.geteilt(farbe.getAnzeigename()));
            feld.setFocusTraversable(true);
            feld.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> feld.setText(jetzt ? Symbole.ERLEDIGT : ""));
            getChildren().add(feld);
        }
        // Ein erneuter Klick auf das gewählte Feld wählt es nicht ab: Es ist immer eine Farbe gewählt.
        gruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt == null && vorher != null) {
                gruppe.selectToggle(vorher);
            }
        });
    }

    /** Schlüssel der gewählten Farbe, null solange noch keine gesetzt wurde. */
    /** Meldet jede Wahl einer Farbe (Schlüssel); nicht beim Setzen im Aufbau, solange noch niemand zuhört. */
    void beiWahl(java.util.function.Consumer<String> zuhoerer) {
        gruppe.selectedToggleProperty().addListener((o, vorher, jetzt) -> {
            if (jetzt != null) {
                zuhoerer.accept((String) jetzt.getUserData());
            }
        });
    }

    String gewaehlt() {
        return gruppe.getSelectedToggle() == null ? null : (String) gruppe.getSelectedToggle().getUserData();
    }

    void setzen(String schluessel) {
        gruppe.getToggles().stream().filter(t -> t.getUserData().equals(schluessel)).findFirst()
                .ifPresent(gruppe::selectToggle);
    }
}
