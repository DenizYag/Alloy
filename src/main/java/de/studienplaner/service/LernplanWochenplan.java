package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

/**
 * Rechnen und Texte für die Wochenansicht des Lernplans (rein): Montag einer Woche, Titel "KW 46, 09.–15.11.", die Einheiten eines
 * Tages, die Minuten einer Woche und die Grenzen, bis zu denen man blättern kann.
 */
public final class LernplanWochenplan {

    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.");

    private LernplanWochenplan() {
    }

    public static LocalDate montag(LocalDate tag) {
        return tag.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** "KW 46, 09.–15.11." bzw. über einen Monatswechsel "KW 49, 30.11.–06.12.". */
    public static String titel(LocalDate montag) {
        LocalDate sonntag = montag.plusDays(6);
        String von = montag.getMonth() == sonntag.getMonth() ? montag.format(TAG) : montag.format(TAG_MONAT);
        return "KW " + montag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + ", " + von + "–" + sonntag.format(TAG_MONAT);
    }

    public static List<Einheit> einheitenAm(List<Einheit> einheiten, LocalDate tag) {
        return einheiten.stream().filter(e -> e.datum().equals(tag)).sorted(Comparator.comparingInt(Einheit::startMinute)).toList();
    }

    /** Alle Minuten der Einheiten in der Woche ab {@code montag}. */
    public static int minutenInWoche(List<Einheit> einheiten, LocalDate montag) {
        LocalDate ende = montag.plusDays(6);
        return einheiten.stream().filter(e -> !e.datum().isBefore(montag) && !e.datum().isAfter(ende))
                .mapToInt(Einheit::dauerMinuten).sum();
    }

    /** Die erste Woche: die Woche des Planstarts (nie vor heute). */
    public static LocalDate ersteWoche(LocalDate planStart, LocalDate heute) {
        return montag(planStart.isBefore(heute) ? heute : planStart);
    }

    /** Die letzte Woche, in die man blättern kann: die mit der letzten Einheit oder Prüfung (mindestens die erste). */
    public static LocalDate letzteWoche(LocalDate erste, List<Einheit> einheiten, List<ModulErgebnis> module) {
        LocalDate letzter = erste;
        for (Einheit e : einheiten) {
            letzter = e.datum().isAfter(letzter) ? e.datum() : letzter;
        }
        for (ModulErgebnis m : module) {
            if (m.pruefung() != null && m.pruefung().isAfter(letzter)) {
                letzter = m.pruefung();
            }
        }
        return montag(letzter);
    }

    /** Stunden als Zahl: ganz, sonst mit einer Nachkommastelle ("12", "1,5"). */
    public static String stundenZahl(long minuten) {
        double stunden = minuten / 60.0;
        return stunden == Math.rint(stunden) ? String.valueOf((long) stunden) : String.format(java.util.Locale.GERMAN, "%.1f", stunden);
    }

    /** "12 h", "1,5 h" */
    public static String stundenText(int minuten) {
        return stundenZahl(minuten) + " h";
    }
}
