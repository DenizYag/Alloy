package de.studienplaner.service;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * P2: feste Uhr im Wintersemester (26.11.2026) für Tests mit Semesterlagen. Die Lage eines Semesters folgt dem Datum
 * ({@link SemesterDatum#lage}); mit der Systemuhr hinge das Ergebnis solcher Tests von der Jahreszeit ab.
 */
@TestConfiguration
class WinterUhr {

    static final LocalDate HEUTE = LocalDate.of(2026, 11, 26);

    @Bean
    @Primary
    Clock feste() {
        return Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("UTC"));
    }
}
