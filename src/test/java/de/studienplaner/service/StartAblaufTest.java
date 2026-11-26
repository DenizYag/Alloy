package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Runde 10 (Teil 8): Regeln der Startanimation. */
class StartAblaufTest {

    @Test
    void nurMitOptionUndNieInDerTestruhe() {
        assertThat(StartAblauf.zeigen(true, null)).isTrue();
        assertThat(StartAblauf.zeigen(false, null)).isFalse();
        assertThat(StartAblauf.zeigen(true, "an")).isFalse();
    }

    // Runde 11 (Anforderung geändert, 26.11.): die Bildfolge ist durch eine gezeichnete Startkarte ersetzt (Tests zu Bildern und Pendeln entfallen)
    @Test
    void ausblendenIstKurz() {
        assertThat(StartAblauf.AUSBLENDEN_MS).isLessThanOrEqualTo(500);
    }

    @Test
    void derLadebalkenFolgtDerLetztenDauerUndWirdNieVorDemFensterVoll() {
        assertThat(StartAblauf.fortschritt(0, 4000, 0)).isZero();
        assertThat(StartAblauf.fortschritt(2000, 4000, 0)).isCloseTo(0.45, within(1e-9));
        assertThat(StartAblauf.fortschritt(4000, 4000, 0)).isCloseTo(0.9, within(1e-9));
        assertThat(StartAblauf.fortschritt(60_000, 4000, 0)).isLessThanOrEqualTo(0.97).isGreaterThan(0.96);
        // ein Zwischenstand der App zieht nach vorn, nie zurück und nie auf 100 %
        assertThat(StartAblauf.fortschritt(1000, 4000, 0.8)).isEqualTo(0.8);
        assertThat(StartAblauf.fortschritt(3800, 4000, 0.5)).isCloseTo(0.855, within(1e-9));
        assertThat(StartAblauf.fortschritt(100, 4000, 1.0)).isEqualTo(0.97);
        // ohne gemerkte Dauer gilt der Standard
        assertThat(StartAblauf.fortschritt(StartAblauf.ERWARTET_STANDARD_MS, 0, 0)).isCloseTo(0.9, within(1e-9));
    }
}
