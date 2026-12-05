package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Zahlen: jeder Tipp nennt eine Zahl aus den Daten, ohne Daten gibt es nur den Hinweis zum Import. */
class VermoegenTippsTest {

    private static LebenService.PlanZeile plan(String name, double start, double rendite, double rate, FinanzPrognose.Anlageart art) {
        return new LebenService.PlanZeile(1L, LebenService.SPARPLAN, name, null, start, rendite, rate, art);
    }

    @Test
    void ohneKontoauszuegeNurDerHinweisZumImport() {
        List<VermoegenTipps.Tipp> t = VermoegenTipps.tipps(new FinanzMuster.Schnitt(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0), List.of(),
                List.of(plan("Depot", 0, 6, 100, FinanzPrognose.Anlageart.ETF)), List.of());
        // Dazu der Freistellungsauftrag aus den Steuerwerten
        assertThat(t).first().satisfies(x -> assertThat(x.text()).startsWith("Importiere Kontoauszüge"));
        assertThat(t).last().satisfies(x -> assertThat(x.text()).contains("1.000,00 €").contains("Freistellungsauftrag"));
    }

    @Test
    void sparrateHoeherAlsDerUeberschussIstEineWarnungUndTeurerKreditWirdGenannt() {
        FinanzMuster.Schnitt s = new FinanzMuster.Schnitt(new BigDecimal("1000"), new BigDecimal("800"), new BigDecimal("200"), 3);
        List<VermoegenTipps.Tipp> t = VermoegenTipps.tipps(s, List.of(), List.of(plan("Depot", 500, 6, 300, FinanzPrognose.Anlageart.ETF)),
                List.of(new FinanzPrognose.Kredit("Beispielkredit", 3000, 9, 100)));
        // Kurze Sätze, Wichtiges zuerst, Stufe statt Farbe (⚠⚠ wichtig, ⚠ Achtung, ℹ Info)
        assertThat(t.get(0).warnung()).isTrue();
        assertThat(t.get(0).zeichen()).isEqualTo("!!"); // Runde Zeichen wie „Auf einen Blick“
        assertThat(t.get(0).text()).contains("300,00 €").contains("200,00 €");
        assertThat(t).anySatisfy(x -> assertThat(x.text()).startsWith("Für Notfälle liegen 0,00 €").contains("gut wären 2.400,00 €")); // Ohne Fachwort
        assertThat(t).anySatisfy(x -> assertThat(x.text()).contains("Beispielkredit").contains("9,00 %"));
        assertThat(t).extracting(VermoegenTipps.Tipp::stufe).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        // Der Satz zu den Sparplänen hat zwei Sätze mit erklärten Zahlen
        assertThat(t).allSatisfy(x -> assertThat(x.text().length()).isLessThanOrEqualTo(130));
    }

    @Test
    void wenigGespartZeigtDenSpielraum() {
        FinanzMuster.Schnitt s = new FinanzMuster.Schnitt(new BigDecimal("1000"), new BigDecimal("600"), new BigDecimal("400"), 2);
        List<VermoegenTipps.Tipp> t = VermoegenTipps.tipps(s, List.of(), List.of(plan("Tagesgeld", 5000, 2, 50, FinanzPrognose.Anlageart.TAGESGELD)),
                List.of());
        assertThat(t.get(0).text()).contains("es bleiben 350,00 € frei"); // Ergebnis zuerst, Zahlen erklärt
        assertThat(t).noneSatisfy(x -> assertThat(x.text()).startsWith("Für Notfälle"));
    }
}
