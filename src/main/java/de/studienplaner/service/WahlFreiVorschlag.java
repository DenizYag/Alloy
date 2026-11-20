package de.studienplaner.service;

import java.util.Locale;

/**
 * Der Schalter „Wahl- oder Freibereich“ am Modulbereich (rein): Bereiche mit „Wahl“ oder „Frei“ im Namen schlagen ihn vor, setzen ihn aber nie
 * selbst. Der Vorschlag ist nur ein Hinweis in der Verwaltung; der Nutzer entscheidet.
 */
public final class WahlFreiVorschlag {

    public static final String SCHALTER = "Wahl- oder Freibereich";
    public static final String SCHALTER_TIPP = "Module aus Wahl- und Freibereichen plant der Semester-Planer nach den Pflichtbereichen ein.";
    public static final String HINWEIS = "Der Name klingt nach einem Wahl- oder Freibereich. Schalte ihn ein, wenn das stimmt.";

    private WahlFreiVorschlag() {
    }

    /** Hinweis zeigen? Nur, wenn der Name „Wahl“ oder „Frei“ enthält und der Schalter aus ist. */
    public static boolean vorschlagen(String name, boolean schalterAn) {
        if (schalterAn || name == null) {
            return false;
        }
        String klein = name.toLowerCase(Locale.GERMAN);
        return klein.contains("wahl") || klein.contains("frei");
    }
}
