package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KuerzelTest {

    @Test
    void leerIstKeinKuerzel() {
        assertThat(Kuerzel.bereinigt(null)).isNull();
        assertThat(Kuerzel.bereinigt("   ")).isNull();
        assertThat(Kuerzel.normalisiert("")).isNull();
        assertThat(Kuerzel.bereinigt("  ZZ-ABC ")).isEqualTo("ZZ-ABC");
    }

    @Test
    void grossKleinUndLeerzeichenZaehlenNicht() {
        assertThat(Kuerzel.gleich("ZZ-ABC", "zz-abc")).isTrue();
        assertThat(Kuerzel.gleich(" ZZ-ABC ", "ZZ-ABC")).isTrue();
        assertThat(Kuerzel.gleich("SE 1", "se1")).isTrue();
        assertThat(Kuerzel.gleich("ZZ-ABC", "ZZ-XYZ")).isFalse();
        assertThat(Kuerzel.gleich("XY-Inf/DM", "XY-Inf")).isFalse();
    }

    @Test
    void ohneKuerzelIstNieEtwasGleich() {
        assertThat(Kuerzel.gleich(null, null)).isFalse();
        assertThat(Kuerzel.gleich("", "ZME")).isFalse();
    }

    @Test
    void meldungNenntKuerzelUndAusweg() {
        assertThat(Kuerzel.doppeltMeldung("ZME")).contains("\"ZME\"").contains("schon").contains("anderes Kürzel")
                .doesNotContain("…");
    }
}
