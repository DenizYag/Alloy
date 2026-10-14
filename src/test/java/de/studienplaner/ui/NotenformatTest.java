package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reiner Unit-Test ohne Spring und ohne JavaFX.
 * Gleiches Paket wie Notenformat, deshalb sind die paket-sichtbaren Methoden erreichbar.
 */
class NotenformatTest {

    @Test
    void formatierenImmerMitKommaUndEinerNachkommastelle() {
        assertThat(Notenformat.formatieren(4)).isEqualTo("4,0");
        assertThat(Notenformat.formatieren(4.0)).isEqualTo("4,0");
        assertThat(Notenformat.formatieren(1.7)).isEqualTo("1,7");
        assertThat(Notenformat.formatieren(null)).isEqualTo("");
    }

    @Test
    void zweiStellenFuerDenDurchschnitt() {
        assertThat(Notenformat.formatierenZweiStellen(new BigDecimal("1.85"))).isEqualTo("1,85");
        assertThat(Notenformat.formatierenZweiStellen(new BigDecimal("1.8"))).isEqualTo("1,80");
        assertThat(Notenformat.formatierenZweiStellen(null)).isEqualTo("");
    }

    @Test
    void anzeigeZeigtBFuerBestandenOhneNote() {
        assertThat(Notenformat.anzeige(true, null)).isEqualTo("B");
        assertThat(Notenformat.anzeige(true, 1.7)).isEqualTo("1,7");
        assertThat(Notenformat.anzeige(false, null)).isEqualTo("");  // nicht bestanden oder offen
        assertThat(Notenformat.anzeige(false, 1.7)).isEqualTo("");
    }

    @Test
    void parsenAkzeptiertPunktUndKomma() {
        assertThat(Notenformat.parsen("4")).isEqualTo(4.0);
        assertThat(Notenformat.parsen("4,0")).isEqualTo(4.0);
        assertThat(Notenformat.parsen("1.7")).isEqualTo(1.7);
        assertThat(Notenformat.parsen(" 1,7 ")).isEqualTo(1.7);
        assertThat(Notenformat.parsen("")).isNull();
    }

    @Test
    void ungueltigerTextGibtVerstaendlicheMeldung() {
        assertThatThrownBy(() -> Notenformat.parsen("abc"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bitte eine Note wie 1,7 eingeben.");
    }
}
