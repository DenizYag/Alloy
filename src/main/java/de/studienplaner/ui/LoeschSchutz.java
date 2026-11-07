package de.studienplaner.ui;

import java.util.function.Consumer;

/**
 * Der EINE Weg für bewusstes Löschen einzelner Module und Versuche in der App: Die Umhüllung (StudienplanerFx) vergleicht den
 * Datenstand vor und nach dem Löschen und passt den Höchststand an ({@code DatenStandDatei.nachBewusstemLoeschenEinzelner}). Ohne
 * Umhüllung (Tests) wird nur gelöscht.
 */
final class LoeschSchutz {

    /** Führt das Löschen aus; die App setzt hier den Stand-Vergleich ein. */
    static Consumer<Runnable> umhuellung = Runnable::run;

    private LoeschSchutz() {
    }

    static void ausfuehren(Runnable loeschen) {
        umhuellung.accept(loeschen);
    }
}
