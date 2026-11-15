package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ArbeitsstundenSummenTest {

    private static ArbeitsstundenEinsatz e(String datum, int minuten, String job, int weg) {
        return new ArbeitsstundenEinsatz(LocalDate.parse(datum), LocalTime.of(9, 0), LocalTime.of(9, 0).plusMinutes(minuten),
                minuten, job, weg);
    }

    @Test
    void monatswechselMitteninDerWocheTeiltDieWocheUndMonatssummenGehenAuf() {
        // 26.10.2026 ist ein Montag: Mi 28.10. und So 01.11. liegen in derselben ISO-Woche 44, aber in zwei Monaten.
        List<ArbeitsstundenEinsatz> einsaetze = List.of(e("2026-10-28", 120, "A", 30), e("2026-11-01", 60, "A", 30));
        ArbeitsstundenSummen.Abschnitt a = ArbeitsstundenSummen.gruppieren(einsaetze, false).get(0);
        assertNull(a.job());
        assertEquals(2, a.monate().size());
        ArbeitsstundenSummen.Woche okt = a.monate().get(0).wochen().get(0);
        ArbeitsstundenSummen.Woche nov = a.monate().get(1).wochen().get(0);
        assertEquals(44, okt.kalenderwoche());
        assertEquals(44, nov.kalenderwoche());
        assertEquals(LocalDate.of(2026, 10, 26), okt.von());
        assertEquals(LocalDate.of(2026, 10, 31), okt.bis());
        assertEquals(LocalDate.of(2026, 11, 1), nov.von());
        assertEquals(LocalDate.of(2026, 11, 1), nov.bis());
        assertEquals(120, a.monate().get(0).summe().minuten());
        assertEquals(60, a.monate().get(1).summe().minuten());
        assertEquals(180, a.summe().minuten());
        assertEquals(60, a.summe().wegMinuten());
        assertEquals(240, a.summe().mitWeg());
        assertEquals(YearMonth.of(2026, 10), a.monate().get(0).monat());
    }

    @Test
    void jeJobEinAbschnittOhneJobZuletztUndGesamtsumme() {
        List<ArbeitsstundenEinsatz> einsaetze = List.of(e("2026-10-05", 60, "Zebra", 10), e("2026-10-06", 90, null, 0),
                e("2026-10-07", 30, "alpha", 20), e("2026-10-08", 30, "Zebra", 10));
        List<ArbeitsstundenSummen.Abschnitt> abschnitte = ArbeitsstundenSummen.gruppieren(einsaetze, true);
        assertEquals(List.of("alpha", "Zebra", ArbeitsstundenEinsatz.OHNE_JOB), abschnitte.stream().map(ArbeitsstundenSummen.Abschnitt::job).toList());
        assertEquals(90, abschnitte.get(1).summe().minuten());
        assertEquals(20, abschnitte.get(1).summe().wegMinuten());
        ArbeitsstundenSummen.Summe gesamt = ArbeitsstundenSummen.gesamt(abschnitte);
        assertEquals(210, gesamt.minuten());
        assertEquals(40, gesamt.wegMinuten());
        assertEquals(4, gesamt.anzahl());
    }

    @Test
    void leereListeErgibtKeinenAbschnitt() {
        assertEquals(List.of(), ArbeitsstundenSummen.gruppieren(List.of(), false));
        assertEquals(0, ArbeitsstundenSummen.gesamt(List.of()).minuten());
    }

    /** Dieselbe Regel wie die Arbeitsseite: Ausgefallene zählen nirgends, alles andere zählt in "Stunden gesamt". */
    @Test
    void gleicheSummeWieDieMonatsstatistikDerArbeitsseite() {
        List<ArbeitVorkommen> seite = List.of(
                new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 5), 7L, Verguetung.LOHN, BigDecimal.TEN, 120, ArbeitStatus.FERTIG),
                new ArbeitVorkommen(2L, LocalDate.of(2026, 10, 6), 7L, Verguetung.LOHN, BigDecimal.TEN, 90, ArbeitStatus.GEPLANT),
                new ArbeitVorkommen(3L, LocalDate.of(2026, 10, 7), 7L, Verguetung.LOHN, BigDecimal.TEN, 600, ArbeitStatus.AUSGEFALLEN));
        MonatsStatistik statistik = MonatsStatistik.berechnen(YearMonth.of(2026, 10), seite, List.of(), LocalDate.of(2026, 10, 20),
                Map.of(7L, "Kellner"));
        List<ArbeitsstundenEinsatz> pdf = seite.stream().filter(v -> !v.ausgefallen())
                .map(v -> e(v.datum().toString(), v.minuten(), "Kellner", 0)).toList();
        assertEquals(statistik.minutenGesamt(), ArbeitsstundenSummen.gesamt(ArbeitsstundenSummen.gruppieren(pdf, true)).minuten());
        assertEquals(ArbeitRechnung.stundenText(statistik.minutenGesamt()), ArbeitsstundenText.stunden(210));
    }
}
