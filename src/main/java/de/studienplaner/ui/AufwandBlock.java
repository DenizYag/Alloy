package de.studienplaner.ui;

import de.studienplaner.service.AufwandText;
import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import de.studienplaner.service.Aufwandsrechnung.Stufenzeile;
import de.studienplaner.service.Lernstufe;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Block "Aufwand" im Modul-Panel. Er beantwortet nur eine Frage: "Wie viele Stunden muss ich für dieses Modul allein lernen?"
 * Abschnittskopf, eine graue Zeile, ein Raster mit Beschriftung links und Wert rechts (die drei Tempos, oder bei einem eigenen Wert
 * eine Zeile "Dein Wert"), die Zeile "Dazu: Vorlesung und Übung" und direkt darunter der Link mit der Rechenerklärung. Es wird nichts
 * gerechnet: Zahlen kommen aus {@link de.studienplaner.service.Aufwandsrechnung}, Texte aus {@link AufwandText}; Optik in
 * studienplaner.css (aufwand-*).
 */
final class AufwandBlock {

    private AufwandBlock() {
    }

    /** Die Knoten des Blocks (Abschnittskopf, graue Zeile, Raster, Link) für das Panel. */
    static List<Node> bauen(Aufwand a) {
        boolean eigener = a.eigenerLernaufwand() != null;
        GridPane raster = new GridPane();
        raster.getStyleClass().add("aufwand-tabelle");
        ColumnConstraints name = new ColumnConstraints();
        name.setHgrow(Priority.ALWAYS);
        ColumnConstraints wert = new ColumnConstraints();
        wert.setHalignment(HPos.RIGHT);
        raster.getColumnConstraints().addAll(name, wert);

        int zeile = 0;
        if (eigener) {
            zeile = zeile(raster, zeile, AufwandText.EIGENER_WERT, AufwandText.TIPP_EIGENER_WERT, null,
                    AufwandText.eigenerWert(a), false);
        } else {
            for (Stufenzeile s : a.stufen()) {
                boolean standard = s.stufe() == Lernstufe.STANDARD;
                zeile = zeile(raster, zeile, AufwandText.stufeName(s.stufe()), AufwandText.stufeTooltip(s.stufe()), null,
                        AufwandText.stunden(s.lernaufwand()), standard);
            }
        }
        zeile(raster, zeile, AufwandText.PRAESENZ, null,
                a.praesenzGeschaetzt() ? HerkunftMarke.geschaetzt(AufwandText.tippGeschaetzt()) : null,
                AufwandText.stunden(a.praesenz()), false);

        List<Node> knoten = new ArrayList<>();
        knoten.add(Formularbausteine.abschnittskopf(AufwandText.BLOCK));
        knoten.add(TrackerRechts.hinweis(eigener ? AufwandText.UNTERZEILE_EIGENER : AufwandText.UNTERZEILE));
        knoten.add(raster);
        // Die Erklärung steht direkt an dem, was sie erklärt: der Link unter dem Raster.
        knoten.add(HilfeLink.erstellen(AufwandText.LINK_RECHNEN, 340, () -> {
            List<Node> saetze = new ArrayList<>();
            AufwandText.rechnenSaetze(a).forEach(satz -> saetze.add(HilfeLink.satz(satz, "rechnen-zeile")));
            return saetze;
        }));
        return knoten;
    }

    /** Eine Zeile: Beschriftung (mit Tooltip und optionaler Marke) links, der Wert rechtsbündig. */
    private static int zeile(GridPane raster, int zeile, String beschriftung, String tooltip, Node marke, String wert,
                             boolean fett) {
        Label name = new Label(beschriftung);
        name.setWrapText(true);
        name.getStyleClass().add("aufwand-stufe");
        if (tooltip != null) {
            name.setTooltip(new Tooltip(tooltip));
        }
        Label zahl = new Label(wert);
        zahl.getStyleClass().add("aufwand-wert");
        if (fett) {
            name.getStyleClass().add("aufwand-standard");
            zahl.getStyleClass().add("aufwand-standard");
        }
        Node links = name;
        if (marke != null) {
            HBox box = new HBox(6, name, marke);
            box.setAlignment(Pos.CENTER_LEFT);
            links = box;
        }
        raster.add(links, 0, zeile);
        raster.add(zahl, 1, zeile);
        GridPane.setHalignment(zahl, HPos.RIGHT);
        return zeile + 1;
    }
}
