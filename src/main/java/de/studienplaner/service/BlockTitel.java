package de.studienplaner.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Die EINE Stelle für kurze Blocktitel in den Wochenansichten (Wochenplan Schritt 2, Kalender Woche), wo ein Block schmal ist (reine Klasse, kein JavaFX):
 * "Lerneinheit Bei" wird "LE Bei", "Blatt 4" wird "B4", "Folien 4" wird "F4", "Skript 2" wird "Sk2", ein eigenes Stück "Praktikum 1" wird "P1".
 * Der volle Titel steht im Tooltip; Tagesansicht und Listen behalten ihn. Alles andere bleibt unverändert.
 */
public final class BlockTitel {

    /** "Blatt 4", "Folien 4 durcharbeiten", "Blatt 4 nachholen": Name, Nummer, optional die Tätigkeit. */
    private static final Pattern STUECK = Pattern.compile("^(\\p{L}[\\p{L}-]*) (\\d+)(?: (?:bearbeiten|durcharbeiten|nachholen))?$");

    private BlockTitel() {
    }

    /**
     * @param titel   der volle Titel des Blocks
     * @param kuerzel das Modulkürzel ({@link ModulKuerzel}); null oder leer = Rest des Titels bleibt stehen
     */
    public static String kurz(String titel, String kuerzel) {
        if (titel == null) {
            return "";
        }
        String t = titel.strip();
        String vorsatz = LernplanText.NAME_VORSATZ;
        if (t.equals(vorsatz) || t.startsWith(vorsatz + " ")) {
            String rest = kuerzel != null && !kuerzel.isBlank() ? kuerzel.strip() : t.substring(vorsatz.length()).strip();
            return rest.isEmpty() ? "LE" : "LE " + rest;
        }
        Matcher m = STUECK.matcher(t);
        if (m.matches()) {
            String name = m.group(1);
            return (name.equals("Skript") ? "Sk" : name.substring(0, 1).toUpperCase()) + m.group(2);
        }
        return t;
    }
}
