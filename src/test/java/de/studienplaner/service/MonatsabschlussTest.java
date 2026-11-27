package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MonatsabschlussTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    private static JobService.TerminZeile einsatz(LocalDate datum, ArbeitStatus status) {
        return new JobService.TerminZeile(false, 1L, datum, 1L, "Job", "", null, null, 60, BigDecimal.TEN, null, status, YearMonth.from(datum),
                List.of(), false, false, StatusDaten.LEER, null, null, datum, null);
    }

    private static JobService.TerminZeile monat(ArbeitStatus status) {
        return new JobService.TerminZeile(true, null, OKTOBER.atDay(1), 1L, "Job", "Lohn", null, null, 60, BigDecimal.TEN, null, status, OKTOBER,
                List.of(), false, false, StatusDaten.LEER, null, null, null, null);
    }

    @Test
    void giltVomLetztenTagBisZumFuenftenDesFolgemonats() {
        assertThat(Monatsabschluss.monat(LocalDate.of(2026, 10, 31))).contains(OKTOBER);
        assertThat(Monatsabschluss.monat(LocalDate.of(2026, 11, 1))).contains(OKTOBER);
        assertThat(Monatsabschluss.monat(LocalDate.of(2026, 11, 5))).contains(OKTOBER);
        assertThat(Monatsabschluss.monat(LocalDate.of(2026, 11, 6))).isEmpty();
        assertThat(Monatsabschluss.monat(LocalDate.of(2026, 10, 30))).isEmpty();
        assertThat(Monatsabschluss.monat(LocalDate.of(2027, 1, 3))).contains(YearMonth.of(2026, 12));
    }

    @Test
    void pruefeEinsaetzeLohnAuszugUndBudget() {
        LocalDate heute = LocalDate.of(2026, 11, 2);
        var zeilen = List.of(monat(ArbeitStatus.FERTIG), einsatz(LocalDate.of(2026, 10, 30), ArbeitStatus.GEPLANT),
                einsatz(LocalDate.of(2026, 10, 12), ArbeitStatus.FERTIG));
        var auszug = List.of(new LebenService.Auszug("A", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, ""));
        var budgets = List.of(new BudgetRechnung.Stand("Essen", BigDecimal.TEN, BigDecimal.ONE, BudgetRechnung.Stufe.UEBER),
                new BudgetRechnung.Stand("Miete", BigDecimal.ONE, null, BudgetRechnung.Stufe.IM_RAHMEN));
        Monatsabschluss.Stand s = Monatsabschluss.stand(OKTOBER, heute, zeilen, auszug, budgets, null);
        assertThat(s.punkte()).extracting(Monatsabschluss.Punkt::art).containsExactly(Monatsabschluss.Art.EINSAETZE,
                Monatsabschluss.Art.LOHN, Monatsabschluss.Art.KONTOAUSZUG, Monatsabschluss.Art.BUDGET);
        assertThat(s.punkte()).noneMatch(Monatsabschluss.Punkt::erledigt);
        assertThat(s.punkte().get(0).text()).isEqualTo("1 Einsatz im Oktober 2026 ohne Status");
        assertThat(s.zeigen()).isTrue();

        // alles erledigt: Status gesetzt, Lohn erhalten, Auszug bis zum Monatsende, kein Budget über
        var fertig = Monatsabschluss.stand(OKTOBER, heute, List.of(monat(ArbeitStatus.ERHALTEN), einsatz(LocalDate.of(2026, 10, 30), ArbeitStatus.ERHALTEN)),
                List.of(new LebenService.Auszug("A", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 29), null, "")),
                List.of(new BudgetRechnung.Stand("Essen", BigDecimal.ONE, BigDecimal.TEN, BudgetRechnung.Stufe.IM_RAHMEN)), null);
        assertThat(fertig.punkte()).allMatch(Monatsabschluss.Punkt::erledigt);
        assertThat(fertig.zeigen()).isFalse();
    }

    @Test
    void ohneSichtbarenBereichOderDatenGibtEsKeinenPunkt() {
        var s = Monatsabschluss.stand(OKTOBER, LocalDate.of(2026, 11, 1), null, List.of(),
                List.of(new BudgetRechnung.Stand("Essen", BigDecimal.TEN, null, BudgetRechnung.Stufe.IM_RAHMEN)), null);
        assertThat(s.punkte()).isEmpty();
        assertThat(s.zeigen()).isFalse();
    }

    @Test
    void vonHandAbgehaktUndGeschlossenWirdGemerkt() {
        String merker = Monatsabschluss.setzen(null, Monatsabschluss.Art.EINSAETZE.name(), true);
        var s = Monatsabschluss.stand(OKTOBER, LocalDate.of(2026, 11, 1), List.of(einsatz(LocalDate.of(2026, 10, 30), ArbeitStatus.GEPLANT)),
                null, null, merker);
        assertThat(s.punkte().get(0).erledigt()).isTrue();
        assertThat(s.punkte().get(0).vonHand()).isTrue();
        assertThat(s.zeigen()).isFalse();
        String zu = Monatsabschluss.setzen(Monatsabschluss.setzen(merker, Monatsabschluss.Art.EINSAETZE.name(), false), Monatsabschluss.ZU, true);
        assertThat(zu).isEqualTo("ZU");
        assertThat(Monatsabschluss.stand(OKTOBER, LocalDate.of(2026, 11, 1), List.of(einsatz(LocalDate.of(2026, 10, 30), ArbeitStatus.GEPLANT)),
                null, null, zu).zeigen()).isFalse();
    }
}
