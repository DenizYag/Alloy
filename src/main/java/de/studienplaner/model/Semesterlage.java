package de.studienplaner.model;

/**
 * In welchem Semester ein Modul angeboten wird, bzw. ob ein Semester ein
 * Winter- oder Sommersemester ist.
 */
public enum Semesterlage {
    // Kurze Texte für schmale Tabellenspalten, lange Texte für Meldungen.
    WINTER("Nur WiSe", "Wintersemester"),
    SOMMER("Nur SoSe", "Sommersemester"),
    BEIDE("Beide Semester", "Winter- und Sommersemester");

    private final String anzeigename;
    private final String langname;

    Semesterlage(String anzeigename, String langname) {
        this.anzeigename = anzeigename;
        this.langname = langname;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Ausgeschriebener Name für Meldungen, z. B. "Sommersemester". */
    public String getLangname() {
        return langname;
    }

    /** Die jeweils andere Lage: WINTER ↔ SOMMER. BEIDE bleibt BEIDE. */
    public Semesterlage andere() {
        return switch (this) {
            case WINTER -> SOMMER;
            case SOMMER -> WINTER;
            case BEIDE -> BEIDE;
        };
    }

    /**
     * Übersetzt die zwei Ankreuzfelder der Oberfläche in eine Semesterlage.
     * Nichts oder beides angekreuzt heißt: semesterunabhängig (BEIDE).
     * "static": gehört zum Enum selbst, man braucht keinen Wert, um sie aufzurufen.
     */
    public static Semesterlage ausAuswahl(boolean sommer, boolean winter) {
        if (sommer && !winter) {
            return SOMMER;
        }
        if (winter && !sommer) {
            return WINTER;
        }
        return BEIDE;
    }
}
