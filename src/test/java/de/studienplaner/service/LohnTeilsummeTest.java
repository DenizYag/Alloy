package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 13b: Welche offenen Posten bezahlt ein Eingang? (reine Logik, erfundene Beträge) */
class LohnTeilsummeTest {

    private static List<LohnTeilsumme.Posten> posten(String... betraege) {
        List<LohnTeilsumme.Posten> liste = new ArrayList<>();
        for (int i = 0; i < betraege.length; i++) {
            LocalDate tag = LocalDate.of(2026, 9, 1).plusDays(i);
            liste.add(new LohnTeilsumme.Posten((long) i + 1, tag, tag, new BigDecimal(betraege[i])));
        }
        return liste;
    }

    private static List<String> betraege(List<LohnTeilsumme.Posten> p) {
        return p.stream().map(x -> x.betrag().toPlainString()).toList();
    }

    @Test
    void exakteTeilmengeAufDenCent() {
        assertThat(betraege(LohnTeilsumme.suchen(posten("100.00", "200.00", "50.00"), new BigDecimal("250.00"))))
                .containsExactly("200.00", "50.00");
        assertThat(betraege(LohnTeilsumme.suchen(posten("12.34", "56.78", "0.01"), new BigDecimal("12.35")))).containsExactly("12.34", "0.01");
    }

    @Test
    void beiGleicherSummeGewinnenDieAelterenPosten() {
        assertThat(LohnTeilsumme.suchen(posten("50.00", "50.00", "50.00"), new BigDecimal("100.00")))
                .extracting(LohnTeilsumme.Posten::eintragId).containsExactly(1L, 2L);
    }

    @Test
    void ohneExakteDieKleinsteAbweichungInnerhalbDerToleranz() {
        // 1 % von 300 € = 3 €: 299,00 liegt darin, 290,00 nicht
        assertThat(betraege(LohnTeilsumme.suchen(posten("100.00", "199.00", "80.00"), new BigDecimal("300.00")))).containsExactly("100.00", "199.00");
        // kleiner Eingang: mindestens 1 €
        assertThat(betraege(LohnTeilsumme.suchen(posten("20.50"), new BigDecimal("20.00")))).containsExactly("20.50");
        assertThat(LohnTeilsumme.toleranz(new BigDecimal("20.00"))).isEqualByComparingTo("1");
    }

    @Test
    void keineTeilmengeInDerToleranzErgibtKeinenVorschlag() {
        assertThat(LohnTeilsumme.suchen(posten("100.00", "200.00"), new BigDecimal("250.00"))).isEmpty();
        assertThat(LohnTeilsumme.suchen(List.of(), new BigDecimal("250.00"))).isEmpty();
    }

    @Test
    void nurDieAeltestenZwanzigGehenInDieSucheUndEsBleibtSchnell() {
        String[] viele = new String[25];
        for (int i = 0; i < 25; i++) {
            viele[i] = i < 20 ? "13.00" : "7.00"; // 7 € gibt es erst ab Posten 21
        }
        long start = System.nanoTime();
        assertThat(LohnTeilsumme.suchen(posten(viele), new BigDecimal("7.00"))).as("Posten 21 bis 25 liegen außerhalb der Grenze").isEmpty();
        assertThat(LohnTeilsumme.suchen(posten(viele), new BigDecimal("26.00"))).extracting(LohnTeilsumme.Posten::eintragId).containsExactly(1L, 2L);
        assertThat((System.nanoTime() - start) / 1_000_000).as("Millisekunden").isLessThan(2000);
    }
}
