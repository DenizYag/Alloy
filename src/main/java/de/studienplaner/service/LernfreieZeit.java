package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lernfreie Zeiten eines Lernplans (rein): beliebig viele Zeiträume "von bis" (Tage einschließlich), in denen nicht gelernt wird, zum
 * Beispiel Urlaub. Überschneidende oder direkt aneinanderstoßende Zeiträume werden stillschweigend zusammengefasst; ein Zeitraum mit
 * "bis" vor "von" ist nicht gültig und wird nicht übernommen.
 */
public final class LernfreieZeit {

    /** Ein Zeitraum von-bis, beide Tage gehören dazu. */
    public record Zeitraum(LocalDate von, LocalDate bis) {
        public boolean gueltig() {
            return von != null && bis != null && !bis.isBefore(von);
        }
    }

    private LernfreieZeit() {
    }

    /** Nur die gültigen, aufsteigend, ohne Überschneidung. */
    public static List<Zeitraum> zusammenfassen(List<Zeitraum> zeitraeume) {
        List<Zeitraum> sortiert = zeitraeume.stream().filter(Zeitraum::gueltig).sorted(Comparator.comparing(Zeitraum::von)).toList();
        List<Zeitraum> ergebnis = new ArrayList<>();
        for (Zeitraum z : sortiert) {
            if (!ergebnis.isEmpty() && !z.von().isAfter(ergebnis.get(ergebnis.size() - 1).bis().plusDays(1))) {
                Zeitraum letzter = ergebnis.remove(ergebnis.size() - 1);
                ergebnis.add(new Zeitraum(letzter.von(), z.bis().isAfter(letzter.bis()) ? z.bis() : letzter.bis()));
            } else {
                ergebnis.add(z);
            }
        }
        return List.copyOf(ergebnis);
    }

    /** Liegt der Tag in einer der Zeiten? */
    public static boolean enthaelt(List<Zeitraum> zeitraeume, LocalDate tag) {
        return zeitraeume.stream().anyMatch(z -> z.gueltig() && !tag.isBefore(z.von()) && !tag.isAfter(z.bis()));
    }
}
