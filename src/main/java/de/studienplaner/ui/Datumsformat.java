package de.studienplaner.ui;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Anzeige und Eingabe von Klausurterminen: Datum immer dd.MM.yyyy, Uhrzeit HH:mm.
 * Nur Format, keine Regeln (die stehen im KlausurService).
 */
final class Datumsformat {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    // Eingabe auch ohne führende Nullen ("5.2.2027").
    private static final DateTimeFormatter DATUM_EINGABE = DateTimeFormatter.ofPattern("d.M.uuuu");
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter UHRZEIT_EINGABE = DateTimeFormatter.ofPattern("H:mm");

    private Datumsformat() {
    }

    static String datum(LocalDate datum) {
        return datum == null ? "" : datum.format(DATUM);
    }

    static String uhrzeit(LocalTime uhrzeit) {
        return uhrzeit == null ? "" : uhrzeit.format(UHRZEIT);
    }

    /** "12.02.2027 10:00", ohne Uhrzeit nur das Datum, ohne Datum "–". */
    static String termin(LocalDate datum, LocalTime uhrzeit) {
        if (datum == null) {
            return "–";
        }
        return uhrzeit == null ? datum(datum) : datum(datum) + " " + uhrzeit(uhrzeit);
    }

    /** Kurzer Wochentag: "Mo", "Di", ... */
    static String wochentag(LocalDate datum) {
        DayOfWeek tag = datum.getDayOfWeek();
        return switch (tag) {
            case MONDAY -> "Mo";
            case TUESDAY -> "Di";
            case WEDNESDAY -> "Mi";
            case THURSDAY -> "Do";
            case FRIDAY -> "Fr";
            case SATURDAY -> "Sa";
            case SUNDAY -> "So";
        };
    }

    /** "Mo, 12.02.2027" */
    static String datumMitWochentag(LocalDate datum) {
        return datum == null ? "" : wochentag(datum) + ", " + datum(datum);
    }

    /** Leerer Text ergibt null; ein ungültiger Text wirft IllegalArgumentException. */
    static LocalDate datumLesen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.strip(), DATUM_EINGABE);
        } catch (DateTimeParseException fehler) {
            throw new IllegalArgumentException("Das Datum ist ungültig. Format: TT.MM.JJJJ.");
        }
    }

    /** Leerer Text ergibt null; ein ungültiger Text wirft IllegalArgumentException. */
    static LocalTime uhrzeitLesen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(text.strip(), UHRZEIT_EINGABE);
        } catch (DateTimeParseException fehler) {
            throw new IllegalArgumentException("Die Uhrzeit ist ungültig.");
        }
    }
}
