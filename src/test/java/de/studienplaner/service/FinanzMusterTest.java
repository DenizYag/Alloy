package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Buchungen (keine echten Daten). */
class FinanzMusterTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 19);

    private static LebenRechnung.Buchung b(LocalDate d, String betrag, boolean einnahme, String text) {
        return new LebenRechnung.Buchung(null, d, new BigDecimal(betrag), einnahme, "Sonstiges", text, false);
    }

    @Test
    void empfaengerOhneBuchungsartNummernUndRechtsform() {
        assertThat(FinanzMuster.schluessel("Lastschrift BEISPIEL-STREAM GmbH 866-579 Mandat 12345 Ref 2026-11-02")).isEqualTo("beispiel stream");
        assertThat(FinanzMuster.schluessel("Kartenzahlung Beispielmarkt 0815 Hamburg")).isEqualTo("beispielmarkt hamburg");
        assertThat(FinanzMuster.anzeigename("beispiel stream")).isEqualTo("Beispiel Stream");
    }

    @Test
    void monatlicheZahlungMitWechselndemTextWirdErkanntEinkaufMitWechselndemBetragNicht() {
        List<LebenRechnung.Buchung> alle = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            alle.add(b(LocalDate.of(2026, 6 + i, 3), "12.99", false, "Lastschrift Beispiel Stream Ref " + (1000 + i)));
            alle.add(b(LocalDate.of(2026, 6 + i, 1), "900.00", true, "Gutschrift Beispielfirma Gehalt " + (6 + i) + "/2026"));
            alle.add(b(LocalDate.of(2026, 6 + i, 10), String.valueOf(20 + i * 30), false, "Kartenzahlung Beispielmarkt"));
        }
        // gekündigt: lief bis Juni
        alle.add(b(LocalDate.of(2026, 4, 5), "9.99", false, "Lastschrift Altes Abo"));
        alle.add(b(LocalDate.of(2026, 5, 5), "9.99", false, "Lastschrift Altes Abo"));
        alle.add(b(LocalDate.of(2026, 6, 5), "9.99", false, "Lastschrift Altes Abo"));
        List<FinanzMuster.Wiederkehrend> w = FinanzMuster.wiederkehrend(alle, HEUTE);
        assertThat(w).extracting(FinanzMuster.Wiederkehrend::name).containsExactly("Beispiel Stream", "Beispielfirma Gehalt");
        assertThat(w.get(0).rhythmus()).isEqualTo(FinanzMuster.Rhythmus.MONATLICH);
        assertThat(w.get(0).naechste()).isAfterOrEqualTo(HEUTE);
        assertThat(FinanzMuster.jeMonat(w, true)).isEqualByComparingTo("900.00");
        assertThat(FinanzMuster.groessteAusgaben(alle, HEUTE, 90, 3).get(0).name()).isEqualTo("Beispielmarkt");
    }

    @Test
    void alteKontoauszuegeZaehlenBisZurLetztenBuchung() {
        List<LebenRechnung.Buchung> alt = List.of(b(LocalDate.of(2024, 3, 1), "1000", true, "Lohn"), b(LocalDate.of(2024, 3, 9), "300", false, "Miete"),
                b(LocalDate.of(2024, 4, 1), "1000", true, "Lohn"));
        LocalDate stand = FinanzMuster.stand(alt, HEUTE);
        assertThat(stand).isEqualTo(LocalDate.of(2024, 4, 1));
        assertThat(FinanzMuster.bilanz(alt, YearMonth.from(stand), 12, 3).verlauf()).hasSize(2).last()
                .satisfies(p -> assertThat(p.summe()).isEqualByComparingTo("1700"));
        assertThat(FinanzMuster.stand(List.of(b(HEUTE.minusDays(3), "5", false, "x")), HEUTE)).isEqualTo(HEUTE);
        assertThat(FinanzMuster.jahre(alt)).containsExactly(2024);
    }

    @Test
    void bilanzUndPrognoseAusDemSchnittDerVollenMonate() {
        List<LebenRechnung.Buchung> alle = List.of(
                b(LocalDate.of(2026, 9, 1), "1000", true, "Lohn"), b(LocalDate.of(2026, 9, 5), "800", false, "Miete"),
                b(LocalDate.of(2026, 10, 1), "1000", true, "Lohn"), b(LocalDate.of(2026, 10, 5), "600", false, "Miete"),
                b(LocalDate.of(2026, 11, 1), "1000", true, "Lohn"));
        FinanzMuster.Bilanz bilanz = FinanzMuster.bilanz(alle, YearMonth.of(2026, 11), 12, 3);
        assertThat(bilanz.verlauf()).hasSize(3);
        assertThat(bilanz.verlauf().get(2).summe()).isEqualByComparingTo("1600");
        assertThat(bilanz.schnittSaldo()).isEqualByComparingTo("300");
        assertThat(bilanz.prognose()).hasSize(3).last().satisfies(p -> assertThat(p.summe()).isEqualByComparingTo("2500"));
        FinanzMuster.Schnitt s = FinanzMuster.schnitt(alle, YearMonth.of(2026, 11), 3);
        assertThat(s.sparquote()).isEqualTo(30.0);
    }
}
