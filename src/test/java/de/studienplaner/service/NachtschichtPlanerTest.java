package de.studienplaner.service;

import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * P7: Lern-Planer und Semester-Planer sehen eine Nachtschicht als belegte Zeit, am Starttag bis 24:00 und am Folgetag ab 0:00. Beispielprofil
 * (erfundene Daten), heute Fr 13.11.2026; die Nachtschicht liegt am Fr 20.11.2026 von 22:00 bis 06:00.
 */
@DataJpaTest
@Import({BeispielProfil.class, SemesterplanService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, EntwurfService.class, IcsImportService.class, KlausurTerminImportService.class, StatistikService.class,
        PlanerService.class, NachtschichtPlanerTest.Uhr.class})
class NachtschichtPlanerTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate FREITAG = LocalDate.of(2026, 11, 20);
    private static final LocalDate SAMSTAG = FREITAG.plusDays(1);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private JobService jobs;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private SemesterplanService semesterplan;
    @Autowired
    private StudiengangService profile;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
        Long job = jobs.jobAnlegen(profil, new JobEingabe("Nachtdienst", "Firma", Verguetung.LOHN, new BigDecimal("13.00"), null,
                LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null)).id();
        jobs.terminAnlegen(profil, new TerminEingabe(job, null, FREITAG, LocalTime.of(22, 0), LocalTime.of(6, 0), null, false, null, null, null, null));
    }

    @Test
    void lernPlanerSiehtDieNachtschichtAnBeidenTagen() {
        var belegt = lernplan.platzkontext(profil, FREITAG, SAMSTAG).belegt().stream().filter(LernplanAnalyse.Belegt::arbeit).toList();
        assertThat(belegt).anySatisfy(b -> {
            assertThat(b.datum()).isEqualTo(FREITAG);
            assertThat(b.von()).isEqualTo(LocalTime.of(22, 0));
            assertThat(b.bis()).isEqualTo(ArbeitRechnung.TAGESENDE);
        }).anySatisfy(b -> {
            assertThat(b.datum()).isEqualTo(SAMSTAG);
            assertThat(b.von()).isEqualTo(LocalTime.MIDNIGHT);
            assertThat(b.bis()).isEqualTo(LocalTime.of(6, 0));
        });
    }

    @Test
    void semesterPlanerSiehtDieNachtschichtAnBeidenTagen() {
        var zeiten = semesterplan.jobZeiten(profil, profile.aktuellesSemester(profil));
        assertThat(zeiten).contains(new Lehrzeit(DayOfWeek.FRIDAY, LocalTime.of(22, 0), ArbeitRechnung.TAGESENDE, FREITAG, FREITAG, 1),
                new Lehrzeit(DayOfWeek.SATURDAY, LocalTime.MIDNIGHT, LocalTime.of(6, 0), SAMSTAG, SAMSTAG, 1));
    }
}
