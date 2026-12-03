package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class VertragErkennungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 6, 15);

    private static LebenRechnung.Buchung einzel(long id, LocalDate d, String betrag, String rubrik, String text) {
        return new LebenRechnung.Buchung(id, d, new BigDecimal(betrag), false, rubrik, text, false);
    }

    private static List<VertragErkennung.Vorschlag> erkenne(List<LebenRechnung.Buchung> b) {
        return VertragErkennung.erkennen(b, Set.of(), Set.of(), HEUTE);
    }

    @Test
    void monatlicheAusgabeOhneLaufzeitWirdVorgeschlagen() {
        var m = new LebenRechnung.Buchung(1L, LocalDate.of(2026, 1, 5), new BigDecimal("12.99"), false, "Abo", "Streamingdienst Premium", true);
        assertThat(erkenne(List.of(m))).singleElement().satisfies(v -> {
            assertThat(v.grund()).isEqualTo(VertragErkennung.Grund.LAUFZEIT_FEHLT);
            assertThat(v.eintragId()).isEqualTo(1L);
        });
        assertThat(VertragErkennung.erkennen(List.of(m), Set.of(1L), Set.of(), HEUTE)).isEmpty();
        assertThat(VertragErkennung.erkennen(List.of(m), Set.of(), Set.of("L1"), HEUTE)).isEmpty();
    }

    @Test
    void dreiMonatlicheZahlungenWerdenErkannt() {
        var b = List.of(einzel(1, LocalDate.of(2026, 3, 3), "9.99", "Abo", "Musikdienst Premium"),
                einzel(2, LocalDate.of(2026, 4, 3), "10.50", "Abo", "Musikdienst Premium"),
                einzel(3, LocalDate.of(2026, 5, 4), "10.00", "Abo", "Musikdienst Premium"));
        assertThat(erkenne(b)).singleElement().satisfies(v -> {
            assertThat(v.grund()).isEqualTo(VertragErkennung.Grund.ERKANNT);
            assertThat(v.seit()).isEqualTo(LocalDate.of(2026, 3, 3));
            assertThat(v.betrag()).isEqualByComparingTo("10.00");
        });
        assertThat(VertragErkennung.erkennen(b, Set.of(), Set.of("E" + FinanzMuster.schluessel("Musikdienst Premium")), HEUTE)).isEmpty();
    }

    @Test
    void zweiMonateReichenNicht() {
        assertThat(erkenne(List.of(einzel(1, LocalDate.of(2026, 4, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(2, LocalDate.of(2026, 5, 3), "10", "Abo", "Musikdienst Premium")))).isEmpty();
    }

    @Test
    void schwankenderBetragBrichtDieReiheAb() {
        assertThat(erkenne(List.of(einzel(1, LocalDate.of(2026, 3, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(2, LocalDate.of(2026, 4, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(3, LocalDate.of(2026, 5, 3), "12", "Abo", "Musikdienst Premium")))).isEmpty();
    }

    @Test
    void umbuchungenUndAlteReihenUndVorhandeneEintraegeZaehlenNicht() {
        var umbuchung = List.of(einzel(1, LocalDate.of(2026, 3, 3), "50", FinanzKategorien.UMBUCHUNG, "Sparkonto Dauer"),
                einzel(2, LocalDate.of(2026, 4, 3), "50", FinanzKategorien.UMBUCHUNG, "Sparkonto Dauer"),
                einzel(3, LocalDate.of(2026, 5, 3), "50", FinanzKategorien.UMBUCHUNG, "Sparkonto Dauer"));
        assertThat(erkenne(umbuchung)).isEmpty();
        var alt = List.of(einzel(1, LocalDate.of(2025, 1, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(2, LocalDate.of(2025, 2, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(3, LocalDate.of(2025, 3, 3), "10", "Abo", "Musikdienst Premium"));
        assertThat(erkenne(alt)).isEmpty();
        var vorhanden = new java.util.ArrayList<>(List.of(einzel(1, LocalDate.of(2026, 3, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(2, LocalDate.of(2026, 4, 3), "10", "Abo", "Musikdienst Premium"),
                einzel(3, LocalDate.of(2026, 5, 3), "10", "Abo", "Musikdienst Premium")));
        vorhanden.add(new LebenRechnung.Buchung(9L, LocalDate.of(2026, 6, 3), new BigDecimal("10"), false, "Abo", "Musikdienst Premium", true));
        assertThat(erkenne(vorhanden)).extracting(VertragErkennung.Vorschlag::grund).containsExactly(VertragErkennung.Grund.LAUFZEIT_FEHLT);
    }
}
