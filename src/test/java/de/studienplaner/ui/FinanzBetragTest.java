package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Paket P1 (2): Der Betrag im Finanz-Formular wird wie überall gelesen (ArbeitRechnung.betragLesen); „12.50“ sind 12,50 €, nicht 1.250 €. */
class FinanzBetragTest {

    @Test
    void punktAlsDezimalzeichen() {
        assertThat(FinanzAnsicht.wert("12.50")).isEqualByComparingTo("12.50");
        assertThat(FinanzAnsicht.wert("1.234,56")).isEqualByComparingTo("1234.56");
        assertThat(FinanzAnsicht.wert("12,50 €")).isEqualByComparingTo("12.50");
        assertThat(FinanzAnsicht.wert("zwölf")).isNull();
        assertThat(FinanzAnsicht.wert("")).isNull();
    }
}
