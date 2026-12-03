package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArbeitUebersichtTextTest {

    // Runde 15d: Kachel-Texte (einsaetze, jobs, bewerbungen) entfernt, weil die Übersicht sie nicht mehr zeigt
    @Test
    void saldo() {
        assertThat(ArbeitUebersichtText.saldo(180)).isEqualTo("+3 Std.");
        assertThat(ArbeitUebersichtText.saldo(-120)).isEqualTo("−2 Std.");
        assertThat(ArbeitUebersichtText.saldo(0)).isEqualTo("±0 Std.");
    }
}
