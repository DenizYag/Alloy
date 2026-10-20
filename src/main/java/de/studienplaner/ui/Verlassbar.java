package de.studienplaner.ui;

/**
 * Eine Seite (oder ein Formular als Seite), die ungespeicherte Änderungen haben kann. Das Hauptfenster fragt sie vor jedem
 * Seitenwechsel und beim Schließen des Fensters; sie fragt bei Änderungen "Änderungen speichern?" (AenderungenDialog).
 */
interface Verlassbar {

    /**
     * Darf die Seite jetzt verlassen werden? Ohne Änderungen sofort ja; sonst nach der Rückfrage: Speichern gelungen oder
     * Verwerfen (dann ist das Formular zurückgesetzt) ja, Abbrechen oder ein Fehler beim Speichern nein.
     */
    boolean verlassenErlaubt();
}
