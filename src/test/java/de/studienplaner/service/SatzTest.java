package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SatzTest {

    @Test
    void nieZweiPunkteAmEnde() {
        assertThat(Satz.ende("Letzter Lauf 5,0 km am 03.11.")).isEqualTo("Letzter Lauf 5,0 km am 03.11.");
        assertThat(Satz.ende("Letzter Lauf 5,0 km")).isEqualTo("Letzter Lauf 5,0 km.");
        assertThat(Satz.ende("Weiter …")).isEqualTo("Weiter …");
    }
}
