package de.studienplaner.ui;

import de.studienplaner.service.AufwandText;
import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import de.studienplaner.service.Aufwandsrechnung.Stufenzeile;
import de.studienplaner.service.Lernstufe;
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
 * Der Block "Aufwand" im Modul-Panel: eine kleine Tabelle mit den drei Stufen (Gesamt und Lernaufwand, die Standard-Stufe hervorgehoben) und
 * darunter Präsenz, Übungen, Handbuch bzw. der Eigene Wert. Es wird nichts gerechnet: Zahlen kommen aus
 * {@link de.studienplaner.service.Aufwandsrechnung}, Texte aus {@link AufwandText}; Optik in studienplaner.css (aufwand-*).
 */
final class AufwandBlock {

    private AufwandBlock() {
    }

    /** Die Knoten des Blocks (Abschnittskopf, Tabelle, Zeilen) für das Panel. */
    static List<Node> bauen(Aufwand a) {
        List<Node> knoten = new ArrayList<>();
        knoten.add(Formularbausteine.abschnittskopf(AufwandText.BLOCK));
        GridPane tabelle = new GridPane();
        tabelle.getStyleClass().add("aufwand-tabelle");
        ColumnConstraints name = new ColumnConstraints();
        name.setHgrow(Priority.ALWAYS);
        ColumnConstraints zahl = new ColumnConstraints();
        zahl.setMinWidth(70);
        tabelle.getColumnConstraints().addAll(name, zahl, zahl);
        boolean eigener = a.eigenerLernaufwand() != null;
        kopf(tabelle, 1, AufwandText.SPALTE_GESAMT, AufwandText.TIPP_GESAMT);
        if (!eigener) {
            kopf(tabelle, 2, AufwandText.SPALTE_LERNAUFWAND, AufwandText.TIPP_LERNAUFWAND);
        }
        int zeile = 1;
        for (Stufenzeile s : a.stufen()) {
            Label stufe = new Label(AufwandText.stufeName(s.stufe()));
            stufe.setTooltip(new Tooltip(AufwandText.stufeTooltip(s.stufe())));
            stufe.getStyleClass().add("aufwand-stufe");
            if (s.stufe() == Lernstufe.STANDARD) {
                stufe.getStyleClass().add("aufwand-standard");
            }
            tabelle.add(stufe, 0, zeile);
            tabelle.add(wert(AufwandText.stunden(s.gesamt())), 1, zeile);
            if (!eigener) {
                tabelle.add(wert(AufwandText.stunden(s.lernaufwand())), 2, zeile);
            }
            zeile++;
        }
        knoten.add(tabelle);
        knoten.add(zeile(AufwandText.PRAESENZ, AufwandText.stunden(a.praesenz()), AufwandText.TIPP_PRAESENZ,
                a.praesenzGeschaetzt() ? HerkunftMarke.geschaetzt(AufwandText.TIPP_GESCHAETZT) : null));
        if (eigener) {
            knoten.add(zeile(AufwandText.EIGENER_WERT, AufwandText.eigenerWert(a), AufwandText.TIPP_EIGENER_WERT, null));
        }
        if (a.uebungsCp() != null) {
            knoten.add(zeile(AufwandText.UEBUNGEN, AufwandText.uebungenWert(a), AufwandText.TIPP_UEBUNGEN, null));
        }
        if (a.handbuchStunden() != null) {
            knoten.add(zeile(AufwandText.HANDBUCH, AufwandText.handbuchWert(a), AufwandText.TIPP_HANDBUCH, null));
        }
        return knoten;
    }

    private static void kopf(GridPane tabelle, int spalte, String text, String tooltip) {
        Label kopf = new Label(text);
        kopf.getStyleClass().add("aufwand-kopf");
        kopf.setTooltip(new Tooltip(tooltip));
        tabelle.add(kopf, spalte, 0);
        GridPane.setHalignment(kopf, javafx.geometry.HPos.RIGHT);
    }

    private static Label wert(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("aufwand-wert");
        GridPane.setHalignment(label, javafx.geometry.HPos.RIGHT);
        return label;
    }

    private static HBox zeile(String name, String wert, String nameTooltip, Node marke) {
        HBox zeile = TrackerRechts.zeile(name, wert, null, null, false, nameTooltip);
        if (marke != null) {
            zeile.getChildren().add(marke);
        }
        return zeile;
    }
}
