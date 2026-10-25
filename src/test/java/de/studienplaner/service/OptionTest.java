package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Liste der Optionen: Standardwerte, erlaubte Werte und das Lesen unbrauchbarer Texte (immer Standard, nie Fehler). */
class OptionTest {

    @Test
    void dieStandardwerteSindFestgelegt() {
        assertThat(Option.EINHEITSDAUER.getStandard()).isEqualTo(120);
        assertThat(Option.ANSTEHEND_TAGE.getStandard()).isEqualTo(30);
        assertThat(Option.ANSTEHEND_ANZAHL.getStandard()).isEqualTo(20);
        assertThat(Option.EINHEIT_BEZEICHNUNG.getStandard()).isEqualTo(0); // LP
    }

    @Test
    void jederStandardwertIstErlaubtUndSchluesselSindEindeutig() {
        java.util.Set<String> schluessel = new java.util.HashSet<>();
        for (Option option : Option.values()) {
            assertThat(option.istErlaubt(option.getStandard())).as(option.name()).isTrue();
            assertThat(schluessel.add(option.getSchluessel())).as("Schlüssel " + option.name()).isTrue();
        }
    }

    @Test
    void einheitsdauerKenntEineEineinhalbUndZweiStunden() {
        assertThat(Option.EINHEITSDAUER.getErlaubt()).containsExactly(60, 90, 120);
        assertThat(Option.EINHEITSDAUER.istErlaubt(45)).isFalse();
    }

    @Test
    void lesenLiefertBeiMuellFehlendemOderUnerlaubtemWertDenStandard() {
        assertThat(Option.EINHEITSDAUER.lesen(null)).isEqualTo(120);
        assertThat(Option.EINHEITSDAUER.lesen("")).isEqualTo(120);
        assertThat(Option.EINHEITSDAUER.lesen("abc")).isEqualTo(120);
        assertThat(Option.EINHEITSDAUER.lesen("75")).isEqualTo(120);
        assertThat(Option.ANSTEHEND_TAGE.lesen("-3")).isEqualTo(30);
    }

    @Test
    void lesenAkzeptiertErlaubteWerteAuchMitLeerzeichen() {
        assertThat(Option.EINHEITSDAUER.lesen("90")).isEqualTo(90);
        assertThat(Option.ANSTEHEND_ANZAHL.lesen(" 50 ")).isEqualTo(50);
    }
}
