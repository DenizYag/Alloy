package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.TableCell;

/** Welche Spalte steht unter dem Klick? Für das Vorwählen des Feldes im Formular nach einem Doppelklick auf eine Tabellenzeile. */
final class KlickSpalte {

    private KlickSpalte() {
    }

    /** Der Titel der Spalte der angeklickten Zelle ("Datum", "Uhrzeit", "Ort", ...); null, wenn das Ziel keine Zelle ist. */
    static String von(Object ziel) {
        for (Node knoten = ziel instanceof Node n ? n : null; knoten != null; knoten = knoten.getParent()) {
            if (knoten instanceof TableCell<?, ?> zelle && zelle.getTableColumn() != null) {
                return Formularbausteine.spaltenTitel(zelle.getTableColumn());
            }
        }
        return null;
    }
}
