package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Der Lernplan-Service sammelt Module, Lerneinheiten und belegte Zeiten aus der Datenbank (erfundene Daten, feste Uhr). */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, JobService.class, LernplanServiceTest.Uhr.class})
class LernplanServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-02T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 10);

    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JobService jobService;

    private Long profil;
    private Long mathe;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        ModulZeile m = modulService.modulAnlegen(profil, "Mathe", 6, 1, null, Semesterlage.BEIDE, false, null);
        mathe = m.id();
        modulService.einplanen(mathe, 1, 1, PRUEFUNG, LocalTime.of(9, 0), "H1");
    }

    private ModulErgebnis ergebnis(LernplanEntwurf entwurf, String name) {
        return lernplan.analyse(profil, entwurf).module().stream().filter(m -> m.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void modulMitGeplanterPruefungErscheintMitTerminBestandeneUndUngeplanteNicht() {
        ModulZeile alt = modulService.modulAnlegen(profil, "Alt", 6, 1, null, Semesterlage.BEIDE, true, 1.7);
        modulService.modulAnlegen(profil, "Nie eingeplant", 6, 1, null, Semesterlage.BEIDE, false, null);
        modulService.einplanen(modulService.modulAnlegen(profil, "Ohne Termin", 6, 1, null, Semesterlage.BEIDE, false, null).id(), 1);

        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);
        var module = lernplan.analyse(profil, entwurf).module();

        assertThat(module).extracting(ModulErgebnis::name).containsExactlyInAnyOrder("Mathe", "Ohne Termin");
        assertThat(ergebnis(entwurf, "Mathe").pruefung()).isEqualTo(PRUEFUNG);
        assertThat(ergebnis(entwurf, "Mathe").zielMin()).isEqualTo(56 * 60);
        assertThat(ergebnis(entwurf, "Ohne Termin").zustand()).isEqualTo(Zustand.OHNE_TERMIN);
        assertThat(alt).isNotNull();
        assertThat(entwurf.semester().text()).isEqualTo("S1 WiSe 26/27");
        assertThat(entwurf.semester().nummer()).isEqualTo(1);
        assertThat(lernplan.semesterOptionen(profil)).extracting(LernplanSemester.Wahl::nummer).containsExactly(1, 2);
        assertThat(entwurf.planStart()).isEqualTo(LocalDate.of(2026, 11, 2));
        assertThat(entwurf.zielStufe()).isEqualTo(Lernstufe.BOSS);
    }

    @Test
    void erledigteUndGeplanteLerneinheitenZaehlenAlsErledigtUndGeplant() {
        LocalDate gestern = LocalDate.of(2026, 11, 1);
        LocalDate morgen = LocalDate.of(2026, 11, 3);
        for (LocalDate tag : new LocalDate[] {gestern, morgen}) {
            kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, null, mathe, null, null,
                    Set.of(tag.getDayOfWeek()), LocalTime.of(10, 0), LocalTime.of(11, 30), tag, tag, null, null, null, null, null, null),
                    true);
        }
        Long gestrigerEintrag = kalender.termineImZeitraum(profil, gestern, gestern).get(0).eintragId();
        kalender.erledigtSetzen(gestrigerEintrag, LocalDateTime.of(gestern, LocalTime.of(10, 0)), true);

        ModulErgebnis m = ergebnis(lernplan.neuerEntwurf(profil), "Mathe");

        assertThat(m.erledigtMin()).isEqualTo(90);
        assertThat(m.geplantMin()).isEqualTo(90);
        assertThat(m.gesamtMin()).isGreaterThanOrEqualTo(180);
    }

    @Test
    void belegteZeitenUndPauseVerkleinernDieKapazitaet() {
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);
        entwurf.setZiel(mathe, Lernstufe.NERD);
        entwurf.setPlanStart(PRUEFUNG.minusDays(14)); // knappe Zeit, damit jede belegte Stunde fehlt
        int ohne = ergebnis(entwurf, "Mathe").planbarMin();
        // alle Tage der letzten Woche vor der Prüfung belegt: Kalender-Termine mit Uhrzeit über das ganze Fenster
        for (int i = 1; i <= 7; i++) {
            LocalDate tag = PRUEFUNG.minusDays(i);
            kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNG, "Belegt " + i, null, null, null,
                    Set.of(tag.getDayOfWeek()), LocalTime.of(8, 0), LocalTime.of(21, 0), tag, tag, null, null, null, null, null, null));
        }
        int mitTerminen = ergebnis(entwurf, "Mathe").planbarMin();
        assertThat(mitTerminen).isLessThan(ohne);
        entwurf.setLernfrei(java.util.List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))));
        assertThat(ergebnis(entwurf, "Mathe").tage().keySet()).noneMatch(d -> d.getMonthValue() == 12);
    }

    @Test
    void dieZielStufeJeModulUndDieGegenmassnahmenGeltenNurImEntwurf() {
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);
        entwurf.setZiel(mathe, Lernstufe.NERD);
        assertThat(ergebnis(entwurf, "Mathe").zielMin()).isEqualTo(70 * 60);
        entwurf.setZielStufe(Lernstufe.ROOKIE);
        assertThat(ergebnis(entwurf, "Mathe").zielMin()).as("neue Standard-Stufe gilt für alle").isEqualTo(40 * 60);
        LernOptionen basis = LernOptionen.standard();
        entwurf.intensivVerlaengern();
        entwurf.intensivVerlaengern();
        entwurf.limitErhoehen();
        entwurf.einheitVerlaengern();
        LernOptionen o = entwurf.angewendet(basis);
        assertThat(o.intensivWochen()).isEqualTo(6);
        assertThat(o.tageslimitStunden()).isEqualTo(8);
        assertThat(o.einheitMinuten()).isEqualTo(120);
        assertThat(basis).isEqualTo(LernOptionen.standard());
        assertThat(entwurf.veraendert(lernplan.neuerEntwurf(profil))).isTrue();
        assertThat(lernplan.neuerEntwurf(profil).veraendert(lernplan.neuerEntwurf(profil))).isFalse();
    }

    @Test
    void dieArtDerPruefungBestimmtObEineKlausurGemeintIst() {
        assertThat(LernplanService.istKlausur(null)).isTrue();
        assertThat(LernplanService.istKlausur(Pruefungsform.KLAUSUR)).isTrue();
        assertThat(LernplanService.istKlausur(Pruefungsform.REFERAT_AUSARBEITUNG)).isFalse();
        assertThat(LernplanService.istKlausur(Pruefungsform.PRAKTIKUMSABSCHLUSS)).isFalse();
        assertThat(LernplanService.istKlausur(Pruefungsform.AUSARBEITUNG)).isFalse();
        assertThat(Versuchsergebnis.GEPLANT).isNotNull();
    }

    @Test
    void nurModuleMitPruefungImGewaehltenSemesterStehenImPlan() {
        ModulZeile spaeter = modulService.modulAnlegen(profil, "Später", 6, 2, null, Semesterlage.BEIDE, false, null);
        modulService.einplanen(spaeter.id(), 2);
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);

        assertThat(lernplan.analyse(profil, entwurf).module()).extracting(ModulErgebnis::name).containsExactly("Mathe");
        entwurf.setSemester(lernplan.semesterOptionen(profil).get(1));
        assertThat(lernplan.analyse(profil, entwurf).module()).extracting(ModulErgebnis::name).containsExactly("Später");
        assertThat(lernplan.semesterOptionen(profil)).extracting(LernplanSemester.Wahl::nummer).containsExactly(1, 2);
    }

    @Test
    void dieWirkungDerKnoepfeIstGerechnetNurBeiEchterVerbesserungUndNullWennNichtsMehrGeht() {
        LernplanEntwurf entwurf = lernplan.neuerEntwurf(profil);
        entwurf.setPlanStart(PRUEFUNG.minusDays(10));
        entwurf.setZielStufe(Lernstufe.NERD);
        var ziel = lernplan.zielWirkung(profil, entwurf, mathe);
        assertThat(ziel).as("knappe Zeit: ein niedrigeres Ziel hilft").isNotNull();
        assertThat(ziel.nachher()).isGreaterThan(ziel.vorher());
        // eine längere Intensivphase hilft nicht, wenn der Plan ohnehin kürzer als die Intensivphase ist: dann wird sie nicht angeboten
        var tage = lernplan.intensivWirkung(profil, entwurf, mathe);
        assertThat(tage == null || tage.nachher() > tage.vorher()).isTrue();
        entwurf.setZiel(mathe, Lernstufe.ROOKIE);
        assertThat(lernplan.zielWirkung(profil, entwurf, mathe)).isNull();
        entwurf.intensivVerlaengern();
        assertThat(lernplan.intensivWirkung(profil, entwurf, mathe)).as("4 + 2 = 6 Wochen sind das Höchste").isNull();
    }

    @Test
    void dieWegzeitDesJobProfilsWirdGespeichertUndAlsAbstandUmDenEinsatzGerechnet() {
        var eingabe = new JobService.JobEingabe("Kellner", "Bar", de.studienplaner.model.Verguetung.LOHN, new java.math.BigDecimal("12.50"),
                null, LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null, null, null, null, null, null, 45);
        var job = jobService.jobAnlegen(profil, eingabe);
        assertThat(job.eingabe().wegMinuten()).isEqualTo(45);
        LocalDate tag = LocalDate.of(2026, 12, 7);
        jobService.einsatzAnlegen(profil, new JobService.TerminEingabe(job.id(), "Schicht", tag, LocalTime.of(10, 0), LocalTime.of(11, 0),
                "Bar", false, Set.of(), tag, tag, null), null);

        var belegt = lernplan.eingabe(profil, lernplan.neuerEntwurf(profil)).belegt();
        assertThat(belegt).filteredOn(b -> b.datum().equals(tag)).extracting(LernplanAnalyse.Belegt::wegMin).containsExactly(45);
        assertThat(lernplan.eingabe(profil, lernplan.neuerEntwurf(profil)).optionen().einheitenProModulTag()).isEqualTo(2);

        // unmöglich: negativ oder über 240 wird nicht gespeichert; leer ist erlaubt
        for (int falsch : new int[] {-1, 241}) {
            assertThatThrownBy(() -> jobService.jobAnlegen(profil, new JobService.JobEingabe("X" + falsch, "Bar",
                    de.studienplaner.model.Verguetung.LOHN, new java.math.BigDecimal("12.50"), null, LocalDate.of(2026, 3, 1), null, Set.of(),
                    null, null, null, null, null, null, null, null, null, falsch))).isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(Wegzeit.FEHLER);
        }
        assertThat(jobService.jobAnlegen(profil, new JobService.JobEingabe("Ohne", "Bar", de.studienplaner.model.Verguetung.LOHN,
                new java.math.BigDecimal("12.50"), null, LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null, null, null, null,
                null, null, null)).eingabe().wegMinuten()).isNull();
    }
}
