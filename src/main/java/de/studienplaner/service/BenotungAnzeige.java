package de.studienplaner.service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Übersetzt die Benotungs-Formulierung aus dem Modulhandbuch in einen Kurzwert und eine einfache Erklärung (rein). Gespeichert wird
 * weiter der Originaltext; hier wird nur die Anzeige bestimmt. Verneinungen gelten zuerst: "wird nicht differenziert benotet" ist NICHT
 * "Mit Note". Unbekannter Text bleibt (gekürzt) stehen.
 */
public final class BenotungAnzeige {

    public static final String MIT_NOTE = "Mit Note";
    public static final String OHNE_NOTE = "Ohne Note";
    public static final String ERKLAERUNG_MIT_NOTE =
            "Die Prüfung bekommt eine Note von 1,0 bis 5,0. Die Note zählt für deine Gesamtnote.";
    public static final String ERKLAERUNG_OHNE_NOTE =
            "Du bekommst nur „bestanden“ oder „nicht bestanden“. Das fließt nicht in deine Gesamtnote ein.";
    public static final String ERKLAERUNG_UNBEKANNT = "So steht es im Modulhandbuch.";
    /** So viele Zeichen zeigt das Panel von einem unbekannten Text höchstens. */
    public static final int MAX_ZEICHEN = 40;

    public enum Art { MIT_NOTE, OHNE_NOTE, UNBEKANNT }

    /** @param kurz der Wert, den das Panel zeigt; @param erklaerung der Text hinter dem "?" */
    public record Anzeige(Art art, String kurz, String erklaerung) {
    }

    private static final Pattern OHNE = Pattern.compile(
            "unbenotet|nicht\\s+(\\w+\\s+){0,3}benotet|undifferenziert|ohne\\s+note|\\bnur\\s+bestanden|nicht\\s+benotbar"
                    + "|bestanden\\s*(/|oder|bzw\\.?)\\s*nicht\\s+bestanden|bestanden\\s*/\\s*durchgefallen");
    private static final Pattern MIT = Pattern.compile("\\bbenotet\\b|mit\\s+note|differenziert\\s+benotet|\\bdifferenziert\\b");

    private BenotungAnzeige() {
    }

    /** @return die Anzeige; null, wenn nichts eingetragen ist */
    public static Anzeige von(String handbuchText) {
        if (handbuchText == null || handbuchText.isBlank()) {
            return null;
        }
        String norm = handbuchText.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}/.\\s]", " ").replaceAll("\\s+", " ").strip();
        if (OHNE.matcher(norm).find()) {
            return new Anzeige(Art.OHNE_NOTE, OHNE_NOTE, ERKLAERUNG_OHNE_NOTE);
        }
        if (MIT.matcher(norm).find()) {
            return new Anzeige(Art.MIT_NOTE, MIT_NOTE, ERKLAERUNG_MIT_NOTE);
        }
        return new Anzeige(Art.UNBEKANNT, gekuerzt(handbuchText.strip()), ERKLAERUNG_UNBEKANNT);
    }

    /** Höchstens {@value #MAX_ZEICHEN} Zeichen, am Wortende geschnitten; der volle Text steht hinter dem "?". */
    static String gekuerzt(String text) {
        String einzeilig = text.replaceAll("\\s+", " ");
        if (einzeilig.length() <= MAX_ZEICHEN) {
            return einzeilig;
        }
        int ende = einzeilig.lastIndexOf(' ', MAX_ZEICHEN);
        return einzeilig.substring(0, ende > 10 ? ende : MAX_ZEICHEN) + "…";
    }
}
