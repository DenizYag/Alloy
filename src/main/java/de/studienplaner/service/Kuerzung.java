package de.studienplaner.service;

import java.util.List;

/**
 * Reine Regel (ohne JavaFX) für lange Listen in der Statistik: Es werden höchstens {@code max} Zeilen gezeigt, der Rest steht als
 * "+ n weitere" (der Tooltip nennt alle). So braucht die Statistik rechts nie einen Bildlauf.
 */
public final class Kuerzung {

    /** Die sichtbaren Einträge und die Zahl der weggelassenen. */
    public record Ergebnis<T>(List<T> sichtbar, int weitere) {

        /** Der Text der letzten Zeile ("+ 2 weitere"); null, wenn nichts fehlt. */
        public String weitereText() {
            return weitere == 0 ? null : "+ " + weitere + " weitere";
        }
    }

    private Kuerzung() {
    }

    public static <T> Ergebnis<T> kuerzen(List<T> liste, int max) {
        return liste.size() <= max ? new Ergebnis<>(liste, 0)
                : new Ergebnis<>(List.copyOf(liste.subList(0, max)), liste.size() - max);
    }
}
