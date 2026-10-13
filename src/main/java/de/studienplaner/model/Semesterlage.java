package de.studienplaner.model;

/**
 * In welchem Semester ein Modul angeboten wird, bzw. ob ein Semester ein
 * Winter- oder Sommersemester ist.
 */
public enum Semesterlage {
    // Anzeigename für Tabellenspalten, Langname für Meldungen, Kürzel z. B. für "Semester 3 (WiSe)".
    WINTER("Nur WiSe", "Wintersemester", "WiSe"),
    SOMMER("Nur SoSe", "Sommersemester", "SoSe"),
    BEIDE("Beide Semester", "Winter- und Sommersemester", "WiSe/SoSe");

    private final String anzeigename;
    private final String langname;
    private final String kuerzel;

    Semesterlage(String anzeigename, String langname, String kuerzel) {
        this.anzeigename = anzeigename;
        this.langname = langname;
        this.kuerzel = kuerzel;
    }

    /** Kurzform, z. B. "WiSe". */
    public String getKuerzel() {
        return kuerzel;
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
