package de.studienplaner.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Die Suche im Kalender (reine Klasse, kein Spring, kein JavaFX): Sie findet Einträge beim Tippen, ohne Groß- und Kleinschreibung, in Titel, Modul (Kürzel und
 * Name), Ort (der freie Text eines Eintrags; ein eigenes Notizfeld gibt es nicht) und Art. Die Treffer kommen nach Tagen getrennt, aufsteigend nach Datum und Uhrzeit,
 * höchstens {@value #HOECHSTENS}; gab es mehr, steht {@link Ergebnis#gekuerzt()} auf true.
 */
public final class KalenderSuche {

    /** Mehr Treffer zeigt die Liste nicht (danach der Hinweis, genauer zu suchen). */
    public static final int HOECHSTENS = 300;

    /** So weit zurück und voraus (in Tagen) sucht die Ansicht im Kalender. */
    public static final int RUECKBLICK_TAGE = 730;
    public static final int VORAUS_TAGE = 730;

    private KalenderSuche() {
    }

    /** Die Treffer eines Tages. */
    public record Tag(LocalDate datum, List<KalenderTermin> termine) {
    }

    /**
     * @param tage     die Treffer nach Tagen, aufsteigend
     * @param treffer  Zahl der gezeigten Treffer (höchstens {@link #HOECHSTENS})
     * @param gekuerzt es gab mehr Treffer, als gezeigt werden
     */
    public record Ergebnis(List<Tag> tage, int treffer, boolean gekuerzt) {
        public boolean leer() {
            return treffer == 0;
        }
    }

    /**
     * Sucht in den Terminen.
     *
     * @param anfrage        der Suchtext (Leerzeichen am Rand zählen nicht; leer gibt kein Ergebnis)
     * @param kuerzelJeModul der Anzeigename (Kürzel) je Modulname; darf leer sein
     */
    public static Ergebnis suche(List<KalenderTermin> termine, String anfrage, Map<String, String> kuerzelJeModul) {
        String gesucht = anfrage == null ? "" : anfrage.strip().toLowerCase(Locale.ROOT);
        if (gesucht.isEmpty()) {
            return new Ergebnis(List.of(), 0, false);
        }
        List<KalenderTermin> treffer = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (passt(t, gesucht, kuerzelJeModul)) {
                treffer.add(t);
            }
        }
        treffer.sort(Comparator.comparing(KalenderTermin::start).thenComparing(t -> t.titel() == null ? "" : t.titel(), String.CASE_INSENSITIVE_ORDER));
        boolean gekuerzt = treffer.size() > HOECHSTENS;
        List<KalenderTermin> gezeigt = gekuerzt ? treffer.subList(0, HOECHSTENS) : treffer;
        List<Tag> tage = new ArrayList<>();
        for (KalenderTermin t : gezeigt) {
            LocalDate datum = t.start().toLocalDate();
            if (tage.isEmpty() || !tage.get(tage.size() - 1).datum().equals(datum)) {
                tage.add(new Tag(datum, new ArrayList<>()));
            }
            tage.get(tage.size() - 1).termine().add(t);
        }
        return new Ergebnis(tage, gezeigt.size(), gekuerzt);
    }

    private static boolean passt(KalenderTermin t, String gesucht, Map<String, String> kuerzelJeModul) {
        return enthaelt(t.titel(), gesucht) || enthaelt(t.modulName(), gesucht) || enthaelt(t.modulName() == null ? null : kuerzelJeModul.get(t.modulName()), gesucht)
                || enthaelt(t.ort(), gesucht) || enthaelt(t.artName(), gesucht) || enthaelt(t.art() == null ? null : t.art().getAnzeigename(), gesucht);
    }

    private static boolean enthaelt(String text, String gesucht) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(gesucht);
    }
}
