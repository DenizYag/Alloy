package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (Teil 9): der Weltraum-Hintergrund bleibt gleich, driftet ruhig und bleibt im Bild. */
class SternenfeldTest {

    @Test
    void immerDieselbenSterneImBild() {
        List<Sternenfeld.Stern> a = Sternenfeld.erzeugen(7, 200, 1280, 820);
        assertThat(a).hasSize(200).isEqualTo(Sternenfeld.erzeugen(7, 200, 1280, 820));
        for (Sternenfeld.Stern s : a) {
            for (double t : new double[] {0, 1, 100, 10_000}) {
                assertThat(Sternenfeld.x(s, t, 1280)).isBetween(0.0, 1280.0);
                assertThat(Sternenfeld.helligkeit(s, t)).isBetween(s.hell() * 0.6, s.hell());
            }
        }
    }

    @Test
    void hintenLangsamerAlsVorn() {
        Sternenfeld.Stern hinten = new Sternenfeld.Stern(500, 10, 1, 1, 0, 0);
        Sternenfeld.Stern vorn = new Sternenfeld.Stern(500, 10, 1, 1, 2, 0);
        assertThat(500 - Sternenfeld.x(hinten, 10, 1280)).isLessThan(500 - Sternenfeld.x(vorn, 10, 1280));
        assertThat(500 - Sternenfeld.x(vorn, 1, 1280)).as("ruhig: wenige Pixel je Sekunde").isLessThan(10);
    }
}
