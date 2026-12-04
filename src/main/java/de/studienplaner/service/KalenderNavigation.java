package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Reine Navigationslogik des Kalenders (ohne JavaFX): Schritte, Wochenstart, Titel, Kalenderwoche. */
public final class KalenderNavigation {

    /** Die Zeitansichten des Kalenders (die Tabelle "Einträge" gehört nicht dazu). */
    public enum Ansicht { TAG, WOCHE, MONAT }

    public static final LocalDate FRUEHESTES_DATUM = LocalDate.of(2000, 1, 1);
    public static final LocalDate SPAETESTES_DATUM = LocalDate.of(2100, 12, 31);

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");

    private KalenderNavigation() {
    }

    /**
     * Ein Schritt vor oder zurück: Tag +-1 Tag, Woche +-7 Tage, Monat +-1 Monat (am Monatsende wird der
     * Tag gekürzt: 31.01. + 1 Monat = 28.02.). Das Ergebnis bleibt zwischen 2000 und 2100.
     *
     * @param richtung +1 oder -1
     */
    public static LocalDate verschieben(LocalDate datum, Ansicht ansicht, int richtung) {
        LocalDate neu = switch (ansicht) {
            case TAG -> datum.plusDays(richtung);
            case WOCHE -> datum.plusDays(7L * richtung);
            case MONAT -> datum.plusMonths(richtung);
        };
        return begrenzen(neu);
    }

    /** Hält ein Datum im Bereich 01.01.2000 bis 31.12.2100. */
    public static LocalDate begrenzen(LocalDate datum) {
        if (datum.isBefore(FRUEHESTES_DATUM)) {
            return FRUEHESTES_DATUM;
        }
        return datum.isAfter(SPAETESTES_DATUM) ? SPAETESTES_DATUM : datum;
    }

    /** Montag der Woche, in der das Datum liegt. */
    public static LocalDate wochenStart(LocalDate datum) {
        return datum.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** ISO-Kalenderwoche (Woche 1 enthält den ersten Donnerstag des Jahres). */
    public static int kalenderwoche(LocalDate datum) {
        return datum.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /**
     * Titel über der Ansicht: Tag "Donnerstag, 15.10.2026", Woche "KW 42 · 12.10.–18.10.2026",
     * Monat "Oktober 2026".
     */
    public static String titel(LocalDate datum, Ansicht ansicht) {
        return switch (ansicht) {
            case TAG -> datum.getDayOfWeek().getDisplayName(TextStyle.FULL, Sprache.locale()) + ", "
                    + DATUM.format(datum);
            case WOCHE -> {
                LocalDate montag = wochenStart(datum);
                yield Sprache.t("KW ", "Wk ") + kalenderwoche(datum) + " · " + TAG_MONAT.format(montag) + " – "
                        + DATUM.format(montag.plusDays(6));
            }
            case MONAT -> datum.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Sprache.locale()) + " "
                    + datum.getYear();
        };
    }
}
