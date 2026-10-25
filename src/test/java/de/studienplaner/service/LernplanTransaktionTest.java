package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.LernplanModulRepository;
import de.studienplaner.repository.LernplanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

/**
 * Plan und Lerneinheiten werden ganz oder gar nicht gespeichert: Schlägt das Anlegen der dritten Einheit fehl, bleibt nichts zurück
 * (weder der Plan noch seine Module noch die ersten Einheiten). Der Test läuft ohne umhüllende Transaktion, damit der Rollback des Services
 * echt ist.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, LernplanTransaktionTest.Uhr.class})
class LernplanTransaktionTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-01-25T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private LernplanService lernplan;
    @MockitoSpyBean
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KalendereintragRepository kalenderRepository;
    @Autowired
    private LernplanRepository lernplanRepository;
    @Autowired
    private LernplanModulRepository lernplanModulRepository;

    @Test
    void einFehlerBeimAnlegenDerDrittenEinheitRolltPlanModuleUndEinheitenZurueck() {
        Long profil = studiengangService.profilAnlegen("Transaktion", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long modul = modulService.modulAnlegen(profil, "Mathe", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 1, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);
        entwurf.setName("Kaputt");
        assertThat(lernplan.analyse(profil, entwurf).einheiten().size()).isGreaterThan(3);

        AtomicInteger aufrufe = new AtomicInteger();
        doAnswer(aufruf -> {
            if (aufrufe.incrementAndGet() == 3) {
                throw new IllegalStateException("Die dritte Einheit geht nicht.");
            }
            return aufruf.callRealMethod();
        }).when(kalender).eintragAnlegen(anyLong(), any(), anyBoolean());

        assertThatThrownBy(() -> lernplan.speichern(profil, entwurf, null)).hasMessage("Die dritte Einheit geht nicht.");

        assertThat(aufrufe.get()).isEqualTo(3);
        assertThat(lernplanRepository.findByStudiengangIdOrderByIdAsc(profil)).as("kein Plan").isEmpty();
        assertThat(lernplanModulRepository.findAll()).as("keine Module").isEmpty();
        assertThat(kalenderRepository.findByStudiengangId(profil).stream().filter(e -> e.getArt() == KalenderArt.LERNEINHEIT))
                .as("keine Einheiten").isEmpty();
        studiengangService.profilLoeschen(profil);
    }
}
