package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LernplanTextTest {

    @Test
    void derStandardnameNenntDasKuerzelSonstDenModulnamenUndIstNieLaengerAlsEinTitel() {
        assertThat(LernplanText.standardName("MA-1", "Analysis")).isEqualTo("Lerneinheit MA-1");
        assertThat(LernplanText.standardName(null, "Analysis")).isEqualTo("Lerneinheit Analysis");
        assertThat(LernplanText.standardName("  ", "Analysis")).isEqualTo("Lerneinheit Analysis");
        assertThat(LernplanText.standardName(null, "")).isEqualTo("Lerneinheit");
        assertThat(LernplanText.standardName(null, "A".repeat(200))).hasSize(80);
    }

    @Test
    void alleTexteSindGanzeSaetzeOhneAuslassung() {
        for (String text : List.of(LernplanText.HILFE_LERNEINHEIT, LernplanText.MODUL_FEHLT, LernplanText.EIN_TAG, LernplanText.TITEL_TIPP,
                LernplanText.GRUPPE_LERNEN, LernplanText.GRUPPE_TERMINE, LernplanText.DATUM)) {
            assertThat(text).isNotBlank().doesNotContain("…").doesNotContain("...");
        }
        assertThat(LernplanText.GRUPPE_LERNEN).isEqualTo("Lerneinheiten / Übungsblätter");
        assertThat(LernplanText.GRUPPE_TERMINE).isEqualTo("Termine");
        assertThat(LernplanText.HILFE_LERNEINHEIT).isEqualTo(AufgabenBegriffe.hilfe(KalenderArt.LERNEINHEIT));
    }

    @Test
    void dieHeuteAnsichtTeiltInLernenObenUndTermineUntenJederEintragEinmal() {
        LocalDateTime t = LocalDateTime.of(2026, 10, 15, 9, 0);
        java.util.function.Function<KalenderArt, TagesZeilen.TagesZeile> zeile = art -> {
            var termin = new KalenderTermin(1L, art.name(), art, art.getAnzeigename(), art.getTyp(), null, null, t, t.plusHours(1), false,
                    1L, "", null, false, null);
            return new TagesZeilen.TagesZeile(termin, null, t, false, "", "");
        };
        List<TagesZeilen.TagesZeile> alle = List.of(zeile.apply(KalenderArt.VORLESUNG), zeile.apply(KalenderArt.LERNEINHEIT),
                zeile.apply(KalenderArt.SONSTIGES_TERMIN), zeile.apply(KalenderArt.UEBUNGSBLATT), zeile.apply(KalenderArt.KLAUSUR));

        TagesZeilen.Gruppen gruppen = TagesZeilen.gruppen(alle);

        assertThat(gruppen.lernen()).extracting(z -> z.art()).containsExactly(KalenderArt.LERNEINHEIT, KalenderArt.UEBUNGSBLATT);
        assertThat(gruppen.termine()).extracting(z -> z.art()).containsExactly(KalenderArt.VORLESUNG, KalenderArt.SONSTIGES_TERMIN,
                KalenderArt.KLAUSUR);
        assertThat(gruppen.lernen().size() + gruppen.termine().size()).isEqualTo(alle.size());
    }
}
