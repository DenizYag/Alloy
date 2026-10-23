package de.studienplaner.service;

/**
 * Die Listen, die die Leiste oben aufklappen kann: die drei Gruppen der Schnellnavigation und die Liste des Profils. Alle folgen
 * denselben Hover-, Fokus-, Tastatur- und Animationsregeln ({@link HoverIntent}, {@link NavigationsTastatur}).
 */
public enum LeistenListe {
    STUDIUM(NavigationsGruppe.STUDIUM),
    PLANUNG(NavigationsGruppe.PLANUNG),
    ARBEIT(NavigationsGruppe.ARBEIT),
    PROFIL(null);

    private final NavigationsGruppe gruppe;

    LeistenListe(NavigationsGruppe gruppe) {
        this.gruppe = gruppe;
    }

    /** Die Navigationsgruppe; null beim Profil. */
    public NavigationsGruppe gruppe() {
        return gruppe;
    }

    public boolean istProfil() {
        return this == PROFIL;
    }

    public static LeistenListe von(NavigationsGruppe gruppe) {
        for (LeistenListe liste : values()) {
            if (liste.gruppe == gruppe) {
                return liste;
            }
        }
        throw new IllegalArgumentException("Unbekannte Gruppe: " + gruppe);
    }
}
