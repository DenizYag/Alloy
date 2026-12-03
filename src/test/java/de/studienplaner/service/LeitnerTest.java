package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15 (9): Leitner-System mit 5 Fächern und den Abständen 1, 2, 4, 8, 16 Tage. */
class LeitnerTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 29);

    @Test
    void neueKarteLiegtInFachEinsUndIstHeuteFaellig() {
        assertThat(Leitner.neu(HEUTE)).isEqualTo(new Leitner.Stand(1, HEUTE));
        assertThat(Leitner.faellig(HEUTE, HEUTE)).isTrue();
        assertThat(Leitner.faellig(HEUTE.minusDays(3), HEUTE)).isTrue();
        assertThat(Leitner.faellig(HEUTE.plusDays(1), HEUTE)).isFalse();
        assertThat(Leitner.faellig(null, HEUTE)).isTrue();
    }

    @Test
    void gewusstRueckeEinFachWeiterMitDoppeltemAbstand() {
        assertThat(Leitner.nachAntwort(1, true, HEUTE)).isEqualTo(new Leitner.Stand(2, HEUTE.plusDays(2)));
        assertThat(Leitner.nachAntwort(2, true, HEUTE)).isEqualTo(new Leitner.Stand(3, HEUTE.plusDays(4)));
        assertThat(Leitner.nachAntwort(3, true, HEUTE)).isEqualTo(new Leitner.Stand(4, HEUTE.plusDays(8)));
        assertThat(Leitner.nachAntwort(4, true, HEUTE)).isEqualTo(new Leitner.Stand(5, HEUTE.plusDays(16)));
        assertThat(Leitner.nachAntwort(5, true, HEUTE)).as("Fach 5 bleibt").isEqualTo(new Leitner.Stand(5, HEUTE.plusDays(16)));
    }

    @Test
    void nichtGewusstGehtZurueckInFachEins() {
        assertThat(Leitner.nachAntwort(4, false, HEUTE)).isEqualTo(new Leitner.Stand(1, HEUTE.plusDays(1)));
        assertThat(Leitner.nachAntwort(null, true, HEUTE)).as("unbekanntes Fach zählt als 1").isEqualTo(new Leitner.Stand(2, HEUTE.plusDays(2)));
        assertThat(Leitner.nachAntwort(9, false, HEUTE)).isEqualTo(new Leitner.Stand(1, HEUTE.plusDays(1)));
    }
}
