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
        // EBWL 3 LP, GDB 6 LP, IGMO 9 LP, WI-BA 12 LP: Rookie / Boss / Nerd = LP × 20 / 25 / 30
        assertThat(werte(3, ModulInfo.LEER)).containsExactly(60, 75, 90);
        assertThat(werte(6, ModulInfo.LEER)).containsExactly(120, 150, 180);
        assertThat(werte(9, ModulInfo.LEER)).containsExactly(180, 225, 270);
        assertThat(werte(12, ModulInfo.LEER)).containsExactly(240, 300, 360);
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
    void dieLernzeitIstLpMalStundenProLp() {
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.ROOKIE)).isEqualByComparingTo("120");
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.BOSS)).isEqualByComparingTo("150");
        assertThat(Aufwandsrechnung.lernzeit(6, Lernstufe.NERD)).isEqualByComparingTo("180");
    }
}