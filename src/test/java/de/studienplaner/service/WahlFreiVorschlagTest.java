package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WahlFreiVorschlagTest {

    @Test
    void wahlOderFreiImNamenSchlaegtVorWennDerSchalterAusIst() {
        assertThat(WahlFreiVorschlag.vorschlagen("Wahlbereich", false)).isTrue();
        assertThat(WahlFreiVorschlag.vorschlagen("Freier Wahlbereich", false)).isTrue();
        assertThat(WahlFreiVorschlag.vorschlagen("FREIE MODULE", false)).isTrue();
        assertThat(WahlFreiVorschlag.vorschlagen("Pflichtbereich", false)).isFalse();
        assertThat(WahlFreiVorschlag.vorschlagen(null, false)).isFalse();
    }

    @Test
    void mitEingeschaltetemSchalterKommtKeinHinweis() {
        assertThat(WahlFreiVorschlag.vorschlagen("Wahlbereich", true)).isFalse();
    }
}
