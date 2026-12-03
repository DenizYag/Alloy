package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15 (13): Sparziel mit Betrag und Datum (reine Logik, erfundene Werte). */
class SparzielRechnungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 6, 15);

    @Test
    void rateIstWasFehltDurchDieMonate() {
        SparzielRechnung.Stand s = SparzielRechnung.stand(1000, 100, 200, 50, LocalDate.of(2026, 12, 15), HEUTE);
        assertThat(s.monate()).isEqualTo(6);
        assertThat(s.erreicht()).isEqualTo(300);
        assertThat(s.fehlt()).isEqualTo(700);
        assertThat(s.rate()).isEqualTo(116.67); // aufgerundet auf den Cent
        assertThat(s.anteil()).isEqualTo(0.3);
        assertThat(s.imPlan()).isFalse();
        assertThat(SparzielRechnung.stand(1000, 100, 200, 120, LocalDate.of(2026, 12, 15), HEUTE).imPlan()).isTrue();
    }

    @Test
    void angefangenerMonatZaehltVoll() {
        assertThat(SparzielRechnung.monate(HEUTE, LocalDate.of(2026, 12, 16))).isEqualTo(7);
        assertThat(SparzielRechnung.monate(HEUTE, HEUTE)).isZero();
    }

    @Test
    void erreichtUndAbgelaufen() {
        SparzielRechnung.Stand fertig = SparzielRechnung.stand(500, 0, 600, 0, LocalDate.of(2026, 7, 1), HEUTE);
        assertThat(fertig.geschafft()).isTrue();
        assertThat(fertig.rate()).isZero();
        assertThat(fertig.anteil()).isEqualTo(1.0);
        SparzielRechnung.Stand vorbei = SparzielRechnung.stand(500, 0, 100, 10, LocalDate.of(2026, 6, 1), HEUTE);
        assertThat(vorbei.abgelaufen()).isTrue();
        assertThat(vorbei.rate()).isEqualTo(400);
    }

    @Test
    void textNenntNurDieNoetigenTeile() {
        SparzielRechnung.Stand s = SparzielRechnung.stand(1000, 0, 250, 10, LocalDate.of(2026, 12, 15), HEUTE);
        assertThat(SparzielText.zeile(s, LocalDate.of(2026, 12, 15))).contains("25 %", "15.12.2026", "lege ab jetzt", "reicht dafür nicht"); // Wortlaut Runde 15c, Inhalt gleich
        assertThat(SparzielText.zeile(SparzielRechnung.stand(100, 0, 100, 0, LocalDate.of(2026, 12, 15), HEUTE), LocalDate.of(2026, 12, 15)))
                .endsWith("Ziel erreicht.");
    }
}
