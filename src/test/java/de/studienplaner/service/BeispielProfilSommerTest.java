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

/** Das Beispielprofil mit „heute“ im Sommersemester (20.05.2027). */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, BeispielProfilSommerTest.Uhr.class})
class BeispielProfilSommerTest extends BeispielProfilBasis {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2027-05-20T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Override
    LocalDate heute() {
        return LocalDate.of(2027, 5, 20);
    }
}
