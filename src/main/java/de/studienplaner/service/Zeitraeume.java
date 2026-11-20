package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Runde 7: Die Auswahl „Zeitraum“ eines Diagramms bietet nur Zeiträume an, in denen es Einträge gibt: die letzten 3 und 12 Monate (wenn
 * dort etwas liegt und sie sich unterscheiden), jedes Jahr mit Einträgen und „Alles“.
 */
public final class Zeitraeume {

    private Zeitraeume() {
    }

    public record Zeitraum(String text, LocalDate von, LocalDate bis) {
        public boolean enthaelt(LocalDate tag) {
            return !tag.isBefore(von) && !tag.isAfter(bis);
        }
    }

    public static final String ALLES = "Alles";

    public static List<Zeitraum> mitDaten(Collection<LocalDate> tage, LocalDate heute) {
        List<Zeitraum> wahl = new ArrayList<>();
        if (tage.isEmpty()) {
            return wahl;
        }
        TreeSet<LocalDate> sortiert = new TreeSet<>(tage);
        Zeitraum drei = new Zeitraum("Letzte 3 Monate", heute.minusMonths(3).plusDays(1), heute);
        Zeitraum zwoelf = new Zeitraum("Letzte 12 Monate", heute.minusMonths(12).plusDays(1), heute);
        long inDrei = sortiert.stream().filter(drei::enthaelt).count();
        long inZwoelf = sortiert.stream().filter(zwoelf::enthaelt).count();
        if (inDrei > 0) {
            wahl.add(drei);
        }
        if (inZwoelf > inDrei) {
            wahl.add(zwoelf);
        }
        sortiert.descendingSet().stream().map(LocalDate::getYear).distinct()
                .forEach(j -> wahl.add(new Zeitraum(String.valueOf(j), LocalDate.of(j, 1, 1), LocalDate.of(j, 12, 31))));
        wahl.add(new Zeitraum(ALLES, sortiert.first(), sortiert.last()));
        return wahl;
    }

    /** Die Vorauswahl: die letzten 12 Monate, sonst die letzten 3, sonst alles. */
    public static Zeitraum vorauswahl(List<Zeitraum> wahl) {
        return wahl.stream().filter(z -> z.text().equals("Letzte 12 Monate")).findFirst()
                .or(() -> wahl.stream().filter(z -> z.text().equals("Letzte 3 Monate")).findFirst())
                .orElse(wahl.isEmpty() ? null : wahl.get(wahl.size() - 1));
    }
}
