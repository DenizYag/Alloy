package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArbeitUebersichtTextTest {

    // Runde 15d: Kachel-Texte (einsaetze, jobs, bewerbungen) entfernt, weil die Übersicht sie nicht mehr zeigt
    @Test
    void textMitZahlen() {
        assertThat(ArbeitUebersichtText.verdienstAenderung(50)).startsWith("▲ ").endsWith(" zum Vormonat");
        assertThat(ArbeitUebersichtText.verdienstAenderung(-50)).startsWith("▼ ");
        assertThat(ArbeitUebersichtText.wochenSchnitt(900, 20)).isEqualTo("Ø 15 Std. (Grenze 20).");
        assertThat(ArbeitUebersichtText.naechster(java.time.LocalDate.of(2026, 12, 4), "Job")).isEqualTo("Fr. 04.12. Job.");
        assertThat(ArbeitUebersichtText.monatKurz(java.time.Month.DECEMBER)).isEqualTo("Dez");
        assertThat(ArbeitUebersichtText.verlaufTipp("Dez", "10 Std.", "200 €")).isEqualTo("Dez: 10 Std., 200 € brutto");
        assertThat(ArbeitUebersichtText.verlaufTipp("Nov", "0 Std.", "")).isEqualTo("Nov: 0 Std.");
    }

    @Test
    void saldo() {
        assertThat(ArbeitUebersichtText.saldo(180)).isEqualTo("+3 Std.");
        assertThat(ArbeitUebersichtText.saldo(-120)).isEqualTo("−2 Std.");
        assertThat(ArbeitUebersichtText.saldo(0)).isEqualTo("±0 Std.");
    }
}
