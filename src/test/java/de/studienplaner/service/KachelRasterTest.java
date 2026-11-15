package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Kacheln schließen jede Lücke: höchstens drei je Zeile, gleichmäßig verteilt, Summe stimmt. */
class KachelRasterTest {

    @Test
    void verteiltGleichmaessigOhneLuecke() {
        assertThat(KachelRaster.zeilen(0)).isEmpty();
        assertThat(KachelRaster.zeilen(1)).containsExactly(1);
        assertThat(KachelRaster.zeilen(2)).containsExactly(2);
        assertThat(KachelRaster.zeilen(4)).containsExactly(2, 2);
        assertThat(KachelRaster.zeilen(5)).containsExactly(3, 2);
        assertThat(KachelRaster.zeilen(7)).containsExactly(3, 2, 2);
        assertThat(KachelRaster.zeilen(8)).containsExactly(3, 3, 2);
        assertThat(KachelRaster.zeilen(9)).containsExactly(3, 3, 3);
        for (int n = 1; n <= 20; n++) {
            List<Integer> z = KachelRaster.zeilen(n);
            assertThat(z.stream().mapToInt(Integer::intValue).sum()).isEqualTo(n);
            assertThat(z).allMatch(k -> k >= 1 && k <= 3);
            assertThat(z.get(0) - z.get(z.size() - 1)).isBetween(0, 1);
        }
    }
}
