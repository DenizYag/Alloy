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

    /** Runde 8: Eine lange Meldung bleibt so lange stehen, dass man sie ganz lesen kann (etwa 15 Zeichen je Sekunde). */
    @Test
    void langeMeldungenBleibenLaenger() {
        assertThat(MeldungsAblauf.dauer(Art.WARNUNG, "Kurz.")).isEqualTo(6000);
        assertThat(MeldungsAblauf.dauer(Art.ERFOLG, "Gespeichert.")).isEqualTo(3000);
        String lang = "x".repeat(300);
        assertThat(MeldungsAblauf.dauer(Art.WARNUNG, lang)).isGreaterThanOrEqualTo(20_000);
        assertThat(MeldungsAblauf.dauer(Art.ERFOLG, lang)).isGreaterThanOrEqualTo(20_000);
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
    void eigeneDauerFuenfzehnSekundenUndAnsehenStartetDieZeitNichtNeu() {
        assertThat(MeldungsAblauf.DAUER_PDF_GESPEICHERT_MS).isEqualTo(15_000);
        MeldungsAblauf ablauf = new MeldungsAblauf();
        ablauf.zeigen(Art.ERFOLG, "PDF gespeichert", MeldungsAblauf.DAUER_PDF_GESPEICHERT_MS);
        assertThat(ablauf.tick(10_000)).as("nach 10 s noch da (Erfolg sonst 3 s)").isFalse();
        ablauf.pausieren();
        ablauf.tick(60_000);
        ablauf.fortsetzen();
        assertThat(ablauf.tick(4900)).isFalse();
        assertThat(ablauf.tick(100)).as("Restzeit 5 s, kein Neustart nach dem Ansehen").isTrue();

        ablauf.zeigen(Art.ERFOLG, "Gespeichert.");
        assertThat(ablauf.tick(3000)).as("andere Erfolgsmeldungen bleiben bei 3 s").isTrue();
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
