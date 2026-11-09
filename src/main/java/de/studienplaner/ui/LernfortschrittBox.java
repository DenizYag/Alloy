package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import javafx.geometry.Insets;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Die Menü-Box "Lernfortschritt" unter der Box "Heute" in der rechten Spalte des Menüs: ein Satz zum aktiven Plan (Prozent, Stunden), die Lage von
 * heute und, wenn es welche gibt, die Zahl überfälliger Einheiten in Orange mit ⚠ (nie nur Farbe). Der Link geht in den Lern-Planer. Nur Anzeige. Die Höhe richtet sich nach dem Inhalt (höchstens etwa 160 px); die Box "Heute" darüber nimmt den Rest.
 */
final class LernfortschrittBox extends VBox {

    LernfortschrittBox(NachholenService service, Long profilId, Runnable lernplaner) {
        super(4);
        getStyleClass().add("lern-box");
        setPadding(new Insets(10, 14, 10, 14));
        setMinWidth(TagesBox.BREITE);
        setPrefWidth(TagesBox.BREITE);
        setMaxWidth(TagesBox.BREITE);
        Label titel = new Label(LernHeuteText.BOX_TITEL);
        titel.getStyleClass().add("ueberschrift");
        NachholenService.Fortschritt f = service.fortschritt(profilId);
        Label plan = new Label(f.text());
        plan.setWrapText(true);
        plan.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(titel, plan);
        if (f.aktiverPlan()) {
            getChildren().add(new Label(LernHeuteText.heuteZeile(f.heuteGeplant(), f.heuteErledigt())));
        }
        if (f.ueberfaellig() > 0) {
            Label ueberfaellig = new Label("⚠ " + LernHeuteText.ueberfaelligZeile(f.ueberfaellig()));
            ueberfaellig.getStyleClass().add("lern-ueberfaellig");
            getChildren().add(ueberfaellig);
        }
        Hyperlink link = HilfeLink.aktion(LernHeuteText.BOX_OEFFNEN, lernplaner);
        getChildren().add(link);
    }
}
