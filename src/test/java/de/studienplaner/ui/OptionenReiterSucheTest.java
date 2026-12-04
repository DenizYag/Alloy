package de.studienplaner.ui;

import de.studienplaner.service.OptionenText;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Link-Kontext {@code OPTIONEN:<Name>} findet den Reiter über den deutschen und den sichtbaren Namen. */
class OptionenReiterSucheTest {

    @Test
    void deutscheNamenDerTippLinksFindenIhrenReiter() {
        assertThat(OptionenAnsicht.reiterIndex("Lern-Planer")).isEqualTo(3);
        assertThat(OptionenAnsicht.reiterIndex("Anzeige")).isEqualTo(2);
        assertThat(OptionenAnsicht.reiterIndex("Stammdaten")).isEqualTo(1);
    }

    @Test
    void sichtbareNamenFindenIhrenReiter() {
        assertThat(OptionenAnsicht.reiterIndex(OptionenText.REITER_LERNPLANER)).isEqualTo(3);
        assertThat(OptionenAnsicht.reiterIndex(OptionenText.REITER_ANZEIGE)).isEqualTo(2);
        assertThat(OptionenAnsicht.reiterIndex(OptionenText.REITER_STAMMDATEN)).isEqualTo(1);
    }

    @Test
    void unbekanntOderLeerOeffnetAllgemein() {
        assertThat(OptionenAnsicht.reiterIndex(null)).isZero();
        assertThat(OptionenAnsicht.reiterIndex("Unbekannt")).isZero();
    }
}
