package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 12 (R10-7): Sterne etwas schneller und schräg, dahinter eine ruhig bewegte violette Nebula (rein, ohne JavaFX). */
class SternenNebulaTest {

    @Test
    void sterneZiehenSchnellerUndSchraegUndBleibenImBild() {
        Sternenfeld.Stern hinten = new Sternenfeld.Stern(500, 400, 1, 1, 0, 0);
        assertThat(500 - Sternenfeld.x(hinten, 1, 1280)).as("hinten doppelt so schnell wie in Runde 10 (1,5 px/s)").isGreaterThanOrEqualTo(3);
        assertThat(Sternenfeld.y(hinten, 10, 820)).as("leicht schräg").isNotEqualTo(400.0);
        for (Sternenfeld.Stern s : Sternenfeld.erzeugen(7, 200, 1280, 820)) {
            for (double t : new double[] {0, 1, 100, 10_000}) {
                assertThat(Sternenfeld.y(s, t, 820)).isBetween(0.0, 820.0);
            }
        }
    }

    @Test
    void nebulaBewegtSichRuhigUndBleibtDezent() {
        List<Sternenfeld.Nebel> start = Sternenfeld.nebel(0, 1280, 820);
        List<Sternenfeld.Nebel> spaeter = Sternenfeld.nebel(30, 1280, 820);
        assertThat(start).hasSizeGreaterThanOrEqualTo(5).isEqualTo(Sternenfeld.nebel(0, 1280, 820));
        assertThat(spaeter).isNotEqualTo(start);
        for (double t : new double[] {0, 7, 30, 600, 36_000}) {
            List<Sternenfeld.Nebel> jetzt = Sternenfeld.nebel(t, 1280, 820);
            List<Sternenfeld.Nebel> eineSekundeSpaeter = Sternenfeld.nebel(t + 1, 1280, 820);
            for (int i = 0; i < jetzt.size(); i++) {
                Sternenfeld.Nebel n = jetzt.get(i);
                assertThat(n.x()).isBetween(0.0, 1280.0);
                assertThat(n.y()).isBetween(0.0, 820.0);
                assertThat(n.deckkraft()).as("dezent, Texte bleiben lesbar").isBetween(0.02, 0.25);
                assertThat(n.farbe()).isBetween(0, Sternenfeld.NEBEL_FARBEN - 1);
                double weg = Math.hypot(eineSekundeSpaeter.get(i).x() - n.x(), eineSekundeSpaeter.get(i).y() - n.y());
                assertThat(weg).as("ruhig: wenige Pixel je Sekunde").isLessThan(6);
            }
        }
    }
}
