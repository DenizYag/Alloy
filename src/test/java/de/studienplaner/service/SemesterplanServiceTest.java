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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Semester-Planer über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil (erfundene Daten), Heute Fr 13.11.2026:
 * Gruppen-Text mit erfundenem Personennamen, Plan, Speichern, Aktivieren (Kalender und Versuche), erneutes Aktivieren ohne Doppel, Deaktivieren.
 */
@DataJpaTest
@Import({BeispielProfil.class, SemesterplanService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, EntwurfService.class, IcsImportService.class, KlausurTerminImportService.class, StatistikService.class,
        PlanerService.class, SemesterplanServiceTest.Uhr.class})
class SemesterplanServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final String GRUPPEN = String.join("\n", "Kleingruppe(n)",
            "* Übung zu Beispielmodul - 1", "Erika Beispiel", "Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]",
            "* Übung zu Beispielmodul - 2", "Erika Beispiel", "Di, 20. Okt. 2026 [10:00]-Di, 26. Jan. 2027 [12:00]");

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private SemesterplanService service;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private IcsImportService ics;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    private SemesterplanDaten planMitGruppen() {
        SemesterplanService.Grundlage g = service.grundlage(profil);
        SemesterplanDaten d = service.neuerPlan(profil, g.standardSemester());
        List<SemesterplanKandidat> kandidaten = service.kandidaten(profil, d.semester);
        KleingruppenParser.Ergebnis gelesen = KleingruppenParser.lesen(GRUPPEN);
        for (SemesterplanKandidat k : kandidaten.stream().filter(k -> !k.gesperrt()).limit(2).toList()) {
            SemesterplanDaten.ModulPlan mp = d.modulOderNeu(k.modulId());
            gelesen.gruppen().forEach(gr -> mp.gruppen.add(SemesterplanDaten.GruppeDaten.aus(gr)));
        }
        d.mindestLp = 10;
        return d;
    }

    @Test
    void grundlageUndKandidatenPassenZumSemester() {
        SemesterplanService.Grundlage g = service.grundlage(profil);
        assertThat(g.semester()).isNotEmpty();
        assertThat(g.lpWerte()).isSortedAccordingTo(Integer::compare);
        List<SemesterplanKandidat> k = service.kandidaten(profil, g.standardSemester());
        assertThat(k).isNotEmpty();
        // gesperrte stehen unter den wählbaren
        int erstesGesperrt = k.stream().filter(SemesterplanKandidat::gesperrt).findFirst().map(k::indexOf).orElse(k.size());
        assertThat(k.subList(erstesGesperrt, k.size())).allMatch(SemesterplanKandidat::gesperrt);
    }

    @Test
    void aktivierenTraegtSerienUndVersucheEinDeaktivierenEntferntNurSerien() {
        SemesterplanDaten d = planMitGruppen();
        SemesterplanVerteiler.Ergebnis e = service.planen(profil, d, 0, Set.of());
        assertThat(e.gefunden()).isTrue();
        SemesterplanService.uebernehmen(d, e);
        Long id = service.speichern(profil, null, d, 2);
        assertThat(service.plaene(profil)).extracting(SemesterplanService.PlanZeile::id).contains(id);

        SemesterplanService.Aktivierung a = service.aktivieren(profil, id, true);
        assertThat(a.serien()).isPositive();
        assertThat(service.aktiverPlan(profil, d.semester)).contains(id);
        int serien = kalender.semesterplanSerien(profil).size();
        assertThat(serien).isEqualTo(a.serien());
        assertThat(kalender.semesterplanSerien(profil)).allSatisfy(s -> assertThat(s.uid()).startsWith("SP" + id + "-"));
        long geplant = modulService.alleModule(profil).stream().filter(m -> a.module().contains(m.id()))
                .filter(m -> m.geplanteSemester().contains(d.semester)).count();
        assertThat(geplant).isEqualTo(a.module().size());

        // erneut aktivieren: kein Doppel
        service.aktivieren(profil, id, true);
        assertThat(kalender.semesterplanSerien(profil).stream().filter(s -> !s.ende().isBefore(kalender.heute())).count()).isEqualTo(serien);

        int entfernt = service.deaktivieren(profil, d.semester);
        assertThat(entfernt).isPositive();
        assertThat(kalender.semesterplanSerien(profil)).isEmpty();
        assertThat(service.aktiverPlan(profil, d.semester)).isEmpty();
        assertThat(modulService.alleModule(profil).stream().filter(m -> a.module().contains(m.id()))
                .filter(m -> m.geplanteSemester().contains(d.semester)).count()).as("Versuche bleiben").isEqualTo(geplant);
    }

    @Test
    void personennameErscheintNirgends() {
        SemesterplanDaten d = planMitGruppen();
        SemesterplanService.uebernehmen(d, service.planen(profil, d, 0, Set.of()));
        Long id = service.speichern(profil, null, d, 2);
        assertThat(service.laden(profil, id).orElseThrow().alsText()).doesNotContain("Erika");
        service.aktivieren(profil, id, false);
        assertThat(kalender.alleEintraege(profil)).noneMatch(z -> z.toString().contains("Erika"));
    }

    @Test
    void zweiterPlanErsetztDenAktivenUndLoeschenDeaktiviert() {
        SemesterplanDaten d = planMitGruppen();
        SemesterplanService.uebernehmen(d, service.planen(profil, d, 0, Set.of()));
        Long eins = service.speichern(profil, null, d, 2);
        Long zwei = service.speichern(profil, null, d.kopie(), 2);
        assertThat(eins).isNotEqualTo(zwei);
        service.aktivieren(profil, eins, false);
        service.aktivieren(profil, zwei, false);
        assertThat(service.aktiverPlan(profil, d.semester)).contains(zwei);
        assertThat(kalender.semesterplanSerien(profil)).allSatisfy(s -> assertThat(s.uid()).startsWith("SP" + zwei + "-"));
        service.loeschen(profil, zwei);
        assertThat(kalender.semesterplanSerien(profil)).isEmpty();
        assertThat(service.plaene(profil)).extracting(SemesterplanService.PlanZeile::id).containsExactly(eins);
    }

    @Test
    void abgelehntWaehltEineAndereGruppe() {
        SemesterplanDaten d = planMitGruppen();
        SemesterplanService.uebernehmen(d, service.planen(profil, d, 0, Set.of()));
        SemesterplanDaten.ModulPlan mitGruppe = d.module.stream().filter(m -> m.gewaehlt && m.gruppe != null).findFirst().orElseThrow();
        int alt = mitGruppe.gruppe;
        assertThat(service.abgelehnt(profil, d, mitGruppe.modulId)).isPresent();
        assertThat(mitGruppe.gruppe).isNotEqualTo(alt);
        assertThat(mitGruppe.gruppeMitNummer(alt).orElseThrow().abgelehnt()).isTrue();
    }

    @Test
    void icsImportNachDemAktivierenLegtKeinDoppelAn() {
        SemesterplanDaten d = planMitGruppen();
        SemesterplanService.uebernehmen(d, service.planen(profil, d, 0, Set.of()));
        SemesterplanDaten.ModulPlan mitGruppe = d.module.stream().filter(m -> m.gewaehlt && m.gruppe != null).findFirst().orElseThrow();
        mitGruppe.gruppe = 1; // Mo 14:00 bis 16:00
        Long id = service.speichern(profil, null, d, 2);
        service.aktivieren(profil, id, false);
        String modulName = modulService.alleModule(profil).stream().filter(m -> m.id().equals(mitGruppe.modulId)).findFirst().orElseThrow().name();
        String datei = String.join("\r\n", "BEGIN:VCALENDAR", "BEGIN:VEVENT", "UID:sp1", "SUMMARY:" + modulName,
                "DTSTART;TZID=Europe/Berlin:20261116T140000", "DTEND;TZID=Europe/Berlin:20261116T160000", "RRULE:FREQ=WEEKLY;COUNT=5",
                "END:VEVENT", "END:VCALENDAR", "");
        IcsVorschau.Plan plan = ics.vorschau(profil, IcsVorschau.Quelle.STINE, IcsParser.lesen(datei, kalender.heute()), false);
        IcsVorschau.Zeile z = plan.zeilen().get(0);
        assertThat(z.modulId).isEqualTo(mitGruppe.modulId);
        assertThat(z.status).isEqualTo(IcsVorschau.Status.AUS_SEMESTERPLAN);
        assertThat(z.gewaehlt).isFalse();
        int vorher = kalender.alleEintraege(profil).size();
        ics.uebernehmen(profil, plan, Set.of());
        assertThat(kalender.alleEintraege(profil)).hasSize(vorher);
    }
}
