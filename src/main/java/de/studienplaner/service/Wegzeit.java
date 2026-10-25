package de.studienplaner.service;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Der Weg zur Arbeit in Minuten (rein; EINE Stelle für Service und Formular): freiwillig, die Auswahl geht von 0 bis 120 in
 * 5er-Schritten. Negative Werte und Werte über 240 sind unmöglich und werden nicht gespeichert; über 120 ist ungewöhnlich (Hinweis
 * vorher). Davor und nach einem Einsatz plant der Lernplaner keine Lerneinheit: Der Abstand ist der größere von Mindestabstand und Weg.
 */
public final class Wegzeit {

    public static final int HOECHSTENS = 240;
    public static final int UNGEWOEHNLICH_AB = 120;

    public static final String BESCHRIFTUNG = "Weg zur Arbeit";
    public static final String ERKLAERUNG = "So lange brauchst du für den Weg. Davor und danach plant der Lernplaner keine Lerneinheit.";
    public static final String FEHLER = "Der Weg zur Arbeit muss zwischen 0 und " + HOECHSTENS + " Minuten liegen.";
    public static final String HINWEIS = "Das sind mehr als " + UNGEWOEHNLICH_AB + " Minuten für den Weg. Prüfe den Wert.";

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
