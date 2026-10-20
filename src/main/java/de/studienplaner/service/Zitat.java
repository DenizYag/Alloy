package de.studienplaner.service;

/**
 * Ein Zitat für das Menü: Text (deutsch, eigene schlichte Übersetzung), Autor, Werk und eine einfache Erklärung in ein
 * bis zwei kurzen Sätzen (null, wenn es keine gibt; dann zeigt das Menü kein Info-Zeichen).
 */
public record Zitat(String text, String autor, String werk, String erklaerung) {

    /** Ohne Erklärung. */
    public Zitat(String text, String autor, String werk) {
        this(text, autor, werk, null);
    }

    /** Gibt es eine Erklärung zum Zitat? */
    public boolean hatErklaerung() {
        return erklaerung != null && !erklaerung.isBlank();
    }

    /** "Marc Aurel · Selbstbetrachtungen" (ohne Werk nur der Autor). */
    public String quelle() {
        return werk == null || werk.isBlank() ? autor : autor + " · " + werk;
    }
}
