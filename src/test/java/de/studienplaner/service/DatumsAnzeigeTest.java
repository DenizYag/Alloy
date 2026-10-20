package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Auswahlkalender öffnet im ersten gültigen Monat (reine Logik). */
class DatumsAnzeigeTest {

    // Semester 3 = WiSe 2027/28: Prüfungsphase 15.01.2028 - 31.03.2028
    private static final SemesterDatum.Pruefungsphase PHASE =
            SemesterDatum.pruefungsphase(3, 1, LocalDate.of(2027, 2, 10));

    @Test
    void leerOeffnetImErstenMonatDerPhase() {
        assertThat(DatumsAnzeige.startTag(null, PHASE)).isEqualTo(LocalDate.of(2028, 1, 15));
        assertThat(DatumsAnzeige.ersterMonat(null, PHASE)).isEqualTo(YearMonth.of(2028, 1));
    }

    @Test
    void wertInDerPhaseOeffnetBeiDiesemWert() {
        LocalDate wert = LocalDate.of(2028, 3, 10);
        assertThat(DatumsAnzeige.startTag(wert, PHASE)).isEqualTo(wert);
        assertThat(DatumsAnzeige.ersterMonat(wert, PHASE)).isEqualTo(YearMonth.of(2028, 3));
    }

    @Test
    void wertAusserhalbOeffnetImErstenMonatDerPhase() {
        assertThat(DatumsAnzeige.ersterMonat(LocalDate.of(2027, 3, 1), PHASE)).isEqualTo(YearMonth.of(2028, 1));
        assertThat(DatumsAnzeige.ersterMonat(LocalDate.of(2028, 4, 1), PHASE)).isEqualTo(YearMonth.of(2028, 1));
    }

    @Test
    void grenzenGehoerenDazu() {
        assertThat(DatumsAnzeige.startTag(LocalDate.of(2028, 1, 15), PHASE)).isEqualTo(LocalDate.of(2028, 1, 15));
        assertThat(DatumsAnzeige.startTag(LocalDate.of(2028, 3, 31), PHASE)).isEqualTo(LocalDate.of(2028, 3, 31));
    }

    @Test
    void ohnePhaseBleibtDerWert() {
        assertThat(DatumsAnzeige.startTag(LocalDate.of(2027, 3, 1), null)).isEqualTo(LocalDate.of(2027, 3, 1));
    }
}
