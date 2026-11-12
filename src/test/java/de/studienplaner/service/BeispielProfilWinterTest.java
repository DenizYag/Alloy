package de.studienplaner.service;

import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Das Beispielprofil mit „heute“ im Wintersemester (12.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, BeispielProfilWinterTest.Uhr.class})
class BeispielProfilWinterTest extends BeispielProfilBasis {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Override
    LocalDate heute() {
        return LocalDate.of(2026, 11, 12);
    }
}
