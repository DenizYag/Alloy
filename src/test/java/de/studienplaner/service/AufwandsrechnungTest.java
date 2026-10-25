package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandsrechnungTest {

    private static ModulInfo info(Integer praesenz, Integer eigener, String uebungsCp, Integer handbuch) {
        return new ModulInfo(null, null, null, null, null, null, null, uebungsCp == null ? null : new BigDecimal(uebungsCp),
                praesenz, handbuch, eigener);
    }

    private static int[] werte(int cp, ModulInfo info) {
        return Aufwandsrechnung.berechne(cp, info).stufen().stream()
                .mapToInt(s -> s.stunden().intValueExact()).toArray();
    }

    @Test
    void kontrollwerteJeStufeOhnePraesenzabzug() {
        // Lernrhythmen: LP / 6 × 20 / 28 / 35 Einheiten × 2 h
        assertThat(werte(3, ModulInfo.LEER)).containsExactly(20, 28, 35);
        assertThat(werte(6, ModulInfo.LEER)).containsExactly(40, 56, 70);
        assertThat(werte(9, ModulInfo.LEER)).containsExactly(60, 84, 105);
        assertThat(werte(12, ModulInfo.LEER)).containsExactly(80, 112, 140);
        assertThat(Lernstufe.STANDARD).isEqualTo(Lernstufe.BOSS);
    }

    @Test
    void praesenzUebungenUndHandbuchGehenInKeineRechnungEin() {
        int[] ohne = werte(6, ModulInfo.LEER);
        assertThat(werte(6, info(56, null, "3", 124))).containsExactly(ohne);
        assertThat(werte(6, info(0, null, null, null))).containsExactly(ohne);
        assertThat(werte(6, info(400, null, null, null))).containsExactly(ohne); // viel Präsenz zieht nichts ab
    }

    @Test
    void derEigeneLernaufwandErsetztDieRechnung() {
        Aufwand a = Aufwandsrechnung.berechne(6, info(56, 15, null, null));

        assertThat(a.eigenerLernaufwand()).isEqualTo(15);
        assertThat(a.stufen()).isEmpty();
        assertThat(a.creditPoints()).isEqualTo(6);
        assertThat(AufwandText.eigenerWert(a)).isEqualTo("15 h");
    }

    @Test
    void ohneLpGibtEsKeineWerte() {
        assertThat(Aufwandsrechnung.berechne(0, ModulInfo.LEER).stufen()).isEmpty();
        assertThat(Aufwandsrechnung.berechne(-3, ModulInfo.LEER).stufen()).isEmpty();
    }

    @Test
    void dieLernzeitIstLpDurchSechsMalEinheitenMalZweiStunden() {
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.ROOKIE)).isEqualByComparingTo("40");
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.BOSS)).isEqualByComparingTo("56");
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.NERD)).isEqualByComparingTo("70");
        assertThat(Aufwandsrechnung.lernminuten(9, Lernstufe.NERD)).isEqualTo(105 * 60);
        assertThat(Aufwandsrechnung.lernzeit(1, Lernstufe.BOSS)).as("Bruchteile mit zwei Stellen").isEqualByComparingTo("9.33");
    }

    @Test
    void dieZahlDerEinheitenIstDieZielzeitDurchDieEinheitsdauerAufgerundet() {
        long nerd9 = Aufwandsrechnung.lernminuten(9, Lernstufe.NERD);
        assertThat(Aufwandsrechnung.einheiten(nerd9, 120)).as("105 h bei 2 h").isEqualTo(53);
        assertThat(Aufwandsrechnung.einheiten(nerd9, 60)).as("1 h verdoppelt die Zahl").isEqualTo(105);
        assertThat(Aufwandsrechnung.einheiten(nerd9, 90)).isEqualTo(70);
        assertThat(Aufwandsrechnung.einheiten(0, 120)).isZero();
    }
}