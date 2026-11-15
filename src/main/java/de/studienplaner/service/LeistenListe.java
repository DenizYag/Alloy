package de.studienplaner.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Eine Liste, die die Leiste oben aufklappen kann: die Liste einer Gruppe der Schnellnavigation oder die Liste des Profils
 * ({@code gruppe} null). Alle folgen denselben Hover-, Fokus-, Tastatur- und Animationsregeln ({@link HoverIntent},
 * {@link NavigationsTastatur}).
 */
public record LeistenListe(NavigationsGruppe gruppe) {

    public static final LeistenListe STUDIUM = new LeistenListe(NavigationsGruppe.STUDIUM);
    public static final LeistenListe PLANUNG = new LeistenListe(NavigationsGruppe.PLANUNG);
    public static final LeistenListe ARBEIT = new LeistenListe(NavigationsGruppe.ARBEIT);
    public static final LeistenListe PROFIL = new LeistenListe(null);

    public boolean istProfil() {
        return gruppe == null;
    }

    // Eine Liste je Gruppe, wie früher beim Enum: dieselbe Gruppe ergibt immer dasselbe Objekt (Vergleiche mit == bleiben richtig).
    private static final java.util.Map<NavigationsGruppe, LeistenListe> JE_GRUPPE = new java.util.concurrent.ConcurrentHashMap<>(
            java.util.Map.of(NavigationsGruppe.STUDIUM, STUDIUM, NavigationsGruppe.PLANUNG, PLANUNG, NavigationsGruppe.ARBEIT, ARBEIT));

    public static LeistenListe von(NavigationsGruppe gruppe) {
        return JE_GRUPPE.computeIfAbsent(Objects.requireNonNull(gruppe, "Unbekannte Gruppe"), LeistenListe::new);
    }

    /** Die Listen der sichtbaren Gruppen in der Reihenfolge der Leiste, zuletzt das Profil. */
    public static List<LeistenListe> values() {
        List<LeistenListe> alle = new ArrayList<>();
        NavigationsGruppe.values().forEach(g -> alle.add(von(g)));
        alle.add(PROFIL);
        return alle;
    }

    @Override
    public String toString() {
        return gruppe == null ? "PROFIL" : gruppe.titel();
    }
}
