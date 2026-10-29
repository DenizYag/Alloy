package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EntwurfRepository;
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

/** Entwürfe speichern, laden, ersetzen, löschen; sie gehen mit dem Profil (erfundene Daten, feste Uhr). */
@DataJpaTest
@Import({EntwurfService.class, StudiengangService.class, KalenderService.class, ModulService.class, FehlversuchService.class,
        EntwurfServiceTest.Uhr.class})
class EntwurfServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-01-25T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private EntwurfService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EntwurfRepository repository;

    @Test
    void esGibtHoechstensEinenEntwurfJeProfilUndArtUndSpeichernErsetzt() {
        service.speichern(1L, EntwurfService.Art.LERNPLAN, 0, "Lernplan A", "{\"a\":1}");
        service.speichern(1L, EntwurfService.Art.LERNPLAN, 1, "Lernplan B", "{\"b\":2}");
        service.speichern(1L, EntwurfService.Art.IMPORT, 2, "Import", "{}");
        service.speichern(2L, EntwurfService.Art.LERNPLAN, 0, "Anderes Profil", "{}");

        assertThat(repository.findAll()).hasSize(3);
        var gespeichert = service.laden(1L, EntwurfService.Art.LERNPLAN).orElseThrow();
        assertThat(gespeichert.schritt()).isEqualTo(1);
        assertThat(gespeichert.beschreibung()).isEqualTo("Lernplan B");
        assertThat(gespeichert.daten()).isEqualTo("{\"b\":2}");
        assertThat(gespeichert.zuletzt().toLocalDate()).isEqualTo(service.heute());
        assertThat(service.vorhanden(1L, EntwurfService.Art.IMPORT)).isTrue();
        assertThat(service.vorhanden(3L, EntwurfService.Art.IMPORT)).isFalse();
        assertThat(service.laden(3L, EntwurfService.Art.IMPORT)).isEmpty();
    }

    @Test
    void loeschenEntferntNurDieEineArtUndEinAblaufOhneProfilNutztDieNull() {
        service.speichern(EntwurfService.OHNE_PROFIL, EntwurfService.Art.IMPORT, 0, "Import", "{}");
        service.speichern(1L, EntwurfService.Art.IMPORT, 0, "Import", "{}");
        service.speichern(1L, EntwurfService.Art.LERNPLAN, 0, "Plan", "{}");

        service.loeschen(1L, EntwurfService.Art.IMPORT);

        assertThat(service.vorhanden(1L, EntwurfService.Art.IMPORT)).isFalse();
        assertThat(service.vorhanden(1L, EntwurfService.Art.LERNPLAN)).isTrue();
        assertThat(service.vorhanden(EntwurfService.OHNE_PROFIL, EntwurfService.Art.IMPORT)).isTrue();
    }

    @Test
    void beimLoeschenDesProfilsGehenSeineEntwuerfeMit() {
        Long profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        service.speichern(profil, EntwurfService.Art.LERNPLAN, 1, "Plan", "{}");
        service.speichern(profil, EntwurfService.Art.IMPORT, 2, "Import", "{}");
        service.speichern(profil + 100, EntwurfService.Art.LERNPLAN, 0, "Fremdes Profil", "{}");

        studiengangService.profilLoeschen(profil);

        assertThat(service.vorhanden(profil, EntwurfService.Art.LERNPLAN)).isFalse();
        assertThat(service.vorhanden(profil, EntwurfService.Art.IMPORT)).isFalse();
        assertThat(service.vorhanden(profil + 100, EntwurfService.Art.LERNPLAN)).isTrue();
    }

    @Test
    void einUnlesbarerEntwurfWirdVomAblaufVerworfenMitDerRuhigenMeldung() {
        service.speichern(1L, EntwurfService.Art.LERNPLAN, 0, "Kaputt", "{kaputt");
        String daten = service.laden(1L, EntwurfService.Art.LERNPLAN).orElseThrow().daten();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> EntwurfJson.lesen(daten, LernplanEntwurf.Daten.class))
                .isInstanceOf(EntwurfUnlesbar.class).hasMessage(EntwurfText.UNLESBAR);
    }
}
