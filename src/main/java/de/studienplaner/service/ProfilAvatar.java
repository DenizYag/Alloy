package de.studienplaner.service;

import de.studienplaner.model.Studiengang;

/**
 * Der Initialen-Kreis eines Profils (rein, ohne JavaFX): die Buchstaben aus dem Namen und die CSS-Klasse der Akzentfarbe.
 * Gespeichert wird nur die Nummer 0 bis 5 ({@code avatar_farbe}, null = Standardgrau); die Töne stehen allein in {@code studienplaner.css}.
 */
public final class ProfilAvatar {

    /** Der Kreis ohne Namen. */
    public static final String OHNE_NAME = "?";
    public static final String STANDARD_KLASSE = "avatar-standard";

    private ProfilAvatar() {
    }

    /** Anzahl der Akzentfarben ohne das Standardgrau. */
    public static int anzahlFarben() {
        return Studiengang.AVATAR_FARBEN;
    }

    /** Erste Buchstaben von bis zu zwei Wörtern, groß ("Anna Maria Schmidt" ergibt "AM"); ohne Namen "?". */
    public static String initialen(String name) {
        if (name == null || name.isBlank()) {
            return OHNE_NAME;
        }
        StringBuilder aus = new StringBuilder();
        int woerter = 0;
        for (String wort : name.strip().split("\\s+")) {
            int erster = wort.codePoints().filter(Character::isLetterOrDigit).findFirst().orElse(-1);
            if (erster < 0) {
                continue;
            }
            aus.appendCodePoint(Character.toUpperCase(erster));
            if (++woerter == 2) {
                break;
            }
        }
        return aus.isEmpty() ? OHNE_NAME : aus.toString();
    }

    /** CSS-Klasse der Farbe: {@code avatar-0} bis {@code avatar-5}; null oder eine Nummer außerhalb ergibt das Standardgrau. */
    public static String farbKlasse(Integer farbe) {
        return farbe == null || farbe < 0 || farbe >= anzahlFarben() ? STANDARD_KLASSE : "avatar-" + farbe;
    }
}
