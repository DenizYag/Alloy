package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lohneingang-Abgleich (Arbeit und Finanzen): welche Einnahme gehört zu welchem Job-Monat; nur erfundene Beträge. */
class LohnAbgleichTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    private static LebenRechnung.Buchung ein(long id, LocalDate tag, String betrag, String kategorie) {
        return new LebenRechnung.Buchung(id, tag, new BigDecimal(betrag), true, kategorie, "Beispiel", false);
    }

    private static LohnAbgleich.Erwartung soll(long job, YearMonth monat, String betrag) {
        return new LohnAbgleich.Erwartung(job, monat, new BigDecimal(betrag));
    }

    @Test
    void mehrereJobsBekommenJeDieBuchungMitDemNaechstenBetrag() {
        List<LohnAbgleich.Treffer> t = LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "1200.00"), soll(2, OKTOBER, "450.00")),
                List.of(ein(10, LocalDate.of(2026, 10, 30), "440.00", "Job"), ein(11, LocalDate.of(2026, 10, 29), "1180.00", "Job")));
        assertThat(t).hasSize(2);
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER).orElseThrow().buchung().id()).isEqualTo(11L);
        assertThat(LohnAbgleich.fuer(t, 2L, OKTOBER).orElseThrow().buchung().id()).isEqualTo(10L);
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER).orElseThrow().abweichung()).isEqualByComparingTo("-20.00");
    }

    /** Runde 13b: Eine zugeordnete Buchung gehört nur ihrem Job und dem Monat des Eingangs, ohne Toleranz. */
    @Test
    void zugeordneteBuchungGehoertNurIhremJobImMonatDesEingangs() {
        assertThat(LohnAbgleich.monatDesEingangs(LocalDate.of(2026, 11, 15))).isEqualTo(OKTOBER);
        assertThat(LohnAbgleich.monatDesEingangs(LocalDate.of(2026, 10, 16))).isEqualTo(OKTOBER);
        List<LohnAbgleich.Erwartung> soll = List.of(soll(1, OKTOBER, "1200.00"), soll(2, OKTOBER, "300.00"));
        List<LebenRechnung.Buchung> ein = List.of(ein(10, LocalDate.of(2026, 11, 2), "1200.00", "Job"));
        assertThat(LohnAbgleich.zuordnen(soll, ein)).singleElement().satisfies(t -> assertThat(t.erwartung().jobId()).isEqualTo(1L));
        // dem Job 2 zugeordnet: passt trotz 300 € Soll nur dort, und nie mehr bei Job 1
        List<LohnAbgleich.Treffer> t = LohnAbgleich.zuordnen(soll, ein, java.util.Map.of(10L, 2L));
        assertThat(t).singleElement().satisfies(x -> assertThat(x.erwartung().jobId()).isEqualTo(2L));
        assertThat(LohnAbgleich.zuordnen(List.of(soll(2, YearMonth.of(2026, 11), "300.00")), ein, java.util.Map.of(10L, 2L)))
                .as("der 2.11. gehört zum Oktober").isEmpty();
    }

    @Test
    void keinTrefferAusserhalbVonFensterOderToleranz() {
        assertThat(LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "1200.00")), List.of(
                ein(10, LocalDate.of(2026, 9, 30), "1200.00", "Job"),   // vor dem Monat
                ein(11, LocalDate.of(2026, 11, 16), "1200.00", "Job"),  // nach dem 15. des Folgemonats
                ein(12, LocalDate.of(2026, 10, 28), "900.00", "Job"),   // 25 % zu wenig
                ein(13, LocalDate.of(2026, 10, 28), "1200.00", "Essen"), // andere Kategorie
                new LebenRechnung.Buchung(14L, LocalDate.of(2026, 10, 28), new BigDecimal("1200.00"), false, "Job", "Beispiel", false)))) // Ausgabe
                .isEmpty();
        assertThat(LohnAbgleich.zuordnen(List.of(), List.of(ein(10, LocalDate.of(2026, 10, 28), "1200.00", "Job")))).isEmpty();
    }

    @Test
    void grenzenDesFenstersUndDerToleranzZaehlenMit() {
        assertThat(LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "1000.00")), List.of(ein(10, LocalDate.of(2026, 11, 15), "850.00", "Job"))))
                .as("15. des Folgemonats und genau 15 % weniger").hasSize(1);
        assertThat(LohnAbgleich.toleranz(new BigDecimal("100.00"))).as("kleine Beträge: mindestens 50 €").isEqualByComparingTo("50");
        assertThat(LohnAbgleich.toleranz(new BigDecimal("1000.00"))).isEqualByComparingTo("150");
    }

    @Test
    void zweiKandidatenFuerEinenMonatDerNaehereBetragGewinntUndDieBuchungZaehltNurEinmal() {
        List<LohnAbgleich.Treffer> t = LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "500.00")),
                List.of(ein(10, LocalDate.of(2026, 10, 5), "540.00", "Job"), ein(11, LocalDate.of(2026, 10, 30), "505.00", "Job")));
        assertThat(t).singleElement().satisfies(x -> assertThat(x.buchung().id()).isEqualTo(11L));
        // zwei gleich hohe Monate, eine Buchung: nur ein Monat bekommt sie
        assertThat(LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "500.00"), soll(1, OKTOBER.plusMonths(1), "500.00")),
                List.of(ein(10, LocalDate.of(2026, 11, 3), "500.00", "Job")))).hasSize(1);
    }

    @Test
    void beiGleichemBetragGehtEineBuchungAnDenMonatDessenEndeSieAmNaechstenIst() {
        // Lohn kommt immer am 3. des Folgemonats: der 03.11. ist der Oktober, der 03.10. der September
        List<LohnAbgleich.Treffer> t = LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "500.00"), soll(1, OKTOBER.plusMonths(1), "500.00")),
                List.of(ein(10, LocalDate.of(2026, 10, 3), "500.00", "Job"), ein(11, LocalDate.of(2026, 11, 3), "500.00", "Job"),
                        ein(12, LocalDate.of(2026, 12, 3), "500.00", "Job")));
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER).orElseThrow().buchung().id()).isEqualTo(11L);
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER.plusMonths(1)).orElseThrow().buchung().id()).isEqualTo(12L);
    }

    @Test
    void eineBuchungAnfangsDesMonatsGehoertZumVormonatAuchWennDerBetragDortEtwasWeiterWegIst() {
        YearMonth september = OKTOBER.minusMonths(1);
        List<LohnAbgleich.Treffer> t = LohnAbgleich.zuordnen(List.of(soll(1, september, "1380.00"), soll(1, OKTOBER, "1390.00"),
                        soll(1, OKTOBER.plusMonths(1), "1200.00")),
                List.of(ein(10, LocalDate.of(2026, 10, 1), "1200.00", "Job"), ein(11, LocalDate.of(2026, 11, 1), "1200.00", "Job")));
        assertThat(LohnAbgleich.fuer(t, 1L, september).orElseThrow().buchung().id()).isEqualTo(10L);
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER).orElseThrow().buchung().id()).isEqualTo(11L);
        assertThat(LohnAbgleich.fuer(t, 1L, OKTOBER.plusMonths(1))).isEmpty();
    }

    @Test
    void umbuchungSparenUndWiederkehrendeBuchungenZaehlenNie() {
        assertThat(LohnAbgleich.zuordnen(List.of(soll(1, OKTOBER, "1200.00")), List.of(
                ein(10, LocalDate.of(2026, 10, 28), "1200.00", FinanzKategorien.UMBUCHUNG),
                ein(11, LocalDate.of(2026, 10, 28), "1200.00", FinanzKategorien.SPAREN),
                new LebenRechnung.Buchung(12L, LocalDate.of(2026, 10, 28), new BigDecimal("1200.00"), true, "Job", "Beispiel", true)))).isEmpty();
        assertThat(LohnAbgleich.kandidat(ein(13, LocalDate.of(2026, 10, 28), "1200.00", "job"))).as("Groß- und Kleinschreibung egal").isTrue();
    }

    @Test
    void texteMitDatumBetragUndVorzeichen() {
        assertThat(LohnBudgetText.eingangText(null, LocalDate.of(2026, 10, 28), new BigDecimal("1234.56")))
                .isEqualTo("Eingang laut Konto: 28.10. · 1.234,56 €");
        assertThat(LohnBudgetText.eingangText("Beispielcafé", LocalDate.of(2026, 10, 28), new BigDecimal("1234.56")))
                .isEqualTo("Eingang laut Konto (Beispielcafé): 28.10. · 1.234,56 €");
        assertThat(LohnBudgetText.abweichungText(new BigDecimal("-12.34"))).isEqualTo("Abweichung zum Soll: −12,34 €");
        assertThat(LohnBudgetText.abweichungText(new BigDecimal("5.00"))).isEqualTo("Abweichung zum Soll: +5,00 €");
        assertThat(LohnBudgetText.abweichungText(BigDecimal.ZERO)).isEqualTo("Abweichung zum Soll: ±0,00 €");
    }
}
