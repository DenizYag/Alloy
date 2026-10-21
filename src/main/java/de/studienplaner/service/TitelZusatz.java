package de.studienplaner.service;

/**
 * Reine Logik: Was die Spalte "Titel" eines Einsatzes zeigt, wenn der Titel nur den Namen des Job-Profils wiederholt.
 * Ist der Titel gleich dem Namen, steht nichts (die Tabelle zeigt "–"); beginnt er damit, steht nur der Zusatz.
 */
public final class TitelZusatz {

    private TitelZusatz() {
    }

    /** Der Zusatz, der in der Titelspalte steht; {@code null} = nichts Eigenes (Anzeige "–"). */
    public static String zusatz(String titel, String jobName) {
        if (titel == null || titel.isBlank()) {
            return null;
        }
        String t = titel.strip();
        if (jobName == null || jobName.isBlank()) {
            return t;
        }
        String name = jobName.strip();
        if (!t.regionMatches(true, 0, name, 0, name.length())) {
            return t;
        }
        String rest = t.substring(name.length()).replaceFirst("^[\\s\\-\u2013\u2014:,;|\u00b7]+", "").strip();
        return rest.isEmpty() ? null : rest;
    }
}
