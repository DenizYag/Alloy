package de.studienplaner.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reine Logik für die Job-Profil-Auswahl im Stundenkonto: Der erste Eintrag ist der Platzhalter "Wähle ein Job-Profil" (nicht
 * wählbar); die Wahl bleibt bis zum Schließen der App erhalten, auch wenn man zwischen den Tabs wechselt.
 */
public final class StundenkontoAuswahl {

    /** Text des Platzhalters. */
    public static final String PLATZHALTER_TEXT = Sprache.t("Wähle ein Job-Profil", "Choose a job profile");

    /** Ein Eintrag der Auswahl; der Platzhalter hat keine Id. */
    public record Eintrag(Long id, String name) {

        /** Nur echte Job-Profile sind wählbar. */
        public boolean waehlbar() {
            return id != null;
        }
    }

    /** Der Platzhalter. */
    public static final Eintrag PLATZHALTER = new Eintrag(null, PLATZHALTER_TEXT);

    // Gemerkte Wahl je Studiengang (nur im Speicher, bis die App geschlossen wird)
    private static final Map<Long, Long> GEMERKT = new HashMap<>();

    private StundenkontoAuswahl() {
    }

    /** Die Einträge der Auswahl: Platzhalter zuerst, dann die Job-Profile. */
    public static List<Eintrag> eintraege(List<Eintrag> jobs) {
        List<Eintrag> liste = new ArrayList<>();
        liste.add(PLATZHALTER);
        liste.addAll(jobs);
        return liste;
    }

    /** Merkt sich die Wahl (der Platzhalter löscht sie). */
    public static void merken(Long studiengangId, Eintrag wahl) {
        if (wahl == null || !wahl.waehlbar()) {
            GEMERKT.remove(studiengangId);
        } else {
            GEMERKT.put(studiengangId, wahl.id());
        }
    }

    /** Der Eintrag, auf dem die Auswahl startet: die gemerkte Wahl, wenn es sie noch gibt, sonst der Platzhalter. */
    public static Eintrag start(Long studiengangId, List<Eintrag> eintraege) {
        Long gemerkt = GEMERKT.get(studiengangId);
        return eintraege.stream().filter(e -> e.waehlbar() && e.id().equals(gemerkt)).findFirst().orElse(PLATZHALTER);
    }

    /** Vergisst alle gemerkten Wahlen (für Tests). */
    public static void zuruecksetzen() {
        GEMERKT.clear();
    }
}
