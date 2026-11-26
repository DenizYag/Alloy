package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (4.6, 4.8): BAföG, Kindergeld und Unterhalt zählen, wenn sie nicht im Kontoauszug stehen (nie doppelt). */
class ZusatzEinnahmenTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 21);

    private static Stammdaten mit(Stammdaten.Mehr m) {
        return new Stammdaten(LocalDate.of(2004, 3, 1), null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, m);
    }

    @Test
    void ohneAuszugZaehltAllesEinmal() {
        Stammdaten s = mit(new Stammdaten.Mehr(null, 600.0, null, null, null, null, true, 100.0, null, null, null));
        assertThat(ZusatzEinnahmen.jeMonat(s, List.of(), HEUTE)).isEqualByComparingTo("959.00"); // 600 + 259 + 100
    }

    @Test
    void imAuszugZaehltEsNichtNochEinmal() {
        Stammdaten s = mit(new Stammdaten.Mehr(null, 600.0, null, null, null, null, true, null, null, null, null));
        List<LebenRechnung.Buchung> b = List.of(new LebenRechnung.Buchung(1L, HEUTE.minusDays(20), new BigDecimal("600"), true, "Sonstiges",
                "BAFOEG Beispiel Bundeskasse", false));
        assertThat(ZusatzEinnahmen.jeMonat(s, b, HEUTE)).isEqualByComparingTo("259.00");
    }

    @Test
    void bafoegNachDemBewilligungszeitraumZaehltNicht() {
        Stammdaten s = mit(new Stammdaten.Mehr(null, 600.0, HEUTE.minusDays(1), null, null, null, null, null, null, null, null));
        assertThat(ZusatzEinnahmen.jeMonat(s, List.of(), HEUTE)).isEqualByComparingTo("0");
    }
}
