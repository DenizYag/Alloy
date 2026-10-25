package de.studienplaner.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Regeln für die Position der Modulbereiche (rein): Eine Änderung verschiebt die anderen nach, keine Position ist doppelt belegt,
 * Lücken schließen sich; die Positionen laufen danach lückenlos von 1 bis zur Anzahl.
 */
public final class BereichsPosition {

    private BereichsPosition() {
    }

    /** Die nächste freie Position am Ende (größte vorhandene plus 1, ohne Positionen 1). */
    public static int naechste(Collection<Integer> positionen) {
        return positionen.stream().filter(p -> p != null).mapToInt(Integer::intValue).max().orElse(0) + 1;
    }

    /**
     * Setzt {@code element} an die Stelle {@code ziel} (1 = ganz vorn, größer als die Anzahl = ganz hinten). Die Liste ist die
     * aktuelle Reihenfolge; das Ergebnis ist die neue (Position = Index + 1).
     */
    public static <T> List<T> verschieben(List<T> reihenfolge, T element, int ziel) {
        List<T> neu = new ArrayList<>(reihenfolge);
        if (!neu.remove(element)) {
            return neu;
        }
        neu.add(Math.max(0, Math.min(ziel - 1, neu.size())), element);
        return neu;
    }
}
