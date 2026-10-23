package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandTextTest {

    @Test
    void stufenNamenUndStandardMarkierung() {
        assertThat(AufwandText.stufeName(Lernstufe.ROOKIE)).isEqualTo("Rookie");
        assertThat(AufwandText.stufeName(Lernstufe.BOSS)).isEqualTo("Boss · Standard");
        assertThat(AufwandText.stufeName(Lernstufe.NERD)).isEqualTo("Nerd");
        assertThat(AufwandText.stufeTooltip(Lernstufe.ROOKIE)).contains("20 Stunden pro CP");
        assertThat(AufwandText.stufeTooltip(Lernstufe.BOSS)).contains("25 Stunden pro CP").contains("Standard");
        assertThat(AufwandText.stufeTooltip(Lernstufe.NERD)).contains("30 Stunden pro CP");
    }

    @Test
    void zahlenMitKommaUndStundenAlsH() {
        assertThat(AufwandText.stunden(new BigDecimal("93.5"))).isEqualTo("94 h"); // HALF_UP
        assertThat(AufwandText.stunden(new BigDecimal("62.666666"))).isEqualTo("63 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("37.5"))).isEqualTo("37,5 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("75"))).isEqualTo("75 h");
    }

    @Test
    void festeTexteHabenKeineAuslassungspunkteUndErklaerenDieBegriffe() throws IllegalAccessException {
        for (java.lang.reflect.Field feld : AufwandText.class.getFields()) {
            if (feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...");
            }
        }
        assertThat(AufwandText.TIPP_PRAESENZ).isEqualTo("Präsenz: Zeit in Vorlesung und Übung vor Ort.");
        assertThat(AufwandText.TIPP_LERNAUFWAND)
                .isEqualTo("Lernaufwand: Zeit, die du allein lernen musst. Gesamtaufwand minus Präsenz.");
        assertThat(AufwandText.TIPP_GESAMT).isEqualTo("Gesamtaufwand: CP mal Stunden pro CP der Stufe.");
        assertThat(AufwandText.BLOCK).isEqualTo("Aufwand");
    }
}
