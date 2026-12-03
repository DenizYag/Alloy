package de.studienplaner.service;

/** Alle festen Texte der Schnellnavigation an einer Stelle. */
public final class NavigationText {

    /** Der kleine Pfeil hinter dem Profilnamen: zeigt, dass der Knopf eine Liste öffnet. */
    public static final String PROFIL_PFEIL = " ▾";

    public static final String MENUE = "Menü";
    public static final String MENUE_TOOLTIP = "Zurück zum Menü";
    public static final String BALD_VERFUEGBAR = "Bald verfügbar";
    /** Tooltip des gewählten Eintrags der Liste. */
    public static final String AKTUELL = "Hier bist du gerade. Ein Klick öffnet die Seite neu.";
    /** Kleines Etikett rechts bei einer noch nicht gebauten Seite (der Tooltip sagt "Bald verfügbar"). */
    public static final String BALD_KURZ = "Bald";

    private NavigationText() {
    }

    /** Meldung des globalen Fehlerfängers (ohne Technik; die steht nur im Log). */
    public static final String UNERWARTET = "Etwas ist schiefgelaufen. Versuch es noch einmal; bleibt es so, starte die App neu.";

    /** Runde 11 (offen A4): Meldung, wenn der Aufbau einer Seite scheitert (ohne Technik; die steht nur im Log). */
    public static String seiteNichtGeoeffnet(Navigationsziel ziel) {
        return "„" + ziel.getTitel() + "“ ließ sich nicht öffnen. Versuch es noch einmal; bleibt es so, starte die App neu.";
    }

    /** Der Tooltip eines Eintrags der Liste; null, wenn er keinen braucht. */
    public static String tooltip(Navigationsziel ziel, Navigationsziel aktuell) {
        if (!ziel.istGebaut()) {
            return BALD_VERFUEGBAR;
        }
        return ziel == aktuell ? AKTUELL : null;
    }
}
