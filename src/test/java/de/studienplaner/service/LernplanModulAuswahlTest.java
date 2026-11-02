package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Lernplan;
import de.studienplaner.model.LernplanModul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.LernplanModulRepository;
import de.studienplaner.repository.LernplanRepository;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module an- und abwählen und die Datumsregel (erfundene Daten, feste Uhr 25.01.2027): Heute ist Semester 1 = WiSe 2026/27
 * (01.10.2026 bis 31.03.2027), Semester 2 = SoSe 2027 (01.04. bis 30.09.2027).
 */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, LernplanModulAuswahlTest.Uhr.class})
class LernplanModulAuswahlTest {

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
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private LernplanRepository lernplanRepository;
    @Autowired
    private LernplanModulRepository lernplanModulRepository;

    private Long profil;
    private Long mathe;
    private Long info;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modul("Mathe", LocalDate.of(2027, 2, 10));
        info = modul("Info", LocalDate.of(2027, 2, 12));
    }

    private Long modul(String name, LocalDate pruefung) {
        Long id = modulService.modulAnlegen(profil, name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(id, 1, 1, pruefung, LocalTime.of(9, 0), "H1");
        return id;
    }

    private LernplanEntwurf entwurf() {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        return e;
    }

    /** Eine Lerneinheit von 90 Minuten von Hand im Kalender, auf Wunsch erledigt. */
    private void einheit(Long modul, LocalDate tag, boolean erledigt) {
        var eintrag = kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, null, modul, null, null,
                Set.of(tag.getDayOfWeek()), LocalTime.of(7, 0), LocalTime.of(8, 30), tag, tag, null, null, null, null, null, null), true);
        if (erledigt) {
            kalender.erledigtSetzen(eintrag.id(), LocalDateTime.of(tag, LocalTime.of(7, 0)), true);
        }
    }

    private int erledigtImPlan(Long planId, String modul) {
        var m = lernplan.plaene(profil).stream().filter(p -> p.id().equals(planId)).findFirst().orElseThrow().module().stream()
                .filter(x -> x.modul().equals(modul)).findFirst().orElseThrow();
        return (m.erledigtMin() + m.bonusMin()) / 90;
    }

    // ---------------------------------------------------------------- Datumsregel

    @Test
    void derFortschrittZaehltNurEinheitenImSemesterDesPlansAuchAnDenGrenzen() {
        Lernplan s1 = lernplanRepository.save(new Lernplan(profil, "Plan S1", 1, "WiSe 2026/27", "ROOKIE", LocalDate.of(2027, 1, 25),
                LocalDate.of(2027, 1, 25)));
        Lernplan s2 = lernplanRepository.save(new Lernplan(profil, "Plan S2", 2, "SoSe 2027", "ROOKIE", LocalDate.of(2027, 4, 1),
                LocalDate.of(2027, 1, 25)));
        lernplanModulRepository.save(new LernplanModul(s1.getId(), mathe, "ROOKIE"));
        lernplanModulRepository.save(new LernplanModul(s2.getId(), mathe, "ROOKIE"));

        // Semester 1: sechs Einheiten, darunter der erste und der letzte Tag; Semester 2: zwei, darunter der erste Tag
        for (LocalDate tag : List.of(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 15), LocalDate.of(2027, 3, 31))) {
            einheit(mathe, tag, true);
        }
        einheit(mathe, LocalDate.of(2027, 4, 1), true);
        einheit(mathe, LocalDate.of(2027, 6, 1), true);
        // nicht erledigt, und aus dem Semester davor: zählt nirgends
        einheit(mathe, LocalDate.of(2027, 2, 2), false);
        einheit(mathe, LocalDate.of(2026, 9, 30), true);

        assertThat(erledigtImPlan(s1.getId(), "Mathe")).as("Plan Semester 1").isEqualTo(6);
        assertThat(erledigtImPlan(s2.getId(), "Mathe")).as("Plan Semester 2").isEqualTo(2);
    }

    @Test
    void einModulImPlanEinesAnderenSemestersBleibtImEntwurfWaehlbar() {
        Lernplan s2 = lernplanRepository.save(new Lernplan(profil, "Plan S2", 2, "SoSe 2027", "ROOKIE", LocalDate.of(2027, 4, 1),
                LocalDate.of(2027, 1, 25)));
        lernplanModulRepository.save(new LernplanModul(s2.getId(), mathe, "ROOKIE"));
        assertThat(lernplan.ausschluesse(profil, entwurf())).as("anderes Semester sperrt nicht").isEmpty();
        assertThat(lernplan.analyse(profil, entwurf()).module()).hasSize(2);

        Lernplan s1 = lernplanRepository.save(new Lernplan(profil, "Plan S1", 1, "WiSe 2026/27", "ROOKIE", LocalDate.of(2027, 1, 25),
                LocalDate.of(2027, 1, 25)));
        lernplanModulRepository.save(new LernplanModul(s1.getId(), info, "ROOKIE"));
        assertThat(lernplan.ausschluesse(profil, entwurf())).extracting(LernplanService.Ausschluss::modul).containsExactly("Info");
        assertThat(lernplan.analyse(profil, entwurf()).module()).extracting(LernplanAnalyse.ModulErgebnis::name).containsExactly("Mathe");
    }

    // ---------------------------------------------------------------- Abgewählte Module

    @Test
    void einAbgewaehltesModulZaehltImPlanNirgendsMitUndErledigteBleibenImKalender() {
        einheit(info, LocalDate.of(2027, 1, 20), true);
        einheit(info, LocalDate.of(2027, 1, 21), true);
        LernplanEntwurf e = entwurf();
        assertThat(lernplan.erledigteAbgewaehlter(profil, e)).as("alle angehakt: nichts abgewählt").isZero();

        e.setAngehakt(info, false);
        assertThat(lernplan.analyse(profil, e).module()).extracting(LernplanAnalyse.ModulErgebnis::name).containsExactly("Mathe");
        assertThat(lernplan.analyse(profil, e).einheiten()).allSatisfy(x -> assertThat(x.modulId()).isEqualTo(mathe));
        assertThat(lernplan.uebersicht(profil, e).zeilen()).hasSize(1);
        assertThat(lernplan.abgewaehlte(profil, e)).extracting(LernplanService.ModulKopf::name).containsExactly("Info");
        assertThat(lernplan.erledigteAbgewaehlter(profil, e)).isEqualTo(2);
        assertThat(LernplanText.erledigteBleiben(2)).isEqualTo("2 erledigte Einheiten bleiben im Kalender, zählen aber nicht mehr im Plan.");

        LernplanPlan plan = lernplan.speichern(profil, e, null);
        assertThat(plan.module()).extracting(LernplanPlan.ModulFortschritt::modul).containsExactly("Mathe");
        assertThat(lernplanModulRepository.findByModulId(info)).isEmpty();
        // die erledigten Einheiten bleiben im Kalender
        assertThat(kalender.termineImZeitraum(profil, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt() && "Info".equals(t.modulName())).count()).isEqualTo(2);

        // Haken wieder gesetzt: das Modul zählt wieder
        LernplanEntwurf bearbeiten = lernplan.entwurfVon(plan.id());
        bearbeiten.setAngehakt(info, false);
        assertThat(lernplan.abgewaehlte(profil, bearbeiten)).extracting(LernplanService.ModulKopf::name).containsExactly("Info");
        bearbeiten.setAngehakt(info, true);
        assertThat(lernplan.analyse(profil, bearbeiten).module()).hasSize(2);
        assertThat(lernplan.abgewaehlte(profil, bearbeiten)).isEmpty();
    }
}
