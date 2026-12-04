package de.studienplaner.service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Übersetzt die Benotungs-Formulierung aus dem Modulhandbuch in einen Kurzwert (rein). Gespeichert wird
 * weiter der Originaltext; hier wird nur die Anzeige bestimmt. Verneinungen gelten zuerst: "wird nicht differenziert benotet" ist NICHT
 * "Mit Note". Unbekannter Text bleibt (gekürzt) stehen.
 */
public final class BenotungAnzeige {

    public static final String MIT_NOTE = Sprache.t("Mit Note", "Graded");
    public static final String OHNE_NOTE = Sprache.t("Ohne Note", "Ungraded");
    /** So viele Zeichen zeigt das Panel von einem unbekannten Text höchstens. */
    public static final int MAX_ZEICHEN = 40;

    public enum Art { MIT_NOTE, OHNE_NOTE, UNBEKANNT }

    /** @param kurz der Wert, den das Panel zeigt; @param original der volle Text aus dem Handbuch (als Tooltip am Wert, wenn er gekürzt ist) */
    public record Anzeige(Art art, String kurz, String original) {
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
            return new Anzeige(Art.OHNE_NOTE, OHNE_NOTE, handbuchText.strip());
        }
        if (MIT.matcher(norm).find()) {
            return new Anzeige(Art.MIT_NOTE, MIT_NOTE, handbuchText.strip());
        }
        return new Anzeige(Art.UNBEKANNT, gekuerzt(handbuchText.strip()), handbuchText.strip());
    }

    /** Höchstens {@value #MAX_ZEICHEN} Zeichen, am Wortende geschnitten; der volle Text steht als Tooltip am Wert. */
    static String gekuerzt(String text) {
        String einzeilig = text.replaceAll("\\s+", " ");
        if (einzeilig.length() <= MAX_ZEICHEN) {
            return einzeilig;
        }
        int ende = einzeilig.lastIndexOf(' ', MAX_ZEICHEN);
        return einzeilig.substring(0, ende > 10 ? ende : MAX_ZEICHEN) + "…";
    }
}
