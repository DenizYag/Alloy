package de.studienplaner.service;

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

/** Phase 2 (Gruppe A): Menü-Daten des Beispielprofils (erfundene Daten); Erfolge und geschlossene Woche werden gemerkt. */
@DataJpaTest
@Import({BeispielProfil.class, MotivationService.class, StatistikService.class, LebenService.class, MaterialplanService.class, NachholenService.class,
        LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, EinstellungService.class, ModulbereichService.class, MotivationServiceTest.Uhr.class})
class MotivationServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-25T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private MotivationService dienst;

    @Test
    void dasMenueDesBeispielprofilsHatSchrittSerieUndMerktErfolge() {
        Long profil = beispiel.anlegen().profilId();
        MotivationService.MenueDaten erstes = dienst.menue(profil);
        assertThat(erstes.schritt().text()).isNotBlank();
        assertThat(erstes.serie()).isNotNull();
        assertThat(dienst.erfolge(profil)).isNotEmpty().noneMatch(Erfolge.Abzeichen::neu);
        // neu erreichte gibt es nur einmal
        assertThat(dienst.menue(profil).neueErfolge()).isEmpty();
        assertThat(dienst.erfolge(profil).stream().filter(Erfolge.Abzeichen::erreicht).count()).isEqualTo(erstes.neueErfolge().size());
    }

    @Test
    void einGeschlossenerRueckblickKommtInDieserWocheNichtWieder() {
        Long profil = beispiel.anlegen().profilId();
        dienst.rueckblickGeschlossen(profil);
        assertThat(dienst.menue(profil).rueckblick()).isNull();
    }
}
