package de.studienplaner.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reiner Unit-Test ohne Spring: Lage jedes Fachsemesters aus der Lage des 1. Semesters.
 */
class StudiengangTest {

    @Test
    void startImWinterWechseltAb() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErsteSemesterLage(Semesterlage.WINTER);

        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 1)).isEqualTo(Semesterlage.WINTER);
        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 2)).isEqualTo(Semesterlage.SOMMER);
        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 3)).isEqualTo(Semesterlage.WINTER);
        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 4)).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void startImSommerWechseltAb() {
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        studiengang.setErsteSemesterLage(Semesterlage.SOMMER);

        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 1)).isEqualTo(Semesterlage.SOMMER);
        assertThat(Studiengang.semesterlage(studiengang.getErsteSemesterLage(), 2)).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void standardIstWinter() {
        assertThat(new Studiengang("Informatik", 180, 6).getErsteSemesterLage())
                .isEqualTo(Semesterlage.WINTER);
    }
}
