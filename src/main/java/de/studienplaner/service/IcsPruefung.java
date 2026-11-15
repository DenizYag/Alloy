package de.studienplaner.service;

import java.util.List;
import java.util.Locale;

/**
 * Die EINE Stelle, die entscheidet, ob ein Stine-Termin eine Prüfung ist (rein). Die Stichwörter stehen hier und sind leicht zu ändern; sie werden im Titel und
 * in CATEGORIES gesucht (ohne Groß- und Kleinschreibung). Im Zweifel wird der Termin als Prüfung gezeigt (Haken aus), nie still eingetragen.
 */
public final class IcsPruefung {

    private IcsPruefung() {
    }

    public static final List<String> STICHWOERTER = List.of("klausur", "prüfung", "pruefung", "nachklausur", "modulprüfung", "examen");

    public static boolean istPruefung(String titel, String kategorien) {
        String text = ((titel == null ? "" : titel) + " " + (kategorien == null ? "" : kategorien)).toLowerCase(Locale.ROOT);
        return STICHWOERTER.stream().anyMatch(text::contains);
    }
}
