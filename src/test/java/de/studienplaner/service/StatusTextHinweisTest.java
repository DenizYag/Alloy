package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die einzige Textquelle für Hinweise an Status-Symbolen ohne Einsatz (Statistik, Statusmenü). */
class StatusTextHinweisTest {

    @Test
    void jederStatusHatEinenHinweisMitNamenUndBedeutung() {
        for (ArbeitStatus status : ArbeitStatus.values()) {
            assertThat(StatusText.hinweis(status)).as(status.name())
                    .startsWith(status.getAnzeigename() + " – ").endsWith(status.getBedeutung());
            assertThat(status.getBedeutung()).as(status.name()).matches("^[A-ZÄÖÜ].+");
        }
    }

    @Test
    void dieTexteSagenEinsatzNichtTermin() {
        for (ArbeitStatus status : ArbeitStatus.values()) {
            assertThat(StatusText.hinweis(status)).as(status.name()).doesNotContain("Termin");
        }
        assertThat(StatusText.hinweis(ArbeitStatus.GEPLANT)).isEqualTo("Geplant – Einsatz steht an");
        assertThat(StatusText.OFFEN_HINWEIS).doesNotContain("Termin");
    }

    @Test
    void offenErklaertFertigPlusAbgeschickt() {
        assertThat(StatusText.OFFEN_HINWEIS).contains("Fertig").contains("abgeschickt").contains("nicht erhalten");
    }
}
