package de.studienplaner.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reiner Unit-Test ohne Spring: prüft alle 4 Kombinationen der zwei Ankreuzfelder.
 */
class SemesterlageTest {

    @Test
    void nichtsAngekreuztIstBeide() {
        assertThat(Semesterlage.ausAuswahl(false, false)).isEqualTo(Semesterlage.BEIDE);
    }

    @Test
    void beidesAngekreuztIstBeide() {
        assertThat(Semesterlage.ausAuswahl(true, true)).isEqualTo(Semesterlage.BEIDE);
    }

    @Test
    void nurSommerIstSommer() {
        assertThat(Semesterlage.ausAuswahl(true, false)).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void nurWinterIstWinter() {
        assertThat(Semesterlage.ausAuswahl(false, true)).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void kuerzel() {
        assertThat(Semesterlage.WINTER.getKuerzel()).isEqualTo("WiSe");
        assertThat(Semesterlage.SOMMER.getKuerzel()).isEqualTo("SoSe");
        assertThat(Semesterlage.BEIDE.getKuerzel()).isEqualTo("WiSe/SoSe");
    }
}
