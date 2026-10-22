package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PrognoseTextTest {

    private static BigDecimal bd(String text) {
        return new BigDecimal(text);
    }

    @Test
    void zahlenMitKomma() {
        assertThat(PrognoseText.gesamtnote(bd("2.1"))).isEqualTo("2,10");
        assertThat(PrognoseText.stufe(bd("2.0"))).isEqualTo("2,0");
        assertThat(PrognoseText.notenzeile(bd("2.13"))).isEqualTo("Note 2,0 · gut");
        assertThat(PrognoseText.notenzeile(bd("4.20"))).isEqualTo("Note 5,0");
    }

    @Test
    void antwortenDesZielrechners() {
        Notenrechnung.Eintrag best = new Notenrechnung.Eintrag(bd("2.0"), 100, 1);
        Notenrechnung.Eintrag rest = new Notenrechnung.Eintrag(null, 100, 1);
        assertThat(PrognoseText.antwort(Notenrechnung.ziel(List.of(best), List.of(rest), bd("2.0")), bd("2.0")))
                .contains("höchstens 2,31").contains("etwa 2,3");
        assertThat(PrognoseText.antwort(Notenrechnung.ziel(List.of(best), List.of(), bd("2.0")), bd("2.0")))
                .contains("Keine offenen Module mehr").contains("2,00").contains("erreicht");
        Notenrechnung.Eintrag schlecht = new Notenrechnung.Eintrag(bd("4.0"), 100, 1);
        assertThat(PrognoseText.antwort(Notenrechnung.ziel(List.of(schlecht), List.of(rest), bd("1.0")), bd("1.0")))
                .startsWith("Das ist nicht mehr erreichbar");
        assertThat(PrognoseText.antwort(Notenrechnung.ziel(List.of(), List.of(), bd("2.0")), bd("2.0")))
                .contains("noch keine Note vorhanden");
        Notenrechnung.Ziel sicher = new Notenrechnung.Ziel(Notenrechnung.Art.SICHER, bd("4.00"), null, null,
                Optional.empty(), true);
        assertThat(PrognoseText.antwort(sicher, bd("2.0"))).startsWith("Das hast du schon sicher");
    }

    @Test
    void unterschiedMitZeichenNichtNurFarbe() {
        assertThat(PrognoseText.unterschied(bd("2.00"), bd("1.50"))).isEqualTo("▲ 0,50 besser als heute");
        assertThat(PrognoseText.unterschied(bd("2.00"), bd("2.25"))).isEqualTo("▼ 0,25 schlechter als heute");
        assertThat(PrognoseText.unterschied(bd("2.00"), bd("2.00"))).contains("Unverändert");
    }
}
