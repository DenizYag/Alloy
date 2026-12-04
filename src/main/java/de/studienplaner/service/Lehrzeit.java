package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ein regelmäßiger Termin einer Lehrveranstaltung (rein): Wochentag, Uhrzeit von bis, erster und letzter Tag, wöchentlich oder 14-täglich. Die
 * einzelnen Termine lassen Feiertage und die Weihnachtspause aus ({@link Vorlesungsfrei}).
 *
 * @param intervallWochen 1 = wöchentlich, 2 = 14-täglich
 */
public record Lehrzeit(DayOfWeek wochentag, LocalTime von, LocalTime bis, LocalDate start, LocalDate ende, int intervallWochen) {

    public Lehrzeit {
        if (wochentag == null || von == null || bis == null) {
            throw new IllegalArgumentException(Sprache.t("Wochentag und Uhrzeit fehlen.", "Weekday and time are missing."));
        }
        if (!bis.isAfter(von)) {
            throw new IllegalArgumentException(Sprache.t("Das Ende liegt nicht nach dem Beginn.", "The end is not after the start."));
        }
        intervallWochen = intervallWochen == 2 ? 2 : 1;
    }

    /** Ohne Zeitraum (Vorlesung von Hand): gilt für das ganze Semester, das der Aufrufer vorgibt. */
    public static Lehrzeit woechentlich(DayOfWeek tag, LocalTime von, LocalTime bis) {
        return new Lehrzeit(tag, von, bis, null, null, 1);
    }

    public int minuten() {
        return (int) java.time.Duration.between(von, bis).toMinutes();
    }

    /** Die einzelnen Termine von {@code start} bis {@code ende} (ohne Zeitraum: leer), ohne vorlesungsfreie Tage. */
    public List<LocalDate> termine() {
        List<LocalDate> tage = new ArrayList<>();
        if (start == null || ende == null) {
            return tage;
        }
        LocalDate tag = start;
        while (tag.getDayOfWeek() != wochentag) {
            tag = tag.plusDays(1);
        }
        for (; !tag.isAfter(ende); tag = tag.plusWeeks(intervallWochen)) {
            if (!Vorlesungsfrei.istFrei(tag)) {
                tage.add(tag);
            }
        }
        return tage;
    }

    /** Liegen die Uhrzeiten am selben Wochentag übereinander (ohne Berührung: 10 bis 12 und 12 bis 14 überschneiden sich nicht)? */
    public boolean zeitGleich(Lehrzeit andere) {
        return wochentag == andere.wochentag && von.isBefore(andere.bis) && andere.von.isBefore(bis);
    }

    /**
     * Überschneiden sich zwei Termine wirklich? Gleicher Wochentag, überlappende Uhrzeit und mindestens ein gemeinsamer Tag; ohne Zeitraum zählt
     * jede Woche.
     */
    public boolean ueberschneidet(Lehrzeit andere) {
        if (!zeitGleich(andere)) {
            return false;
        }
        if (start == null || ende == null || andere.start == null || andere.ende == null) {
            return true;
        }
        if (intervallWochen == 1 && andere.intervallWochen == 1) {
            return !start.isAfter(andere.ende) && !andere.start.isAfter(ende);
        }
        Set<LocalDate> meine = new HashSet<>(termine());
        return andere.termine().stream().anyMatch(meine::contains);
    }
}
