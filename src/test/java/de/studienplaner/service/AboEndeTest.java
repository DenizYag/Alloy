package de.studienplaner.service;

import de.studienplaner.service.LebenRechnung.Buchung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** P7: Eine monatliche Buchung mit „Läuft bis“ wiederholt sich bis einschließlich dieses Monats, danach nicht mehr (reine Logik). */
class AboEndeTest {

    private static final Buchung ABO = new Buchung(1L, LocalDate.of(2026, 1, 31), new BigDecimal("9.99"), false, "Abo", "Streaming", true,
            false, null, null, LocalDate.of(2026, 4, 1));

    @Test
    void aboLaeuftBisEinschliesslichDesLetztenMonats() {
        List<Buchung> alle = List.of(ABO);
        assertThat(LebenRechnung.monat(alle, YearMonth.of(2026, 1)).ausgaben()).isEqualByComparingTo("9.99");
        assertThat(LebenRechnung.monat(alle, YearMonth.of(2026, 2)).buchungen()).singleElement()
                .satisfies(b -> assertThat(b.datum()).isEqualTo(LocalDate.of(2026, 2, 28)));
        assertThat(LebenRechnung.monat(alle, YearMonth.of(2026, 4)).ausgaben()).isEqualByComparingTo("9.99");
        assertThat(LebenRechnung.monat(alle, YearMonth.of(2026, 5)).buchungen()).isEmpty();
        assertThat(LebenRechnung.imMonat(ABO, YearMonth.of(2026, 5))).isFalse();
        assertThat(LebenRechnung.imMonat(ABO, YearMonth.of(2025, 12))).isFalse();
    }

    @Test
    void ohneEndeWiederholtSichWeiter() {
        Buchung miete = new Buchung(2L, LocalDate.of(2026, 1, 1), new BigDecimal("400"), false, "Miete", null, true);
        assertThat(LebenRechnung.monat(List.of(miete), YearMonth.of(2030, 7)).ausgaben()).isEqualByComparingTo("400.00");
    }

    @Test
    void prognoseRechnetDasAboNurBisZumLetztenMonat() {
        // eine Einnahme je Monat, damit es einen Schnitt gibt; das Abo endet im April
        Buchung lohn = new Buchung(3L, LocalDate.of(2026, 1, 1), new BigDecimal("500"), true, "Lohn", "Firma", true);
        Buchung stand = new Buchung(4L, LocalDate.of(2026, 3, 31), new BigDecimal("1"), false, "Essen", "Mensa", false); // Stand: Ende März
        FinanzMuster.Bilanz b = FinanzMuster.bilanz(List.of(ABO, lohn, stand), YearMonth.of(2026, 3), 3, 3);
        assertThat(b.rechenweg()).extracting(FinanzMuster.Prognosemonat::monat)
                .containsExactly(YearMonth.of(2026, 4), YearMonth.of(2026, 5), YearMonth.of(2026, 6));
        assertThat(b.rechenweg().get(0).festAus()).isEqualByComparingTo("9.99");
        assertThat(b.rechenweg().get(1).festAus()).isEqualByComparingTo("0");
        assertThat(b.rechenweg().get(1).festEin()).isEqualByComparingTo("500");
    }

    @Test
    void beendetesAboIstKeineWiederkehrendeZahlungMehr() {
        assertThat(FinanzMuster.wiederkehrend(List.of(ABO), LocalDate.of(2026, 3, 15))).hasSize(1);
        assertThat(FinanzMuster.wiederkehrend(List.of(ABO), LocalDate.of(2026, 6, 15))).isEmpty();
    }
}
