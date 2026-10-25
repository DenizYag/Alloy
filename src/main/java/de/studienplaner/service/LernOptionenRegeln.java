package de.studienplaner.service;

/**
 * Plausibilität der Lernplaner-Optionen (rein; EINE Stelle für Service und Oberfläche). Unmögliche Werte (Ende nicht nach dem Beginn des
 * Lernzeitfensters, Tageslimit unter 1 Stunde) werden nicht gespeichert; ungewöhnliche (Limit über 10 Stunden) bekommen vorher einen Hinweis.
 */
public final class LernOptionenRegeln {

    public static final int LIMIT_UNGEWOEHNLICH = 10;

    /** Ergebnis der Prüfung; {@code text} ist null bei OK. */
    public record Pruefung(Art art, String text) {
        public enum Art { OK, UNMOEGLICH, UNGEWOEHNLICH }

        static final Pruefung OK = new Pruefung(Art.OK, null);
    }

    private LernOptionenRegeln() {
    }

    public static Pruefung pruefe(Option option, int wert, LernOptionen aktuell) {
        return switch (option) {
            case LERN_FENSTER_BEGINN -> wert >= aktuell.fensterEnde()
                    ? new Pruefung(Pruefung.Art.UNMOEGLICH, LernplanText.FENSTER_BEGINN_ZU_SPAET) : Pruefung.OK;
            case LERN_FENSTER_ENDE -> wert <= aktuell.fensterBeginn()
                    ? new Pruefung(Pruefung.Art.UNMOEGLICH, LernplanText.FENSTER_ENDE_ZU_FRUEH) : Pruefung.OK;
            case LERN_TAGESLIMIT -> wert < 1 ? new Pruefung(Pruefung.Art.UNMOEGLICH, LernplanText.LIMIT_ZU_KLEIN)
                    : wert > LIMIT_UNGEWOEHNLICH ? new Pruefung(Pruefung.Art.UNGEWOEHNLICH, LernplanText.LIMIT_VIEL) : Pruefung.OK;
            default -> Pruefung.OK;
        };
    }
}
