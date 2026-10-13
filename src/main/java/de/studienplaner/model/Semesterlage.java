package de.studienplaner.model;

/**
 * In welchem Semester ein Modul angeboten wird.
 */
public enum Semesterlage {
    // Kurze Texte, damit sie auch in schmalen Tabellenspalten passen.
    WINTER("Nur WiSe"),
    SOMMER("Nur SoSe"),
    BEIDE("Beide Semester");

    private final String anzeigename;

    Semesterlage(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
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
