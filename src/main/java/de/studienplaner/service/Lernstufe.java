package de.studienplaner.service;

/**
 * Lernrhythmus: Wie viele Lerneinheiten ein Modul mit {@value #BASIS_LP} Punkten braucht. Referenz ist ein Semester von 15 Wochen mit
 * einer Einheit alle 3 Tage (35 Einheiten, Nerd). Boss ist der Standard. Die Einheiten und ihre Referenzdauer stehen NUR hier;
 * {@link Aufwandsrechnung} rechnet daraus die Zielzeit.
 */
public enum Lernstufe {
    ROOKIE("Rookie", 20),
    BOSS("Boss", 28),
    NERD("Nerd", 35);

    /** Die Stufe, die als Standard gilt. */
    public static final Lernstufe STANDARD = BOSS;
    /** Die Einheiten der Stufen gelten für ein Modul mit so vielen Punkten. */
    public static final int BASIS_LP = 6;
    /** Dauer einer Referenz-Einheit in Minuten (2 Stunden). */
    public static final int REFERENZ_MINUTEN = 120;

    private final String anzeigename;
    private final int einheitenJeBasis;

    Lernstufe(String anzeigename, int einheitenJeBasis) {
        this.anzeigename = anzeigename;
        this.einheitenJeBasis = einheitenJeBasis;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Lerneinheiten für ein Modul mit {@value #BASIS_LP} Punkten. */
    public int getEinheitenJeBasis() {
        return einheitenJeBasis;
    }
}
