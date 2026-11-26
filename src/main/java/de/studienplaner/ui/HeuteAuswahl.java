package de.studienplaner.ui;

import de.studienplaner.service.FristDringlichkeit.Frist;
import de.studienplaner.service.TagesZeilen.TagesZeile;

/**
 * Reine Regeln der Auswahl in der Info-Box "Heute" (ohne JavaFX, getestet): der Schlüssel einer Zeile und ihr Hintergrund.
 * Gewählt ist hellblau wie in den Kalenderlisten; sonst gilt wie bisher das helle Rot der Frist von heute.
 */
final class HeuteAuswahl {

    /** Hintergrund der gewählten Zeile (wie `.kalender-liste` in studienplaner.css). */
    static final String AUSWAHL_HINTERGRUND = "-gruppe-aktuell-grund";

    private HeuteAuswahl() {
    }

    /**
     * Schlüssel einer Zeile: Eintrag-ID plus Beginn (so wählt auch der Kalender) und die Art des Puzzle-Teils, denn
     * Aufgaben und Fristen stehen als einzelne Teile START und ENDE in der Liste.
     */
    static String schluessel(TagesZeile zeile) {
        return zeile.termin().schluessel() + "|" + (zeile.teil() == null ? "-" : zeile.teil().typ().name());
    }

    /** Der Stil der Zeile: gewählt blau (hat Vorrang), sonst das Rot der Frist von heute, sonst nichts. */
    static String hintergrund(boolean gewaehlt, Frist frist) {
        return gewaehlt ? "-fx-background-color: " + AUSWAHL_HINTERGRUND + ";" : FristEtikett.hintergrund(frist);
    }
}
