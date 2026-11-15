package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gruppiert und summiert die Einsätze für das PDF (rein): je Job ein Abschnitt, darin Monate, darin Wochen (Montag bis Sonntag;
 * am Monatswechsel wird eine Woche geteilt, damit die Monatssummen aufgehen). Es gibt nur EINE Rechenregel: die Minuten eines
 * Einsatzes kommen schon aus {@link ArbeitRechnung#minuten}, hier wird nur addiert (Ausgefallene sind vorher entfernt).
 */
public final class ArbeitsstundenSummen {

    /** Summe aus Arbeitsminuten, Wegminuten und Anzahl der Einsätze. */
    public record Summe(int minuten, int wegMinuten, int anzahl) {
        static final Summe LEER = new Summe(0, 0, 0);

        Summe plus(ArbeitsstundenEinsatz e) {
            return new Summe(minuten + e.minuten(), wegMinuten + e.wegMinuten(), anzahl + 1);
        }

        Summe plus(Summe s) {
            return new Summe(minuten + s.minuten, wegMinuten + s.wegMinuten, anzahl + s.anzahl);
        }

        /** Arbeitszeit plus Wegzeit. */
        public int mitWeg() {
            return minuten + wegMinuten;
        }
    }

    public record Woche(int kalenderwoche, LocalDate von, LocalDate bis, List<ArbeitsstundenEinsatz> einsaetze, Summe summe) {
    }

    public record Monat(YearMonth monat, List<Woche> wochen, Summe summe) {
    }

    /** @param job Name des Jobs; null bei einem einzelnen Job (kein Abschnittskopf) */
    public record Abschnitt(String job, List<Monat> monate, Summe summe) {
    }

    private ArbeitsstundenSummen() {
    }

    /**
     * @param jeJob true bei "Alle Jobs": ein Abschnitt je Job (nach Name, "Ohne Job-Profil" zuletzt); false: ein Abschnitt
     *              ohne Kopf
     */
    public static List<Abschnitt> gruppieren(List<ArbeitsstundenEinsatz> einsaetze, boolean jeJob) {
        List<Abschnitt> ergebnis = new ArrayList<>();
        if (!jeJob) {
            if (!einsaetze.isEmpty()) {
                ergebnis.add(abschnitt(null, einsaetze));
            }
            return ergebnis;
        }
        Map<String, List<ArbeitsstundenEinsatz>> jeName = new TreeMap<>(
                Comparator.comparing((String n) -> ArbeitsstundenEinsatz.OHNE_JOB.equals(n))
                        .thenComparing(String.CASE_INSENSITIVE_ORDER).thenComparing(Comparator.naturalOrder()));
        for (ArbeitsstundenEinsatz e : einsaetze) {
            jeName.computeIfAbsent(e.job(), k -> new ArrayList<>()).add(e);
        }
        jeName.forEach((name, liste) -> ergebnis.add(abschnitt(name, liste)));
        return ergebnis;
    }

    /** Die Gesamtsumme über alle Abschnitte. */
    public static Summe gesamt(List<Abschnitt> abschnitte) {
        Summe summe = Summe.LEER;
        for (Abschnitt a : abschnitte) {
            summe = summe.plus(a.summe());
        }
        return summe;
    }

    private static Abschnitt abschnitt(String job, List<ArbeitsstundenEinsatz> einsaetze) {
        List<ArbeitsstundenEinsatz> sortiert = einsaetze.stream()
                .sorted(Comparator.comparing(ArbeitsstundenEinsatz::datum)
                        .thenComparing(ArbeitsstundenEinsatz::beginn, Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
        Map<YearMonth, Map<LocalDate, List<ArbeitsstundenEinsatz>>> baum = new TreeMap<>();
        for (ArbeitsstundenEinsatz e : sortiert) {
            LocalDate montag = e.datum().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            baum.computeIfAbsent(YearMonth.from(e.datum()), k -> new TreeMap<>())
                    .computeIfAbsent(montag, k -> new ArrayList<>()).add(e);
        }
        List<Monat> monate = new ArrayList<>();
        Summe gesamt = Summe.LEER;
        for (Map.Entry<YearMonth, Map<LocalDate, List<ArbeitsstundenEinsatz>>> monat : baum.entrySet()) {
            List<Woche> wochen = new ArrayList<>();
            Summe monatsSumme = Summe.LEER;
            for (Map.Entry<LocalDate, List<ArbeitsstundenEinsatz>> woche : monat.getValue().entrySet()) {
                Summe wochenSumme = Summe.LEER;
                for (ArbeitsstundenEinsatz e : woche.getValue()) {
                    wochenSumme = wochenSumme.plus(e);
                }
                LocalDate von = woche.getKey().isBefore(monat.getKey().atDay(1)) ? monat.getKey().atDay(1) : woche.getKey();
                LocalDate sonntag = woche.getKey().plusDays(6);
                LocalDate bis = sonntag.isAfter(monat.getKey().atEndOfMonth()) ? monat.getKey().atEndOfMonth() : sonntag;
                wochen.add(new Woche(woche.getKey().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), von, bis, woche.getValue(), wochenSumme));
                monatsSumme = monatsSumme.plus(wochenSumme);
            }
            monate.add(new Monat(monat.getKey(), wochen, monatsSumme));
            gesamt = gesamt.plus(monatsSumme);
        }
        return new Abschnitt(job, monate, gesamt);
    }
}
