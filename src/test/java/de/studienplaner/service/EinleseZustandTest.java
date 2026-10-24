package de.studienplaner.service;

import de.studienplaner.service.EinleseZustand.Art;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EinleseZustandTest {

    private long jetzt;
    private final EinleseZustand zustand = new EinleseZustand(() -> jetzt);

    @Test
    void reihenfolgeLeerLaedtFertig() {
        assertThat(zustand.art()).isEqualTo(Art.LEER);
        int lauf = zustand.starten();
        assertThat(zustand.art()).isEqualTo(Art.LAEDT);
        jetzt = 900;
        assertThat(zustand.fertig(lauf, "Gelesen: 3.")).isTrue();
        assertThat(zustand.art()).isEqualTo(Art.FERTIG);
        assertThat(zustand.text()).isEqualTo("Gelesen: 3.");
    }

    @Test
    void einSofortigesErgebnisBleibtMindestensSechshundertMillisekundenEinLaden() {
        int lauf = zustand.starten();
        zustand.fertig(lauf, "Fertig.");
        assertThat(zustand.art()).isEqualTo(Art.LAEDT);
        assertThat(zustand.text()).isEmpty();
        assertThat(zustand.restMs()).isEqualTo(600);
        jetzt = 599;
        assertThat(zustand.art()).isEqualTo(Art.LAEDT);
        assertThat(zustand.restMs()).isEqualTo(1);
        jetzt = 600;
        assertThat(zustand.art()).isEqualTo(Art.FERTIG);
        assertThat(zustand.restMs()).isZero();
    }

    @Test
    void auchEinFehlerWirdErstNachDerMindestdauerGezeigt() {
        int lauf = zustand.starten();
        zustand.fehler(lauf, "Das ging nicht.");
        assertThat(zustand.art()).isEqualTo(Art.LAEDT);
        jetzt = 650;
        assertThat(zustand.art()).isEqualTo(Art.FEHLER);
        assertThat(zustand.text()).isEqualTo("Das ging nicht.");
    }

    @Test
    void einVeraltetesErgebnisWirdIgnoriert() {
        int alt = zustand.starten();
        int neu = zustand.starten();
        assertThat(zustand.fertig(alt, "Alt.")).isFalse();
        jetzt = 1000;
        assertThat(zustand.art()).isEqualTo(Art.LAEDT);
        assertThat(zustand.fertig(neu, "Neu.")).isTrue();
        assertThat(zustand.text()).isEqualTo("Neu.");
    }

    @Test
    void leerenVerwirftEinLaufendesLesen() {
        int lauf = zustand.starten();
        zustand.leeren();
        assertThat(zustand.art()).isEqualTo(Art.LEER);
        assertThat(zustand.fertig(lauf, "Zu spät.")).isFalse();
        assertThat(zustand.art()).isEqualTo(Art.LEER);
    }
}
