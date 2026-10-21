package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Vorbelegung "heute" (reine Logik) und die Warnung zu leeren Monaten im Stundenkonto. */
class StandardDatumTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @Test
    void einNeuerEintragBekommtHeuteOderDenGewaehltenTag() {
        assertThat(StandardDatum.eintrag(null, HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.eintrag(LocalDate.of(2026, 10, 3), HEUTE)).isEqualTo(LocalDate.of(2026, 10, 3));
        assertThat(StandardDatum.vonEinerSerie(null, HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.vonEinerSerie(LocalDate.of(2026, 11, 2), HEUTE)).isEqualTo(LocalDate.of(2026, 11, 2));
        assertThat(StandardDatum.beschaeftigtSeit(HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.buchung(HEUTE)).isEqualTo(HEUTE);
    }

    @Test
    void aufDerSeiteArbeitGiltHeuteImLaufendenMonatSonstDerErsteDesGewaehltenMonats() {
        assertThat(StandardDatum.einsatzImMonat(YearMonth.of(2026, 10), HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.einsatzImMonat(YearMonth.of(2026, 9), HEUTE)).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(StandardDatum.einsatzImMonat(YearMonth.of(2027, 1), HEUTE)).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(StandardDatum.buchungImMonat(null, HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.buchungImMonat(YearMonth.of(2026, 8), HEUTE)).isEqualTo(LocalDate.of(2026, 8, 1));
    }

    @Test
    void enddatenPruefungsterminUndBisVorHeuteBekommenKeinStandarddatum() {
        assertThat(StandardDatum.enddatum()).isNull();
        assertThat(StandardDatum.pruefungstermin()).isNull();
        assertThat(StandardDatum.bisVorschlag(LocalDate.of(2026, 9, 30), HEUTE)).isNull(); // vor heute
        assertThat(StandardDatum.bisVorschlag(null, HEUTE)).isNull();
        assertThat(StandardDatum.bisVorschlag(HEUTE, HEUTE)).isEqualTo(HEUTE);
        assertThat(StandardDatum.bisVorschlag(LocalDate.of(2027, 3, 31), HEUTE)).isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    void einAbgeschlossenerMonatOhneEinsatzUndBuchungTraegtEineWarnung() {
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(new java.math.BigDecimal("16"), null, 0, LocalDate.of(2026, 8, 1), null,
                HEUTE, List.of(new ArbeitVorkommen(1L, LocalDate.of(2026, 9, 7), 1L, de.studienplaner.model.Verguetung.GEHALT,
                        null, 120, null)), Map.of(YearMonth.of(2026, 8), 480));
        Stundenkonto.Monat august = e.monate().get(2);
        Stundenkonto.Monat september = e.monate().get(1);
        Stundenkonto.Monat oktober = e.monate().get(0);
        assertThat(Stundenkonto.warnung(august)).isNull();   // hat eine Buchung
        assertThat(Stundenkonto.warnung(september)).isNull(); // hat einen Einsatz
        assertThat(Stundenkonto.warnung(oktober)).isNull();  // läuft noch
        Stundenkonto.Ergebnis leer = Stundenkonto.berechnen(new java.math.BigDecimal("16"), null, 0, LocalDate.of(2026, 8, 1),
                null, HEUTE, List.of(), Map.of());
        assertThat(Stundenkonto.warnung(leer.monate().get(1))).isEqualTo(
                "Kein Einsatz und keine Buchung in diesem Monat. Trage Einsätze oder z. B. Urlaub als Buchung ein.");
    }
}
