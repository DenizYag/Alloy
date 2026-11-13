package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** Lauf Kalender-Bilanz: Zustand des Panels über den Dienst, den das Klausur-Panel aufruft (Beispielprofil, Heute Do 12.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, LernbilanzPanelServiceTest.Uhr.class})
class LernbilanzPanelServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T17:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KlausurService klausur;
    @Autowired
    private ModulService modulService;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    @Test
    void jederVersuchLiefertEinenZustandUndDatenhabenEineBilanz() {
        int daten = 0;
        for (var zeile : klausur.klausurUebersicht(profil, true)) {
            LernbilanzPanel p = lernplan.lernbilanzPanel(zeile.versuchId());
            assertThat(p.zustand()).isNotNull();
            if (p.zustand() == LernbilanzPanel.Zustand.DATEN) {
                daten++;
                assertThat(p.bilanz().sollMin()).isPositive();
                assertThat(LernbilanzText.zeile1(p.bilanz())).startsWith("Du hast ");
            } else {
                assertThat(p.bilanz()).isNull();
            }
        }
        assertThat(daten).as("das Beispielprofil hat einen Lernplan mit Modulen").isPositive();
    }
}
