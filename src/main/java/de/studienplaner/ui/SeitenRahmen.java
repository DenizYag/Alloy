package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.ScrollPane;

/**
 * Jede Unterseite scrollt in sich: Sie liegt in einer ScrollPane (ohne waagerechte Leiste, senkrechte nur bei Bedarf), die Leiste oben
 * und die Statuszeile unten bleiben immer sichtbar. Ist der Inhalt höher als das Fenster, scrollt nur er. Ursache früher: Die Seite
 * Die Seite Einstellungen lag ohne Rahmen direkt in der Mitte; ihre Mindesthöhe schob das Layout über das Fenster hinaus.
 */
final class SeitenRahmen {

    static final String KLASSE = "seiten-scroll";

    private SeitenRahmen() {
    }

    /** Packt die Seite in den Rahmen. */
    static ScrollPane umhuellen(Node seite) {
        ScrollPane rahmen = new ScrollPane(seite);
        rahmen.setFitToWidth(true);
        rahmen.setFitToHeight(true);
        rahmen.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rahmen.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rahmen.getStyleClass().addAll("panel-scroll", KLASSE);
        return rahmen;
    }

    /** Die Seite hinter dem Rahmen (oder der Knoten selbst, wenn er keinen Rahmen hat). */
    static Node seite(Node mitte) {
        return mitte instanceof ScrollPane s && s.getStyleClass().contains(KLASSE) ? s.getContent() : mitte;
    }
}
