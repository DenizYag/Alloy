package de.studienplaner.ui;

import de.studienplaner.service.WertungsHilfe;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/** Der Link "Welche Wertung gilt für meinen Studiengang? ›" mit seinem Popover (Text aus {@link WertungsHilfe}, Baustein HilfeLink). */
final class WertungsHilfeLink {

    private static final double BREITE = 380;

    private WertungsHilfeLink() {
    }

    static Hyperlink erstellen(boolean imModul) {
        return HilfeLink.erstellen(WertungsHilfe.LINK, BREITE, () -> {
            List<Node> zeilen = new ArrayList<>();
            zeilen.add(HilfeLink.satz(WertungsHilfe.TITEL, "popover-titel"));
            WertungsHilfe.zeilen(imModul).forEach(satz -> zeilen.add(HilfeLink.satz(satz, "rechnen-zeile")));
            return zeilen;
        });
    }

    /** Der Link ganz unten im Panel: ein Abstandshalter schiebt ihn nach unten, linksbündig, mit Abstand nach oben. */
    static void untenAnhaengen(VBox panel, boolean imModul) {
        Region abstand = new Region();
        VBox.setVgrow(abstand, Priority.ALWAYS);
        abstand.setMinHeight(8);
        panel.getChildren().addAll(abstand, erstellen(imModul));
    }
}
