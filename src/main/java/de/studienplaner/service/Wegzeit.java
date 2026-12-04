package de.studienplaner.service;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Der Weg zur Arbeit in Minuten (rein; EINE Stelle für Service und Formular): freiwillig, die Auswahl geht von 0 bis 120 in
 * 5er-Schritten. Negative Werte und Werte über 240 sind unmöglich und werden nicht gespeichert; über 120 ist ungewöhnlich (Hinweis
 * vorher). Davor und nach einem Einsatz plant der Lernplaner keine Lerneinheit: Der Abstand ist der größere von 60 Minuten und Weg.
 */
public final class Wegzeit {

    public static final int HOECHSTENS = 240;
    public static final int UNGEWOEHNLICH_AB = 120;

    public static final String BESCHRIFTUNG = Sprache.t("Weg zur Arbeit", "Commute to work");
    public static final String ERKLAERUNG = Sprache.t("So lange brauchst du für den Weg. Davor und danach plant der Lern-Planer keine Lerneinheit.",
            "This is how long you need to get there. The study planner schedules no study session before or after.");
    public static final String FEHLER = Sprache.englisch() ? "The commute must be between 0 and " + HOECHSTENS + " minutes."
            : "Der Weg zur Arbeit muss zwischen 0 und " + HOECHSTENS + " Minuten liegen.";
    public static final String HINWEIS = Sprache.englisch() ? "That is more than " + UNGEWOEHNLICH_AB + " minutes for the commute. Check the value."
            : "Das sind mehr als " + UNGEWOEHNLICH_AB + " Minuten für den Weg. Prüfe den Wert.";

    public enum Art { OK, UNMOEGLICH, UNGEWOEHNLICH }

    private Wegzeit() {
    }

    /** Die Werte der Auswahl: 0, 5, 10 bis 120. */
    public static List<Integer> auswahl() {
        return IntStream.rangeClosed(0, UNGEWOEHNLICH_AB / 5).map(i -> i * 5).boxed().toList();
    }

    /** null (nicht angegeben) ist erlaubt. */
    public static Art pruefe(Integer minuten) {
        if (minuten == null) {
            return Art.OK;
        }
        if (minuten < 0 || minuten > HOECHSTENS) {
            return Art.UNMOEGLICH;
        }
        return minuten > UNGEWOEHNLICH_AB ? Art.UNGEWOEHNLICH : Art.OK;
    }

    /** "45 min" für die Auswahl. */
    public static String text(int minuten) {
        return minuten + " min";
    }
}
