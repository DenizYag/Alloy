package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VorkommenTest {

    @Test
    void alleVorkommenEinerSerieGehoerenZumBearbeitetenEintrag() {
        assertThat(VorkommenAuswahl.gehoertZu("12|2026-10-19T10:00", "12")).isTrue();
        assertThat(VorkommenAuswahl.gehoertZu("12|2026-10-26T10:00", "12")).isTrue();
        assertThat(VorkommenAuswahl.gehoertZu("123|2026-10-19T10:00", "12")).isFalse();
    }

    @Test
    void klausurenHabenIhrenEigenenSchluessel() {
        assertThat(VorkommenAuswahl.gehoertZu("klausur-7", "klausur-7")).isTrue();
        assertThat(VorkommenAuswahl.gehoertZu("klausur-70", "klausur-7")).isFalse();
        assertThat(VorkommenAuswahl.gehoertZu("7|2026-10-19T10:00", "klausur-7")).isFalse();
    }

    @Test
    void ohneBearbeitungIstNichtsGekennzeichnet() {
        assertThat(VorkommenAuswahl.gehoertZu("12|x", null)).isFalse();
        assertThat(VorkommenAuswahl.gehoertZu(null, "12")).isFalse();
    }
}
