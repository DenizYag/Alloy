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
        // Runde 15: Erfolge kommen mit dem Level aus profil() (vorher erfolge())
        assertThat(dienst.profil(profil).erfolge()).isNotEmpty().noneMatch(Erfolge.Abzeichen::neu);
        // neu erreichte gibt es nur einmal
        MotivationService.MenueDaten zweites = dienst.menue(profil);
        assertThat(zweites.neueErfolge()).isEmpty();
        assertThat(dienst.profil(profil).erfolge().stream().filter(Erfolge.Abzeichen::erreicht).count()).isEqualTo(erstes.neueErfolge().size());
        assertThat(erstes.aufgestiegen()).as("erstes Merken meldet keinen Aufstieg").isFalse();
        assertThat(zweites.aufgestiegen()).isFalse();
        assertThat(zweites.level()).isEqualTo(dienst.profil(profil).level());
    }

    /** Runde 15: das Beispielprofil sammelt Erfolge aus mehreren Bereichen und steigt dadurch über Level 1. */
    @Test
    void dasBeispielprofilHatErfolgeAusMehrerenBereichenUndEinLevel() {
        Long profil = beispiel.anlegen().profilId();
        MotivationService.ProfilDaten daten = dienst.profil(profil);
        assertThat(daten.erfolge()).hasSizeGreaterThanOrEqualTo(30);
        assertThat(daten.erfolge().stream().filter(Erfolge.Abzeichen::erreicht).map(a -> a.erfolg().groesse.bereich).distinct().count())
                .as("erreichte Erfolge aus mehreren Bereichen").isGreaterThanOrEqualTo(2);
        assertThat(daten.level().level()).isGreaterThan(1);
        assertThat(daten.level().xp()).as("dazu XP aus Lerntagen").isGreaterThan(AccountLevel.xp(daten.erfolge(), 0));
    }

    @Test
    void einGeschlossenerRueckblickKommtInDieserWocheNichtWieder() {
        Long profil = beispiel.anlegen().profilId();
        dienst.rueckblickGeschlossen(profil);
        assertThat(dienst.menue(profil).rueckblick()).isNull();
    }
}
