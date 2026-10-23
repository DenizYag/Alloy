package de.studienplaner.service;

import de.studienplaner.service.NavigationsModell.Eintragszustand;

import java.util.List;

/**
 * Reine Tastaturregeln der Schnellnavigation (ohne JavaFX). Zustand: Der Fokus steht auf einem Gruppenknopf (LEISTE) oder auf
 * einem Eintrag der offenen Liste (LISTE).
 * <ul>
 *   <li>Pfeil links/rechts wechselt die Gruppe (am Ende von vorn); ist die Liste offen, zeigt sie die neue Gruppe.</li>
 *   <li>Pfeil runter, Enter und Leertaste auf einer Gruppe öffnen die Liste und gehen in sie hinein (erster klickbarer Eintrag).</li>
 *   <li>In der Liste bewegen Pfeil hoch/runter zum vorherigen/nächsten klickbaren Eintrag (gesperrte werden übersprungen,
 *       am Ende von vorn); Enter und Leertaste wählen den Eintrag.</li>
 *   <li>Esc schließt und gibt den Fokus an die Gruppe zurück. Tab verlässt die Leiste: Die Liste schließt, die Taste
 *       wird nicht verbraucht (der Fokus wandert normal weiter).</li>
 * </ul>
 */
public final class NavigationsTastatur {

    public enum Taste { LINKS, RECHTS, RUNTER, HOCH, ENTER, LEERTASTE, ESC, TAB }

    public enum Ort { LEISTE, LISTE }

    /** Wo der Fokus steht: {@code gruppe} = Index der Gruppe, {@code eintrag} = Index in der Liste (nur bei LISTE). */
    public record Zustand(Ort ort, int gruppe, int eintrag, boolean offen) { }

    /**
     * Das Ergebnis einer Taste.
     *
     * @param verarbeitet false = die Oberfläche lässt die Taste unverändert weiterlaufen (Tab, nicht belegte Tasten)
     * @param waehlen     das Ziel, das gewählt wurde (die Liste schließt, die Seite wechselt); sonst null
     */
    public record Ergebnis(boolean verarbeitet, Zustand zustand, Navigationsziel waehlen) { }

    private NavigationsTastatur() {
    }

    public static Ergebnis taste(Taste taste, Zustand z, Navigationsziel aktuell) {
        List<NavigationsGruppe> gruppen = NavigationsModell.gruppen();
        int n = gruppen.size();
        if (taste == Taste.TAB) {
            return new Ergebnis(false, new Zustand(Ort.LEISTE, z.gruppe(), 0, false), null);
        }
        if (taste == Taste.ESC) {
            // Nur wenn etwas offen ist, wird Esc verbraucht; der Fokus geht an die Gruppe zurück.
            return new Ergebnis(z.offen(), new Zustand(Ort.LEISTE, z.gruppe(), 0, false), null);
        }
        if (taste == Taste.LINKS || taste == Taste.RECHTS) {
            int neu = Math.floorMod(z.gruppe() + (taste == Taste.RECHTS ? 1 : -1), n);
            if (z.ort() == Ort.LISTE) {
                return new Ergebnis(true, new Zustand(Ort.LISTE, neu, ersterKlickbarer(gruppen.get(neu), aktuell), true), null);
            }
            return new Ergebnis(true, new Zustand(Ort.LEISTE, neu, 0, z.offen()), null);
        }
        if (z.ort() == Ort.LEISTE) {
            if (taste == Taste.RUNTER || taste == Taste.ENTER || taste == Taste.LEERTASTE) {
                return new Ergebnis(true,
                        new Zustand(Ort.LISTE, z.gruppe(), ersterKlickbarer(gruppen.get(z.gruppe()), aktuell), true), null);
            }
            return new Ergebnis(false, z, null);
        }
        List<Navigationsziel> eintraege = gruppen.get(z.gruppe()).eintraege();
        if (taste == Taste.ENTER || taste == Taste.LEERTASTE) {
            Navigationsziel ziel = eintraege.get(z.eintrag());
            boolean klickbar = NavigationsModell.zustand(ziel, aktuell) != Eintragszustand.GESPERRT;
            return new Ergebnis(true, klickbar ? new Zustand(Ort.LEISTE, z.gruppe(), 0, false) : z, klickbar ? ziel : null);
        }
        int richtung = taste == Taste.RUNTER ? 1 : -1;
        int index = z.eintrag();
        for (int schritt = 0; schritt < eintraege.size(); schritt++) {
            index = Math.floorMod(index + richtung, eintraege.size());
            if (NavigationsModell.zustand(eintraege.get(index), aktuell) != Eintragszustand.GESPERRT) {
                return new Ergebnis(true, new Zustand(Ort.LISTE, z.gruppe(), index, true), null);
            }
        }
        return new Ergebnis(true, z, null); // nichts ist klickbar: der Fokus bleibt
    }

    private static int ersterKlickbarer(NavigationsGruppe gruppe, Navigationsziel aktuell) {
        List<Navigationsziel> eintraege = gruppe.eintraege();
        for (int i = 0; i < eintraege.size(); i++) {
            if (NavigationsModell.zustand(eintraege.get(i), aktuell) != Eintragszustand.GESPERRT) {
                return i;
            }
        }
        return 0;
    }
}
