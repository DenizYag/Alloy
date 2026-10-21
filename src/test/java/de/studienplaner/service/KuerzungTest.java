package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Zeilenzahl-Regel der Statistik: höchstens drei Zeilen, der Rest als "+ n weitere". */
class KuerzungTest {

    @Test
    void bisZurGrenzeBleibtAllesSichtbar() {
        for (int n = 0; n <= 3; n++) {
            Kuerzung.Ergebnis<Integer> e = Kuerzung.kuerzen(IntStream.range(0, n).boxed().toList(), 3);
            assertThat(e.sichtbar()).hasSize(n);
            assertThat(e.weitere()).isZero();
            assertThat(e.weitereText()).isNull();
        }
    }

    @Test
    void darueberStehenDreiZeilenUndDieZahlDerWeiterenOhneVerlust() {
        for (int n = 4; n <= 12; n++) {
            List<Integer> liste = IntStream.range(0, n).boxed().toList();
            Kuerzung.Ergebnis<Integer> e = Kuerzung.kuerzen(liste, 3);
            assertThat(e.sichtbar()).containsExactly(0, 1, 2);
            assertThat(e.weitere()).isEqualTo(n - 3);
            assertThat(e.sichtbar().size() + e.weitere()).isEqualTo(n); // nichts geht verloren
            assertThat(e.weitereText()).isEqualTo("+ " + (n - 3) + " weitere");
        }
    }
}
