package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9: Brutto aus den Job-Profilen (F1) und Werkstudent-Hinweise nach den tatsächlichen Stunden (F2), erfundene Zahlen. */
class JobBruttoTest {

    @Test
    void vergangenTatsaechlichKuenftigSollMehrereJobsAddiert() {
        Map<YearMonth, BigDecimal> ist = Map.of(YearMonth.of(2026, 9), new BigDecimal("500"), YearMonth.of(2026, 10), new BigDecimal("600"));
        JobBrutto.Job lohn = new JobBrutto.Job(LocalDate.of(2026, 9, 15), null, new BigDecimal("15"), null, new BigDecimal("10"), new BigDecimal("4"), ist);
        JobBrutto.Job gehalt = new JobBrutto.Job(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), null, new BigDecimal("1000"), null, null, Map.of());
        // Lohn: Sep 500 + Okt 600 (vergangen, tatsächlich), Nov und Dez je 10 × 4 × 15 = 600 (Soll); Gehalt: Jan bis Mär vergangen, aber ohne Ist = 0
        assertThat(JobBrutto.jahr(2026, YearMonth.of(2026, 11), List.of(lohn))).isEqualTo(2_300);
        assertThat(JobBrutto.jahr(2026, YearMonth.of(2026, 1), List.of(lohn, gehalt))).as("im Januar: alles Soll, Gehalt 3 Monate")
                .isEqualTo(4 * 600 + 3_000);
        assertThat(JobBrutto.jahr(2025, YearMonth.of(2026, 11), List.of(lohn))).as("vor dem Beginn nichts").isZero();
    }

    @Test
    void werkstudentNachDenTatsaechlichenStunden() {
        LocalDate heute = LocalDate.of(2026, 11, 21);
        assertThat(JobGrenzen.vorlesungszeit(LocalDate.of(2026, 11, 10))).isTrue();
        assertThat(JobGrenzen.vorlesungszeit(LocalDate.of(2026, 8, 10))).as("Prüfungsphase und Ferien").isFalse();
        assertThat(JobGrenzen.vorlesungszeit(LocalDate.of(2026, 12, 28))).as("Weihnachtspause").isFalse();
        List<JobGrenzen.Einsatz> e = new ArrayList<>();
        e.add(new JobGrenzen.Einsatz(LocalDate.of(2026, 11, 2), 12 * 60));
        e.add(new JobGrenzen.Einsatz(LocalDate.of(2026, 11, 4), 11 * 60)); // Woche ab 02.11.: 23 h
        e.add(new JobGrenzen.Einsatz(LocalDate.of(2026, 8, 3), 25 * 60)); // Ferien: erlaubt, zählt aber zu den 26 Wochen
        List<String> h = JobGrenzen.werkstudentIst(e, heute);
        assertThat(h).containsExactly("Werkstudent: 1 Woche in der Vorlesungszeit über 20 Stunden (zuletzt ab 02.11.: 23 h).");
        // 27 Wochen in den Ferien über 20 Stunden
        List<JobGrenzen.Einsatz> viele = new ArrayList<>();
        for (int i = 0; i < 27; i++) {
            viele.add(new JobGrenzen.Einsatz(LocalDate.of(2026, 1, 5).plusWeeks(i), 21 * 60));
        }
        assertThat(JobGrenzen.werkstudentIst(viele, heute)).anyMatch(x -> x.contains("mehr als 26"));
        assertThat(JobGrenzen.werkstudentIst(List.of(), heute)).isEmpty();
    }
}
