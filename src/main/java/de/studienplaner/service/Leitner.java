package de.studienplaner.service;

import java.time.LocalDate;

/**
 * Runde 15 (9): das Leitner-System der Karteikarten (rein, ohne JavaFX und Spring). Eine Karte liegt in einem von {@link #FAECHER} Fächern; eine
 * neue Karte liegt in Fach 1 und ist sofort fällig. Gewusst: ein Fach weiter (höchstens Fach 5); nicht gewusst: zurück in Fach 1. Die nächste
 * Wiederholung liegt so viele Tage nach heute, wie das neue Fach vorgibt (1, 2, 4, 8, 16).
 */
public final class Leitner {

    public static final int FAECHER = 5;

    /** Tage bis zur nächsten Wiederholung je Fach (Index 0 = Fach 1). */
    private static final int[] ABSTAND = {1, 2, 4, 8, 16};

    /** Fach und Fälligkeit einer Karte. */
    public record Stand(int fach, LocalDate faellig) { }

    private Leitner() {
    }

    /** Eine neue Karte: Fach 1, heute fällig. */
    public static Stand neu(LocalDate heute) {
        return new Stand(1, heute);
    }

    /** Der Stand nach einer Antwort; ein unbekanntes Fach (null oder außerhalb 1 bis 5) zählt als Fach 1. */
    public static Stand nachAntwort(Integer fach, boolean gewusst, LocalDate heute) {
        int neu = gewusst ? Math.min(gueltig(fach) + 1, FAECHER) : 1;
        return new Stand(neu, heute.plusDays(abstand(neu)));
    }

    /** Tage bis zur nächsten Wiederholung in diesem Fach. */
    public static int abstand(int fach) {
        return ABSTAND[gueltig(fach) - 1];
    }

    /** Fällig ist eine Karte ab ihrem Fälligkeitstag (ohne Tag: sofort). */
    public static boolean faellig(LocalDate faellig, LocalDate heute) {
        return faellig == null || !faellig.isAfter(heute);
    }

    private static int gueltig(Integer fach) {
        return fach == null || fach < 1 || fach > FAECHER ? 1 : fach;
    }
}
