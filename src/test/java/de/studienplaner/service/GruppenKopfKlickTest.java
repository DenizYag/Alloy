package de.studienplaner.service;

import de.studienplaner.service.JobService.TerminZeile;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

/** Was ein Klick auf die Monatsüberschrift der Einsätze-Tabelle bewirkt. */
class GruppenKopfKlickTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @Test
    void einKlickAufDenKopfEinesAnderenMonatsWechseltZuDiesemMonat() {
        TerminZeile kopf = TerminZeile.kopf(SEPTEMBER, "September 2026 · noch offen");
        assertThat(GruppenKopfKlick.ziel(kopf, OKTOBER)).isEqualTo(SEPTEMBER);
        assertThat(GruppenKopfKlick.tooltip(kopf, OKTOBER)).isEqualTo("Zu September 2026 wechseln");
    }

    @Test
    void einKlickAufDenKopfDesGewaehltenMonatsTutNichts() {
        TerminZeile kopf = TerminZeile.kopf(OKTOBER, "Oktober 2026 · aktuell");
        assertThat(GruppenKopfKlick.ziel(kopf, OKTOBER)).isNull();
        assertThat(GruppenKopfKlick.tooltip(kopf, OKTOBER)).isNull();
    }

    @Test
    void trennzeilenUndAndereZeilenSindKeineUeberschrift() {
        assertThat(GruppenKopfKlick.ziel(TerminZeile.trenner(SEPTEMBER, 1L), OKTOBER)).isNull();
        assertThat(GruppenKopfKlick.ziel(null, OKTOBER)).isNull();
    }
}
