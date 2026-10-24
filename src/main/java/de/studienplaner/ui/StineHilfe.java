package de.studienplaner.ui;

import de.studienplaner.service.ImportText;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Die Hilfe im Import: ein kleiner Link "Wie geht das? ›" mit Info-Symbol. Das Popover zeigt die Schritte in Worten und DARÜBER eine
 * Animation (animiertes GIF), falls die Ressource vorhanden ist. Fehlt die Datei, zeigt es nur den Text (kein Platzhalterbild, kein
 * Fehler). Das Bild wird erst beim Öffnen geladen. Die GIFs liegen unter {@code /de/studienplaner/hilfe/} und werden vom Nutzer angelegt.
 */
final class StineHilfe {

    static final String KONTO_GIF = "/de/studienplaner/hilfe/stine-leistungskonto.gif";
    static final String HANDBUCH_GIF = "/de/studienplaner/hilfe/stine-modulhandbuch.gif";
    static final double BREITE = 380;
    private static final double BILD_BREITE = BREITE - 28;
    private static final double BILD_HOEHE = 240;

    private StineHilfe() {
    }

    /** Symbol und Link; das Bild wird beim Öffnen aus der Ressource geladen. */
    static HBox link(String ressource, List<String> schritte) {
        HBox zeile = new HBox(6, InfoHinweis.symbol(ImportText.HILFE_TIPP), HilfeLink.erstellen(ImportText.HILFE_LINK, BREITE,
                () -> inhalt(schritte, () -> StineHilfe.class.getResourceAsStream(ressource))));
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    /** Die Zeilen des Popovers: das Bild (falls vorhanden) und darunter die nummerierten Schritte. */
    static List<Node> inhalt(List<String> schritte, Supplier<InputStream> bildQuelle) {
        List<Node> zeilen = new ArrayList<>();
        Node bild = bild(bildQuelle.get());
        if (bild != null) {
            zeilen.add(bild);
        }
        for (int i = 0; i < schritte.size(); i++) {
            zeilen.add(HilfeLink.satz((i + 1) + ". " + schritte.get(i), "import-hinweis"));
        }
        return zeilen;
    }

    /** Das Bild aus dem Datenstrom; ohne Datenstrom oder bei einer kaputten Datei null (dann bleibt nur der Text). */
    static ImageView bild(InputStream strom) {
        if (strom == null) {
            return null;
        }
        try (strom) {
            Image bild = new Image(strom);
            if (bild.isError() || bild.getWidth() <= 0) {
                return null;
            }
            ImageView ansicht = new ImageView(bild);
            ansicht.setPreserveRatio(true);
            ansicht.setFitWidth(BILD_BREITE);
            ansicht.setFitHeight(BILD_HOEHE);
            return ansicht;
        } catch (java.io.IOException | RuntimeException kaputt) {
            return null;
        }
    }

    /** Für Tests: ein Label mit dem Text eines Schritts. */
    static boolean istSchritt(Node knoten) {
        return knoten instanceof Label l && l.getStyleClass().contains("import-hinweis");
    }
}
