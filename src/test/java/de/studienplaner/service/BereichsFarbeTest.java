package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BereichsFarbeTest {

    @Test
    void achtFarbenMitVerschiedenenSchluesselnUndKlassen() {
        assertThat(BereichsFarbe.values()).hasSize(8);
        assertThat(java.util.Arrays.stream(BereichsFarbe.values()).map(BereichsFarbe::cssKlasse).distinct()).hasSize(8);
        assertThat(BereichsFarbe.TUERKIS.cssKlasse()).isEqualTo("bereich-chip-tuerkis");
    }

    @Test
    void naechsteFreieNimmtDieErsteUnbelegteUndBeginntDannVonVorn() {
        assertThat(BereichsFarbe.naechsteFreie(List.of())).isEqualTo(BereichsFarbe.VIOLETT);
        assertThat(BereichsFarbe.naechsteFreie(List.of(BereichsFarbe.VIOLETT, BereichsFarbe.ROSA)))
                .isEqualTo(BereichsFarbe.ORCHIDEE);
        assertThat(BereichsFarbe.naechsteFreie(List.copyOf(EnumSet.allOf(BereichsFarbe.class))))
                .isEqualTo(BereichsFarbe.VIOLETT);
    }

    @Test
    void wirksamNimmtDenGespeichertenWertSonstDiePosition() {
        assertThat(BereichsFarbe.wirksam("GELB", 0)).isEqualTo(BereichsFarbe.GELB);
        assertThat(BereichsFarbe.wirksam(null, 2)).isEqualTo(BereichsFarbe.ROSA);
        assertThat(BereichsFarbe.wirksam(null, 9)).isEqualTo(BereichsFarbe.ORCHIDEE);
        assertThat(BereichsFarbe.wirksam("KNALLPINK", 1)).isEqualTo(BereichsFarbe.ORCHIDEE);
    }

    @Test
    void einUnbekannterSchluesselWirdAbgelehnt() {
        assertThat(BereichsFarbe.vonSchluessel("TAUPE")).isEqualTo(BereichsFarbe.TAUPE);
        assertThatThrownBy(() -> BereichsFarbe.vonSchluessel("KNALLPINK")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BereichsFarbe.vonSchluessel("taupe")).isInstanceOf(IllegalArgumentException.class);
    }
}
