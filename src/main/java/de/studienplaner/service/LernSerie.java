package de.studienplaner.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Phase 2 (A1): die Lern-Serie (rein, ohne JavaFX und Spring). Ein Tag zählt, wenn an ihm eine Lerneinheit aus einem Plan erledigt ist
 * oder die erledigte Lernzeit (Lern-Timer, eigene Lerneinheiten) mindestens {@link #MIN_MINUTEN} Minuten beträgt. Die Serie zählt die Tage
 * in Folge bis heute; ist heute noch nicht erfüllt, zählt sie bis gestern (sie bricht erst, wenn auch gestern fehlt).
 */
public final class LernSerie {

    /** So viele Minuten freie Lernzeit an einem Tag reichen für die Serie. */
    public static final int MIN_MINUTEN = 25;

    /** Ein erledigtes Vorkommen einer Lerneinheit. */
    public record Einheit(LocalDate tag, int minuten, boolean ausPlan) { }

    /** Die Serie heute und der Rekord (nie kleiner als der gemerkte). */
    public record Ergebnis(int aktuell, int rekord, boolean heuteErfuellt) { }

    private LernSerie() {
    }

    /** Die Tage, die für die Serie zählen. */
    public static Set<LocalDate> erfuellteTage(Collection<Einheit> einheiten) {
        Map<LocalDate, Integer> minuten = new HashMap<>();
        Set<LocalDate> tage = new TreeSet<>();
        for (Einheit e : einheiten) {
            if (e.ausPlan()) {
                tage.add(e.tag());
            }
            if (minuten.merge(e.tag(), Math.max(0, e.minuten()), Integer::sum) >= MIN_MINUTEN) {
                tage.add(e.tag());
            }
        }
        return tage;
    }

    /** @param gemerkterRekord der bisher gespeicherte Rekord (0 = keiner) */
    public static Ergebnis berechnen(Collection<Einheit> einheiten, LocalDate heute, int gemerkterRekord) {
        Set<LocalDate> tage = erfuellteTage(einheiten);
        tage.removeIf(t -> t.isAfter(heute)); // vorab abgehakte Einheiten zählen erst an ihrem Tag
        boolean heuteErfuellt = tage.contains(heute);
        int aktuell = 0;
        for (LocalDate tag = heuteErfuellt ? heute : heute.minusDays(1); tage.contains(tag); tag = tag.minusDays(1)) {
            aktuell++;
        }
        int laengste = 0;
        int lauf = 0;
        LocalDate vorher = null;
        for (LocalDate tag : tage) { // TreeSet: aufsteigend
            lauf = vorher != null && vorher.plusDays(1).equals(tag) ? lauf + 1 : 1;
            laengste = Math.max(laengste, lauf);
            vorher = tag;
        }
        return new Ergebnis(aktuell, Math.max(Math.max(gemerkterRekord, laengste), aktuell), heuteErfuellt);
    }
}
