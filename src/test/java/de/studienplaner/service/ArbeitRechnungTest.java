package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Stunden, Verdienst, Formate, Beschäftigung, Warnungen und Zeiteingabe des Arbeits (reine Logik). */
class ArbeitRechnungTest {

    @Test
    void zweiEinhalbStundenMalZwoelfFuenfzigSindEinunddreissigFuenfundzwanzig() {
        int minuten = ArbeitRechnung.minuten(LocalTime.of(14, 0), LocalTime.of(16, 30));
        assertThat(minuten).isEqualTo(150);
        assertThat(ArbeitRechnung.lohn(minuten, new BigDecimal("12.50"))).isEqualByComparingTo("31.25");
        assertThat(ArbeitRechnung.lohn(minuten, new BigDecimal("12.50")).scale()).isEqualTo(2);
    }

    @Test
    void lohnWirdHalfUpAufZweiStellenGerundet() {
        assertThat(ArbeitRechnung.lohn(20, new BigDecimal("10.00"))).isEqualByComparingTo("3.33"); // 3,333…
        assertThat(ArbeitRechnung.lohn(25, new BigDecimal("7.50"))).isEqualByComparingTo("3.13"); // 3,125 -> 3,13
        assertThat(ArbeitRechnung.lohn(0, new BigDecimal("12.50"))).isEqualByComparingTo("0.00");
    }

    @Test
    void terminOhneUhrzeitZaehltNullMinuten() {
        assertThat(ArbeitRechnung.minuten(null, null)).isZero();
        assertThat(ArbeitRechnung.minuten(LocalTime.of(9, 0), null)).isZero();
        // P7: Ein Ende vor dem Beginn ist eine Nachtschicht (Folgetag), nie negative Stunden.
        assertThat(ArbeitRechnung.minuten(LocalTime.of(10, 0), LocalTime.of(9, 0))).isEqualTo(23 * 60);
    }

    @Test
    void nachtschichtWirdInTagesstueckeGeteilt() {
        java.time.LocalDateTime start = java.time.LocalDateTime.of(2026, 11, 20, 22, 0);
        assertThat(ArbeitRechnung.tagesstuecke(start, start.plusHours(8))).containsExactly(
                new ArbeitRechnung.Tagesstueck(LocalDate.of(2026, 11, 20), LocalTime.of(22, 0), ArbeitRechnung.TAGESENDE),
                new ArbeitRechnung.Tagesstueck(LocalDate.of(2026, 11, 21), LocalTime.MIDNIGHT, LocalTime.of(6, 0)));
        // ein Tag bleibt ein Stück; bis genau 0:00 gibt es kein leeres Stück am Folgetag
        assertThat(ArbeitRechnung.tagesstuecke(start.withHour(9), start.withHour(17))).containsExactly(
                new ArbeitRechnung.Tagesstueck(LocalDate.of(2026, 11, 20), LocalTime.of(9, 0), LocalTime.of(17, 0)));
        assertThat(ArbeitRechnung.tagesstuecke(start, start.plusHours(2))).containsExactly(
                new ArbeitRechnung.Tagesstueck(LocalDate.of(2026, 11, 20), LocalTime.of(22, 0), ArbeitRechnung.TAGESENDE));
    }

    @Test
    void nachtschichtEndetAmFolgetag() {
        assertThat(ArbeitRechnung.minuten(LocalTime.of(22, 0), LocalTime.of(6, 0))).isEqualTo(480);
        assertThat(ArbeitRechnung.minuten(LocalTime.of(23, 30), LocalTime.MIDNIGHT)).isEqualTo(30);
        assertThat(ArbeitRechnung.endeAmFolgetag(LocalTime.of(22, 0), LocalTime.of(6, 0))).isTrue();
        assertThat(ArbeitRechnung.endeAmFolgetag(LocalTime.of(9, 0), LocalTime.of(17, 0))).isFalse();
        assertThat(ArbeitRechnung.endeAmFolgetag(LocalTime.of(9, 0), LocalTime.of(9, 0))).isFalse();
        // Ende gleich Beginn bleibt ungültig: 0 Stunden
        assertThat(ArbeitRechnung.minuten(LocalTime.of(9, 0), LocalTime.of(9, 0))).isZero();
        assertThat(ArbeitRechnung.zeitText(LocalTime.of(22, 0), LocalTime.of(6, 0))).isEqualTo("22:00–06:00 (+1)");
        assertThat(ArbeitRechnung.zeitText(LocalTime.of(14, 0), LocalTime.of(16, 0))).isEqualTo("14:00–16:00");
        assertThat(ArbeitRechnung.zeitText(null, LocalTime.of(16, 0))).isEqualTo("–");
        assertThat(ArbeitRechnung.zeitBereichLesen("22:00-06:00")).containsExactly(LocalTime.of(22, 0), LocalTime.of(6, 0));
        assertThat(ArbeitRechnung.zeitBereichLesen("22:00–06:00 (+1)")).containsExactly(LocalTime.of(22, 0), LocalTime.of(6, 0));
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("14:00-14:00")).hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);
    }

    @Test
    void anzeigeDeutschMitKommaUndPunkt() {
        assertThat(ArbeitRechnung.geld(new BigDecimal("1234.56"))).isEqualTo("1.234,56 €");
        assertThat(ArbeitRechnung.geld(new BigDecimal("31.25"))).isEqualTo("31,25 €");
        assertThat(ArbeitRechnung.geld(null)).isEqualTo("–");
        assertThat(ArbeitRechnung.stundenText(750)).isEqualTo("12,50 h");
        assertThat(ArbeitRechnung.stundenText(90)).isEqualTo("1,50 h");
        assertThat(ArbeitRechnung.monatText(YearMonth.of(2026, 10))).isEqualTo("Oktober 2026");
    }

    @Test
    void beschaeftigungImMonatMitSeitUndBis() {
        LocalDate seit = LocalDate.of(2026, 3, 15);
        // vor Seit: nein; im Seit-Monat: ja (ab Seit bis Monatsende zählt der ganze Monat)
        assertThat(ArbeitRechnung.beschaeftigtIm(seit, null, YearMonth.of(2026, 2))).isFalse();
        assertThat(ArbeitRechnung.beschaeftigtIm(seit, null, YearMonth.of(2026, 3))).isTrue();
        assertThat(ArbeitRechnung.beschaeftigtIm(seit, null, YearMonth.of(2030, 1))).isTrue();
        // nach Bis: nein; im Bis-Monat: ja
        LocalDate bis = LocalDate.of(2026, 8, 10);
        assertThat(ArbeitRechnung.beschaeftigtIm(seit, bis, YearMonth.of(2026, 8))).isTrue();
        assertThat(ArbeitRechnung.beschaeftigtIm(seit, bis, YearMonth.of(2026, 9))).isFalse();
    }

    @Test
    void warnungenKeineUhrzeitUndAusserhalbDerBeschaeftigung() {
        LocalDate seit = LocalDate.of(2026, 3, 1);
        LocalDate bis = LocalDate.of(2026, 6, 30);
        List<Warnung> ohneUhr = ArbeitRechnung.warnungen(0, LocalDate.of(2026, 4, 1), true, seit, bis);
        assertThat(ohneUhr).containsExactly(new Warnung(WarnFeld.UHRZEIT, "Keine Uhrzeit, Stunden fehlen."));

        List<Warnung> draussen = ArbeitRechnung.warnungen(120, LocalDate.of(2026, 7, 1), true, seit, bis);
        assertThat(draussen).containsExactly(new Warnung(WarnFeld.DATUM, "Einsatz liegt außerhalb der Beschäftigung."));

        // ohne Job-Profil gibt es keinen Zeitraum zu prüfen, dafür die Warnung "Keinem Job-Profil zugeordnet."
        assertThat(ArbeitRechnung.warnungen(120, LocalDate.of(2026, 7, 1), false, null, null))
                .containsExactly(new Warnung(WarnFeld.TAETIGKEIT, "Keinem Job-Profil zugeordnet."));
        assertThat(ArbeitRechnung.warnungen(120, LocalDate.of(2026, 4, 1), true, seit, bis)).isEmpty();
    }

    @Test
    void zeitBereichWirdGelesen() {
        assertThat(ArbeitRechnung.zeitBereichLesen("14:00–16:00"))
                .containsExactly(LocalTime.of(14, 0), LocalTime.of(16, 0));
        assertThat(ArbeitRechnung.zeitBereichLesen("14:00-16:30"))
                .containsExactly(LocalTime.of(14, 0), LocalTime.of(16, 30));
        assertThat(ArbeitRechnung.zeitBereichLesen("1400 - 1630"))
                .containsExactly(LocalTime.of(14, 0), LocalTime.of(16, 30));
        assertThat(ArbeitRechnung.zeitBereichLesen("9-17")).containsExactly(LocalTime.of(9, 0), LocalTime.of(17, 0));
        assertThat(ArbeitRechnung.zeitBereichLesen("930-1100")).containsExactly(LocalTime.of(9, 30), LocalTime.of(11, 0));
    }

    @Test
    void ungueltigeZeitenWerdenAbgelehnt() {
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("abc")).hasMessageContaining("ungültig");
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("14:00")).hasMessageContaining("ungültig");
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("25:00-26:00")).hasMessageContaining("ungültig");
        // P7: "16:00-14:00" ist jetzt eine Nachtschicht (siehe nachtschichtEndetAmFolgetag), nur gleiche Zeiten sind ungültig.
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("16:00-16:00"))
                .hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);
        assertThatThrownBy(() -> ArbeitRechnung.zeitBereichLesen("")).hasMessageContaining("ungültig");
    }

    @Test
    void betraegeWerdenMitKommaOderPunktGelesen() {
        assertThat(ArbeitRechnung.betragLesen("12,50")).isEqualByComparingTo("12.50");
        assertThat(ArbeitRechnung.betragLesen("12.50")).isEqualByComparingTo("12.50");
        assertThat(ArbeitRechnung.betragLesen("1.234,56")).isEqualByComparingTo("1234.56");
        assertThat(ArbeitRechnung.betragLesen(" 520 € ")).isEqualByComparingTo("520");
        assertThat(ArbeitRechnung.betragLesen("")).isNull();
        assertThat(ArbeitRechnung.betragLesen("  ")).isNull();
        assertThat(ArbeitRechnung.betragLesen(null)).isNull();
    }

    @Test
    void ungueltigeBetraegeWerdenAbgelehnt() {
        assertThatThrownBy(() -> ArbeitRechnung.betragLesen("abc"))
                .hasMessage("Bitte gib einen Betrag ein, zum Beispiel 12,50.");
        assertThatThrownBy(() -> ArbeitRechnung.betragLesen("12,5,0")).hasMessageContaining("Betrag");
        assertThatThrownBy(() -> ArbeitRechnung.betragLesen("-5")).hasMessageContaining("Betrag");
        assertThatThrownBy(() -> ArbeitRechnung.betragLesen("12,")).hasMessageContaining("Betrag");
    }

    @Test
    void jobFilterPasstZuTerminenUndJobs() {
        assertThat(JobFilter.ALLE.passt(null)).isTrue();
        assertThat(JobFilter.ALLE.passt(5L)).isTrue();
        assertThat(JobFilter.OHNE_JOB.passt(null)).isTrue();
        assertThat(JobFilter.OHNE_JOB.passt(5L)).isFalse();
        assertThat(JobFilter.job(5L).passt(5L)).isTrue();
        assertThat(JobFilter.job(5L).passt(6L)).isFalse();
        assertThat(JobFilter.job(5L).passt(null)).isFalse();
        // Gehalt-Zeilen gibt es nur für Jobs, nie bei "Ohne Job".
        assertThat(JobFilter.OHNE_JOB.passtJob(5L)).isFalse();
        assertThat(JobFilter.ALLE.passtJob(5L)).isTrue();
        assertThat(JobFilter.job(5L).passtJob(5L)).isTrue();
    }

    @Test
    void seitText() {
        LocalDate heute = LocalDate.of(2026, 10, 15);
        assertThat(ArbeitRechnung.seitText(LocalDate.of(2026, 3, 15), heute)).isEqualTo("seit 7 Monaten");
        assertThat(ArbeitRechnung.seitText(LocalDate.of(2026, 9, 15), heute)).isEqualTo("seit 1 Monat");
        assertThat(ArbeitRechnung.seitText(LocalDate.of(2026, 10, 1), heute)).isEqualTo("seit weniger als einem Monat");
        assertThat(ArbeitRechnung.seitText(LocalDate.of(2026, 12, 1), heute)).isEqualTo("noch nicht begonnen");
    }
}
