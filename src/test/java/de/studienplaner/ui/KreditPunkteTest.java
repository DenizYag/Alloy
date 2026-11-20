package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 8: Die Punkte der Restschuld liegen auf den Strichen der x-Achse (Monats- bzw. Jahresanfang), dazu Start und Ende. */
class KreditPunkteTest {

    @Test
    void diePunkteLiegenAufDenAchsenstrichen() {
        LocalDate heute = LocalDate.of(2026, 11, 20);
        List<Double> monatlich = new ArrayList<>();
        for (int i = 0; i <= 90; i++) { // 7,5 Jahre: Jahresstriche
            monatlich.add(9000.0 - i * 100);
        }
        LocalDate ende = heute.plusMonths(90);
        Map<LocalDate, Double> punkte = FinanzPrognoseAnsicht.punkte(monatlich, heute, ende);
        DiagrammSkala.Zeitachse achse = DiagrammSkala.zeitachse(heute, ende);
        assertThat(achse.monate()).isTrue();
        double schritt = achse.bereich().schritt();
        for (LocalDate tag : punkte.keySet()) {
            if (tag.equals(heute) || tag.equals(ende)) {
                continue;
            }
            double x = achse.x(tag);
            assertThat(Math.abs((x - achse.bereich().unten()) % schritt)).as("Punkt %s auf einem Strich", tag).isLessThan(1e-9);
        }
        assertThat(punkte).containsKeys(heute, ende, LocalDate.of(2027, 1, 1), LocalDate.of(2034, 1, 1));
        assertThat(punkte.get(ende)).isEqualTo(0.0);
        assertThat(punkte.get(LocalDate.of(2027, 1, 1))).as("Wert nach zwei Monaten").isEqualTo(8800.0);

        // die kürzere Linie (mit Zusatzbetrag) nutzt dieselben Striche wie die längere
        Map<LocalDate, Double> kurz = FinanzPrognoseAnsicht.punkte(monatlich.subList(0, 30), heute, ende);
        assertThat(kurz).containsKeys(LocalDate.of(2027, 1, 1), LocalDate.of(2029, 1, 1), heute.plusMonths(29))
                .doesNotContainKey(LocalDate.of(2030, 1, 1));
    }
}
