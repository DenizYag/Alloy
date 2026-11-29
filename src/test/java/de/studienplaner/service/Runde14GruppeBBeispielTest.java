package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 14, Gruppe B: die Dienste der neuen Funktionen mit dem Beispielprofil (heute im Wintersemester). */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, PrognoseService.class,
        LernTimerService.class, Runde14GruppeBBeispielTest.Uhr.class})
class Runde14GruppeBBeispielTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    BeispielProfil beispiel;
    @Autowired
    LernplanService lernplan;
    @Autowired
    NachholenService nachholen;
    @Autowired
    KlausurService klausuren;
    @Autowired
    ModulService module;
    @Autowired
    PrognoseService prognose;
    @Autowired
    LernTimerService timer;

    @Test
    void jedeEingeplanteKlausurDesSemestersHatEineBereitschaft() {
        Long pid = beispiel.anlegen().profilId();
        Map<Long, KlausurBereitschaft> bereit = nachholen.bereitschaft(pid);
        assertThat(bereit).isNotEmpty();
        assertThat(klausuren.aktuelleKlausuren(pid)).allSatisfy(z -> assertThat(bereit).containsKey(z.modulId()));
        assertThat(bereit.values()).allSatisfy(b -> {
            assertThat(b.zielMin()).isPositive();
            assertThat(b.prozent()).isBetween(0, 100);
        });
    }

    @Test
    void derRueckblickZeigtDieBilanzDesVorigenSemesters() {
        Long pid = beispiel.anlegen().profilId();
        SemesterRueckblick r = lernplan.semesterRueckblick(pid, BeispielProfil.AKTUELL - 1);
        assertThat(r.bestandene()).isEqualTo(2);
        assertThat(r.lp()).isEqualTo(6);
        assertThat(r.fehlversuche()).isEqualTo(2);
        assertThat(r.schnitt()).isNotNull();
    }

    @Test
    void derNotenbedarfGibtEsErstMitGewaehlterZielnoteUndNurFuerOffeneModule() {
        Long pid = beispiel.anlegen().profilId();
        Long offen = module.alleModule(pid).stream().filter(m -> m.name().equals("Beispielsysteme")).findFirst().orElseThrow().id();
        Long bestanden = module.alleModule(pid).stream().filter(m -> m.name().equals("Beispielkunst")).findFirst().orElseThrow().id();
        // Runde 15 (bewusst geändert, früher leer): ohne gewählte Zielnote gilt wie in Prognose › Zielnote die Wunschnote des Profils (2,0);
        // sie stand dort schon als Zielnote, wurde aber nie gemerkt, darum sah der Nutzer bei Modulen nichts
        assertThat(prognose.notenbedarf(pid, offen)).as("ohne gewählte Zielnote: die Wunschnote").hasValueSatisfying(s -> assertThat(s).contains("Zielnote 2,0"));
        prognose.zielnoteMerken(pid, new BigDecimal("2.3"));
        assertThat(prognose.notenbedarf(pid, offen)).hasValueSatisfying(s -> assertThat(s).contains("Zielnote 2,3"));

        prognose.zielnoteMerken(pid, new BigDecimal("2.0"));
        assertThat(prognose.gemerkteZielnote(pid)).hasValueSatisfying(z -> assertThat(z).isEqualByComparingTo("2.0"));
        assertThat(prognose.notenbedarf(pid, offen)).hasValueSatisfying(s -> assertThat(s).contains("Zielnote 2,0"));
        assertThat(prognose.notenbedarf(pid, bestanden)).isEmpty();
    }

    @Test
    void dasTageszielZaehltDieGespeicherteLernzeitVonHeute() {
        Long pid = beispiel.anlegen().profilId();
        int vorher = timer.heuteGelerntMinuten(pid);
        Long modul = timer.lernModule(pid).get(0).id();
        LernTimer t = timer.starten(pid, modul, null);
        timer.speichern(t, timer.jetzt(), 30, false, null);
        assertThat(timer.heuteGelerntMinuten(pid)).isEqualTo(vorher + 30);
        assertThat(timer.tageszielMinuten(pid)).isEqualTo(Option.LERN_TAGESZIEL.getStandard());
        assertThat(timer.pomodoro(pid)).isEqualTo(new Pomodoro(25, 5, 15));
    }
}
