package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.TerminEingabe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Einsätze für das Arbeitsstunden-PDF kommen aus derselben Quelle und Regel wie die Arbeitsseite (erfundene Daten). */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class JobServiceArbeitsstundenTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 3, 1);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private JobZeile kellner;
    private JobZeile werk;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-11-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        kellner = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Firma", Verguetung.LOHN, new BigDecimal("12.50"), null,
                SEIT, null, Set.of(), null, null, null, null, null, null, null, null, null, 25));
        werk = service.jobAnlegen(profilId, new JobEingabe("Werkstudent", "Firma", Verguetung.GEHALT, null, new BigDecimal("520.00"),
                SEIT, null, Set.of(), null, null, null, null, null, null));
    }

    private Long einsatz(Long jobId, String datum, int vonStunde, int bisStunde, int bisMinute) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, LocalDate.parse(datum), LocalTime.of(vonStunde, 0),
                LocalTime.of(bisStunde, bisMinute), null, false, null, null, null, null));
    }

    @Test
    void zeitraumFilterWegzeitUndAusgefalleneUndDieSummeDerArbeitsseite() {
        einsatz(kellner.id(), "2026-10-01", 14, 16, 30);
        Long ausgefallen = einsatz(kellner.id(), "2026-10-02", 14, 16, 30);
        einsatz(kellner.id(), "2026-10-20", 14, 16, 30);
        einsatz(werk.id(), "2026-10-05", 9, 13, 0);
        einsatz(kellner.id(), "2026-11-02", 14, 16, 30); // außerhalb
        service.statusSetzen(ausgefallen, LocalDate.of(2026, 10, 2), ArbeitStatus.AUSGEFALLEN);
        LocalDate von = LocalDate.of(2026, 10, 1);
        LocalDate bis = LocalDate.of(2026, 10, 31);

        List<ArbeitsstundenEinsatz> alle = service.arbeitsstundenEinsaetze(profilId, von, bis, JobFilter.ALLE);
        assertThat(alle).extracting(ArbeitsstundenEinsatz::datum)
                .containsExactly(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 20));
        // dieselbe Regel wie die Monatsstatistik auf der Arbeitsseite
        int seite = service.monatsStatistik(profilId, YearMonth.of(2026, 10), JobFilter.ALLE).minutenGesamt();
        assertThat(alle.stream().mapToInt(ArbeitsstundenEinsatz::minuten).sum()).isEqualTo(seite).isEqualTo(150 + 240 + 150);

        List<ArbeitsstundenEinsatz> nurKellner = service.arbeitsstundenEinsaetze(profilId, von, bis, JobFilter.job(kellner.id()));
        assertThat(nurKellner).hasSize(2).allSatisfy(e -> {
            assertThat(e.job()).isEqualTo("Kellner");
            assertThat(e.wegMinuten()).isEqualTo(25);
            assertThat(e.minuten()).isEqualTo(150);
        });
        assertThat(alle.stream().filter(e -> e.job().equals("Werkstudent")).findFirst().orElseThrow().wegMinuten()).isZero();

        assertThat(service.arbeitsstundenEinsaetze(profilId, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 20), JobFilter.ALLE))
                .hasSize(2);
        assertThat(service.arbeitsstundenEinsaetze(profilId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), JobFilter.ALLE))
                .isEmpty();
    }

    @Test
    void einsatzUeberMitternachtZaehltAmStarttag() {
        // Runde 13 (P7, Nachtschicht freigegeben): Ende vor Beginn = Folgetag; der Einsatz steht einmal am Starttag mit 4 h im PDF.
        service.terminAnlegen(profilId, new TerminEingabe(kellner.id(), null,
                LocalDate.of(2026, 10, 3), LocalTime.of(22, 0), LocalTime.of(2, 0), null, false, null, null, null, null));
        List<ArbeitsstundenEinsatz> liste = service.arbeitsstundenEinsaetze(profilId, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                JobFilter.ALLE);
        assertThat(liste).hasSize(1);
        assertThat(liste.get(0).minuten()).isEqualTo(240);
    }

    /** In der Nacht zur Zeitumstellung (So 25.10.2026, 3 Uhr zurück auf 2 Uhr) zählt die Uhrzeitdifferenz, wie auf der Arbeitsseite. */
    @Test
    void sommerzeitUmstellungAendertDieStundenNicht() {
        einsatz(kellner.id(), "2026-10-25", 1, 4, 0);
        List<ArbeitsstundenEinsatz> liste = service.arbeitsstundenEinsaetze(profilId, LocalDate.of(2026, 10, 25), LocalDate.of(2026, 10, 25),
                JobFilter.ALLE);
        assertThat(liste).hasSize(1);
        assertThat(liste.get(0).minuten()).isEqualTo(180);
        assertThat(service.monatsStatistik(profilId, YearMonth.of(2026, 10), JobFilter.ALLE).minutenGesamt()).isEqualTo(180);
    }
}
