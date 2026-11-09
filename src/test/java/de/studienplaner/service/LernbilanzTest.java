package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** B4: Lernbilanz (erledigte von Soll-Einheiten, Rückstand): reine Rechnung und Service mit beweglicher Uhr; erfundene Daten. */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, LernbilanzTest.Uhr.class})
class LernbilanzTest {

    /** Eine Uhr, deren Tag der Test verstellt. */
    static final class BeweglicheUhr extends Clock {
        static volatile Instant jetzt = Instant.parse("2027-01-25T12:00:00Z");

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
            return jetzt;
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock bewegliche() {
            return new BeweglicheUhr();
        }
    }

    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KalendereintragRepository kalenderRepository;

    private Long profil;
    private Long mathe;
    private Long info;

    @BeforeEach
    void vorbereiten() {
        BeweglicheUhr.jetzt = Instant.parse("2027-01-25T12:00:00Z");
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modul("Mathe", LocalDate.of(2027, 3, 10));
        info = modul("Info", LocalDate.of(2027, 3, 12));
    }

    private Long modul(String name, LocalDate pruefung) {
        Long id = modulService.modulAnlegen(profil, name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(id, 1, 1, pruefung, LocalTime.of(9, 0), "H1");
        return id;
    }

    private Long planMitMathe() {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        return lernplan.speichern(profil, e, null).id();
    }

    private void erledigt(Kalendereintrag e) {
        kalender.erledigtSetzen(e.getId(), LocalDateTime.of(e.getStartdatum(), e.getBeginn()), true);
    }

    // ---------- reine Rechnung ----------

    @Test
    void sollIstLpDurchSechsMalEinheitenDerStufe() {
        assertThat(new Lernbilanz(6, Lernstufe.ROOKIE, 0, 0).sollEinheiten()).isEqualTo(20);
        assertThat(new Lernbilanz(6, Lernstufe.BOSS, 0, 0).sollEinheiten()).isEqualTo(28);
        assertThat(new Lernbilanz(6, Lernstufe.NERD, 0, 0).sollEinheiten()).isEqualTo(35);
        assertThat(new Lernbilanz(12, Lernstufe.BOSS, 0, 0).sollEinheiten()).isEqualTo(56);
        assertThat(new Lernbilanz(3, Lernstufe.BOSS, 0, 0).sollEinheiten()).isEqualTo(14);
        assertThat(new Lernbilanz(5, Lernstufe.BOSS, 0, 0).sollEinheiten()).as("aufgerundet: 23,3").isEqualTo(24);
    }

    @Test
    void erledigtWirdInEinheitenZuZweiStundenGerundetUndRueckstandIstEinFehlenderTeil() {
        Lernbilanz b = new Lernbilanz(6, Lernstufe.BOSS, 7 * 120, 9 * 120);
        assertThat(b.erledigtEinheiten()).isEqualTo(7);
        assertThat(b.faelligEinheiten()).isEqualTo(9);
        assertThat(b.rueckstand()).isTrue();
        assertThat(new Lernbilanz(6, Lernstufe.BOSS, 9 * 120, 9 * 120).rueckstand()).as("genau im Plan").isFalse();
        assertThat(new Lernbilanz(6, Lernstufe.BOSS, 10 * 120, 9 * 120).rueckstand()).as("vor dem Plan").isFalse();
        assertThat(new Lernbilanz(6, Lernstufe.BOSS, 0, 0).rueckstand()).as("noch nichts fällig").isFalse();
        assertThat(new Lernbilanz(6, Lernstufe.BOSS, 90, 0).erledigtEinheiten()).as("1,5 wird 1").isEqualTo(1);
    }

    @Test
    void dieTexteNennenErledigtSollUndDieRechnung() {
        Lernbilanz b = new Lernbilanz(6, Lernstufe.BOSS, 7 * 120, 9 * 120);
        assertThat(LernbilanzText.zelle(b)).isEqualTo("7/28");
        assertThat(LernbilanzText.tipp(b, false)).contains("7 von 28 Lerneinheiten erledigt").contains("6 LP ÷ 6 × 28 Einheiten").contains("Boss")
                .contains("2 Stunden").doesNotContain("Rückstand");
        assertThat(LernbilanzText.tipp(b, true)).startsWith("Rückstand: Bis heute waren 9 Einheiten des Plans fällig, erledigt sind 7.");
    }

    // ---------- Service ----------

    @Test
    void jedesPlanModulHatEineBilanzModuleOhnePlanUndAndereSemesterNicht() {
        planMitMathe();
        int semester = lernplan.neuerEntwurf(profil).semester().nummer();

        Map<Long, Lernbilanz> bilanz = lernplan.lernbilanz(profil, semester);

        assertThat(bilanz).containsKeys(mathe, info);
        assertThat(bilanz.get(mathe).sollEinheiten()).isEqualTo(20);
        assertThat(bilanz.get(mathe).erledigtMin()).isZero();
        assertThat(bilanz.get(mathe).rueckstand()).as("heute ist noch nichts fällig").isFalse();
        assertThat(lernplan.lernbilanz(profil, semester + 5)).isEmpty();
    }

    @Test
    void zaehltNurAbgehakteEinheitenDesModulsImSemester() {
        Long plan = planMitMathe();
        int semester = lernplan.neuerEntwurf(profil).semester().nummer();
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(plan).stream()
                .filter(e -> e.getModul().getId().equals(mathe)).sorted(java.util.Comparator.comparing(Kalendereintrag::getStartdatum)).toList();
        assertThat(einheiten).hasSizeGreaterThan(3);
        erledigt(einheiten.get(0));
        erledigt(einheiten.get(1));
        int dauer = (int) java.time.Duration.between(einheiten.get(0).getBeginn(), einheiten.get(0).getEnde()).toMinutes();

        Lernbilanz bilanz = lernplan.lernbilanz(profil, semester).get(mathe);

        assertThat(bilanz.erledigtMin()).isEqualTo(2 * dauer);
        assertThat(lernplan.lernbilanz(profil, semester).get(info).erledigtMin()).as("Info bleibt bei 0").isZero();
    }

    @Test
    void rueckstandEntstehtErstWennEinheitenFaelligWerdenUndNichtAbgehaktSind() {
        Long plan = planMitMathe();
        int semester = lernplan.neuerEntwurf(profil).semester().nummer();
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(plan).stream()
                .filter(e -> e.getModul().getId().equals(mathe)).sorted(java.util.Comparator.comparing(Kalendereintrag::getStartdatum)).toList();
        erledigt(einheiten.get(0));

        BeweglicheUhr.jetzt = Instant.parse("2027-02-10T12:00:00Z"); // zwei Wochen später: viele Einheiten sind vorbei, eine ist abgehakt
        Lernbilanz spaeter = lernplan.lernbilanz(profil, semester).get(mathe);

        assertThat(spaeter.faelligMin()).isGreaterThan(spaeter.erledigtMin());
        assertThat(spaeter.rueckstand()).isTrue();

        // alles Fällige nachgeholt: kein Rückstand mehr
        einheiten.stream().filter(e -> e.getStartdatum().isBefore(LocalDate.of(2027, 2, 10))).forEach(this::erledigt);
        assertThat(lernplan.lernbilanz(profil, semester).get(mathe).rueckstand()).isFalse();
    }
}
