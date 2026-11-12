package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Berechnet die Freigabetermine eines Materialplans (reine Klasse, kein Spring, kein JavaFX). Ein Modul hat drei feste Zeilen (Folien, Skript,
 * Übungsblätter) und beliebig viele eigene ("Sonstiges", zum Beispiel Praktikum); jede Zeile hat Anzahl, Wochentag und Uhrzeit. Modulweit gelten
 * erstes und letztes Datum, der Rhythmus (jede Woche oder alle 2 Wochen), die Ausfallzeiträume und die Abgabefrist der Übungsblätter. Die
 * Freigaben einer Zeile sind der erste passende Wochentag ab dem ersten Datum, dann alle 7 oder 14 Tage bis zum letzten Datum; ein Termin in
 * einem Ausfallzeitraum entfällt, die Zählung geht beim nächsten gültigen Termin weiter. Eine Zeile mit Anzahl 0 bleibt leer.
 */
public final class Materialtermine {

    public static final int MAX_ANZAHL = 60;
    public static final int STANDARD_FRIST_TAGE = 7;
    public static final int MAX_FRIST_TAGE = 90;
    /** Anzahl "leer" im Formular: so viele Termine, wie bis zum letzten Datum passen (Lauf Material-Wochen). */
    public static final int ALLE = -1;
    public static final int MAX_NAME = 30;
    public static final int MAX_SONSTIGES = 10;

    private Materialtermine() {
    }

    /** Die Art einer Zeile; nur {@link #SONSTIGES} hat einen eigenen, änderbaren Namen. */
    public enum Art {
        FOLIEN("Folien"), SKRIPT("Skript"), BLAETTER("Übungsblätter"), SONSTIGES(null);

        private final String name;

        Art(String name) {
            this.name = name;
        }

        /** Der feste Name, bei Sonstiges null. */
        public String festerName() {
            return name;
        }
    }

    /**
     * Eine Zeile des Plans. Bei den festen Arten ist der Name der feste Name (der übergebene Name wird ignoriert).
     *
     * @param anzahl 0 = die Zeile bleibt leer
     */
    public record Zeile(Art art, String name, int anzahl, DayOfWeek wochentag, LocalTime uhrzeit) {
        public Zeile {
            name = art == Art.SONSTIGES ? (name == null ? "" : name.strip()) : art.festerName();
        }

        public static Zeile fest(Art art, int anzahl, DayOfWeek wochentag, LocalTime uhrzeit) {
            return new Zeile(art, null, anzahl, wochentag, uhrzeit);
        }

        public static Zeile sonstiges(String name, int anzahl, DayOfWeek wochentag, LocalTime uhrzeit) {
            return new Zeile(Art.SONSTIGES, name, anzahl, wochentag, uhrzeit);
        }

        /** Titel des Eintrags im Kalender: "Folien 3", "Skript 2", "Blatt 4", "Praktikum 1". */
        public String titel(int nummer) {
            return (art == Art.BLAETTER ? "Blatt" : name) + " " + nummer;
        }

        /** Titel der Lerneinheit zum Eintrag: "Folien 3 durcharbeiten", "Blatt 4 bearbeiten". */
        public String lernTitel(int nummer) {
            return titel(nummer) + (art == Art.BLAETTER ? " bearbeiten" : " durcharbeiten");
        }
    }

    /**
     * @param erstes       erste Freigabe (ab diesem Tag, der Wochentag der Zeile zählt)
     * @param letztes      letzte mögliche Freigabe (einschließlich)
     * @param rhythmWochen 1 = jede Woche, 2 = alle 2 Wochen
     * @param fristTage    Tage von der Freigabe bis zur Abgabe der Übungsblätter, 1 bis {@value #MAX_FRIST_TAGE}; null oder 0 = ohne Frist (dann gilt ein
     *                     Blatt bis zur nächsten Freigabe; 0 wird zu null)
     * @param zeilen       Folien, Skript, Übungsblätter und die eigenen Zeilen
     * @param ausfall      Zeiträume ohne Freigabe
     */
    public record Eingabe(LocalDate erstes, LocalDate letztes, int rhythmWochen, Integer fristTage, List<Zeile> zeilen,
                          List<LernfreieZeit.Zeitraum> ausfall) {
        public Eingabe {
            fristTage = fristTage != null && fristTage == 0 ? null : fristTage;
            zeilen = List.copyOf(zeilen);
            ausfall = List.copyOf(ausfall);
        }

        /** Wie diese Eingabe, aber mit der tatsächlichen Zahl statt {@link #ALLE} (höchstens {@value #MAX_ANZAHL}); die einzige Stelle dieser Rechnung. */
        public Eingabe aufgeloest() {
            if (zeilen.stream().noneMatch(z -> z.anzahl() == ALLE)) {
                return this;
            }
            List<Zeile> neu = new ArrayList<>();
            for (Zeile z : zeilen) {
                neu.add(z.anzahl() == ALLE ? new Zeile(z.art(), z.name(), Math.min(MAX_ANZAHL, freigaben(this, z.wochentag()).size()), z.wochentag(), z.uhrzeit()) : z);
            }
            return new Eingabe(erstes, letztes, rhythmWochen, fristTage, neu, ausfall);
        }

        /** Die Zeile dieser festen Art, falls vorhanden. */
        public Optional<Zeile> zeile(Art art) {
            return zeilen.stream().filter(z -> z.art() == art).findFirst();
        }
    }

    /**
     * Das Ergebnis beim Lesen des Zahlenfelds der Frist.
     *
     * @param tage   1 bis {@value #MAX_FRIST_TAGE}, null = keine Frist (leer oder 0)
     * @param fehler der Satz zum Feldfehler (Text, negativ, zu groß), sonst null
     */
    public record Frist(Integer tage, String fehler) {
    }

    /** Liest das Zahlenfeld der Frist: leer oder 0 = keine Frist, 1 bis {@value #MAX_FRIST_TAGE} = Tage, alles andere ist ein Feldfehler. */
    public static Frist fristLesen(String text) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            return new Frist(null, null);
        }
        if (!t.matches("\\d{1,6}")) {
            return new Frist(null, MaterialplanText.fristFalsch(MAX_FRIST_TAGE));
        }
        int tage = Integer.parseInt(t);
        if (tage == 0) {
            return new Frist(null, null);
        }
        return tage > MAX_FRIST_TAGE ? new Frist(null, MaterialplanText.fristFalsch(MAX_FRIST_TAGE)) : new Frist(tage, null);
    }

    /** Eine Freigabe: Nummer ab 1 innerhalb ihrer Zeile; {@code abgabe} nur bei Übungsblättern mit Frist, sonst null. */
    public record Termin(Zeile zeile, int nummer, LocalDate freigabe, LocalDate abgabe) {
    }

    /** Alle gültigen Freigabetage einer Zeile im Zeitraum (ohne Ausfall), aufsteigend. */
    public static List<LocalDate> freigaben(Eingabe e, DayOfWeek wochentag) {
        List<LocalDate> tage = new ArrayList<>();
        if (e.erstes() == null || e.letztes() == null || wochentag == null || e.rhythmWochen() < 1) {
            return tage;
        }
        for (LocalDate tag = e.erstes().with(TemporalAdjusters.nextOrSame(wochentag)); !tag.isAfter(e.letztes());
             tag = tag.plusWeeks(e.rhythmWochen())) {
            if (!LernfreieZeit.enthaelt(e.ausfall(), tag)) {
                tage.add(tag);
            }
        }
        return tage;
    }

    /**
     * Wo im Formular der Fehler sitzt: {@code ANZAHL} (Anzahl der Zeile {@code zeile}), {@code KEINE_ANZAHL} (alle Anzahlen sind 0), {@code DATEN}
     * (erstes oder letztes Datum fehlt), {@code LETZTES}, {@code RHYTHMUS}, {@code NAME} und {@code WOCHENTAG} (der Zeile), {@code FRIST},
     * {@code ZU_WENIGE} (Anzahl der Zeile und letztes Datum), {@code ALLGEMEIN} (kein einzelnes Feld).
     */
    public enum Stelle { ANZAHL, KEINE_ANZAHL, DATEN, LETZTES, RHYTHMUS, NAME, WOCHENTAG, FRIST, ZU_WENIGE, ALLGEMEIN }

    /** Ein Fehler mit seiner Stelle; {@code zeile} ist der Index in {@link Eingabe#zeilen()} (-1, wenn die Stelle keine Zeile hat). */
    public record Fehler(Stelle stelle, int zeile, String text) {
    }

    /** Prüft die Eingabe; der erste Fehler als Satz, leer wenn alles passt. */
    public static Optional<String> fehler(Eingabe e) {
        return fehlerStelle(e).map(Fehler::text);
    }

    /** Wie {@link #fehler}, aber mit der Stelle, an der die Oberfläche den Fehler zeigt (roter Rand und Blase am Feld). */
    public static Optional<Fehler> fehlerStelle(Eingabe e) {
        e = e.aufgeloest();
        for (int i = 0; i < e.zeilen().size(); i++) {
            Zeile z = e.zeilen().get(i);
            if (z.anzahl() < 0 || z.anzahl() > MAX_ANZAHL) {
                return Optional.of(new Fehler(Stelle.ANZAHL, i, MaterialplanText.anzahlFalsch(MAX_ANZAHL)));
            }
        }
        if (e.zeilen().stream().noneMatch(z -> z.anzahl() > 0)) {
            return Optional.of(new Fehler(Stelle.KEINE_ANZAHL, -1, MaterialplanText.NICHTS));
        }
        if (e.erstes() == null || e.letztes() == null) {
            return Optional.of(new Fehler(Stelle.DATEN, -1, MaterialplanText.DATUM_FEHLT));
        }
        if (e.letztes().isBefore(e.erstes())) {
            return Optional.of(new Fehler(Stelle.LETZTES, -1, MaterialplanText.LETZTES_VOR_ERSTEM));
        }
        if (e.rhythmWochen() != 1 && e.rhythmWochen() != 2) {
            return Optional.of(new Fehler(Stelle.RHYTHMUS, -1, MaterialplanText.RHYTHMUS_FALSCH));
        }
        Optional<Fehler> name = namensfehler(e.zeilen());
        if (name.isPresent()) {
            return name;
        }
        for (int i = 0; i < e.zeilen().size(); i++) {
            Zeile z = e.zeilen().get(i);
            if (z.anzahl() > 0 && (z.wochentag() == null || z.uhrzeit() == null)) {
                return Optional.of(new Fehler(Stelle.WOCHENTAG, i, MaterialplanText.wochentagFehlt(z.name())));
            }
        }
        if (e.fristTage() != null && (e.fristTage() < 1 || e.fristTage() > MAX_FRIST_TAGE)) {
            return Optional.of(new Fehler(Stelle.FRIST, -1, MaterialplanText.fristFalsch(MAX_FRIST_TAGE)));
        }
        for (int i = 0; i < e.zeilen().size(); i++) {
            Zeile z = e.zeilen().get(i);
            int moeglich = freigaben(e, z.wochentag()).size();
            if (z.anzahl() > 0 && moeglich < z.anzahl()) {
                return Optional.of(new Fehler(Stelle.ZU_WENIGE, i, MaterialplanText.zuWenigeTermine(z.name(), moeglich, z.anzahl())));
            }
        }
        return Optional.empty();
    }

    /** Eigene Zeilen: Name Pflicht, höchstens {@value #MAX_NAME} Zeichen, ohne Steuerzeichen, nie doppelt und nie wie eine feste Zeile. */
    private static Optional<Fehler> namensfehler(List<Zeile> alle) {
        Set<String> gesehen = new HashSet<>();
        for (Art art : Art.values()) {
            if (art.festerName() != null) {
                gesehen.add(art.festerName().toLowerCase(Locale.ROOT));
            }
        }
        gesehen.add("blätter");
        gesehen.add("blatt");
        int eigene = 0;
        for (int i = 0; i < alle.size(); i++) {
            Zeile z = alle.get(i);
            if (z.art() != Art.SONSTIGES) {
                continue;
            }
            eigene++;
            if (z.name().isEmpty()) {
                return Optional.of(new Fehler(Stelle.NAME, i, MaterialplanText.NAME_FEHLT));
            }
            if (z.name().length() > MAX_NAME) {
                return Optional.of(new Fehler(Stelle.NAME, i, MaterialplanText.nameZuLang(MAX_NAME)));
            }
            if (z.name().chars().anyMatch(Character::isISOControl)) {
                return Optional.of(new Fehler(Stelle.NAME, i, MaterialplanText.NAME_ZEICHEN));
            }
            if (!gesehen.add(z.name().toLowerCase(Locale.ROOT))) {
                return Optional.of(new Fehler(Stelle.NAME, i, MaterialplanText.nameDoppelt(z.name())));
            }
        }
        return eigene > MAX_SONSTIGES ? Optional.of(new Fehler(Stelle.ALLGEMEIN, -1, MaterialplanText.zuVieleZeilen(MAX_SONSTIGES))) : Optional.empty();
    }

    /**
     * Die Termine aller nicht leeren Zeilen, nach Freigabe und dann nach Reihenfolge der Zeilen sortiert; wirft
     * {@link IllegalArgumentException} mit dem Satz von {@link #fehler}, wenn die Eingabe nicht passt.
     */
    public static List<Termin> berechne(Eingabe eingabe) {
        Eingabe e = eingabe.aufgeloest();
        fehler(e).ifPresent(satz -> {
            throw new IllegalArgumentException(satz);
        });
        List<Termin> termine = new ArrayList<>();
        for (Zeile z : e.zeilen()) {
            List<LocalDate> tage = freigaben(e, z.wochentag());
            for (int i = 0; i < z.anzahl(); i++) {
                LocalDate abgabe = z.art() == Art.BLAETTER && e.fristTage() != null ? tage.get(i).plusDays(e.fristTage()) : null;
                termine.add(new Termin(z, i + 1, tage.get(i), abgabe));
            }
        }
        termine.sort(Comparator.comparing(Termin::freigabe));
        return termine;
    }
}
