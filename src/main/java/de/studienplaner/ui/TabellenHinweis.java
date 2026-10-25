package de.studienplaner.ui;

import javafx.scene.layout.HBox;

/**
 * Der einheitliche Hinweis unter einer Tabelle (Info-Symbol und ein kurzer Satz), zum Beispiel "Doppelklick auf einen Eintrag zum
 * Bearbeiten.". Ein Baustein, damit der Hinweis überall gleich aussieht und gleich heißt.
 */
final class TabellenHinweis {

    static final String DOPPELKLICK = "Doppelklick auf einen Eintrag zum Bearbeiten.";

    private TabellenHinweis() {
    }

    /** Die Zeile mit dem Hinweis zum Doppelklick. */
    static HBox doppelklick() {
        return InfoHinweis.tippZeile(DOPPELKLICK);
    }
}
