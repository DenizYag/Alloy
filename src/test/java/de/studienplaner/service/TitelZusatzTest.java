package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Was die Titelspalte zeigt, wenn der Titel den Namen des Job-Profils wiederholt. */
class TitelZusatzTest {

    @Test
    void einTitelGleichDemNamenZeigtNichts() {
        assertThat(TitelZusatz.zusatz("Hilfskraft", "Hilfskraft")).isNull();
        assertThat(TitelZusatz.zusatz("  hilfskraft ", "Hilfskraft")).isNull();
    }

    @Test
    void beginntDerTitelMitDemNamenStehtNurDerZusatz() {
        assertThat(TitelZusatz.zusatz("Hilfskraft – Inventur", "Hilfskraft")).isEqualTo("Inventur");
        assertThat(TitelZusatz.zusatz("Hilfskraft: Kasse", "Hilfskraft")).isEqualTo("Kasse");
        assertThat(TitelZusatz.zusatz("Hilfskraft Spätschicht", "Hilfskraft")).isEqualTo("Spätschicht");
        assertThat(TitelZusatz.zusatz("Hilfskraft - ", "Hilfskraft")).isNull();
    }

    @Test
    void sonstigeTitelBleibenUnveraendertUndOhneTitelOderNameStehtDerTitel() {
        assertThat(TitelZusatz.zusatz("Inventur", "Hilfskraft")).isEqualTo("Inventur");
        assertThat(TitelZusatz.zusatz("Inventur", null)).isEqualTo("Inventur");
        assertThat(TitelZusatz.zusatz(null, "Hilfskraft")).isNull();
        assertThat(TitelZusatz.zusatz("  ", "Hilfskraft")).isNull();
    }
}
