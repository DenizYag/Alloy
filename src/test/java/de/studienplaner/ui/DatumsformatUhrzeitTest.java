package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Optionale Uhrzeit-Eingabe ohne Haken (reine Logik, ohne JavaFX). */
class DatumsformatUhrzeitTest {

    @Test
    void leeresFeldBedeutetKeineUhrzeit() {
        assertThat(Datumsformat.uhrzeitOptional("")).isNull();
        assertThat(Datumsformat.uhrzeitOptional("   ")).isNull();
        assertThat(Datumsformat.uhrzeitOptional(null)).isNull();
    }

    @Test
    void mitternachtIstEineEchteUhrzeit() {
        assertThat(Datumsformat.uhrzeitOptional("00:00")).isEqualTo(LocalTime.MIDNIGHT);
        assertThat(Datumsformat.uhrzeitOptional("0000")).isEqualTo(LocalTime.MIDNIGHT);
    }

    @Test
    void normaleEingabenWerdenAufgefuellt() {
        assertThat(Datumsformat.uhrzeitOptional("09:30")).isEqualTo(LocalTime.of(9, 30));
        assertThat(Datumsformat.uhrzeitOptional("930")).isEqualTo(LocalTime.of(9, 30));
        assertThat(Datumsformat.uhrzeitOptional("9")).isEqualTo(LocalTime.of(9, 0));
        assertThat(Datumsformat.uhrzeitOptional("1515")).isEqualTo(LocalTime.of(15, 15));
    }

    @Test
    void ungueltigesWirdAbgelehnt() {
        assertThatThrownBy(() -> Datumsformat.uhrzeitOptional("25:00")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ungültig");
        assertThatThrownBy(() -> Datumsformat.uhrzeitOptional("12:75")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Datumsformat.uhrzeitOptional("abc")).isInstanceOf(IllegalArgumentException.class);
    }
}
