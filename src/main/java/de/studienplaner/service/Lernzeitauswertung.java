package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runde 15 (10, 11): Auswertung der gespeicherten Lernzeit (rein, ohne JavaFX und Spring). Heatmap: je Tag des Semesters die Minuten und eine
 * Stufe 0 bis 4 (0 = nichts, dann bis 30, bis 60, bis 120, darüber). Beste Lernzeiten: Minuten je Tageszeit und je Wochentag, der stärkste
 * Wochentag mit seiner stärksten Tageszeit und ein Vorschlag für den Wochenplan.
 */
public final class Lernzeitauswertung {

    /** Gespeicherte Lernzeit: Beginn und Minuten. */
    public record Lernzeit(LocalDateTime beginn, int minuten) { }

    /** Ein Feld der Heatmap: Spalte = Woche seit Semesterbeginn, Zeile = Wochentag (0 = Montag). */
    public record Tag(LocalDate datum, int minuten, int stufe, int spalte, int zeile) { }

    /** Ein Balken: Minuten und Anteil am größten Wert (0 bis 1). */
    public record Balken(String name, int minuten, double anteil) { }

    /** Tageszeiten nach der Startstunde. */
    public enum Tageszeit {
        MORGEN("Morgen", "morgens", 5, 11), MITTAG("Mittag", "mittags", 11, 17), ABEND("Abend", "abends", 17, 22), NACHT("Nacht", "nachts", 22, 5);

        private final String name;
        private final String adverb;
        private final int von;
        private final int bis;

        Tageszeit(String name, String adverb, int von, int bis) {
            this.name = name;
            this.adverb = adverb;
            this.von = von;
            this.bis = bis;
        }

        public String anzeige() { return name; }
        public String adverb() { return adverb; }

        /** Die Tageszeit einer Startstunde (Nacht: 22 bis 5 Uhr). */
        public static Tageszeit von(int stunde) {
            for (Tageszeit t : values()) {
                if (t.von < t.bis && stunde >= t.von && stunde < t.bis) {
                    return t;
                }
            }
            return NACHT;
        }
    }

    /** Das Ergebnis für die Seite; {@code besterTag} und {@code besteZeit} sind null, solange nichts gelernt ist. */
    public record Ergebnis(List<Tag> tage, int wochen, int summeMinuten, List<Balken> jeTageszeit, List<Balken> jeWochentag,
                           DayOfWeek besterTag, Tageszeit besteZeit) {
        public boolean leer() {
            return summeMinuten == 0;
        }
    }

    private Lernzeitauswertung() {
    }

    /** Stufe der Heatmap: 0 = nichts, 1 bis 30 Minuten, 2 bis 60, 3 bis 120, 4 darüber. */
    public static int stufe(int minuten) {
        return minuten <= 0 ? 0 : minuten <= 30 ? 1 : minuten <= 60 ? 2 : minuten <= 120 ? 3 : 4;
    }

    /**
     * Wertet die Lernzeiten für den Zeitraum {@code von} bis {@code bis} aus (Heatmap über alle Tage; Lernzeit außerhalb zählt nicht).
     * shortcut: die ganze Dauer zählt zur Tageszeit und zum Tag ihres Beginns; bei vielen Einheiten über Mitternacht aufteilen.
     */
    public static Ergebnis auswerten(List<Lernzeit> zeiten, LocalDate von, LocalDate bis) {
        Map<LocalDate, Integer> jeTag = new HashMap<>();
        Map<Tageszeit, Integer> zeit = new EnumMap<>(Tageszeit.class);
        Map<DayOfWeek, Integer> wochentag = new EnumMap<>(DayOfWeek.class);
        Map<DayOfWeek, Map<Tageszeit, Integer>> beides = new EnumMap<>(DayOfWeek.class);
        int summe = 0;
        for (Lernzeit l : zeiten) {
            LocalDate tag = l.beginn().toLocalDate();
            int m = Math.max(0, l.minuten());
            if (tag.isBefore(von) || tag.isAfter(bis) || m == 0) {
                continue;
            }
            Tageszeit tz = Tageszeit.von(l.beginn().getHour());
            jeTag.merge(tag, m, Integer::sum);
            zeit.merge(tz, m, Integer::sum);
            wochentag.merge(tag.getDayOfWeek(), m, Integer::sum);
            beides.computeIfAbsent(tag.getDayOfWeek(), d -> new EnumMap<>(Tageszeit.class)).merge(tz, m, Integer::sum);
            summe += m;
        }
        LocalDate montag = von.minusDays(von.getDayOfWeek().getValue() - 1L);
        List<Tag> tage = new ArrayList<>();
        for (LocalDate d = von; !d.isAfter(bis); d = d.plusDays(1)) {
            int m = jeTag.getOrDefault(d, 0);
            tage.add(new Tag(d, m, stufe(m), (int) (ChronoUnit.DAYS.between(montag, d) / 7), d.getDayOfWeek().getValue() - 1));
        }
        int wochen = tage.isEmpty() ? 0 : tage.get(tage.size() - 1).spalte() + 1;
        List<Balken> zeitBalken = new ArrayList<>();
        int maxZeit = zeit.values().stream().max(Integer::compare).orElse(0);
        for (Tageszeit t : Tageszeit.values()) {
            zeitBalken.add(balken(t.anzeige(), zeit.getOrDefault(t, 0), maxZeit));
        }
        List<Balken> tagBalken = new ArrayList<>();
        int maxTag = wochentag.values().stream().max(Integer::compare).orElse(0);
        for (DayOfWeek d : DayOfWeek.values()) {
            tagBalken.add(balken(LernzeitText.wochentagKurz(d), wochentag.getOrDefault(d, 0), maxTag));
        }
        DayOfWeek besterTag = groesster(wochentag);
        Tageszeit besteZeit = besterTag == null ? null : groesster(beides.get(besterTag));
        return new Ergebnis(tage, wochen, summe, zeitBalken, tagBalken, besterTag, besteZeit);
    }

    /** Lernminuten je Tag von {@code von} bis {@code bis} (jeder Tag, auch ohne Lernzeit mit 0), Daten für die Lernzeit-Heatmap. */
    public static Map<LocalDate, Integer> minutenJeTag(List<Lernzeit> zeiten, LocalDate von, LocalDate bis) {
        Map<LocalDate, Integer> jeTag = new java.util.TreeMap<>();
        for (LocalDate d = von; !d.isAfter(bis); d = d.plusDays(1)) {
            jeTag.put(d, 0);
        }
        for (Lernzeit l : zeiten) {
            jeTag.computeIfPresent(l.beginn().toLocalDate(), (d, m) -> m + Math.max(0, l.minuten()));
        }
        return jeTag;
    }

    private static Balken balken(String name, int minuten, int max) {
        return new Balken(name, minuten, max == 0 ? 0 : (double) minuten / max);
    }

    /** Der Schlüssel mit den meisten Minuten (bei Gleichstand der frühere); null ohne Werte. */
    private static <K extends Enum<K>> K groesster(Map<K, Integer> werte) {
        K best = null;
        for (Map.Entry<K, Integer> e : werte.entrySet()) {
            if (best == null || e.getValue() > werte.get(best)) {
                best = e.getKey();
            }
        }
        return best;
    }
}
