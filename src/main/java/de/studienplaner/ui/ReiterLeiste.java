package de.studienplaner.ui;

import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Eine Reiterleiste im App-Stil (Pillen wie die Schnellnavigation, CSS {@code reiter-knopf}, gewählter Reiter hellblau mit blauem Text).
 * Genau ein Reiter ist gewählt. Tastatur: Tab erreicht die Leiste, ← → wählen den Nachbarn (mit Umlauf).
 */
final class ReiterLeiste extends HBox {

    private final List<ToggleButton> knoepfe = new ArrayList<>();
    private final ToggleGroup gruppe = new ToggleGroup();

    /** @param gewaehlt läuft, wenn ein Reiter gewählt wird (Index); der erste Reiter ist am Anfang gewählt und löst es nicht aus */
    ReiterLeiste(IntConsumer gewaehlt, String... titel) {
        super(6);
        getStyleClass().add("reiter-leiste");
        for (int i = 0; i < titel.length; i++) {
            int index = i;
            ToggleButton knopf = new ToggleButton(titel[i]);
            knopf.getStyleClass().add("reiter-knopf");
            knopf.setToggleGroup(gruppe);
            knopf.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.RIGHT || e.getCode() == KeyCode.LEFT) {
                    int ziel = (index + (e.getCode() == KeyCode.RIGHT ? 1 : knoepfe.size() - 1)) % knoepfe.size();
                    waehlen(ziel);
                    knoepfe.get(ziel).requestFocus();
                    e.consume();
                }
            });
            knoepfe.add(knopf);
            getChildren().add(knopf);
        }
        knoepfe.get(0).setSelected(true);
        // Ein gewählter Reiter lässt sich nicht abwählen.
        gruppe.selectedToggleProperty().addListener((o, alt, neu) -> {
            if (neu == null && alt != null) {
                alt.setSelected(true);
            } else if (neu != null) {
                gewaehlt.accept(knoepfe.indexOf(neu));
            }
        });
    }

    void waehlen(int index) {
        knoepfe.get(index).setSelected(true);
    }

    int gewaehlt() {
        return knoepfe.indexOf((ToggleButton) gruppe.getSelectedToggle());
    }

    List<ToggleButton> knoepfeFuerTest() {
        return knoepfe;
    }
}
