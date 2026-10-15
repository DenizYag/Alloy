package de.studienplaner.service;

import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.AufgabenTeile.Teil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reine Logik (ohne JavaFX) für die Begrenzung des Aufgabenbereichs: Wie viele Teile sind sichtbar, welche
 * stehen nur im "+n"-Popup? Reihenfolge der Teile: nach Uhrzeit, dann Titel (AufgabenTeile.REIHENFOLGE).
 */
public final class AufgabenAnzeige {

    /** Höchstens so viele Teile je Tag stehen in der Woche im Aufgabenbereich. */
    public static final int LIMIT_WOCHE = 2;
    /** Höchstens so viele Karten stehen in der Tagesansicht (4 pro Zeile, 2 Zeilen). */
    public static final int LIMIT_TAG = 8;

    private AufgabenAnzeige() {
    }

    /** Sichtbare und ausgeblendete Teile. */
    public record Anzeige(List<Teil> sichtbar, List<Teil> versteckt) {
        /** Zahl für den Chip "+n". */
        public int anzahlVersteckt() {
            return versteckt.size();
        }
    }

    /** Die ersten {@code limit} Teile (nach Uhrzeit, dann Titel) sind sichtbar, der Rest ist ausgeblendet. */
    public static Anzeige begrenzen(List<Teil> teile, int limit) {
        List<Teil> sortiert = new ArrayList<>(teile);
        sortiert.sort(AufgabenTeile.REIHENFOLGE);
        int grenze = Math.min(limit, sortiert.size());
        return new Anzeige(new ArrayList<>(sortiert.subList(0, grenze)),
                new ArrayList<>(sortiert.subList(grenze, sortiert.size())));
    }

    /**
     * Die Teile, die das Layout der Woche nicht platzieren konnte, gruppiert nach Tag (für den Chip "+n" und
     * sein Popup), je Tag in der Reihenfolge Uhrzeit, Titel.
     */
    public static Map<LocalDate, List<Teil>> versteckteJeTag(List<Teil> alle, List<Platziert> platziert) {
        Set<Teil> sichtbar = new HashSet<>();
        for (Platziert p : platziert) {
            sichtbar.add(p.teil());
        }
        List<Teil> sortiert = new ArrayList<>(alle);
        sortiert.sort(AufgabenTeile.REIHENFOLGE);
        Map<LocalDate, List<Teil>> ergebnis = new LinkedHashMap<>();
        for (Teil teil : sortiert) {
            if (!sichtbar.contains(teil)) {
                ergebnis.computeIfAbsent(teil.tag(), t -> new ArrayList<>()).add(teil);
            }
        }
        return ergebnis;
    }
}
