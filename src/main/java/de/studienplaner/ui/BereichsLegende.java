package de.studienplaner.ui;

import de.studienplaner.service.BereichStatistik;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.List;

/**
 * Kleine Legende der Bereichsfarben (Farbe und voller Bereichsname) unter den Tabellen des Planers: ein Chip je Bereich des
 * Profils, dieselben Chips wie in den Tabellen. Ohne Bereiche gibt es keine Legende.
 */
final class BereichsLegende extends FlowPane {

    /** Beschriftung vor den Chips. */
    static final String TITEL = "Bereiche:";

    private BereichsLegende(List<BereichStatistik> bereiche) {
        super(6, 4);
        getStyleClass().add("bereichs-legende");
        Label titel = new Label(TITEL);
        titel.getStyleClass().add("legende-titel");
        getChildren().add(titel);
        for (BereichStatistik bereich : bereiche) {
            getChildren().add(BereichsChip.neu(bereich.name(), bereich.farbe()));
        }
    }

    /** Die Legende, oder null, wenn das Profil keinen Bereich hat. */
    static BereichsLegende neu(List<BereichStatistik> bereiche) {
        return bereiche == null || bereiche.isEmpty() ? null : new BereichsLegende(bereiche);
    }
}
