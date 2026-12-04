package de.studienplaner.service;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Runde 13c: der Inhalt jeder Rückfrage. Der Titel ist die Frage selbst ("Modul BDB löschen?"), darunter stehen höchstens drei
 * kurze Punkte; ein Punkt kann eine Zahl tragen, die als Badge hervorgehoben wird ("● 55 offene Lerneinheiten"), oder leise (grau)
 * sein ("Erledigte bleiben im Kalender."). Reine Daten ohne JavaFX; gezeichnet wird in {@code Formularbausteine}.
 */
public record DialogFrage(String titel, List<Punkt> punkte) {

    public static final int HOECHSTENS = 3;

    /** Ein Punkt; {@code zahl} null = ohne Badge; {@code leise} = grauer Nachsatz ohne Punkt. */
    public record Punkt(String zahl, String text, boolean leise) {
    }

    public DialogFrage {
        Objects.requireNonNull(titel, "titel");
        punkte = punkte.stream().filter(Objects::nonNull).toList(); // weggelassene Punkte (null) zählen nicht
        if (punkte.size() > HOECHSTENS) {
            throw new IllegalArgumentException(Sprache.t("Höchstens " + HOECHSTENS + " Punkte je Rückfrage", "At most " + HOECHSTENS + " points per confirmation"));
        }
    }

    /** Frage mit Punkten; null-Punkte (siehe {@link #zahl}, {@link #punkt}, {@link #leise}) fallen weg. */
    public static DialogFrage von(String titel, Punkt... punkte) {
        return new DialogFrage(titel, Arrays.asList(punkte));
    }

    /**
     * Frage mit einem kurzen Text darunter: jeder Absatz (getrennt durch eine Leerzeile) wird ein leiser Punkt, eine Liste mit
     * einfachen Zeilenumbrüchen bleibt ein Punkt; leer = nur die Frage.
     */
    public static DialogFrage kurz(String titel, String text) {
        if (text == null || text.isBlank()) {
            return von(titel);
        }
        List<String> zeilen = Arrays.stream(text.split("\n\\s*\n")).map(String::strip).filter(z -> !z.isEmpty()).toList();
        if (zeilen.size() > HOECHSTENS) { // nie abstürzen: der Rest hängt am letzten Punkt
            zeilen = List.of(zeilen.get(0), zeilen.get(1), String.join("\n", zeilen.subList(2, zeilen.size())));
        }
        return new DialogFrage(titel, zeilen.stream().map(DialogFrage::leise).toList());
    }

    /** Zahl als Badge vor dem Text; bei 0 oder weniger fällt der Punkt weg (null). */
    public static Punkt zahl(long anzahl, String einzahl, String mehrzahl) {
        return anzahl <= 0 ? null : new Punkt(String.valueOf(anzahl), anzahl == 1 ? einzahl : mehrzahl, false);
    }

    /** Punkt ohne Zahl; leer fällt weg. */
    public static Punkt punkt(String text) {
        return text == null || text.isBlank() ? null : new Punkt(null, text, false);
    }

    /** Grauer Nachsatz; leer fällt weg. */
    public static Punkt leise(String text) {
        return text == null || text.isBlank() ? null : new Punkt(null, text, true);
    }

    /** Alle Punkte als Text, je Punkt eine Zeile (für Tests und Rückfragen ohne Fenster). */
    public String text() {
        return punkte.stream().map(p -> p.zahl() == null ? p.text() : p.zahl() + " " + p.text()).collect(Collectors.joining("\n"));
    }
}
