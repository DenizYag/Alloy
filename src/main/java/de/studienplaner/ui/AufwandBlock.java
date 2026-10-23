package de.studienplaner.ui;

import de.studienplaner.service.AufwandText;
import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import de.studienplaner.service.Aufwandsrechnung.Stufenzeile;
import de.studienplaner.service.Lernstufe;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Block "Aufwand" im Modul-Panel in einfacher Sprache: ein Satz, EIN Raster mit drei Spalten (Lerntempo, Gesamt, Davon allein
 * lernen) und darunter Zeit vor Ort, Modulhandbuch, Übungen und der eigene Wert in derselben Wertespalte (rechtsbündig).
 * Es wird nichts gerechnet: Zahlen kommen aus {@link de.studienplaner.service.Aufwandsrechnung}, Texte aus {@link AufwandText};
 * Optik in studienplaner.css (aufwand-*).
 */
final class AufwandBlock {

    private AufwandBlock() {
    }

    /** Die Knoten des Blocks (Abschnittskopf, Satz, ggf. Hinweis auf den eigenen Wert, Raster). */
    static List<Node> bauen(Aufwand a) {
        boolean eigener = a.eigenerLernaufwand() != null;
        GridPane raster = new GridPane();
        raster.getStyleClass().add("aufwand-tabelle");
        ColumnConstraints name = new ColumnConstraints();
        name.setHgrow(Priority.ALWAYS);
        ColumnConstraints gesamt = new ColumnConstraints();
        gesamt.setHalignment(HPos.RIGHT);
        ColumnConstraints allein = new ColumnConstraints();
        allein.setHalignment(HPos.RIGHT);
        raster.getColumnConstraints().addAll(name, gesamt, allein);

        int zeile = 0;
        kopf(raster, 0, zeile, AufwandText.SPALTE_TEMPO, null);
        kopf(raster, 1, zeile, AufwandText.SPALTE_GESAMT, AufwandText.TIPP_GESAMT);
        kopf(raster, 2, zeile, AufwandText.SPALTE_ALLEIN, AufwandText.TIPP_ALLEIN);
        zeile++;
        for (Stufenzeile s : a.stufen()) {
            boolean standard = s.stufe() == Lernstufe.STANDARD;
            raster.add(text(AufwandText.stufeName(s.stufe()), "aufwand-stufe", standard, null), 0, zeile);
            raster.add(wert(AufwandText.stunden(s.gesamt()), standard), 1, zeile);
            raster.add(wert(eigener ? AufwandText.KEIN_WERT : AufwandText.stunden(s.lernaufwand()), standard), 2, zeile);
            zeile++;
        }
        // Die übrigen Zeilen: Beschriftung links, der Wert rechts in derselben Spalte wie die Zahlen darüber.
        zeile = zusatz(raster, zeile, text(AufwandText.PRAESENZ, "aufwand-stufe", false, AufwandText.TIPP_PRAESENZ),
                a.praesenzGeschaetzt() ? HerkunftMarke.geschaetzt(AufwandText.TIPP_GESCHAETZT) : null,
                AufwandText.stunden(a.praesenz()));
        if (a.handbuchStunden() != null) {
            zeile = zusatz(raster, zeile, text(AufwandText.handbuchName(a), "aufwand-stufe", false, AufwandText.TIPP_HANDBUCH),
                    null, AufwandText.handbuchWert(a));
        }
        if (a.uebungsCp() != null) {
            zeile = zusatz(raster, zeile, text(AufwandText.UEBUNGEN, "aufwand-stufe", false, AufwandText.TIPP_UEBUNGEN),
                    null, AufwandText.uebungenWert(a));
        }
        if (eigener) {
            zusatz(raster, zeile, text(AufwandText.EIGENER_WERT, "aufwand-stufe", false, AufwandText.TIPP_EIGENER_WERT),
                    null, AufwandText.eigenerWert(a));
        }

        List<Node> knoten = new ArrayList<>();
        knoten.add(Formularbausteine.abschnittskopf(AufwandText.BLOCK));
        knoten.add(TrackerRechts.hinweis(AufwandText.EINLEITUNG));
        if (eigener) {
            knoten.add(TrackerRechts.hinweis(AufwandText.EIGENER_ERSETZT));
        }
        knoten.add(raster);
        return knoten;
    }

    /** Der Link am Ende des Panels: öffnet das Popover mit der Rechnung in drei kurzen Sätzen. */
    static Hyperlink rechnenLink() {
        return HilfeLink.erstellen(AufwandText.LINK_RECHNEN, 340, () -> {
            List<Node> zeilen = new ArrayList<>();
            AufwandText.RECHNEN_ZEILEN.forEach(satz -> zeilen.add(HilfeLink.satz(satz, "rechnen-zeile")));
            return zeilen;
        });
    }

    private static void kopf(GridPane raster, int spalte, int zeile, String text, String tooltip) {
        Label kopf = new Label(text);
        kopf.getStyleClass().add("aufwand-kopf");
        if (tooltip != null) {
            kopf.setTooltip(new Tooltip(tooltip));
        }
        raster.add(kopf, spalte, zeile);
        GridPane.setHalignment(kopf, spalte == 0 ? HPos.LEFT : HPos.RIGHT);
    }

    private static Label text(String text, String klasse, boolean fett, String tooltip) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add(klasse);
        if (fett) {
            label.getStyleClass().add("aufwand-standard");
        }
        if (tooltip != null) {
            label.setTooltip(new Tooltip(tooltip));
        }
        return label;
    }

    private static Label wert(String text, boolean fett) {
        Label label = new Label(text);
        label.getStyleClass().add("aufwand-wert");
        if (fett) {
            label.getStyleClass().add("aufwand-standard");
        }
        GridPane.setHalignment(label, HPos.RIGHT);
        return label;
    }

    /** Eine Zeile unter den Stufen: Beschriftung (mit Marke) links, der Wert über die Zahlenspalten rechtsbündig. */
    private static int zusatz(GridPane raster, int zeile, Label beschriftung, Node marke, String wert) {
        Node links = beschriftung;
        if (marke != null) {
            HBox box = new HBox(6, beschriftung, marke);
            box.setAlignment(Pos.CENTER_LEFT);
            links = box;
        }
        raster.add(links, 0, zeile);
        Label zahl = wert(wert, false);
        raster.add(zahl, 1, zeile, 2, 1);
        return zeile + 1;
    }
}
