package de.studienplaner.service;

import java.util.Locale;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Runde 17: die Sprache der App, Deutsch (Standard) oder Englisch. Sie wird EINMAL festgelegt und gilt bis zum Neustart, deshalb
 * dürfen alle Texte {@code static final} bleiben: {@code public static final String SPEICHERN = Sprache.t("Speichern", "Save");}.
 * <p>
 * Warum keine {@link Option} in der Datenbank? Die Sprache muss feststehen, bevor Spring startet und bevor die erste Text-Klasse
 * geladen wird; deshalb liegt die Wahl in den Java-Preferences (unter Windows in der Registry des Benutzers), nicht in der DB.
 * <p>
 * Quelle: Systemeigenschaft {@code -Dsprache=de|en} (Tests, Screenshots) vor der gespeicherten Wahl, sonst Deutsch.
 */
public final class Sprache {

    static final String SCHLUESSEL = "sprache";
    private static final String KNOTEN = "alloy";

    /** null = noch nicht festgelegt; danach unveränderlich. */
    private static Boolean englisch;

    private Sprache() {
    }

    /** Ganz am Anfang von {@code Launcher.main}: Systemeigenschaft, sonst gespeicherte Wahl, sonst Deutsch. */
    public static synchronized void beimStartFestlegen() {
        if (englisch == null) {
            englisch = istEnglisch(System.getProperty(SCHLUESSEL), gespeichert());
        }
    }

    /**
     * Ob die App Englisch spricht. Lief der Launcher nicht (Tests), zählt nur die Systemeigenschaft: So bleiben Tests deutsch,
     * auch wenn auf diesem Rechner in der App Englisch gewählt ist.
     */
    public static synchronized boolean englisch() {
        if (englisch == null) {
            englisch = istEnglisch(System.getProperty(SCHLUESSEL), null);
        }
        return englisch;
    }

    /** Der Text in der geltenden Sprache. */
    public static String t(String deutsch, String englisch) {
        return englisch() ? englisch : deutsch;
    }

    /** Für Datums-, Monats- und Wochentagsnamen. */
    public static Locale locale() {
        return englisch() ? Locale.ENGLISH : Locale.GERMAN;
    }

    /** Die gespeicherte Wahl ("de" oder "en") für den Umschalter in den Einstellungen; gilt erst nach dem Neustart. */
    public static String gespeichert() {
        try {
            return "en".equals(knoten().get(SCHLUESSEL, "de")) ? "en" : "de";
        } catch (RuntimeException e) {
            return "de"; // Preferences nicht lesbar: Standard
        }
    }

    /** Speichert die Wahl für den nächsten Start; false, wenn das nicht ging. */
    public static boolean merken(boolean englisch) {
        try {
            Preferences knoten = knoten();
            knoten.put(SCHLUESSEL, englisch ? "en" : "de");
            knoten.flush();
            return true;
        } catch (BackingStoreException | RuntimeException e) {
            return false;
        }
    }

    /** Die eine Regel: Die Systemeigenschaft hat Vorrang, dann die gespeicherte Wahl; nur "en" ist Englisch. */
    static boolean istEnglisch(String system, String gespeichert) {
        return "en".equals(system != null ? system : gespeichert);
    }

    private static Preferences knoten() {
        return Preferences.userRoot().node(KNOTEN);
    }
}
