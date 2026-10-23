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
 *   <li>Esc schließt zuerst die offene Liste (Fokus zurück an die Gruppe).</li>
 * </ul>
 * Tab und das Verlassen der Leiste sind eigene Regeln ({@link #tab}, {@link #esc}): Tab wandert im Kreis durch die Leiste
 * (Menü, Studium, Planung, Arbeit, Profil, dann wieder Menü; Shift+Tab rückwärts) und verlässt sie nie. Esc schließt in Stufen:
 * erst eine offene Liste (auch die des Profils), und ein weiteres Esc verlässt die Leiste (Fokus an den Seiteninhalt). Das Profil ist
 * eine Pille wie die Gruppen mit eigener Liste ({@link ProfilAktion}); seine Tasten stehen in {@link #profilTaste}.
 */
public final class NavigationsTastatur {

    public enum Taste { LINKS, RECHTS, RUNTER, HOCH, ENTER, LEERTASTE, ESC, TAB }

    public enum Ort { LEISTE, LISTE }

    /** Die Elemente der Leiste in Tab-Reihenfolge; {@code GRUPPE} mit Index der Gruppe. */
    public enum Element { MENUE, GRUPPE, PROFIL }

    /** Wo der Fokus in der Leiste steht ({@code gruppe} nur bei GRUPPE). */
    public record LeistenFokus(Element element, int gruppe) { }

    /** Was ein Esc tut: erst die Liste (auch die des Profils), dann die Leiste verlassen. */
    public enum EscFolge { LISTE_SCHLIESSEN, LEISTE_VERLASSEN }

    /** Wo der Fokus beim Profil steht: auf der Pille (LEISTE) oder auf einem Eintrag der Profil-Liste (LISTE). */
    public record ProfilZustand(Ort ort, int eintrag, boolean offen) { }

    /**
     * Das Ergebnis einer Taste beim Profil.
     *
     * @param verarbeitet false = die Taste läuft unverändert weiter
     * @param waehlen     der gewählte Eintrag (die Liste schließt); sonst null
     */
    public record ProfilErgebnis(boolean verarbeitet, ProfilZustand zustand, ProfilAktion waehlen) { }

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
            return new Ergebnis(false, z, null); // Tab regelt tab(), nicht diese Methode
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

    /**
     * Tasten auf der Profil-Pille und in ihrer Liste: Pfeil runter, Enter und Leertaste auf der Pille öffnen die Liste und gehen
     * hinein; in der Liste bewegen Pfeil hoch/runter (im Kreis), Enter und Leertaste wählen; Esc schließt die Liste und gibt den
     * Fokus an die Pille zurück. Links, rechts und Tab laufen unverändert weiter.
     */
    public static ProfilErgebnis profilTaste(Taste taste, ProfilZustand z) {
        int anzahl = ProfilAktion.values().length;
        if (taste == Taste.ESC) {
            return new ProfilErgebnis(z.offen(), new ProfilZustand(Ort.LEISTE, 0, false), null);
        }
        if (z.ort() == Ort.LEISTE) {
            if (taste == Taste.RUNTER || taste == Taste.ENTER || taste == Taste.LEERTASTE) {
                return new ProfilErgebnis(true, new ProfilZustand(Ort.LISTE, 0, true), null);
            }
            return new ProfilErgebnis(false, z, null);
        }
        if (taste == Taste.ENTER || taste == Taste.LEERTASTE) {
            return new ProfilErgebnis(true, new ProfilZustand(Ort.LEISTE, 0, false), ProfilAktion.values()[z.eintrag()]);
        }
        if (taste == Taste.RUNTER || taste == Taste.HOCH) {
            int neu = Math.floorMod(z.eintrag() + (taste == Taste.RUNTER ? 1 : -1), anzahl);
            return new ProfilErgebnis(true, new ProfilZustand(Ort.LISTE, neu, true), null);
        }
        return new ProfilErgebnis(false, z, null);
    }

    /**
     * Das nächste Element bei Tab (oder das vorherige bei Shift+Tab), im Kreis. Auf dem Menü selbst gibt es nur das Profilmenü
     * (kein "Menü", keine Gruppen); dort bleibt der Fokus darauf.
     *
     * @param gruppenZeigen false auf dem Menü
     */
    public static LeistenFokus tab(LeistenFokus aktuell, boolean rueckwaerts, boolean gruppenZeigen) {
        List<LeistenFokus> ring = ring(gruppenZeigen);
        int index = ring.indexOf(aktuell);
        if (index < 0) {
            return rueckwaerts ? ring.get(ring.size() - 1) : ring.get(0);
        }
        return ring.get(Math.floorMod(index + (rueckwaerts ? -1 : 1), ring.size()));
    }

    /** Die Tab-Reihenfolge: Menü, die Gruppen, Profil (auf dem Menü nur Profil). */
    public static List<LeistenFokus> ring(boolean gruppenZeigen) {
        if (!gruppenZeigen) {
            return List.of(new LeistenFokus(Element.PROFIL, 0));
        }
        List<LeistenFokus> ring = new java.util.ArrayList<>();
        ring.add(new LeistenFokus(Element.MENUE, 0));
        for (int i = 0; i < NavigationsModell.gruppen().size(); i++) {
            ring.add(new LeistenFokus(Element.GRUPPE, i));
        }
        ring.add(new LeistenFokus(Element.PROFIL, 0));
        return ring;
    }

    /** Die Stufen von Esc: eine offene Liste zuerst (auch die des Profils), sonst verlässt Esc die Leiste. */
    public static EscFolge esc(boolean listeOffen) {
        return listeOffen ? EscFolge.LISTE_SCHLIESSEN : EscFolge.LEISTE_VERLASSEN;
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
