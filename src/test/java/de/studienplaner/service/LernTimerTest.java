package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class LernTimerTest {

    private static final long MIN = 60_000;

    @Test
    void pauseZaehltNichtUndStoppGibtGanzeMinuten() {
        LernTimer t = LernTimer.starten(1L, 7L, null, null, 0);
        t = t.pausieren(25 * MIN);
        assertThat(t.laeuft()).isFalse();
        assertThat(t.minuten(40 * MIN)).as("Pause zählt nicht").isEqualTo(25);
        t = t.fortsetzen(40 * MIN);
        assertThat(t.minuten(50 * MIN + 59_000)).isEqualTo(35);
        assertThat(LernTimer.stundenMinuten(85)).isEqualTo("01:25");
        assertThat(LernTimer.anzeige(65 * MIN + 9_000)).isEqualTo("1:05:09");
        assertThat(LernTimer.anzeige(5 * MIN + 9_000)).isEqualTo("05:09");
    }

    @Test
    void keineMindestdauer() {
        assertThat(LernTimer.starten(1L, 7L, null, null, 0).minuten(30_000)).isZero();
        assertThat(LernTimer.bloecke(LocalDateTime.of(2026, 11, 13, 10, 0), 0)).isEmpty();
    }

    @Test
    void ueberMitternachtEntstehenZweiBloecke() {
        var b = LernTimer.bloecke(LocalDateTime.of(2026, 11, 14, 0, 30), 90);
        assertThat(b).containsExactly(
                new LernTimer.Block(LocalDate.of(2026, 11, 13), LocalTime.of(22, 59), LocalTime.of(23, 59)),
                new LernTimer.Block(LocalDate.of(2026, 11, 14), LocalTime.of(0, 0), LocalTime.of(0, 30)));
        assertThat(LernTimer.bloecke(LocalDateTime.of(2026, 11, 13, 11, 0), 45))
                .containsExactly(new LernTimer.Block(LocalDate.of(2026, 11, 13), LocalTime.of(10, 15), LocalTime.of(11, 0)));
    }

    @Test
    void derStandUeberlebtAlsTextUndUnlesbaresGibtKeinenTimer() {
        LernTimer t = LernTimer.starten(3L, 7L, 42L, LocalDateTime.of(2026, 11, 13, 10, 0), 1_000).pausieren(61_000);
        assertThat(LernTimer.aus(t.alsText())).isEqualTo(t);
        assertThat(LernTimer.aus("v1;x")).isNull();
        assertThat(LernTimer.aus(null)).isNull();
        assertThat(LernTimer.aus("")).isNull();
        assertThat(t.alsText().length()).isLessThanOrEqualTo(EinstellungService.DATEN_MAX);
    }
}
