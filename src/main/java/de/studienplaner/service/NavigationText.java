package de.studienplaner.service;

/** Alle festen Texte der Schnellnavigation an einer Stelle. */
public final class NavigationText {

    public static final String MENUE = "Menü";
    public static final String MENUE_TOOLTIP = "Zurück zum Menü";
    public static final String BALD_VERFUEGBAR = "Bald verfügbar";
    /** Tooltip des gewählten Eintrags der Liste. */
    public static final String AKTUELL = "Hier bist du gerade.";
    /** Zeichen vor dem Namen der aktuellen Seite (nie nur Farbe oder Fettdruck). */
    public static final String AKTUELL_ZEICHEN = "✓";

    private NavigationText() {
    }

    /** Der Text eines Eintrags der Liste: bei einer noch nicht gebauten Seite mit dem Zusatz "Bald verfügbar". */
    public static String eintragText(Navigationsziel ziel) {
        return ziel.istGebaut() ? ziel.getTitel() : ziel.getTitel() + " · " + BALD_VERFUEGBAR;
    }

    /** Der Tooltip eines Eintrags der Liste; null, wenn er keinen braucht. */
    public static String tooltip(Navigationsziel ziel, Navigationsziel aktuell) {
        if (!ziel.istGebaut()) {
            return BALD_VERFUEGBAR;
        }
        return ziel == aktuell ? AKTUELL : null;
    }
}
