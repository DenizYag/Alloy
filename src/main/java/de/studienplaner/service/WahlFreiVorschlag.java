package de.studienplaner.service;

import java.util.Locale;

/**
 * Der Schalter „Wahl- oder Freibereich“ am Modulbereich (rein): Bereiche mit „Wahl“ oder „Frei“ im Namen schlagen ihn vor, setzen ihn aber nie
 * selbst. Der Vorschlag ist nur ein Hinweis in der Verwaltung; der Nutzer entscheidet.
 */
public final class WahlFreiVorschlag {

    public static final String SCHALTER = Sprache.t("Wahl- oder Freibereich", "Elective or free area");
    public static final String SCHALTER_TIPP = Sprache.t("Module aus Wahl- und Freibereichen plant der Semester-Planer nach den Pflichtbereichen ein.",
            "The semester planner schedules modules from elective and free areas after the required areas.");
    public static final String HINWEIS = Sprache.t("Der Name klingt nach einem Wahl- oder Freibereich. Schalte ihn ein, wenn das stimmt.",
            "The name sounds like an elective or free area. Turn it on if that is right.");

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
