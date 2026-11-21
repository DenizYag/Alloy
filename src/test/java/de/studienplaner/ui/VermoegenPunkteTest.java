package de.studienplaner.ui;

import de.studienplaner.service.FinanzPrognose;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9 (A3): Im Vermögensaufbau liegen die Punkte wie bei den Krediten auf den Strichen der x-Achse, dazu Start und Ende. */
class VermoegenPunkteTest {

    @Test
    void vermoegenNutztDieselbePunktwahlWieDieKredite() {
        LocalDate heute = LocalDate.of(2026, 11, 21);
        List<FinanzPrognose.Sparplan> plaene = List.of(new FinanzPrognose.Sparplan("Beispiel-ETF", null, 1000, 5, 100, 0, 0));
        int monate = 120;
        Map<String, Map<LocalDate, Double>> linien = FinanzPrognoseAnsicht.vermoegenLinien(plaene, monate, heute);
        LocalDate ende = heute.plusMonths(monate);
        DiagrammSkala.Zeitachse achse = DiagrammSkala.zeitachse(heute, ende);
        for (Map<LocalDate, Double> linie : linien.values()) {
            assertThat(linie).containsKeys(heute, ende, LocalDate.of(2027, 1, 1), LocalDate.of(2036, 1, 1));
            for (LocalDate tag : linie.keySet()) {
                if (tag.equals(heute) || tag.equals(ende)) {
                    continue;
                }
                double x = achse.x(tag);
                assertThat(Math.abs((x - achse.bereich().unten()) % achse.bereich().schritt())).as("Punkt %s auf einem Strich", tag).isLessThan(1e-9);
            }
        }
        // Eingezahlt nach zwei Monaten (01.01.2027): Start 1.000 + 2 × 100
        assertThat(linien.get("Eingezahlt").get(LocalDate.of(2027, 1, 1))).isEqualTo(1200.0);
        List<FinanzPrognose.Stand> monatlich = FinanzPrognose.verlaufMonatlich(plaene, monate);
        assertThat(linien.get("Vermögen")).isEqualTo(FinanzPrognoseAnsicht.punkte(monatlich.stream().map(FinanzPrognose.Stand::vermoegen).toList(), heute, ende));
    }
}
