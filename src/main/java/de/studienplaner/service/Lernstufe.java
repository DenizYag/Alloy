package de.studienplaner.service;

/**
 * Wie gründlich man lernt: Stunden Gesamtaufwand pro CP. Boss ist der Standard. (Die Wahl der Ziel-Stufe als Option und die Stufen
 * im Lernplaner kommen später; heute zeigt das Modul-Panel alle drei.)
 */
public enum Lernstufe {
    ROOKIE("Rookie", 20),
    BOSS("Boss", 25),
    NERD("Nerd", 30);

    /** Die Stufe, die als Standard gilt. */
    public static final Lernstufe STANDARD = BOSS;

    private final String anzeigename;
    private final int stundenProCp;

    Lernstufe(String anzeigename, int stundenProCp) {
        this.anzeigename = anzeigename;
        this.stundenProCp = stundenProCp;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Stunden Gesamtaufwand pro CP. */
    public int getStundenProCp() {
        return stundenProCp;
    }
}
