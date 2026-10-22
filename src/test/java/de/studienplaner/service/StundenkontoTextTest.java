package de.studienplaner.service;

import de.studienplaner.service.StundenkontoText.Art;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Klartext-Texte der Statuskarte: Zahl mit Worten, ein Satz ohne Zahl, Monatsnamen. */
class StundenkontoTextTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @Test
    void minusZeigtZahlOhneVorzeichenMitWortImMinus() {
        assertThat(StundenkontoText.anzeige(-9934).text()).isEqualTo("165,57 h im Minus");
        assertThat(StundenkontoText.anzeige(-9934).zahl()).isEqualTo("165,57 h");
        assertThat(StundenkontoText.anzeige(-9934).wort()).isEqualTo("im Minus");
        assertThat(StundenkontoText.satz(-9934)).isEqualTo("Du hast bisher weniger gearbeitet, als vereinbart war.");
    }

    @Test
    void plusZeigtZahlMitWortImPlus() {
        assertThat(StundenkontoText.anzeige(750).text()).isEqualTo("12,50 h im Plus");
        assertThat(StundenkontoText.satz(750)).isEqualTo("Du hast bisher mehr gearbeitet, als vereinbart war.");
    }

    @Test
    void nullIstAusgeglichenOhneZahl() {
        assertThat(StundenkontoText.anzeige(0).text()).isEqualTo("ausgeglichen");
        assertThat(StundenkontoText.anzeige(0).wort()).isEmpty();
        assertThat(StundenkontoText.satz(0)).isEqualTo("Du hast genau so viel gearbeitet, wie vereinbart war.");
    }

    @Test
    void dieAnzeigeRundetAufZweiStellenSoGiltEinWinzigerWertAlsAusgeglichen() {
        assertThat(StundenkontoText.art(new BigDecimal("0.004"))).isEqualTo(Art.AUSGEGLICHEN);
        assertThat(StundenkontoText.art(new BigDecimal("-0.004"))).isEqualTo(Art.AUSGEGLICHEN);
        assertThat(StundenkontoText.art(new BigDecimal("0.005"))).isEqualTo(Art.PLUS);
        assertThat(StundenkontoText.art(new BigDecimal("-0.005"))).isEqualTo(Art.MINUS);
        // in ganzen Minuten ist schon 1 Minute (0,02 h) nicht mehr ausgeglichen
        assertThat(StundenkontoText.art(1)).isEqualTo(Art.PLUS);
        assertThat(StundenkontoText.art(-1)).isEqualTo(Art.MINUS);
    }

    @Test
    void monatsnamenStehenOhneJahrImLaufendenJahr() {
        assertThat(StundenkontoText.gezaehltBis(YearMonth.of(2026, 9), OKTOBER)).isEqualTo("Gezählt bis Ende September");
        assertThat(StundenkontoText.gezaehltBis(YearMonth.of(2025, 12), OKTOBER)).isEqualTo("Gezählt bis Ende Dezember 2025");
        assertThat(StundenkontoText.gezaehltBis(null, OKTOBER)).isEqualTo("Noch kein Monat abgeschlossen");
        assertThat(StundenkontoText.endeVoraussichtlich(OKTOBER, -13184, OKTOBER))
                .isEqualTo("Ende Oktober voraussichtlich: 219,73 h im Minus");
        assertThat(StundenkontoText.endeVoraussichtlich(OKTOBER, 0, OKTOBER)).isEqualTo("Ende Oktober voraussichtlich: ausgeglichen");
    }

    @Test
    void vereinbartNenntWochenUndMonatsstunden() {
        assertThat(StundenkontoText.vereinbart(new BigDecimal("16"), 4157)).isEqualTo("Vereinbart: 16 Std./Woche · 69,28 h pro Monat");
    }
}
