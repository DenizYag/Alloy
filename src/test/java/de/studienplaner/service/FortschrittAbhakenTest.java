package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fix-Runde nach Block B: Abhaken von Lerneinheiten im Kalender (so wie die Oberfläche abhakt, über {@code KalenderTermin#ursprungStart()})
 * muss Plan-Fortschritt, Menü-Box, Lernbilanz und "Heute" erhöhen. Ursache des Fehlers: Das Halbjahr des Plans wurde bei jedem Lesen aus dem
 * aktuellen Fachsemester des Profils neu gerechnet; änderte sich dieses, lagen die abgehakten Einheiten außerhalb (Fortschritt 0).
 * Erfundene Daten, feste Uhr mitten im Semester.
 */
@DataJpaTest
@Import({NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, FortschrittAbhakenTest.Uhr.class})
class FortschrittAbhakenTest {

    static final class FesteUhr extends Clock {
        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.parse("2026-11-09T12:00:00Z");
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FesteUhr();
        }
    }

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private StudiengangRepository studiengangRepository;

    private Long profil;
    private Long mathe;
    private int dauer;
    private List<KalenderTermin> einheiten;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Mathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        lernplan.speichern(profil, e, null);
        einheiten = kalender.termineImZeitraum(profil, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT).toList();
        dauer = (int) Duration.between(einheiten.get(0).start(), einheiten.get(0).ende()).toMinutes();
        einheiten.stream().limit(3).forEach(t -> kalender.erledigtSetzen(t.eintragId(), t.ursprungStart(), true));
    }

    private void allesZaehltDreiEinheiten() {
        assertThat(lernplan.plaene(profil).get(0).module().get(0).erledigtMin()).as("Plan: Erledigt").isEqualTo(3 * dauer);
        int semester = lernplan.neuerEntwurf(profil).semester().nummer();
        assertThat(lernplan.lernbilanz(profil, 3).get(mathe).erledigtMin()).as("Bilanz (Semester " + semester + ")").isEqualTo(3 * dauer);
        NachholenService.Fortschritt box = nachholen.fortschritt(profil);
        assertThat(box.erledigtMin()).as("Menü-Box").isEqualTo(3 * dauer);
        assertThat(box.prozent()).isEqualTo((int) Math.round(3 * dauer * 100.0 / (einheiten.size() * dauer)));
        assertThat(box.heuteErledigt()).as("Heute: erste Einheit ist heute und abgehakt").isEqualTo(1);
    }

    @Test
    void abhakenErhoehtPlanBilanzMenuBoxUndHeute() {
        allesZaehltDreiEinheiten();
    }

    @Test
    void einAndertesFachsemesterDesProfilsLaesstDenFortschrittNichtAufNullFallen() {
        var st = studiengangRepository.findById(profil).orElseThrow();
        st.setAktuellesSemester(4);
        studiengangRepository.save(st);

        assertThat(lernplan.plaene(profil).get(0).module().get(0).erledigtMin()).isEqualTo(3 * dauer);
        assertThat(nachholen.fortschritt(profil).erledigtMin()).isEqualTo(3 * dauer);
    }
}
