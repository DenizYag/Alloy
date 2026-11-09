package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Berechnet die Freigabetermine eines Materialplans (reine Klasse, kein Spring, kein JavaFX). Freigaben sind der erste passende Wochentag ab dem
 * ersten Datum, dann alle 7 oder 14 Tage bis zum letzten Datum. Ein Termin in einem Ausfallzeitraum (Feiertage, vorlesungsfreie Zeit) entfällt, die
 * Zählung geht beim nächsten gültigen Termin weiter. Folien 1 bis n und Blatt 1 bis m nehmen die ersten Freigaben (beide Arten teilen sie).
 */
public final class Materialtermine {

    public static final int MAX_ANZAHL = 60;
    public static final int STANDARD_FRIST_TAGE = 7;
    public static final int MAX_FRIST_TAGE = 60;

    private Materialtermine() {
    }

    /**
     * @param folien       Anzahl Foliensätze (0 bis {@value #MAX_ANZAHL})
     * @param blaetter     Anzahl Übungsblätter (0 bis {@value #MAX_ANZAHL})
     * @param erstes       erste Freigabe (ab diesem Tag, der Wochentag zählt)
     * @param letztes      letzte mögliche Freigabe (einschließlich)
     * @param rhythmWochen 1 = jede Woche, 2 = alle 2 Wochen
     * @param fristTage    Tage von der Freigabe bis zur Abgabe der Blätter
     * @param ausfall      Zeiträume ohne Freigabe
     */
    public record Eingabe(int folien, int blaetter, LocalDate erstes, LocalDate letztes, DayOfWeek wochentag, LocalTime uhrzeit,
                          int rhythmWochen, int fristTage, List<LernfreieZeit.Zeitraum> ausfall) {
    }

    /** Eine Freigabe: Nummer ab 1; {@code folie} und {@code blatt} sagen, was an diesem Termin erscheint. */
    public record Termin(int nummer, LocalDate freigabe, LocalDate abgabe, boolean folie, boolean blatt) {
    }

    /** Alle gültigen Freigabetage im Zeitraum (ohne Ausfall), aufsteigend. */
    public static List<LocalDate> freigaben(Eingabe e) {
        List<LocalDate> tage = new ArrayList<>();
        if (e.erstes() == null || e.letztes() == null || e.wochentag() == null || e.rhythmWochen() < 1) {
            return tage;
        }
        for (LocalDate tag = e.erstes().with(TemporalAdjusters.nextOrSame(e.wochentag())); !tag.isAfter(e.letztes());
             tag = tag.plusWeeks(e.rhythmWochen())) {
            if (!LernfreieZeit.enthaelt(e.ausfall(), tag)) {
                tage.add(tag);
            }
        }
        return tage;
    }

    /** Prüft die Eingabe; der erste Fehler als Satz, leer wenn alles passt. */
    public static Optional<String> fehler(Eingabe e) {
        if (e.folien() < 0 || e.blaetter() < 0 || e.folien() > MAX_ANZAHL || e.blaetter() > MAX_ANZAHL) {
            return Optional.of(MaterialplanText.anzahlFalsch(MAX_ANZAHL));
        }
        if (e.folien() == 0 && e.blaetter() == 0) {
            return Optional.of(MaterialplanText.NICHTS);
        }
        if (e.erstes() == null || e.letztes() == null) {
            return Optional.of(MaterialplanText.DATUM_FEHLT);
        }
        if (e.letztes().isBefore(e.erstes())) {
            return Optional.of(MaterialplanText.LETZTES_VOR_ERSTEM);
        }
        if (e.wochentag() == null || e.uhrzeit() == null) {
            return Optional.of(MaterialplanText.WOCHENTAG_FEHLT);
        }
        if (e.rhythmWochen() != 1 && e.rhythmWochen() != 2) {
            return Optional.of(MaterialplanText.RHYTHMUS_FALSCH);
        }
        if (e.fristTage() < 1 || e.fristTage() > MAX_FRIST_TAGE) {
            return Optional.of(MaterialplanText.fristFalsch(MAX_FRIST_TAGE));
        }
        int noetig = Math.max(e.folien(), e.blaetter());
        int moeglich = freigaben(e).size();
        if (moeglich < noetig) {
            return Optional.of(MaterialplanText.zuWenigeTermine(moeglich, noetig));
        }
        return Optional.empty();
    }

    /** Die Termine; wirft {@link IllegalArgumentException} mit dem Satz von {@link #fehler}, wenn die Eingabe nicht passt. */
    public static List<Termin> berechne(Eingabe e) {
        fehler(e).ifPresent(satz -> {
            throw new IllegalArgumentException(satz);
        });
        List<LocalDate> tage = freigaben(e);
        int noetig = Math.max(e.folien(), e.blaetter());
        List<Termin> termine = new ArrayList<>();
        for (int i = 0; i < noetig; i++) {
            LocalDate freigabe = tage.get(i);
            termine.add(new Termin(i + 1, freigabe, freigabe.plusDays(e.fristTage()), i < e.folien(), i < e.blaetter()));
        }
        return termine;
    }
}
