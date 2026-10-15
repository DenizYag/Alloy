package de.studienplaner.service;

import de.studienplaner.service.KalenderNavigation.Ansicht;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Testet die reine Navigationslogik des Kalenders. Der 15.10.2026 ist ein Donnerstag in KW 42. */
class KalenderNavigationTest {

    private static final LocalDate DO = LocalDate.of(2026, 10, 15);

    @Test
    void tagSpringtEinenTag() {
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.TAG, 1)).isEqualTo(LocalDate.of(2026, 10, 16));
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.TAG, -1)).isEqualTo(LocalDate.of(2026, 10, 14));
    }

    @Test
    void wocheSpringtSiebenTage() {
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.WOCHE, 1)).isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.WOCHE, -1)).isEqualTo(LocalDate.of(2026, 10, 8));
    }

    @Test
    void monatSpringtEinenMonat() {
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.MONAT, 1)).isEqualTo(LocalDate.of(2026, 11, 15));
        assertThat(KalenderNavigation.verschieben(DO, Ansicht.MONAT, -1)).isEqualTo(LocalDate.of(2026, 9, 15));
    }

    @Test
    void monatswechselAm31JanuarKuerztDenTag() {
        assertThat(KalenderNavigation.verschieben(LocalDate.of(2027, 1, 31), Ansicht.MONAT, 1))
                .isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(KalenderNavigation.verschieben(LocalDate.of(2028, 1, 31), Ansicht.MONAT, 1))
                .isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    void verschiebenBleibtZwischen2000Und2100() {
        assertThat(KalenderNavigation.verschieben(LocalDate.of(2000, 1, 1), Ansicht.TAG, -1))
                .isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(KalenderNavigation.verschieben(LocalDate.of(2100, 12, 31), Ansicht.WOCHE, 1))
                .isEqualTo(LocalDate.of(2100, 12, 31));
    }

    @Test
    void wochenStartIstDerMontag() {
        assertThat(KalenderNavigation.wochenStart(DO)).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(KalenderNavigation.wochenStart(LocalDate.of(2026, 10, 12))).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(KalenderNavigation.wochenStart(LocalDate.of(2026, 10, 18))).isEqualTo(LocalDate.of(2026, 10, 12));
    }

    @Test
    void kalenderwocheDes15Oktober2026IstDie42() {
        assertThat(KalenderNavigation.kalenderwoche(DO)).isEqualTo(42);
        assertThat(KalenderNavigation.kalenderwoche(LocalDate.of(2026, 1, 1))).isEqualTo(1);
    }

    @Test
    void titelFormate() {
        assertThat(KalenderNavigation.titel(DO, Ansicht.TAG)).isEqualTo("Donnerstag, 15.10.2026");
        assertThat(KalenderNavigation.titel(DO, Ansicht.WOCHE)).isEqualTo("KW 42 · 12.10. – 18.10.2026");
        assertThat(KalenderNavigation.titel(DO, Ansicht.MONAT)).isEqualTo("Oktober 2026");
    }
}
