package de.studienplaner.ui;

import de.studienplaner.service.ProfilAvatar;
import de.studienplaner.service.ProfilText;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Die Farbpunkte unter oder neben dem Kreis: Standardgrau und sechs Töne. Genau einer ist gewählt (Haken und Rand, nie nur Farbe);
 * der Tooltip nennt den Namen. Gewählt wird die Nummer 0 bis 5, Standardgrau ist null.
 */
final class AvatarFarbWahl extends FlowPane {

    private final ToggleGroup gruppe = new ToggleGroup();
    private final List<ToggleButton> punkte = new ArrayList<>(); // Index 0 = Standardgrau, danach die Farben 0 bis 5
    private Consumer<Integer> zuhoerer = farbe -> { };
    // true, solange setzen() die Wahl von außen einstellt (kein Rückruf).
    private boolean setzt;

    AvatarFarbWahl() {
        super(6, 6);
        // Alle sieben Punkte in einer Reihe (7 x 24 + 6 x 6 px); im schmalen Feld bricht die Reihe bei Bedarf um.
        setPrefWrapLength(7 * 24 + 6 * 6);
        punkt(null);
        for (int farbe = 0; farbe < ProfilAvatar.anzahlFarben(); farbe++) {
            punkt(farbe);
        }
        // Ein erneuter Klick auf den gewählten Punkt wählt ihn nicht ab: Es ist immer eine Farbe gewählt.
        gruppe.selectedToggleProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (jetzt == null && vorher != null) {
                gruppe.selectToggle(vorher);
            } else if (jetzt != null && !setzt) {
                zuhoerer.accept(farbeVon(jetzt));
            }
        });
        punkte.get(0).setSelected(true);
    }

    private void punkt(Integer farbe) {
        ToggleButton knopf = new ToggleButton();
        knopf.getStyleClass().addAll("avatar-punkt", ProfilAvatar.farbKlasse(farbe));
        knopf.setUserData(farbe);
        knopf.setToggleGroup(gruppe);
        knopf.setTooltip(TooltipFabrik.geteilt(ProfilText.avatarFarbName(farbe)));
        knopf.setFocusTraversable(true);
        knopf.selectedProperty().addListener((eigenschaft, vorher, jetzt) -> knopf.setText(jetzt ? Symbole.ERLEDIGT : ""));
        punkte.add(knopf);
        getChildren().add(knopf);
    }

    private static Integer farbeVon(javafx.scene.control.Toggle knopf) {
        return (Integer) knopf.getUserData();
    }

    /** Meldet jede Wahl des Nutzers (nicht das Setzen von außen). */
    void beiWahl(Consumer<Integer> zuhoerer) {
        this.zuhoerer = zuhoerer;
    }

    /** Die gewählte Farbe (0 bis 5); null = Standardgrau. */
    Integer gewaehlt() {
        return farbeVon(gruppe.getSelectedToggle());
    }

    /** Stellt die Wahl ein (null oder unbekannt = Standardgrau), ohne den Zuhörer zu rufen. */
    void setzen(Integer farbe) {
        setzt = true;
        try {
            int index = farbe == null || farbe < 0 || farbe >= ProfilAvatar.anzahlFarben() ? 0 : farbe + 1;
            punkte.get(index).setSelected(true);
        } finally {
            setzt = false;
        }
    }

    /** Für Tests: der Punkt der Farbe (null = Standardgrau). */
    ToggleButton punktVon(Integer farbe) {
        return punkte.get(farbe == null ? 0 : farbe + 1);
    }
}
