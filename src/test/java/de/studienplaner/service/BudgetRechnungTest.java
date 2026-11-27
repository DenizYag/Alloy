package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Monatsbudget je Ausgaben-Kategorie: „ausgegeben x von y“, ⚠ beim Überschreiten, ruhiger Hinweis ab 90 %; erfundene Beträge. */
class BudgetRechnungTest {

    private static Map<String, BigDecimal> map(String... paare) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (int i = 0; i < paare.length; i += 2) {
            m.put(paare[i], paare[i + 1] == null ? null : new BigDecimal(paare[i + 1]));
        }
        return m;
    }

    @Test
    void ohneBudgetStehtNichtsDa() {
        assertThat(BudgetRechnung.stand(map(), map("Essen", "80.00"))).isEmpty();
        assertThat(BudgetRechnung.stand(map("Essen", null), map("Essen", "80.00"))).isEmpty();
    }

    @Test
    void genauErreichtIstFastAberNichtUeberschritten() {
        BudgetRechnung.Stand s = BudgetRechnung.stand(map("Essen", "250.00"), map("Essen", "250.00")).get(0);
        assertThat(s.stufe()).isEqualTo(BudgetRechnung.Stufe.FAST);
        assertThat(LohnBudgetText.budget(s)).isEqualTo("Essen: 250,00 € von 250,00 € (fast erreicht)");
        assertThat(BudgetRechnung.stand(map("Essen", "250.00"), map("Essen", "224.99")).get(0).stufe()).as("unter 90 %")
                .isEqualTo(BudgetRechnung.Stufe.IM_RAHMEN);
        assertThat(BudgetRechnung.stand(map("Essen", "250.00"), map("Essen", "225.00")).get(0).stufe()).as("ab 90 %")
                .isEqualTo(BudgetRechnung.Stufe.FAST);
    }

    @Test
    void ueberschrittenBekommtDasWarnzeichen() {
        List<BudgetRechnung.Stand> s = BudgetRechnung.stand(map("Freizeit", "100.00"), map("freizeit", "70.00", "Freizeit", "45.50"));
        assertThat(s).singleElement().satisfies(x -> {
            assertThat(x.ausgegeben()).as("Groß- und Kleinschreibung zusammen").isEqualByComparingTo("115.50");
            assertThat(x.stufe()).isEqualTo(BudgetRechnung.Stufe.UEBER);
            assertThat(LohnBudgetText.budget(x)).isEqualTo("⚠ Freizeit: 115,50 € von 100,00 € (15,50 € drüber)");
        });
        assertThat(BudgetRechnung.ueberschritten(s)).isTrue();
    }

    @Test
    void kategorieOhneAusgabenZeigtNullVonBudget() {
        BudgetRechnung.Stand s = BudgetRechnung.stand(map("Miete", "600.00"), map("Essen", "80.00")).get(0);
        assertThat(s.ausgegeben()).isEqualByComparingTo("0");
        assertThat(s.stufe()).isEqualTo(BudgetRechnung.Stufe.IM_RAHMEN);
        assertThat(LohnBudgetText.budget(s)).isEqualTo("Miete: 0,00 € von 600,00 €");
        assertThat(BudgetRechnung.ueberschritten(List.of(s))).isFalse();
    }

    @Test
    void satzFuerDieUebersichtNurBeiUeberschrittenemBudget() {
        assertThat(BudgetRechnung.uebersichtSatz(BudgetRechnung.stand(map("Essen", "100.00"), map("Essen", "95.00")))).isEmpty();
        assertThat(BudgetRechnung.uebersichtSatz(BudgetRechnung.stand(map("Essen", "100.00", "Freizeit", "50.00"),
                map("Essen", "120.00", "Freizeit", "60.00")))).contains("Budget überschritten: Essen und 1 weitere.");
        assertThat(BudgetRechnung.uebersichtSatz(BudgetRechnung.stand(map("Essen", "100.00"), map("Essen", "120.00"))))
                .contains("Budget für Essen überschritten.");
    }

    @Test
    void betragPruefen() {
        assertThat(BudgetRechnung.fehler(null)).as("leer = kein Budget").isEmpty();
        assertThat(BudgetRechnung.fehler(new BigDecimal("0"))).isPresent();
        assertThat(BudgetRechnung.fehler(new BigDecimal("1000001"))).isPresent();
        assertThat(BudgetRechnung.fehler(new BigDecimal("250"))).isEmpty();
    }
}
