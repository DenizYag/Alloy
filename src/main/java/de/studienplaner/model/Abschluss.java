package de.studienplaner.model;

/**
 * Art des Abschlusses. Jeder Wert kennt sein Kürzel für die Anzeige.
 */
public enum Abschluss {
    BACHELOR("B.Sc."),
    MASTER("M.Sc.");

    private final String kuerzel;

    Abschluss(String kuerzel) {
        this.kuerzel = kuerzel;
    }

    public String getKuerzel() {
        return kuerzel;
    }
}
