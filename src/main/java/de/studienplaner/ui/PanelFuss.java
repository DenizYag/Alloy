package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/**
 * Die Fußzeile eines Rechtspanels: Knöpfe wie "Modul hinzufügen" stehen FEST ganz unten im Panel, der Inhalt darüber scrollt
 * (bzw. füllt den Platz). Reihenfolge im Panel: Inhalt, dann ein Link (z. B. "Versuch für dieses Modul einplanen ›"), ganz unten die
 * Knopfzeile. Ein Panel meldet seine Fußzeile mit {@link #setzen}; {@link TrackerRechts#zeige} baut sie beim Anzeigen ein.
 * Optik in studienplaner.css (panel-fuss, panel-scroll).
 */
final class PanelFuss {

    private static final String SCHLUESSEL = "panelFuss";
    private static final String LINK = "panelLink";

    private PanelFuss() {
    }

    /** Ein Knopf der Fußzeile (kein eigener Abstand: der Abstand gehört der Fußzeile). */
    static Button knopf(String text, Runnable aktion) {
        Button knopf = new Button(text);
        knopf.setOnAction(event -> aktion.run());
        return knopf;
    }

    /** Legt fest, dass diese Knöpfe fest am unteren Rand des Panels stehen. */
    static void setzen(VBox inhalt, Node... knoepfe) {
        inhalt.getProperties().put(SCHLUESSEL, fuss(knoepfe));
    }

    /** Ein Link, der fest unten im Panel steht, direkt über der Trennlinie der Fußzeile (nur zusammen mit {@link #setzen}). */
    static void linkSetzen(VBox inhalt, Node link) {
        inhalt.getProperties().put(LINK, link);
    }

    /** Die Fußzeile mit Trenner darüber (gleiche Optik in jedem Panel). */
    static VBox fuss(Node... knoepfe) {
        VBox fuss = new VBox(8, knoepfe);
        fuss.getStyleClass().addAll("panel-fuss", Leerklick.INHALTSFELD);
        return fuss;
    }

    /** Die Fußzeile eines Panels; null, wenn es keine hat. */
    static Node fussVon(Node inhalt) {
        return inhalt.getProperties().get(SCHLUESSEL) instanceof Node fuss ? fuss : null;
    }

    /** Baut aus einem Panel mit Fußzeile die feste Anordnung: Inhalt scrollt in der Mitte, die Fußzeile steht unten. */
    static Node einbauen(Node inhalt) {
        Node fuss = fussVon(inhalt);
        if (fuss != null && inhalt.getProperties().get(LINK) instanceof Node link) {
            VBox zeile = new VBox(link);
            zeile.getStyleClass().add("panel-link-zeile");
            fuss = new VBox(zeile, fuss);
        }
        return einbauen(inhalt, fuss);
    }

    /** Wie oben mit einer ausdrücklich übergebenen Fußzeile (null = keine). */
    static Node einbauen(Node inhalt, Node fuss) {
        if (fuss == null) {
            return inhalt;
        }
        ScrollPane mitte = new ScrollPane(inhalt);
        mitte.getStyleClass().addAll("panel-scroll", Leerklick.INHALTSFELD);
        mitte.setFitToWidth(true);
        mitte.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        BorderPane seite = new BorderPane(mitte);
        seite.setBottom(fuss);
        seite.setMinHeight(0);
        seite.getStyleClass().add(Leerklick.INHALTSFELD);
        return seite;
    }
}
