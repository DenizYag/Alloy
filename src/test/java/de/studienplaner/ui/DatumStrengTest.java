package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Datumseingaben werden streng geprüft: Tage, die es nicht gibt, werden nie zurechtgerückt. */
class DatumStrengTest {

    private static void ungueltig(String text) {
        assertThatThrownBy(() -> Datumsformat.datumLesen(text))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Dieses Datum gibt es nicht. Bitte prüfe Tag und Monat.");
    }

    @Test
    void einunddreissigsterFebruarGibtEsNicht() {
        ungueltig("31.02.2027");
    }

    @Test
    void neunundzwanzigsterFebruarNurImSchaltjahr() {
        assertThat(Datumsformat.datumLesen("29.02.2028")).isEqualTo(LocalDate.of(2028, 2, 29));
        ungueltig("29.02.2027");
    }

    @Test
    void einunddreissigsterNurInLangenMonaten() {
        assertThat(Datumsformat.datumLesen("30.04.2027")).isEqualTo(LocalDate.of(2027, 4, 30));
        ungueltig("31.04.2027");
        assertThat(Datumsformat.datumLesen("31.03.2027")).isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    void leerIstKeinFehler() {
        assertThat(Datumsformat.datumLesen("")).isNull();
        assertThat(Datumsformat.datumLesen("   ")).isNull();
        assertThat(Datumsformat.datumLesen(null)).isNull();
    }

    @Test
    void ungueltigeMonateTageUndTexte() {
        ungueltig("00.01.2027");
        ungueltig("15.13.2027");
        ungueltig("morgen");
    }

    @Test
    void zellbearbeitungLehntEinNichtVorhandenesDatumAb() {
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Datum", "31.02.2027", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Dieses Datum gibt es nicht. Bitte prüfe Tag und Monat.");
    }
}
