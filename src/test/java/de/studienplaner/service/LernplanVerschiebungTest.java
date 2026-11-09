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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** B5: Verschiebungen im Entwurf, in der Analyse und beim Speichern; Regelprüfung des neuen Platzes; reine Zielrechnung. Feste Uhr 25.01.2027, erfundene Daten. */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        EinstellungService.class, ModulbereichService.class, LernplanVerschiebungTest.Uhr.class})
class LernplanVerschiebungTest {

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
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KalendereintragRepository kalenderRepository;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        for (String name : new String[] {"Mathe", "Info"}) {
            Long id = modulService.modulAnlegen(profil, name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
            modulService.einplanen(id, 1, 1, LocalDate.of(2027, 2, "Mathe".equals(name) ? 10 : 12), LocalTime.of(9, 0), "H1");
        }
    }

    private LernplanEntwurf entwurf() {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        return e;
    }

    // ---------- reine Rechnung ----------

    @Test
    void zielStartRundetAufFuenfzehnMinutenUndBleibtImTag() {
        assertThat(LernplanWochenplan.zielStart(480, 960, 0, 60)).as("Hälfte des Rasters = 12:00").isEqualTo(12 * 60);
        assertThat(LernplanWochenplan.zielStart(480, 960, 30, 60)).as("Griff 30 Minuten unter dem Beginn").isEqualTo(12 * 60 - 30);
        assertThat(LernplanWochenplan.zielStart(481, 960, 0, 60)).as("gerundet").isEqualTo(12 * 60);
        assertThat(LernplanWochenplan.zielStart(-50, 960, 0, 60)).as("nicht vor Mitternacht").isZero();
        assertThat(LernplanWochenplan.zielStart(5000, 960, 0, 120)).as("endet vor Mitternacht").isLessThanOrEqualTo(24 * 60 - 120).isEqualTo(22 * 60 - 15 + 15 - 15);
        assertThat(LernplanWochenplan.zielStart(100, 0, 0, 60)).as("ohne Höhe nichts Sinnloses").isZero();
    }

    @Test
    void dieVerschiebungMerktDasOriginalUndWirdWiederAufgehoben() {
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Einheit a = new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 26), 9 * 60, 120);
        LernplanAnalyse.Einheit b = new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 27), 10 * 60, 120);
        LernplanAnalyse.Einheit c = new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 28), 11 * 60, 120);

        e.verschiebungSetzen(a, b);
        assertThat(e.verschiebungen()).containsExactly(new LernplanEntwurf.Verschiebung(a, b));
        e.verschiebungSetzen(b, c); // dieselbe Einheit noch einmal gezogen: Original bleibt a
        assertThat(e.verschiebungen()).containsExactly(new LernplanEntwurf.Verschiebung(a, c));
        e.verschiebungSetzen(c, a); // zurück am Original: keine Verschiebung mehr
        assertThat(e.verschiebungen()).isEmpty();
        e.verschiebungSetzen(a, b);
        e.verschiebungenLeeren();
        assertThat(e.verschiebungen()).isEmpty();
    }

    // ---------- Service ----------

    @Test
    void dieAnalyseLegtVerschiebungenUeberDenVorschlagUndSpeichernNutztSie() {
        LernplanEntwurf e = entwurf();
        List<LernplanAnalyse.Einheit> vorschlag = lernplan.analyse(profil, e).einheiten();
        LernplanAnalyse.Einheit alt = vorschlag.get(0);
        LernplanAnalyse.Einheit neu = new LernplanAnalyse.Einheit(alt.modulId(), alt.datum().plusDays(1), 15 * 60, alt.dauerMinuten());

        e.verschiebungSetzen(alt, neu);
        List<LernplanAnalyse.Einheit> danach = lernplan.analyse(profil, e).einheiten();

        assertThat(danach).hasSameSizeAs(vorschlag).contains(neu).doesNotContain(alt);
        LernplanPlan plan = lernplan.speichern(profil, e, null);
        List<Kalendereintrag> eintraege = kalenderRepository.findByLernplanId(plan.id());
        assertThat(eintraege).hasSize(vorschlag.size());
        assertThat(eintraege).anySatisfy(x -> {
            assertThat(x.getStartdatum()).isEqualTo(neu.datum());
            assertThat(x.getBeginn()).isEqualTo(neu.beginn());
        });
        assertThat(eintraege).noneSatisfy(x -> assertThat(x.getStartdatum().equals(alt.datum()) && x.getBeginn().equals(alt.beginn())).isTrue());
    }

    @Test
    void eineVerschiebungOhneOriginalWirdIgnoriert() {
        LernplanEntwurf e = entwurf();
        int vorher = lernplan.analyse(profil, e).einheiten().size();
        e.verschiebungSetzen(new LernplanAnalyse.Einheit(99, LocalDate.of(2027, 1, 1), 60, 60), new LernplanAnalyse.Einheit(99, LocalDate.of(2027, 1, 2), 60, 60));

        assertThat(lernplan.analyse(profil, e).einheiten()).hasSize(vorher);
    }

    @Test
    void verschiebenPruefenMeldetVerstoesseAberSperrtNie() {
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Einheit alt = lernplan.analyse(profil, e).einheiten().get(0);

        LernplanAnalyse.Einheit frei = new LernplanAnalyse.Einheit(alt.modulId(), alt.datum(), 9 * 60, 120);
        assertThat(lernplan.verschiebenPruefen(profil, e, alt, frei)).as("ein einzelner Platz im Lernfenster ist in Ordnung").isEmpty();

        LernplanAnalyse.Einheit nachts = new LernplanAnalyse.Einheit(alt.modulId(), alt.datum(), 3 * 60, 120);
        assertThat(lernplan.verschiebenPruefen(profil, e, alt, nachts)).hasSize(1).first().asString().startsWith("Außerhalb deiner Lernzeit");

        e.setLernfrei(List.of(new LernfreieZeit.Zeitraum(alt.datum(), alt.datum())));
        assertThat(lernplan.verschiebenPruefen(profil, e, alt, frei)).contains(VerteilerText.LERNFREI);
        assertThat(lernplan.analyse(profil, e).einheiten()).as("Prüfen ändert nichts").isNotEmpty();
    }
}
