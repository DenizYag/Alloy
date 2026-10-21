package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Reine Regeln für das Datum eines Einsatzes: Freigabe nach dem Job-Profil und Grenzen im Picker. */
class EinsatzDatumTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 3, 1);
    private static final LocalDate BIS = LocalDate.of(2026, 9, 30);

    @Test
    void dasDatumWirdErstNachDemJobProfilFrei() {
        assertThat(EinsatzDatum.gesperrtGrund(false)).isEqualTo("Wähle zuerst ein Job-Profil.");
        assertThat(EinsatzDatum.gesperrtGrund(true)).isNull();
    }

    @Test
    void tageAusserhalbDerBeschaeftigungSindNichtWaehlbar() {
        assertThat(EinsatzDatum.waehlbar(SEIT, SEIT, BIS)).isTrue();
        assertThat(EinsatzDatum.waehlbar(BIS, SEIT, BIS)).isTrue();
        assertThat(EinsatzDatum.waehlbar(SEIT.minusDays(1), SEIT, BIS)).isFalse();
        assertThat(EinsatzDatum.waehlbar(BIS.plusDays(1), SEIT, BIS)).isFalse();
    }

    @Test
    void ohneGrenzeGibtEsKeineEinschraenkung() {
        assertThat(EinsatzDatum.waehlbar(LocalDate.of(2000, 1, 1), null, BIS)).isTrue();
        assertThat(EinsatzDatum.waehlbar(LocalDate.of(2100, 1, 1), SEIT, null)).isTrue();
        assertThat(EinsatzDatum.waehlbar(LocalDate.of(2026, 5, 5), null, null)).isTrue();
    }

    @Test
    void einGrauerTagNenntDenGrund() {
        assertThat(EinsatzDatum.graueTagHinweis(SEIT.minusDays(1), SEIT, BIS))
                .isEqualTo("Vor dem Beginn der Beschäftigung (01.03.2026)");
        assertThat(EinsatzDatum.graueTagHinweis(BIS.plusDays(1), SEIT, BIS))
                .isEqualTo("Nach dem Ende der Beschäftigung (30.09.2026)");
    }
}
