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

    /** Die Bildfolge (aus Alloy_Start_Animation.mp4 gekürzt): je Bild eine Kachel-Maske, etwa 2 Sekunden, zusammen unter 5 MB. */
    @Test
    void bildfolgeUndMaskenPassenZusammen() throws java.io.IOException {
        java.nio.file.Path ordner = java.nio.file.Path.of("src/main/resources/start");
        try (java.util.stream.Stream<java.nio.file.Path> s = java.nio.file.Files.list(ordner)) {
            java.util.List<java.nio.file.Path> dateien = s.toList();
            long bilder = dateien.stream().filter(p -> p.toString().endsWith(".jpg")).count();
            long groesse = 0;
            for (java.nio.file.Path p : dateien) {
                groesse += java.nio.file.Files.size(p);
            }
            long masken = java.nio.file.Files.readAllLines(ordner.resolve("masken.txt")).stream().filter(z -> !z.isBlank() && !z.startsWith("#")).count();
            assertThat(masken).isEqualTo(bilder);
            assertThat(bilder * 1000 / StartAblauf.FPS).as("Dauer in ms").isBetween(1500L, 2500L);
            assertThat(groesse).isLessThan(5L * 1024 * 1024);
        }
    }

    /** Prüfung 22.11.: die Animation läuft weiter, bis die App steht: nach dem ersten Durchlauf pendelt sie ohne Sprung. */
    @Test
    void bildfolgeMitDreissigBildernJeSekundeUndPendelnBisZumStart() {
        assertThat(StartAblauf.bild(0, 60, 40)).isZero();
        assertThat(StartAblauf.bild(1000, 60, 40)).isEqualTo(30);
        assertThat(StartAblauf.bild(-5, 60, 40)).isZero();
        int vorher = StartAblauf.bild(0, 60, 40);
        for (long ms = 0; ms < 20_000; ms += 1000 / StartAblauf.FPS) {
            int jetzt = StartAblauf.bild(ms, 60, 40);
            assertThat(Math.abs(jetzt - vorher)).as("kein Sprung bei " + ms).isLessThanOrEqualTo(1);
            if (ms > 2000) {
                assertThat(jetzt).as("pendelt im Strahlen-Teil").isBetween(40, 59);
            }
            vorher = jetzt;
        }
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
