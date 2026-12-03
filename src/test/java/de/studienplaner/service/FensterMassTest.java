package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FensterMassTest {

    @Test
    void verkleinertNurAufKleinenBildschirmen() {
        assertThat(FensterMass.faktor(1280, 680)).as("1920 x 1080 bei 150 %").isCloseTo(0.8, within(1e-9));
        assertThat(FensterMass.faktor(1366, 728)).as("1366 x 768").isCloseTo(0.856, within(0.001));
        assertThat(FensterMass.faktor(1920, 1040)).as("großer Bildschirm").isEqualTo(1.0);
        assertThat(FensterMass.faktor(1280, 850)).as("passt genau").isEqualTo(1.0);
    }

    @Test
    void schmalerBildschirmBestimmtUndUntergrenzeGilt() {
        assertThat(FensterMass.faktor(1024, 2000)).isCloseTo(0.8, within(1e-9));
        assertThat(FensterMass.faktor(400, 300)).isEqualTo(0.6);
    }
}
