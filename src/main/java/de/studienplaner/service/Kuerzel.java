package de.studienplaner.service;

import java.util.Locale;

/**
 * Reine Regeln für das Kürzel eines Moduls (z. B. "ZZ-ABC"). Zwei Kürzel sind gleich, wenn sie sich nur in Groß- und
 * Kleinschreibung oder in Leerzeichen unterscheiden ("SE 1" und "se1"); das Kürzel gilt pro Profil nur einmal.
 */
public final class Kuerzel {

    private Kuerzel() {
    }

    /** Das Kürzel, wie es gespeichert wird: ohne Leerzeichen am Rand; leer ergibt null (kein Kürzel). */
    public static String bereinigt(String eingabe) {
        if (eingabe == null || eingabe.isBlank()) {
            return null;
        }
        return eingabe.strip();
    }

    /** Der Vergleichswert: Großbuchstaben, alle Leerzeichen entfernt; null bei keinem Kürzel. */
    public static String normalisiert(String eingabe) {
        String text = bereinigt(eingabe);
        return text == null ? null : text.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Sind zwei Kürzel dasselbe Kürzel? Ohne Kürzel (null) ist nie etwas gleich. */
    public static boolean gleich(String a, String b) {
        String x = normalisiert(a);
        return x != null && x.equals(normalisiert(b));
    }

    /** Die Meldung, wenn das Kürzel in diesem Profil schon vergeben ist. */
    public static String doppeltMeldung(String kuerzel) {
        return Sprache.t("Ein Modul mit dem Kürzel \"" + kuerzel + "\" gibt es in diesem Profil schon. Wähle ein anderes Kürzel.",
                "A module with the code \"" + kuerzel + "\" already exists in this profile. Choose another code.");
    }
}
