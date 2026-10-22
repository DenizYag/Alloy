package de.studienplaner.service;

import de.studienplaner.service.MeldungsAblauf.Art;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Dauer je Art, Ersetzen der laufenden Meldung und Pausieren (die reine Logik des Meldungs-Overlays). */
class MeldungsAblaufTest {

    @Test
    void dauerJeArt() {
        assertThat(MeldungsAblauf.dauer(Art.ERFOLG)).isEqualTo(3000);
        assertThat(MeldungsAblauf.dauer(Art.HINWEIS)).isEqualTo(6000);
        assertThat(MeldungsAblauf.dauer(Art.WARNUNG)).isEqualTo(6000);
        assertThat(MeldungsAblauf.dauer(Art.FEHLER)).isEqualTo(6000);
    }

    @Test
    void erfolgLaeuftNachDreiSekundenAb() {
        MeldungsAblauf ablauf = new MeldungsAblauf();
        ablauf.zeigen(Art.ERFOLG, "Gespeichert.");
        assertThat(ablauf.tick(2900)).isFalse();
        assertThat(ablauf.aktuell()).isPresent();
        assertThat(ablauf.tick(100)).isTrue();
        assertThat(ablauf.aktuell()).isEmpty();
        assertThat(ablauf.tick(100)).as("nichts mehr zu schließen").isFalse();
    }

    @Test
    void eineNeueMeldungErsetztDieLaufendeUndStartetDieZeitNeu() {
        MeldungsAblauf ablauf = new MeldungsAblauf();
        long erste = ablauf.zeigen(Art.ERFOLG, "Eins").orElseThrow().nummer();
        ablauf.tick(2500);
        MeldungsAblauf.Meldung zweite = ablauf.zeigen(Art.FEHLER, "Zwei").orElseThrow();
        assertThat(zweite.nummer()).isGreaterThan(erste);
        assertThat(ablauf.aktuell()).contains(zweite);      // nur eine, kein Stapel
        assertThat(ablauf.tick(5900)).isFalse();             // die volle Zeit der neuen Art
        assertThat(ablauf.tick(100)).isTrue();
    }

    @Test
    void diePauseHaeltDieZeitAnUndDanachLaeuftDieRestzeitWeiter() {
        MeldungsAblauf ablauf = new MeldungsAblauf();
        ablauf.zeigen(Art.ERFOLG, "Gespeichert.");
        ablauf.tick(2000);
        ablauf.pausieren();
        assertThat(ablauf.tick(60_000)).isFalse();
        assertThat(ablauf.aktuell()).isPresent();
        ablauf.fortsetzen();
        assertThat(ablauf.tick(900)).isFalse();
        assertThat(ablauf.tick(100)).isTrue();
    }

    @Test
    void eineNeueMeldungHebtDiePauseAufUndLeererTextSchliesst() {
        MeldungsAblauf ablauf = new MeldungsAblauf();
        ablauf.zeigen(Art.HINWEIS, "Eins");
        ablauf.pausieren();
        ablauf.zeigen(Art.ERFOLG, "Zwei");
        assertThat(ablauf.tick(3000)).isTrue();

        ablauf.zeigen(Art.ERFOLG, "Drei");
        assertThat(ablauf.zeigen(Art.ERFOLG, " ")).isEmpty();
        assertThat(ablauf.aktuell()).isEmpty();
        ablauf.zeigen(Art.FEHLER, "Vier");
        ablauf.schliessen();
        assertThat(ablauf.aktuell()).isEmpty();
    }
}
