package de.studienplaner.ui;

import de.studienplaner.service.AufwandText;
import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import de.studienplaner.service.Aufwandsrechnung.Stufenzeile;
import de.studienplaner.service.Lernstufe;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Block "Aufwand" im Modul-Panel. Er beantwortet nur eine Frage: "Wie viele Stunden soll ich für dieses Modul einplanen?"
 * Abschnittskopf, eine graue Zeile, ein Raster mit Beschriftung links und Wert rechts (die drei Tempos, oder bei einem eigenen Wert
 * eine Zeile "Dein Wert") und direkt darunter der Link mit der Rechenerklärung. Es wird nichts gerechnet: Zahlen kommen aus
 * {@link de.studienplaner.service.Aufwandsrechnung}, Texte aus {@link AufwandText}; Optik in studienplaner.css (aufwand-*).
 */
final class AufwandBlock {

    private AufwandBlock() {
    }

    /** Die Knoten des Blocks (Abschnittskopf, graue Zeile, Raster, Link) für das Panel. */
    static List<Node> bauen(Aufwand a) {
        GridPane raster = new GridPane();
        raster.getStyleClass().add("aufwand-tabelle");
        ColumnConstraints name = new ColumnConstraints();
        name.setHgrow(Priority.ALWAYS);
        ColumnConstraints wert = new ColumnConstraints();
        wert.setHalignment(HPos.RIGHT);
        raster.getColumnConstraints().addAll(name, wert);

        int zeile = 0;
        if (a.eigenerLernaufwand() != null) {
            zeile(raster, zeile, AufwandText.EIGENER_WERT, AufwandText.TIPP_EIGENER_WERT, AufwandText.eigenerWert(a), false);
        } else {
            for (Stufenzeile s : a.stufen()) {
                zeile = zeile(raster, zeile, AufwandText.stufeName(s.stufe()), AufwandText.stufeTooltip(s.stufe()),
                        AufwandText.stunden(s.stunden()), s.stufe() == Lernstufe.STANDARD);
            }
        }

        List<Node> knoten = new ArrayList<>();
        knoten.add(Formularbausteine.abschnittskopf(AufwandText.BLOCK));
        knoten.add(TrackerRechts.hinweis(AufwandText.UNTERZEILE));
        knoten.add(raster);
        // Die Erklärung steht direkt an dem, was sie erklärt: der Link unter dem Raster.
        knoten.add(HilfeLink.erstellen(AufwandText.LINK_RECHNEN, 340, () -> {
            List<Node> saetze = new ArrayList<>();
            AufwandText.rechnenSaetze(a).forEach(satz -> saetze.add(HilfeLink.satz(satz, "rechnen-zeile")));
            return saetze;
        }));
        return knoten;
    }

    /** Eine Zeile: Beschriftung (mit Tooltip) links, der Wert rechtsbündig. */
    private static int zeile(GridPane raster, int zeile, String beschriftung, String tooltip, String wert, boolean fett) {
        Label nameText = new Label(beschriftung);
        nameText.getStyleClass().add("aufwand-stufe");
        javafx.scene.layout.HBox name = Formularbausteine.erklaert(nameText, tooltip);
        Label zahl = new Label(wert);
        zahl.getStyleClass().add("aufwand-wert");
        if (fett) {
            nameText.getStyleClass().add("aufwand-standard");
            name.getStyleClass().add("aufwand-standard");
            zahl.getStyleClass().add("aufwand-standard");
        }
        raster.add(name, 0, zeile);
        raster.add(zahl, 1, zeile);
        GridPane.setHalignment(zahl, HPos.RIGHT);
        return zeile + 1;
    }
}