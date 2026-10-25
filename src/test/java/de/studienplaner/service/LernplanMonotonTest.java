package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Eigenschaft: Mehr Intensivphase ergibt nie weniger Abdeckung (erfundene Szenarien mit eng beieinander liegenden Prüfungen und knappem
 * Tageslimit; früher sank die Abdeckung dort von 88 % auf 83 %, weil sich Module die Tage der Intensivphase teilen).
 */
class LernplanMonotonTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25);

    private static List<ModulEingabe> szenario(Random r) {
        int n = 2 + r.nextInt(4);
        List<ModulEingabe> module = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            module.add(new ModulEingabe(k + 1L, "M" + k, 3 + 3 * r.nextInt(3), HEUTE.plusDays(10 + r.nextInt(70)), true, null,
                    Lernstufe.values()[r.nextInt(3)], 0, 0));
        }
        return module;
    }

    private static int abdeckung(List<ModulEingabe> module, LernOptionen o) {
        return LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, module, List.of(), o)).bericht().abdeckungProzent();
    }

    @Test
    void eineLaengereIntensivphaseErgibtNieWenigerAbdeckung() {
        Random r = new Random(7);
        for (int i = 0; i < 400; i++) {
            List<ModulEingabe> module = szenario(r);
            LernOptionen o = LernOptionen.standard().mitTageslimit(2 + r.nextInt(6));
            int vorher = abdeckung(module, o);
            for (int wochen = o.intensivWochen() + 1; wochen <= 6; wochen++) {
                assertThat(abdeckung(module, o.mitIntensivWochen(wochen))).as("Szenario " + i + ", " + wochen + " Wochen")
                        .isGreaterThanOrEqualTo(vorher);
            }
        }
    }

    @Test
    void angebotenGegenmassnahmenVerbessernDieAbdeckungImmer() {
        Random r = new Random(11);
        for (int i = 0; i < 200; i++) {
            List<ModulEingabe> module = szenario(r);
            LernOptionen o = LernOptionen.standard().mitTageslimit(2 + r.nextInt(5));
            var bericht = LernplanAnalyse.analysiere(new Eingabe(HEUTE, HEUTE, module, List.of(), o)).bericht();
            assertThat(bericht.massnahmen()).allSatisfy(m -> assertThat(m.nachher()).isGreaterThan(m.vorher()));
        }
    }
}
