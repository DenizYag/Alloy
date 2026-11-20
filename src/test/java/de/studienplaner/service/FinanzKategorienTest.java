package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 5: gelernte Kategorien, „Wer und wofür“ und Zeiträume der Finanzliste; nur erfundene Buchungstexte. */
class FinanzKategorienTest {

    @Test
    void gleicherAehnlicherUndImTextGenannterEmpfaengerBekommenDieGelernteKategorie() {
        Map<String, String> regeln = Map.of("beispielmarkt nord", "Lebensmittel", "beispielstream", "Abos");
        assertThat(FinanzKategorien.vorschlag("Kartenzahlung BEISPIELMARKT NORD 4711", regeln)).contains("Lebensmittel");
        assertThat(FinanzKategorien.vorschlag("Lastschrift Beispielmarkt Süd Filiale", regeln)).as("gleiches erstes Wort").contains("Lebensmittel");
        assertThat(FinanzKategorien.vorschlag("PayPal Europe Beispielstream International", regeln)).as("im Text genannt").contains("Abos");
        assertThat(FinanzKategorien.vorschlag("Überweisung Beispielvermieter Miete", regeln)).isEmpty();
        assertThat(FinanzKategorien.vorschlag("", regeln)).isEmpty();
    }

    @Test
    void kurzeWoerterZaehlenNichtAlsAehnlichkeitUndDerLaengsteTrefferGewinnt() {
        assertThat(FinanzKategorien.vorschlag("Lastschrift xy Beispielladen", Map.of("xy anders", "Falsch"))).isEmpty();
        Map<String, String> regeln = Map.of("beispielbahn", "Mobilität", "beispielbahn fernverkehr", "Reisen");
        assertThat(FinanzKategorien.vorschlag("Kartenzahlung Beispielbahn Fernverkehr Ticket", regeln)).contains("Reisen");
        assertThat(FinanzKategorien.fehler(" ")).isPresent();
        assertThat(FinanzKategorien.fehler("x".repeat(61))).isPresent();
        assertThat(FinanzKategorien.fehler("Lebensmittel")).isEmpty();
    }

    @Test
    void werUndWofuerKurzOhneNummernUndKuerzel() {
        String text = "Lastschrift BEISPIELSTUDIO GMBH Monatsbeitrag Fitness EREF 123456 IBAN DE00";
        assertThat(FinanzMuster.wer(text)).isEqualTo("Beispielstudio Monatsbeitrag");
        // Runde 6: Zweck ohne Buchungsart (Lastschrift, Kartenzahlung …), die steht nur noch im Tooltip
        assertThat(FinanzMuster.zweck(text)).isEqualTo("Fitness");
        assertThat(FinanzMuster.zweck("Kartenzahlung")).isEmpty();
        assertThat(FinanzMuster.zweck(null)).isEmpty();
    }

    @Test
    void monatDesAuszugsUndSpannenDerListe() {
        assertThat(FinanzMuster.zeitraumText(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))).isEqualTo("Oktober 2026");
        assertThat(FinanzMuster.zeitraumText(LocalDate.of(2026, 10, 15), LocalDate.of(2026, 11, 14))).isEqualTo("Okt.–Nov. 2026");
        assertThat(FinanzMuster.zeitraumText(LocalDate.of(2025, 12, 15), LocalDate.of(2026, 1, 14))).isEqualTo("Dez. 2025–Jan. 2026");
        YearMonth nov = YearMonth.of(2026, 11);
        assertThat(FinanzMuster.bereich(FinanzMuster.Spanne.QUARTAL, nov, List.of())).containsExactly(YearMonth.of(2026, 10), YearMonth.of(2026, 12));
        assertThat(FinanzMuster.spanneText(FinanzMuster.Spanne.QUARTAL, nov)).isEqualTo("4. Quartal 2026");
        assertThat(FinanzMuster.schritt(FinanzMuster.Spanne.JAHR, nov, -1)).isEqualTo(YearMonth.of(2025, 11));
        List<LebenRechnung.Buchung> alle = List.of(
                new LebenRechnung.Buchung(1L, LocalDate.of(2026, 9, 3), new BigDecimal("100.00"), true, "Job", "Beispiellohn", false),
                new LebenRechnung.Buchung(2L, LocalDate.of(2026, 10, 3), new BigDecimal("30.00"), false, "Essen", "Beispielmensa", false),
                new LebenRechnung.Buchung(3L, LocalDate.of(2026, 9, 1), new BigDecimal("10.00"), false, "Abos", "Beispielabo", true));
        assertThat(FinanzMuster.bereich(FinanzMuster.Spanne.ALLES, nov, alle)).containsExactly(YearMonth.of(2026, 9), YearMonth.of(2026, 10));
        LebenRechnung.Monat q = FinanzMuster.zeitraum(alle, YearMonth.of(2026, 9), YearMonth.of(2026, 10));
        assertThat(q.einnahmen()).isEqualByComparingTo("100");
        assertThat(q.ausgaben()).as("das Abo zählt in beiden Monaten").isEqualByComparingTo("50");
        assertThat(q.buchungen()).hasSize(4).first().extracting(LebenRechnung.Buchung::datum).isEqualTo(LocalDate.of(2026, 10, 3));
    }
}
