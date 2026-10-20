package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Monats- und Jobstatistik (reine Rechnung, ohne Datenbank). Heute ist der 15.10.2026. */
class ArbeitStatistikTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final BigDecimal LOHN = new BigDecimal("12.50");

    private static ArbeitVorkommen lohn(int tag, int minuten, ArbeitStatus status) {
        return new ArbeitVorkommen(1L, LocalDate.of(2026, 10, tag), 7L, Verguetung.LOHN, LOHN, minuten, status);
    }

    // ---------- Monatsstatistik ----------

    @Test
    void mixAusStatusWirdNachStatusGetrenntGesummt() {
        // je 2 h 30 min = 31,25 €
        List<ArbeitVorkommen> v = List.of(lohn(1, 150, ArbeitStatus.ERHALTEN), lohn(2, 150, ArbeitStatus.ABGESCHICKT),
                lohn(5, 150, ArbeitStatus.FERTIG), lohn(6, 150, ArbeitStatus.FERTIG),
                lohn(20, 150, ArbeitStatus.GEPLANT));
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, v, List.of(), HEUTE, java.util.Map.of());

        assertThat(s.einsaetze()).isEqualTo(5);
        assertThat(s.erhalten()).isEqualByComparingTo("31.25");
        assertThat(s.abgeschickt()).isEqualByComparingTo("31.25");
        assertThat(s.fertig()).isEqualByComparingTo("62.50");
        assertThat(s.geplant()).isEqualByComparingTo("31.25");
        assertThat(s.gesamt()).isEqualByComparingTo("156.25");
        // Offen = Fertig + Abgeschickt
        assertThat(s.offen()).isEqualByComparingTo("93.75");
    }

    @Test
    void stundenGesamtUndGeleistetTrennenVergangenheitUndZukunft() {
        List<ArbeitVorkommen> v = List.of(lohn(1, 120, ArbeitStatus.FERTIG), lohn(15, 60, ArbeitStatus.GEPLANT),
                lohn(16, 90, ArbeitStatus.GEPLANT));
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, v, List.of(), HEUTE, java.util.Map.of());
        assertThat(s.minutenGesamt()).isEqualTo(270);
        // Geleistet zählt nach Status (Fertig, Abgeschickt, Erhalten), nicht nach Datum: nur der fertige Einsatz.
        assertThat(s.minutenGeleistet()).isEqualTo(120);
    }

    @Test
    void gehaltsMonateFliessenMitIhremMonatsstatusEin() {
        // Ein Gehalt-Job: Die Termine zählen nur Stunden, der Verdienst kommt aus der Monatszeile.
        ArbeitVorkommen gehaltTermin = new ArbeitVorkommen(2L, LocalDate.of(2026, 10, 5), 8L, Verguetung.GEHALT, null,
                240, ArbeitStatus.GEPLANT);
        GehaltsMonat gehalt = new GehaltsMonat(8L, OKTOBER, new BigDecimal("520.00"), ArbeitStatus.ABGESCHICKT);
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(gehaltTermin), List.of(gehalt), HEUTE, java.util.Map.of());

        assertThat(s.einsaetze()).isEqualTo(1);
        assertThat(s.minutenGesamt()).isEqualTo(240);
        assertThat(s.abgeschickt()).isEqualByComparingTo("520.00");
        assertThat(s.gesamt()).isEqualByComparingTo("520.00");
        assertThat(s.offen()).isEqualByComparingTo("520.00");
        assertThat(s.erhalten()).isEqualByComparingTo("0");
    }

    @Test
    void terminOhneJobHatKeinenVerdienstZaehltAberStunden() {
        ArbeitVorkommen ohneJob = new ArbeitVorkommen(3L, LocalDate.of(2026, 10, 2), null, null, null, 180,
                ArbeitStatus.FERTIG);
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(ohneJob), List.of(), HEUTE, java.util.Map.of());
        assertThat(ohneJob.verdienst()).isNull();
        assertThat(s.einsaetze()).isEqualTo(1);
        assertThat(s.minutenGesamt()).isEqualTo(180);
        assertThat(s.gesamt()).isEqualByComparingTo("0");
    }

    @Test
    void terminOhneUhrzeitZaehltNullStundenUndBringtNullEuro() {
        MonatsStatistik s = MonatsStatistik.berechnen(OKTOBER, List.of(lohn(1, 0, ArbeitStatus.FERTIG)), List.of(),
                HEUTE, java.util.Map.of());
        assertThat(s.einsaetze()).isEqualTo(1);
        assertThat(s.minutenGesamt()).isZero();
        assertThat(s.fertig()).isEqualByComparingTo("0.00");
    }

    // ---------- Jobstatistik ----------

    @Test
    void durchschnittProMonatZaehltAlleKalendermonateBisZumLaufendenMonat() {
        // Seit 20.08.2026: August, September, Oktober = 3 Monate (der laufende Monat zählt voll).
        LocalDate seit = LocalDate.of(2026, 8, 20);
        List<ArbeitVorkommen> v = List.of(
                new ArbeitVorkommen(1L, LocalDate.of(2026, 8, 25), 7L, Verguetung.LOHN, LOHN, 300, ArbeitStatus.ERHALTEN),
                new ArbeitVorkommen(1L, LocalDate.of(2026, 9, 10), 7L, Verguetung.LOHN, LOHN, 180, ArbeitStatus.ABGESCHICKT),
                new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 14), 7L, Verguetung.LOHN, LOHN, 120, ArbeitStatus.FERTIG),
                // in der Zukunft: zählt nicht
                new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 30), 7L, Verguetung.LOHN, LOHN, 600, ArbeitStatus.GEPLANT));
        JobStatistik s = JobStatistik.berechnen(seit, null, v, List.of(), HEUTE);

        assertThat(s.monate()).isEqualTo(3);
        assertThat(s.termine()).isEqualTo(3);
        assertThat(s.minutenGesamt()).isEqualTo(600);
        // 600 min / 3 Monate = 200 min = 3,33 h
        assertThat(s.stundenProMonat()).isEqualByComparingTo("3.33");
        // 5 h = 62,50 €, 3 h = 37,50 €, 2 h = 25,00 € -> 125,00 €; Ø = 41,67 €
        assertThat(s.gesamtVerdienst()).isEqualByComparingTo("125.00");
        assertThat(s.verdienstProMonat()).isEqualByComparingTo("41.67");
        assertThat(s.erhalten()).isEqualByComparingTo("62.50");
        assertThat(s.offen()).isEqualByComparingTo("62.50"); // Abgeschickt 37,50 + Fertig 25,00
        assertThat(s.seitText()).isEqualTo("seit 1 Monat");
    }

    @Test
    void monatswechselUndBeendeterJobBegrenzenDieMonate() {
        // Beendet am 10.09.2026: nur August und September zählen, nicht der heutige Oktober.
        JobStatistik s = JobStatistik.berechnen(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 9, 10), List.of(),
                List.of(), HEUTE);
        assertThat(s.monate()).isEqualTo(2);
        // Ein Job, der erst im November beginnt: 0 Monate, alles 0.
        JobStatistik spaeter = JobStatistik.berechnen(LocalDate.of(2026, 11, 1), null, List.of(), List.of(), HEUTE);
        assertThat(spaeter.monate()).isZero();
        assertThat(spaeter.verdienstProMonat()).isEqualByComparingTo("0");
        assertThat(spaeter.stundenProMonat()).isEqualByComparingTo("0");
    }

    @Test
    void gehaltZaehltMitSeinemMonatsstatusUndNurBisZumLaufendenMonat() {
        List<GehaltsMonat> monate = List.of(
                new GehaltsMonat(8L, YearMonth.of(2026, 8), new BigDecimal("520.00"), ArbeitStatus.ERHALTEN),
                new GehaltsMonat(8L, YearMonth.of(2026, 9), new BigDecimal("520.00"), ArbeitStatus.ABGESCHICKT),
                new GehaltsMonat(8L, YearMonth.of(2026, 10), new BigDecimal("520.00"), ArbeitStatus.GEPLANT),
                new GehaltsMonat(8L, YearMonth.of(2026, 11), new BigDecimal("520.00"), ArbeitStatus.GEPLANT));
        JobStatistik s = JobStatistik.berechnen(LocalDate.of(2026, 8, 1), null, List.of(), monate, HEUTE);

        assertThat(s.gesamtVerdienst()).isEqualByComparingTo("1560.00"); // November hat noch nicht begonnen
        assertThat(s.erhalten()).isEqualByComparingTo("520.00");
        assertThat(s.offen()).isEqualByComparingTo("520.00");
        assertThat(s.verdienstProMonat()).isEqualByComparingTo("520.00");
    }
}
