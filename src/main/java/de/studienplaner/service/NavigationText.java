package de.studienplaner.service;

/** Alle festen Texte der Schnellnavigation an einer Stelle. */
public final class NavigationText {

    /** Der kleine Pfeil hinter dem Profilnamen: zeigt, dass der Knopf eine Liste öffnet. */
    public static final String PROFIL_PFEIL = " ▾"; // bleibt deutsch: Pfeilzeichen ohne Sprache

    public static final String MENUE = Sprache.t("Menü", "Menu");
    public static final String MENUE_TOOLTIP = Sprache.t("Zurück zum Menü", "Back to menu");
    public static final String BALD_VERFUEGBAR = Sprache.t("Bald verfügbar", "Coming soon");
    /** Tooltip des gewählten Eintrags der Liste. */
    public static final String AKTUELL = Sprache.t("Hier bist du gerade. Ein Klick öffnet die Seite neu.",
            "You are here. A click reopens the page.");
    /** Kleines Etikett rechts bei einer noch nicht gebauten Seite (der Tooltip sagt "Bald verfügbar"). */
    public static final String BALD_KURZ = Sprache.t("Bald", "Soon");

    private NavigationText() {
    }

    /** Meldung des globalen Fehlerfängers (ohne Technik; die steht nur im Log). */
    public static final String UNERWARTET = Sprache.t("Etwas ist schiefgelaufen. Versuch es noch einmal; bleibt es so, starte die App neu.",
            "Something went wrong. Try again; if it persists, restart the app.");

    /** Runde 11 (offen A4): Meldung, wenn der Aufbau einer Seite scheitert (ohne Technik; die steht nur im Log). */
    public static String seiteNichtGeoeffnet(Navigationsziel ziel) {
        return Sprache.englisch()
                ? "“" + ziel.getTitel() + "” could not be opened. Try again; if it persists, restart the app."
                : "„" + ziel.getTitel() + "“ ließ sich nicht öffnen. Versuch es noch einmal; bleibt es so, starte die App neu.";
    }

    /** Der Tooltip eines Eintrags der Liste; null, wenn er keinen braucht. */
    public static String tooltip(Navigationsziel ziel, Navigationsziel aktuell) {
        if (!ziel.istGebaut()) {
            return BALD_VERFUEGBAR;
        }
        return ziel == aktuell ? AKTUELL : null;
    }
}
