package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VertragSummeTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 6, 1);

    private static VertragsFrist.Vertrag v(long id, LocalDate gekuendigt) {
        return new VertragsFrist.Vertrag(id, "V" + id, LocalDate.of(2026, 1, 1), 12, 1, 1, gekuendigt);
    }

    @Test
    void summiertNurLaufendeUndNenntNaechsteFrist() {
        var staende = VertragsFrist.staende(List.of(v(1, null), v(2, null), v(3, LocalDate.of(2026, 7, 1))), HEUTE);
        var s = VertragSumme.von(staende, Map.of(1L, new BigDecimal("10.50"), 2L, new BigDecimal("20"), 3L, new BigDecimal("99")));
        assertThat(s.anzahl()).isEqualTo(2);
        assertThat(s.proMonat()).isEqualByComparingTo("30.50");
        assertThat(s.proJahr()).isEqualByComparingTo("366.00");
        assertThat(s.naechste().vertrag().gekuendigt()).isNull();
    }

    @Test
    void ohneVertraegeNull() {
        var s = VertragSumme.von(List.of(), Map.of());
        assertThat(s.anzahl()).isZero();
        assertThat(s.naechste()).isNull();
    }
}
