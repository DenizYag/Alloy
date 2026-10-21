package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Die Daten des Mini-Balkendiagramms im Stundenkonto: letzte 6 abgeschlossene Monate plus laufender Monat, Skalierung. */
class KontoBalkenTest {

    private static final BigDecimal SOLL = new BigDecimal("16");
    private static final BigDecimal WOCHEN = new BigDecimal("4.33");
    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    /** Ein Konto ab dem gegebenen Monat; jeder Monat hat die angegebenen Gutschriften (Minuten) und sonst keine Einsätze. */
    private static Stundenkonto.Ergebnis konto(LocalDate beginn, Map<YearMonth, Integer> gutschriften) {
        return Stundenkonto.berechnen(SOLL, WOCHEN, 0, beginn, null, HEUTE, List.of(), gutschriften);
    }

    @Test
    void zeigtDieLetztenSechsAbgeschlossenenMonateUndDenLaufendenMonatMarkiert() {
        KontoBalken.Daten daten = KontoBalken.berechnen(konto(LocalDate.of(2026, 1, 1), Map.of()).monate());

        assertThat(daten.balken()).extracting(KontoBalken.Balken::kuerzel)
                .containsExactly("Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt");
        // alt zuerst; nur der letzte Balken (Oktober) ist der laufende Monat
        assertThat(daten.balken()).extracting(KontoBalken.Balken::laeuft)
                .containsExactly(false, false, false, false, false, false, true);
        assertThat(daten.balken().get(6).tooltip()).isEqualTo("Oktober 2026: −69,28 h (Prognose)");
        assertThat(daten.balken().get(0).tooltip()).isEqualTo("April 2026: −69,28 h");
    }

    @Test
    void mitNurEinemMonatGibtEsNurDiesenBalken() {
        KontoBalken.Daten daten = KontoBalken.berechnen(konto(LocalDate.of(2026, 10, 1), Map.of()).monate());
        assertThat(daten.balken()).hasSize(1);
        assertThat(daten.balken().get(0).laeuft()).isTrue();
        assertThat(daten.balken().get(0).kuerzel()).isEqualTo("Okt");
    }

    @Test
    void dieSkalierungTeiltDieFlaecheImVerhaeltnisVonPlusZuMinus() {
        // Juli +10 h (600 min), August 0, September −5 h; Oktober läuft (−Soll)
        Stundenkonto.Ergebnis e = konto(LocalDate.of(2026, 7, 1), Map.of(YearMonth.of(2026, 7), 4157 + 600,
                YearMonth.of(2026, 8), 4157, YearMonth.of(2026, 9), 4157 - 300, YearMonth.of(2026, 10), 4157));
        KontoBalken.Daten daten = KontoBalken.berechnen(e.monate());

        assertThat(daten.maxPlusMinuten()).isEqualTo(600);
        assertThat(daten.maxMinusMinuten()).isEqualTo(300);
        assertThat(daten.nullLinie()).isCloseTo(600.0 / 900, within(1e-9));
        assertThat(daten.hoehe(daten.balken().get(0))).isCloseTo(600.0 / 900, within(1e-9)); // Juli
        assertThat(daten.hoehe(daten.balken().get(1))).isZero();                              // August
        assertThat(daten.hoehe(daten.balken().get(2))).isCloseTo(300.0 / 900, within(1e-9)); // September
    }

    @Test
    void sindAlleBalkenPositivLiegtDieNullLinieUntenSindAlleNegativLiegtSieOben() {
        Stundenkonto.Ergebnis plus = konto(LocalDate.of(2026, 9, 1), Map.of(YearMonth.of(2026, 9), 4157 + 120,
                YearMonth.of(2026, 10), 4157 + 60));
        KontoBalken.Daten oben = KontoBalken.berechnen(plus.monate());
        assertThat(oben.maxMinusMinuten()).isZero();
        assertThat(oben.nullLinie()).isEqualTo(1.0);

        Stundenkonto.Ergebnis minus = konto(LocalDate.of(2026, 9, 1), Map.of());
        KontoBalken.Daten unten = KontoBalken.berechnen(minus.monate());
        assertThat(unten.maxPlusMinuten()).isZero();
        assertThat(unten.nullLinie()).isZero();
        assertThat(unten.hoehe(unten.balken().get(0))).isEqualTo(1.0);
    }

    @Test
    void ohneJedenAusschlagLiegtDieNullLinieInDerMitte() {
        KontoBalken.Daten daten = new KontoBalken.Daten(List.of(), 0, 0);
        assertThat(daten.nullLinie()).isEqualTo(0.5);
    }
}
