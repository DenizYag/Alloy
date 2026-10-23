package de.studienplaner.service;

import de.studienplaner.service.Aufwandsrechnung.Aufwand;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandsrechnungTest {

    private static int lern(int cp, Integer praesenz, Lernstufe stufe) {
        return Aufwandsrechnung.ganzeStunden(Aufwandsrechnung.lernaufwand(cp, praesenz, stufe));
    }

    private static ModulInfo info(Integer praesenz, Integer eigener, String uebungsCp, Integer handbuch) {
        return new ModulInfo(null, null, null, null, null, null, null, uebungsCp == null ? null : new BigDecimal(uebungsCp),
                praesenz, handbuch, eigener);
    }

    @Test
    void kontrollwerteJeStufe() {
        // CP, Präsenz, Rookie, Boss, Nerd (EBWL, GDB, IGMO, WI-BA)
        int[][] tabelle = {
                {3, 28, 32, 47, 62},
                {6, 56, 64, 94, 124},
                {9, 84, 96, 141, 186},
                {12, 0, 240, 300, 360}
        };
        for (int[] z : tabelle) {
            assertThat(lern(z[0], z[1], Lernstufe.ROOKIE)).as(z[0] + " CP Rookie").isEqualTo(z[2]);
            assertThat(lern(z[0], z[1], Lernstufe.BOSS)).as(z[0] + " CP Boss").isEqualTo(z[3]);
            assertThat(lern(z[0], z[1], Lernstufe.NERD)).as(z[0] + " CP Nerd").isEqualTo(z[4]);
        }
    }

    @Test
    void gesamtaufwandIstCpMalStundenProCp() {
        assertThat(Aufwandsrechnung.gesamt(6, Lernstufe.ROOKIE)).isEqualByComparingTo("120");
        assertThat(Aufwandsrechnung.gesamt(6, Lernstufe.BOSS)).isEqualByComparingTo("150");
        assertThat(Aufwandsrechnung.gesamt(6, Lernstufe.NERD)).isEqualByComparingTo("180");
        assertThat(Lernstufe.STANDARD).isEqualTo(Lernstufe.BOSS);
    }

    @Test
    void ohnePraesenzwertWirdExaktGeschaetztUndErstZurAnzeigeGerundet() {
        assertThat(Aufwandsrechnung.ganzeStunden(Aufwandsrechnung.praesenz(3, null))).isEqualTo(28);
        assertThat(Aufwandsrechnung.ganzeStunden(Aufwandsrechnung.praesenz(6, null))).isEqualTo(56);
        assertThat(Aufwandsrechnung.ganzeStunden(Aufwandsrechnung.praesenz(9, null))).isEqualTo(84);
        BigDecimal vier = Aufwandsrechnung.praesenz(4, null);
        assertThat(vier.doubleValue()).isCloseTo(37.3333333, org.assertj.core.data.Offset.offset(0.0001)); // exakt, nicht 37
        assertThat(Aufwandsrechnung.ganzeStunden(vier)).isEqualTo(37);
        assertThat(AufwandText.stunden(vier)).isEqualTo("37 h");
        assertThat(Aufwandsrechnung.istGeschaetzt(null)).isTrue();
    }

    @Test
    void dieSchaetzungWirdErstAmEndeGerundet() {
        // 4 CP: Präsenz 37,33; Boss 100 − 37,33 = 62,67 → 63; Nerd 120 − 37,33 = 82,67 → 83; Rookie 80 − 37,33 = 42,67 → 43.
        assertThat(lern(4, null, Lernstufe.BOSS)).isEqualTo(63);
        assertThat(lern(4, null, Lernstufe.NERD)).isEqualTo(83);
        assertThat(lern(4, null, Lernstufe.ROOKIE)).isEqualTo(43);
    }

    @Test
    void einGespeicherterNullWertIstKeineSchaetzung() {
        assertThat(Aufwandsrechnung.istGeschaetzt(0)).isFalse();
        assertThat(Aufwandsrechnung.praesenz(12, 0)).isEqualByComparingTo("0");
        Aufwand a = Aufwandsrechnung.berechne(12, info(0, null, null, null));
        assertThat(a.praesenzGeschaetzt()).isFalse();
        assertThat(a.stufen().get(1).lernaufwand()).isEqualByComparingTo("300");
    }

    @Test
    void derLernaufwandIstNieNegativ() {
        // 3 CP Rookie: Gesamt 60, Präsenz 100 → 0.
        assertThat(Aufwandsrechnung.lernaufwand(3, 100, Lernstufe.ROOKIE)).isEqualByComparingTo("0");
        assertThat(Aufwandsrechnung.berechne(3, info(100, null, null, null)).stufen().get(0).lernaufwand().signum()).isZero();
    }

    @Test
    void derEigeneLernaufwandErsetztDieRechnung() {
        Aufwand a = Aufwandsrechnung.berechne(6, info(56, 90, null, null));

        assertThat(a.eigenerLernaufwand()).isEqualTo(90);
        a.stufen().forEach(s -> assertThat(s.lernaufwand()).isNull()); // keine gerechneten Werte daneben
        assertThat(a.stufen().get(1).gesamt()).isEqualByComparingTo("150");
        assertThat(AufwandText.eigenerWert(a)).isEqualTo("90 h");
    }

    @Test
    void derUebungsanteilIstNurAnzeigeUndKeinTeilDesLernaufwands() {
        Aufwand ohne = Aufwandsrechnung.berechne(6, info(56, null, null, null));
        Aufwand mit = Aufwandsrechnung.berechne(6, info(56, null, "3", null));

        assertThat(ohne.uebungsCp()).isNull();
        assertThat(ohne.uebungsStunden()).isNull();
        assertThat(mit.uebungsStunden()).isEqualByComparingTo("75"); // 3 CP × 25 (Boss)
        for (int i = 0; i < 3; i++) {
            assertThat(mit.stufen().get(i).lernaufwand()).isEqualByComparingTo(ohne.stufen().get(i).lernaufwand());
        }
        assertThat(Aufwandsrechnung.uebungsanteil(new BigDecimal("1.5"), Lernstufe.BOSS)).isEqualByComparingTo("37.5");
        assertThat(AufwandText.uebungenWert(mit)).isEqualTo("3 CP");
        assertThat(AufwandText.uebungenWert(Aufwandsrechnung.berechne(6, info(56, null, "1.5", null))))
                .isEqualTo("1,5 CP");
        assertThat(AufwandText.stundenGenau(Aufwandsrechnung.berechne(6, info(56, null, "1.5", null)).uebungsStunden()))
                .isEqualTo("37,5 h");
    }

    @Test
    void dasHandbuchIstNurAnzeigeUndEntsprichtNerdMitEinerStundeToleranz() {
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, 124)).entsprichtNerd()).isTrue();
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, 125)).entsprichtNerd()).isTrue();
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, 123)).entsprichtNerd()).isTrue();
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, 126)).entsprichtNerd()).isFalse();
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, null)).entsprichtNerd()).isFalse();
        assertThat(AufwandText.handbuchName(Aufwandsrechnung.berechne(6, info(56, null, null, 124))))
                .isEqualTo("Laut Modulhandbuch (entspricht Gründlich)");
        assertThat(AufwandText.handbuchName(Aufwandsrechnung.berechne(6, info(56, null, null, 140))))
                .isEqualTo("Laut Modulhandbuch");
        // Das Handbuch verändert keine Rechnung.
        assertThat(Aufwandsrechnung.berechne(6, info(56, null, null, 140)).stufen().get(2).lernaufwand())
                .isEqualByComparingTo("124");
    }

    @Test
    void dasBeispielGdbBoss() {
        // Gesamtaufwand 150 h, Präsenz 56 h, Lernaufwand 94 h, davon Übungen 75 h (3 CP), Handbuch 124 h Selbststudium.
        Aufwand a = Aufwandsrechnung.berechne(6, info(56, null, "3", 124));
        assertThat(a.stufen().get(1).gesamt()).isEqualByComparingTo("150");
        assertThat(a.praesenz()).isEqualByComparingTo("56");
        assertThat(a.stufen().get(1).lernaufwand()).isEqualByComparingTo("94");
        assertThat(a.uebungsStunden()).isEqualByComparingTo("75");
        assertThat(a.entsprichtNerd()).isTrue();
    }
}
