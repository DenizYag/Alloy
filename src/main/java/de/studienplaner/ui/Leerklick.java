package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TreeTableRow;
import javafx.scene.control.TreeTableView;
import javafx.scene.control.TreeView;
import javafx.scene.control.skin.TableColumnHeader;
import javafx.scene.input.MouseEvent;
import javafx.scene.Parent;

import java.util.ArrayList;
import java.util.List;

/**
 * Die EINE Leerklick-Lösung für die ganze App: Ein Mausklick auf eine leere Fläche der Seite hebt die Auswahl aller
 * Tabellen und Baumtabellen der Seite auf.
 * <p>
 * Nur BEDIENBARE Knoten und Inhaltsfelder zählen als "nicht leer": Knöpfe (ButtonBase: Button, CheckBox, RadioButton,
 * ToggleButton, MenuButton, Hyperlink), Auswahllisten (ComboBox, DatePicker), Eingabefelder, Spinner, Slider,
 * Bildlaufleisten, Tabellen, Baumtabellen, Listen, Bäume und Knoten mit der CSS-Klasse "inhaltsfeld". Label, ScrollPane,
 * SplitPane, TitledPane, Region und Pane zählen NICHT: Ein Klick darauf ist eine leere Fläche. Eine Tabelle ist nur
 * dann bedienbar, wenn man eine gefüllte Zeile oder den Spaltenkopf trifft; leere Tabellenzeilen sind leere Fläche.
 * <p>
 * Die Entscheidung steht als reine Funktion über eine Typangabe in {@link #leer(List)}; {@link #art(Node)} ordnet
 * einem Knoten seine Art zu. Der Filter hängt an der Szene (MOUSE_PRESSED, läuft also vor den Controls) und bleibt
 * über alle Seitenwechsel aktiv. Ein Klick, dessen Ziel kein Knoten ist (die Szene selbst), zählt als leere Fläche.
 * Der Semesterbaum im Planer (Eigenschaft "keinLeerklick") bleibt unberührt, weil seine Auswahl die Seite steuert.
 */
final class Leerklick {

    static final String INHALTSFELD = "inhaltsfeld";
    static final String KEIN_LEERKLICK = "keinLeerklick";
    /** Eigenschaft einer Tabelle: ein Runnable, das bei jedem Leerklick läuft (auch wenn nichts gewählt war). */
    static final String AKTION = "leerklickAktion";
    /** CSS-Klasse des Kalenderbereichs (Raster, Köpfe, Listen): zählt wie ein Inhaltsfeld. */
    static final String KALENDERBEREICH = "kalenderbereich";

    /** Was ein Knoten in der Kette vom Klickziel nach oben ist (für die Entscheidung). */
    enum Art {
        /** Alles andere: Label, ScrollPane, Pane, Region, ... zählt als leere Fläche. */
        SONSTIGES,
        /** Knopf, Auswahlliste, Eingabefeld, Spinner, Slider, Bildlaufleiste, Spaltenkopf, Liste, Baum. */
        BEDIENBAR,
        /** Knoten mit der CSS-Klasse inhaltsfeld. */
        INHALTSFELD,
        /** Gefüllte Zeile einer Tabelle oder Baumtabelle. */
        ZEILE_GEFUELLT,
        /** Leere Zeile einer Tabelle (die Fläche unter den Daten). */
        ZEILE_LEER
    }

    private Leerklick() {
    }

    static void installieren(Scene szene) {
        szene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            // Zuerst: Ein offener Zell-Editor endet bei jedem Klick außerhalb von ihm, auch ins Leere (kein Fokuswechsel).
            ZellBearbeitung.klick(event.getTarget());
            if (event.getTarget() instanceof Node ziel && !leer(kette(ziel))) {
                return;
            }
            auswahlAufheben(szene.getRoot());
        });
    }

    /**
     * Reine Entscheidung: Ist der Klick auf eine leere Fläche? Die Kette läuft vom angeklickten Knoten nach oben.
     * Die erste Zeile entscheidet bei Tabellen (gefüllt = bedienbar, leer = leere Fläche); sonst ist es keine leere
     * Fläche, sobald irgendein Knoten der Kette bedienbar oder ein Inhaltsfeld ist.
     */
    static boolean leer(List<Art> kette) {
        for (Art art : kette) {
            switch (art) {
                case ZEILE_GEFUELLT, BEDIENBAR, INHALTSFELD -> {
                    return false;
                }
                case ZEILE_LEER -> {
                    return true;
                }
                default -> { }
            }
        }
        return true;
    }

    private static List<Art> kette(Node ziel) {
        List<Art> arten = new ArrayList<>();
        for (Node knoten = ziel; knoten != null; knoten = knoten.getParent()) {
            arten.add(art(knoten));
        }
        return arten;
    }

    /** Ordnet einem Knoten seine Art zu. */
    static Art art(Node knoten) {
        if (knoten instanceof TableRow<?> zeile) {
            return zeile.isEmpty() ? Art.ZEILE_LEER : Art.ZEILE_GEFUELLT;
        }
        if (knoten instanceof TreeTableRow<?> zeile) {
            return zeile.isEmpty() ? Art.ZEILE_LEER : Art.ZEILE_GEFUELLT;
        }
        if (knoten.getStyleClass().contains(INHALTSFELD) || knoten.getStyleClass().contains(KALENDERBEREICH)) {
            return Art.INHALTSFELD;
        }
        if (knoten instanceof ButtonBase || knoten instanceof ComboBoxBase || knoten instanceof TextInputControl
                || knoten instanceof Spinner || knoten instanceof Slider || knoten instanceof ScrollBar
                || knoten instanceof TableColumnHeader || knoten instanceof ListView || knoten instanceof TreeView
                || knoten instanceof TableView || knoten instanceof TreeTableView) {
            // Tabellen und Baumtabellen selbst sind nur bedienbar, wenn keine Zeile davor kam (Kopf, Rand, Platzhalter).
            return Art.BEDIENBAR;
        }
        return Art.SONSTIGES;
    }

    /** Hebt die Auswahl aller sichtbaren Tabellen und Baumtabellen unterhalb der Wurzel auf. */
    private static void auswahlAufheben(Parent wurzel) {
        for (Node knoten : alleKnoten(wurzel)) {
            if (!(knoten instanceof TableView) && knoten.isVisible()
                    && knoten.getProperties().get(AKTION) instanceof Runnable aktion) {
                aktion.run(); // z. B. der Kalender: ein Klick ins Leere beendet den Bearbeiten-Modus
            }
            if (knoten instanceof TableView<?> tabelle && tabelle.isVisible()) {
                tabelle.getSelectionModel().clearSelection();
                if (tabelle.getProperties().get(AKTION) instanceof Runnable aktion) {
                    aktion.run();
                }
            } else if (knoten instanceof TreeTableView<?> baum && baum.isVisible()
                    && !Boolean.TRUE.equals(baum.getProperties().get(KEIN_LEERKLICK))) {
                baum.getSelectionModel().clearSelection();
            }
        }
    }

    /** Alle Knoten unterhalb der Wurzel (auch die in Containern und in den Skins der Controls). */
    private static List<Node> alleKnoten(Parent wurzel) {
        List<Node> liste = new ArrayList<>();
        List<Node> offen = new ArrayList<>();
        offen.add(wurzel);
        while (!offen.isEmpty()) {
            Node knoten = offen.remove(offen.size() - 1);
            liste.add(knoten);
            if (knoten instanceof Parent eltern) {
                offen.addAll(eltern.getChildrenUnmodifiable());
            }
        }
        return liste;
    }
}
