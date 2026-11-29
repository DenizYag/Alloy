package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: Tooltips bleiben im Fenster und stehen nie unter dem Zeiger. Fenster: x 100, y 50, 1280 × 850. */
class TooltipPositionTest {

    @Test
    void wasPasstBleibtStehen() {
        assertThat(TooltipPosition.links(500, 300, 100, 1280)).isEqualTo(500);
        assertThat(TooltipPosition.oben(400, 80, 393, 50, 850)).isEqualTo(400);
    }

    @Test
    void anDerRechtenKanteRutschtErNachLinksMitAchtPixelnRand() {
        // rechte Fensterkante bei 1380: 1380 - 8 - 300
        assertThat(TooltipPosition.links(1300, 300, 100, 1280)).isEqualTo(1072);
    }

    @Test
    void breiterAlsDasFensterBeginntErAmLinkenRand() {
        assertThat(TooltipPosition.links(600, 1400, 100, 1280)).isEqualTo(108);
    }

    @Test
    void anDerUnterenKanteStehtErGanzUeberDemZeiger() {
        // untere Kante 900; 880 + 60 ragt hinaus: über dem Zeiger (873 - 8 - 60)
        double oben = TooltipPosition.oben(880, 60, 873, 50, 850);
        assertThat(oben).isEqualTo(805);
        assertThat(oben + 60).as("nie unter dem Zeiger").isLessThan(873);
    }

    @Test
    void ueberDemZeigerNieUeberDenOberenRand() {
        assertThat(TooltipPosition.oben(200, 900, 193, 50, 850)).isEqualTo(58);
    }
}
