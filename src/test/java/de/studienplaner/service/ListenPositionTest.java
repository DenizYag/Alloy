package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ListenPositionTest {

    @Test
    void eineListeDieRechtsUeberstuendeRutschtNachLinks() {
        // Fenster 1000 breit, Liste 210: höchstens bis 1000 - 210 - 8 = 782
        assertThat(ListenPosition.klemmen(900, 210, 1000, 8)).isEqualTo(782);
        assertThat(ListenPosition.links(900, 980, 210, 1000, false)).isEqualTo(782);
    }

    @Test
    void wasPasstBleibtUnveraendert() {
        assertThat(ListenPosition.klemmen(300, 210, 1000, 8)).isEqualTo(300);
        assertThat(ListenPosition.links(300, 380, 210, 1000, false)).isEqualTo(300);
    }

    @Test
    void randfaelle() {
        assertThat(ListenPosition.klemmen(-20, 210, 1000, 8)).isEqualTo(8); // links nie außerhalb
        assertThat(ListenPosition.klemmen(782, 210, 1000, 8)).isEqualTo(782); // genau am Rand
        assertThat(ListenPosition.klemmen(5, 500, 400, 8)).isEqualTo(8); // breiter als das Fenster
    }

    @Test
    void dasProfilIstRechtsbuendigZumKnopf() {
        // Knopf von 880 bis 1000-15=985: Liste 210 breit beginnt bei 985-210=775, bleibt aber 8 px vom Rand weg
        assertThat(ListenPosition.links(880, 985, 210, 1000, true)).isEqualTo(775);
        assertThat(ListenPosition.links(880, 999, 210, 1000, true)).isEqualTo(782);
        // ein linker Knopf, dessen rechtsbündige Liste links überstünde, beginnt am Rand
        assertThat(ListenPosition.links(10, 60, 210, 1000, true)).isEqualTo(8);
    }
}
