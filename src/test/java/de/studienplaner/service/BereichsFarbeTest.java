package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BereichsFarbeTest {

    @Test
    void zehnFarbenMitVerschiedenenSchluesselnUndKlassen() {
        assertThat(BereichsFarbe.values()).hasSize(10);
        assertThat(java.util.Arrays.stream(BereichsFarbe.values()).map(BereichsFarbe::cssKlasse).distinct()).hasSize(10);
        assertThat(BereichsFarbe.TUERKIS.cssKlasse()).isEqualTo("bereich-chip-tuerkis");
    }

    @Test
    void naechsteFreieNimmtDieErsteUnbelegteUndBeginntDannVonVorn() {
        assertThat(BereichsFarbe.naechsteFreie(List.of())).isEqualTo(BereichsFarbe.BLAU);
        assertThat(BereichsFarbe.naechsteFreie(List.of(BereichsFarbe.BLAU, BereichsFarbe.ROSA)))
                .isEqualTo(BereichsFarbe.LILA);
        assertThat(BereichsFarbe.naechsteFreie(List.copyOf(EnumSet.allOf(BereichsFarbe.class))))
                .isEqualTo(BereichsFarbe.BLAU);
    }

    @Test
    void wirksamNimmtDenGespeichertenWertSonstDiePosition() {
        assertThat(BereichsFarbe.wirksam("GELB", 0)).isEqualTo(BereichsFarbe.GELB);
        assertThat(BereichsFarbe.wirksam(null, 2)).isEqualTo(BereichsFarbe.GRUEN);
        assertThat(BereichsFarbe.wirksam(null, 10)).isEqualTo(BereichsFarbe.BLAU);
        assertThat(BereichsFarbe.wirksam("KNALLPINK", 1)).isEqualTo(BereichsFarbe.LILA);
    }

    @Test
    void einUnbekannterSchluesselWirdAbgelehnt() {
        assertThat(BereichsFarbe.vonSchluessel("SAND")).isEqualTo(BereichsFarbe.SAND);
        assertThatThrownBy(() -> BereichsFarbe.vonSchluessel("KNALLPINK")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BereichsFarbe.vonSchluessel("sand")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dieZuweisungFolgtDerVereinbartenReihenfolge() {
        assertThat(BereichsFarbe.values()).extracting(Enum::name).containsExactly(
                "BLAU", "LILA", "GRUEN", "ORANGE", "ROT", "GELB", "TUERKIS", "ROSA", "GRAU", "SAND");
    }

    @Test
    void alteSchluesselDerAchtFarbenPaletteBleibenGueltig() {
        assertThat(BereichsFarbe.wirksam("VIOLETT", 0)).isEqualTo(BereichsFarbe.LILA);
        assertThat(BereichsFarbe.wirksam("ORCHIDEE", 0)).isEqualTo(BereichsFarbe.ROSA);
        assertThat(BereichsFarbe.wirksam("LINDGRUEN", 0)).isEqualTo(BereichsFarbe.GRUEN);
        assertThat(BereichsFarbe.wirksam("TAUPE", 0)).isEqualTo(BereichsFarbe.SAND);
        assertThat(BereichsFarbe.vonSchluessel("TAUPE")).isEqualTo(BereichsFarbe.SAND);
    }
}
