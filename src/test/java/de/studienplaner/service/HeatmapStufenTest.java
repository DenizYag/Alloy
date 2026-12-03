package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: Stufen der Heatmap (rein). */
class HeatmapStufenTest {

    @Test
    void nichtsIstStufeNull() {
        assertThat(HeatmapStufen.stufe(0, 5)).isZero();
        assertThat(HeatmapStufen.stufe(-3, 5)).isZero();
    }

    @Test
    void jederWertUeberNullHatMindestensStufeEinsUndDerHoechstwertStufeVier() {
        assertThat(HeatmapStufen.stufe(1, 100)).isEqualTo(1);
        assertThat(HeatmapStufen.stufe(100, 100)).isEqualTo(4);
        assertThat(HeatmapStufen.stufe(50, 100)).isEqualTo(2);
        assertThat(HeatmapStufen.stufe(51, 100)).isEqualTo(3);
        assertThat(HeatmapStufen.stufe(75, 100)).isEqualTo(3);
        assertThat(HeatmapStufen.stufe(76, 100)).isEqualTo(4);
    }

    @Test
    void einWertUeberDemHoechstwertGiltAlsHoechstwert() {
        assertThat(HeatmapStufen.stufe(7, 3)).isEqualTo(4);
        assertThat(HeatmapStufen.stufe(2, 0)).isEqualTo(4);
    }

    @Test
    void hoechstwertEinerLeerenMengeIstNull() {
        assertThat(HeatmapStufen.hoechstwert(List.of())).isZero();
        assertThat(HeatmapStufen.hoechstwert(Arrays.asList(2, null, 9, 4))).isEqualTo(9);
    }
}
