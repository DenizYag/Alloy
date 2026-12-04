package de.studienplaner.service;

/**
 * Die Einheitsdauer des GERADE geöffneten Profils in Minuten (wie {@link Leistungseinheit}: ein Zustand, den die Oberfläche beim
 * Öffnen des Profils und nach einer Änderung der Option setzt). Texte über Lerneinheiten nennen die Dauer und die Zahl der Einheiten
 * aus diesem Wert, nie ein fest eingetragenes "2 Stunden".
 */
public final class Einheitsdauer {

    private static int minuten = Option.EINHEITSDAUER.getStandard();

    private Einheitsdauer() {
    }

    public static int minuten() {
        return minuten;
    }

    public static void setzen(int neu) {
        minuten = Option.EINHEITSDAUER.istErlaubt(neu) ? neu : Option.EINHEITSDAUER.getStandard();
    }

    public static void zuruecksetzen() {
        minuten = Option.EINHEITSDAUER.getStandard();
    }

    /** "1 h", "1,5 h", "2 h". */
    public static String text() {
        return LernplanWochenplan.stundenZahl(minuten) + " h";
    }

    /** Lerneinheiten, die eine Stufe bei 6 Punkten braucht, mit der Einheitsdauer des Profils (aufgerundet). */
    public static int einheiten(Lernstufe stufe) {
        return Aufwandsrechnung.einheiten(Aufwandsrechnung.lernminuten(Lernstufe.BASIS_LP, stufe), minuten);
    }

    /** "etwa 40 h, 56 h oder 70 h" bzw. mit Vorsatz; die Stunden der drei Stufen bei 6 Punkten. */
    static String stunden(Lernstufe stufe) {
        return LernplanWochenplan.stundenZahl(Aufwandsrechnung.lernminuten(Lernstufe.BASIS_LP, stufe)) + " h";
    }

    /** "Mit deiner Einheitsdauer von 2 h sind das 20, 28 oder 35 Lerneinheiten." */
    public static String einheitenSatz() {
        return Sprache.t("Mit deiner Einheitsdauer von " + text() + " sind das " + einheiten(Lernstufe.ROOKIE) + ", " + einheiten(Lernstufe.BOSS)
                + " oder " + einheiten(Lernstufe.NERD) + " Lerneinheiten.", "With your session length of " + text() + " that is "
                + einheiten(Lernstufe.ROOKIE) + ", " + einheiten(Lernstufe.BOSS) + " or " + einheiten(Lernstufe.NERD) + " study sessions.");
    }
}
