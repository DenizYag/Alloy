package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Rechnungen, die aus der Oberfläche in Dienste und reine Klassen gezogen sind (je eine Methode); alle Werte erfunden. */
class AnsichtRechnungenTest {

    private static final LocalDate STAND = LocalDate.of(2026, 11, 13);

    private static LebenRechnung.Buchung b(String datum, String betrag, boolean einnahme, String rubrik) {
        return new LebenRechnung.Buchung(null, LocalDate.parse(datum), new BigDecimal(betrag), einnahme, rubrik, "", false);
    }

    @Test
    void sparquoteIstEineRechnungFuerAnsichtKennzahlenUndSchnitt() {
        assertThat(LebenRechnung.sparquote(new BigDecimal("1000.00"), new BigDecimal("250.00"))).isEqualTo(25.0);
        assertThat(LebenRechnung.sparquote(new BigDecimal("1000.00"), new BigDecimal("-125.00"))).isEqualTo(-12.5);
        assertThat(LebenRechnung.sparquote(BigDecimal.ZERO, new BigDecimal("-50.00"))).as("ohne Einnahmen keine Quote").isNull();
        FinanzMuster.Schnitt s = new FinanzMuster.Schnitt(new BigDecimal("800.00"), new BigDecimal("600.00"), new BigDecimal("200.00"), 2);
        assertThat(s.sparquote()).as("der Schnitt rechnet dieselbe Quote").isEqualTo(LebenRechnung.sparquote(s.einnahmen(), s.saldo()));
    }

    @Test
    void abweichungInProzentZurBasis() {
        assertThat(LebenRechnung.abweichungProzent(new BigDecimal("110"), new BigDecimal("100"))).isCloseTo(10.0, within(1e-9));
        assertThat(LebenRechnung.abweichungProzent(new BigDecimal("90"), new BigDecimal("100"))).isCloseTo(-10.0, within(1e-9));
        assertThat(LebenRechnung.abweichungProzent(new BigDecimal("90"), BigDecimal.ZERO)).isNull();
    }

    @Test
    void kcalSchnittUeberSiebenTageNurTageMitEintraegen() {
        List<Ernaehrung.Tag> tage = List.of(new Ernaehrung.Tag(STAND, 2000, 0, 0, 0), new Ernaehrung.Tag(STAND.minusDays(3), 1000, 0, 0, 0),
                new Ernaehrung.Tag(STAND.minusDays(7), 5000, 0, 0, 0), new Ernaehrung.Tag(STAND.plusDays(1), 9000, 0, 0, 0));
        assertThat(Ernaehrung.schnitt7(tage, STAND)).as("der Tag vor sieben Tagen und morgen zählen nicht").isEqualTo(1500);
        assertThat(Ernaehrung.schnitt7(List.of(), STAND)).isZero();
    }

    @Test
    void summenDerKrediteUndSparplaene() {
        FinanzPrognose.KreditSummen k = FinanzPrognose.summen(List.of(new FinanzPrognose.Kredit("Beispielkredit A", 1200, 12, 100),
                new FinanzPrognose.Kredit("Beispielkredit B", 600, 0, 50)));
        assertThat(k.raten()).isEqualTo(150.0);
        assertThat(k.zinsenImMonat()).isEqualTo(12.0);
        assertThat(k.restschuld()).isEqualTo(1800.0);
        List<FinanzPrognose.Sparplan> plaene = List.of(new FinanzPrognose.Sparplan("Beispielplan X", 1000.0, 0, 5, 50),
                new FinanzPrognose.Sparplan("Beispielplan Y", null, 100, 5, 25));
        assertThat(FinanzPrognose.sparrate(plaene)).isEqualTo(75.0);
        assertThat(FinanzPrognose.zielSumme(plaene)).as("ein Plan ohne Ziel zählt nicht").isEqualTo(1000.0);
    }

    @Test
    void ausschnittDerAuswertungBisZumStand() {
        List<LebenRechnung.Buchung> alle = List.of(b("2026-09-10", "1000.00", true, "Job"), b("2026-10-05", "400.00", false, "Miete"),
                b("2026-11-02", "400.00", false, "Miete"), b("2025-06-01", "50.00", false, "Essen"));
        FinanzMuster.Ausschnitt a = FinanzMuster.ausschnitt(alle, new Zeitraeume.Zeitraum("Letzte 3 Monate", LocalDate.of(2026, 9, 1), STAND), STAND);
        assertThat(a.ende()).isEqualTo(STAND);
        assertThat(a.bis()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(a.monate()).isEqualTo(3);
        assertThat(a.tage()).isEqualTo(30 + 31 + 13);
        assertThat(a.aktuell()).isTrue();
        assertThat(a.drin()).hasSize(3);
        assertThat(a.bisEnde()).hasSize(4);
        assertThat(a.schnitt().monate()).as("ohne den laufenden Monat").isEqualTo(2);

        FinanzMuster.Ausschnitt jahr = FinanzMuster.ausschnitt(alle, new Zeitraeume.Zeitraum("2025", LocalDate.of(2025, 1, 1),
                LocalDate.of(2025, 12, 31)), STAND);
        assertThat(jahr.ende()).isEqualTo(LocalDate.of(2025, 12, 31));
        assertThat(jahr.monate()).isEqualTo(12);
        assertThat(jahr.tage()).isEqualTo(365);
        assertThat(jahr.aktuell()).isFalse();
        assertThat(jahr.drin()).hasSize(1);
    }

    @Test
    void prozentImWochenplanHoechstens100() {
        assertThat(LernplanWochenplan.prozent(modul(600, 120, 180))).isEqualTo(50);
        assertThat(LernplanWochenplan.prozent(modul(600, 300, 900))).isEqualTo(100);
        assertThat(LernplanWochenplan.prozent(modul(0, 300, 0))).as("ohne Ziel").isZero();
    }

    private static LernplanAnalyse.ModulErgebnis modul(long zielMin, int erledigt, int geplant) {
        return new LernplanAnalyse.ModulErgebnis(1, "Beispielmodul", 6, null, 0, zielMin, erledigt, geplant, 0, 0, null,
                LernplanAnalyse.Zustand.AUF_KURS, List.of(), Map.of());
    }

    @Test
    void nochFreiIstNieNegativ() {
        int verplant = ModulbereichService.mindestSumme(List.of(new Modulbereich("Beispiel A", 60), new Modulbereich("Beispiel B", 90)));
        assertThat(verplant).isEqualTo(150);
        assertThat(ModulbereichService.nochFrei(180, verplant)).isEqualTo(30);
        assertThat(ModulbereichService.nochFrei(120, verplant)).as("mehr verplant als gesamt").isZero();
    }

    @Test
    void fortschrittImMenueAusDemStatistikDienst() {
        assertThat(StatistikService.fortschritt(90, 180)).isEqualTo(50.0);
        assertThat(StatistikService.fortschritt(200, 180)).isEqualTo(100.0);
        assertThat(StatistikService.fortschritt(5, 0)).isZero();
    }

    @Test
    void letztesSemesterAusDenModulZeilen() {
        assertThat(SemesterListeText.letztes(6, 3, List.of(zeile(List.of(2, 8)), zeile(List.of())))).isEqualTo(8);
        assertThat(SemesterListeText.letztes(6, 3, List.of())).isEqualTo(6);
    }

    private static ModulZeile zeile(List<Integer> geplant) {
        return new ModulZeile(1L, "Beispielmodul", 6, 1, geplant, Semesterlage.UNBEKANNT, null, null,
                null, ModulStatus.OFFEN, null, 0, 4, false, 1, Warnstufe.KEINE, "", false, null, 0, null, Wertung.NORMAL, null);
    }

    @Test
    void lohnJeStundeAusBetragUndEinheit() {
        assertThat(ArbeitRechnung.lohnJeStunde(new BigDecimal("25"), new BigDecimal("45"))).isEqualByComparingTo("33.33");
        assertThat(ArbeitRechnung.lohnJeStunde(new BigDecimal("12.50"), new BigDecimal("60"))).isEqualByComparingTo("12.50");
        assertThat(ArbeitRechnung.lohnJeStunde(null, new BigDecimal("45"))).isNull();
        assertThat(ArbeitRechnung.lohnJeStunde(new BigDecimal("25"), BigDecimal.ZERO)).isNull();
    }

    @Test
    void groesseUndGewichtHabenIhreGrenzenAnEinerStelle() {
        assertThat(LebenRechnung.groesseFehler(99)).isPresent();
        assertThat(LebenRechnung.groesseFehler(100)).isEmpty();
        assertThat(LebenRechnung.groesseFehler(250)).isEmpty();
        assertThat(LebenRechnung.groesseFehler(251)).isPresent();
        assertThat(LebenRechnung.gewichtFehler(29.9)).contains(LebenRechnung.GEWICHT_FEHLER);
        assertThat(LebenRechnung.gewichtFehler(300)).isEmpty();
    }
}
