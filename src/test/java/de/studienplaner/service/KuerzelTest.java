package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KuerzelTest {

    @Test
    void leerIstKeinKuerzel() {
        assertThat(Kuerzel.bereinigt(null)).isNull();
        assertThat(Kuerzel.bereinigt("   ")).isNull();
        assertThat(Kuerzel.normalisiert("")).isNull();
        assertThat(Kuerzel.bereinigt("  InfB-GDB ")).isEqualTo("InfB-GDB");
    }

    @Test
    void grossKleinUndLeerzeichenZaehlenNicht() {
        assertThat(Kuerzel.gleich("InfB-GDB", "infb-gdb")).isTrue();
        assertThat(Kuerzel.gleich(" InfB-GDB ", "InfB-GDB")).isTrue();
        assertThat(Kuerzel.gleich("SE 1", "SE1")).isTrue();
        assertThat(Kuerzel.gleich("InfB-GDB", "InfB-IGMO")).isFalse();
        assertThat(Kuerzel.gleich("MATH-Inf/DM", "MATH-Inf")).isFalse();
    }

    @Test
    void ohneKuerzelIstNieEtwasGleich() {
        assertThat(Kuerzel.gleich(null, null)).isFalse();
        assertThat(Kuerzel.gleich("", "SE1")).isFalse();
    }

    @Test
    void meldungNenntKuerzelUndAusweg() {
        assertThat(Kuerzel.doppeltMeldung("SE1")).contains("\"SE1\"").contains("schon").contains("anderes Kürzel")
                .doesNotContain("…");
    }
}
