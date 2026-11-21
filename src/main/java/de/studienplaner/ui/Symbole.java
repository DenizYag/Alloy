package de.studienplaner.ui;

/**
 * Runde 9: alle Text-Symbole der Oberfläche an einer Stelle. Nur Zeichen, die die Schrift sauber zeigt (keine bunten Emoji); Symbole stehen nur
 * dort, wo sie wirklich helfen (Menüs, Reiter-Köpfe, Leerzustände, Aktionsknöpfe), nie als Schmuck in Fließtext oder Tabellenzellen.
 * Die Bild-Symbole der Bereiche stehen in {@code service/MenueSymbol}.
 */
final class Symbole {

    private Symbole() {
    }

    static final String BEARBEITEN = "✎";
    static final String ENTFERNEN = "✕";
    static final String EINSTELLUNGEN = "⚙";
    static final String WECHSELN = "⇄";
    /** Ein Bündel aus mehreren Fixkosten. */
    static final String BUENDEL = "▣";
    /** Eine Umbuchung zwischen eigenen Konten. */
    static final String UMBUCHUNG = "⇄";
    static final String HINZUFUEGEN = "+";
    static final String WARNUNG = "⚠";
    static final String ERLEDIGT = "✓";
    static final String START = "▶";
    static final String PAUSE = "❚❚";
    static final String ZURUECK = "↺";
}
