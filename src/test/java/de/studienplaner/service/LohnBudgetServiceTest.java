package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lohneingang-Abgleich und Budgets über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil (heute 21.11.2026): Gehalt 1.200 €
 * am 1.9. und 1.10. auf dem Girokonto, Job-Profile „Beispielhilfskraft“ (Gehalt) und „Beispielcafé“ (Lohn).
 */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, LohnBudgetServiceTest.Uhr.class})
class LohnBudgetServiceTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService dienst;
    @Autowired
    private JobService jobs;
    @Autowired
    private EinstellungService einstellungen;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegenMitFinanzen().profilId();
    }

    private Long job(String name) {
        return jobs.jobsListe(profil).stream().filter(j -> j.name().equals(name)).findFirst().orElseThrow().id();
    }

    @Test
    void gehaltseingangWirdGefundenUndUeberDenVorhandenenWegAlsErhaltenMarkiert() {
        Long gehalt = job("Beispielhilfskraft");
        LohnAbgleich.Eingang e = dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.ALLE).stream().filter(x -> x.jobId().equals(gehalt))
                .findFirst().orElseThrow();
        assertThat(e.datum()).as("das Gehalt vom 1.10. gehört zum September").isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(e.betrag()).isEqualByComparingTo("1200.00");
        assertThat(e.abweichung()).as("Ist minus Soll (1.385,60 €)").isEqualByComparingTo("-185.60");
        // Runde 15: das Beispielprofil ordnet das Gehalt zu, der Abgleich hat den September schon auf Erhalten gesetzt
        assertThat(e.markierbar()).isFalse();
        assertThat(jobs.monatsStatus(gehalt, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);
        // Runde 15: im Oktober steht nur das Gehalt vom 1.11. (der 1.10. zählt nur einmal)
        assertThat(dienst.lohnEingaenge(profil, OKTOBER, JobFilter.job(gehalt))).as("der 1.10. zählt nur einmal").singleElement()
                .satisfies(x -> assertThat(x.datum()).isEqualTo(LocalDate.of(2026, 11, 1)));
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(job("Beispielcafé")))).as("Lohn passt nicht zu 1.200 €").isEmpty();
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.OHNE_JOB)).isEmpty();

        // „Als erhalten markieren“ geht den Weg des Menüs und Monatsformulars
        jobs.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN, new StatusDaten(null, null, e.datum()));

        assertThat(jobs.monatsStatus(gehalt, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(jobs.monatsDaten(gehalt, SEPTEMBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(gehalt))).singleElement()
                .satisfies(x -> assertThat(x.markierbar()).isFalse());
    }

    @Test
    void eineUmbuchungMitPassendemBetragWirdNieAlsLohnErkannt() {
        Long gehalt = job("Beispielhilfskraft");
        dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 9, 30), new BigDecimal("1385.60"), true, FinanzKategorien.UMBUCHUNG,
                "Beispiel Gegenkonto", false, "Girokonto");
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(gehalt))).singleElement()
                .satisfies(x -> assertThat(x.datum()).isEqualTo(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void budgetsWerdenGespeichertAusgewertetUndBleibenBeimZuruecksetzen() {
        Map<String, BigDecimal> neu = new LinkedHashMap<>(dienst.budgets(profil));
        assertThat(neu).containsKeys("Essen", "Miete").doesNotContainKey("Job");
        // Runde 15: das Beispielprofil hat Budgets für Essen, Mobilität und Abos
        assertThat(neu).containsEntry("Essen", new BigDecimal("200.00")).containsEntry("Mobilität", new BigDecimal("50.00"))
                .containsEntry("Abos", new BigDecimal("30.00"));
        assertThat(neu.get("Miete")).isNull();
        neu.put("Essen", new BigDecimal("60.00"));
        neu.put("Miete", new BigDecimal("600.00"));
        dienst.budgetsSetzen(profil, neu);

        assertThat(dienst.budgets(profil)).containsEntry("Essen", new BigDecimal("60.00"));
        Map<String, BudgetRechnung.Stand> stand = new LinkedHashMap<>();
        dienst.budgetStand(profil, OKTOBER).forEach(s -> stand.put(s.kategorie(), s));
        assertThat(stand.get("Essen").stufe()).isEqualTo(BudgetRechnung.Stufe.UEBER);
        assertThat(stand.get("Essen").ausgegeben()).as("Runde 15: vier Einkäufe im Oktober").isEqualByComparingTo("178.50");
        assertThat(stand.get("Miete").stufe()).as("520 von 600 € sind unter 90 %").isEqualTo(BudgetRechnung.Stufe.IM_RAHMEN);

        einstellungen.zuruecksetzen(profil);
        assertThat(dienst.budgets(profil)).containsEntry("Miete", new BigDecimal("600.00"));

        dienst.kategorieUmbenennen(profil, "Essen", "Lebensmittel");
        assertThat(dienst.budgets(profil)).as("das Budget geht mit der Kategorie mit").containsEntry("Lebensmittel", new BigDecimal("60.00"));
        assertThat(dienst.budgets(profil).get("Essen")).isNull();

        neu = new LinkedHashMap<>(dienst.budgets(profil));
        neu.put("Miete", null);
        dienst.budgetsSetzen(profil, neu);
        assertThat(dienst.budgets(profil).get("Miete")).as("leer = kein Budget").isNull();
    }
}
