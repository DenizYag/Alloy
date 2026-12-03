package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AkzentFarbeTest {

    @Test
    void gespeicherterWertWirdZurFarbe() {
        assertThat(AkzentFarbe.von("PINK")).isEqualTo(AkzentFarbe.PINK);
        assertThat(AkzentFarbe.PINK.klasse()).isEqualTo("akzent-pink");
        assertThat(AkzentFarbe.GRUEN.wahlKlasse()).isEqualTo("akzent-wahl-gruen");
    }

    @Test
    void leerOderUnbekanntIstTuerkis() {
        assertThat(AkzentFarbe.von(null)).isEqualTo(AkzentFarbe.TUERKIS);
        assertThat(AkzentFarbe.von("")).isEqualTo(AkzentFarbe.TUERKIS);
        assertThat(AkzentFarbe.von("lila")).isEqualTo(AkzentFarbe.TUERKIS);
    }

    @Test
    void jedeFarbeHatEinenNamen() {
        for (AkzentFarbe f : AkzentFarbe.values()) {
            assertThat(AkzentText.name(f)).isNotBlank();
        }
    }
}
