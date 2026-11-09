package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;

/**
 * Die Seite Lern-Planer mit zwei Reitern: "Pläne" (die bisherige Seite, {@link LernplanAnsicht}) und "Heute" ({@link LernplanHeuteAnsicht}: Fortschritt,
 * Überfälliges, Nachholen). Der Reiter "Heute" lädt beim Öffnen neu. Die beiden Seiten bleiben unverändert; hier steht nur der Wechsel.
 */
final class LernplanSeite extends BorderPane {

    private final ReiterLeiste reiter;

    LernplanSeite(Node plaene, LernplanHeuteAnsicht heute) {
        reiter = new ReiterLeiste(index -> {
            if (index == 1) {
                heute.neuLaden();
            }
            setCenter(index == 0 ? plaene : heute);
        }, LernHeuteText.REITER_PLAENE, LernHeuteText.REITER_HEUTE);
        VBox kopf = new VBox(reiter);
        kopf.setPadding(new Insets(15, 15, 0, 15));
        setTop(kopf);
        setCenter(plaene);
    }

    ReiterLeiste reiterFuerTest() {
        return reiter;
    }
}
