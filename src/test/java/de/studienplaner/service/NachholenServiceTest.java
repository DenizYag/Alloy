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
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** B3: Überfälliges und Nachholen (Vorschau ohne Wirkung, Verschieben nur bestätigter Vorschläge, Regeln des Verteilers, Fortschritt). Bewegliche Uhr. */
@DataJpaTest
@Import({NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, NachholenServiceTest.Uhr.class})
class NachholenServiceTest {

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
    private KalendereintragRepository kalenderRepository;

    private Long profil;
    private Long planId;

    @BeforeEach
    void vorbereiten() {
        BeweglicheUhr.jetzt = Instant.parse("2027-01-25T12:00:00Z");
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modul("Mathe", LocalDate.of(2027, 3, 10));
        modul("Info", LocalDate.of(2027, 3, 12));
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        planId = lernplan.speichern(profil, e, null).id();
    }

    private void modul(String name, LocalDate pruefung) {
        Long id = modulService.modulAnlegen(profil, name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(id, 1, 1, pruefung, LocalTime.of(9, 0), "H1");
    }

    private void heuteIst(String tag) {
        BeweglicheUhr.jetzt = Instant.parse(tag + "T12:00:00Z");
    }

    private Map<Long, Kalendereintrag> einheitenNachId() {
        return kalenderRepository.findByLernplanId(planId).stream().collect(Collectors.toMap(Kalendereintrag::getId, e -> e));
    }

    @Test
    void amAnfangIstNichtsUeberfaellig() {
        assertThat(nachholen.ueberfaellige(profil)).isEmpty();
        assertThat(nachholen.vorschau(profil)).isEmpty();
    }

    @Test
    void nichtAbgehakteEinheitenVorHeuteSindUeberfaelligAbgehakteNicht() {
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(planId).stream()
                .sorted(java.util.Comparator.comparing(Kalendereintrag::getStartdatum).thenComparing(Kalendereintrag::getBeginn)).toList();
        Kalendereintrag erste = einheiten.get(0);
        kalender.erledigtSetzen(erste.getId(), LocalDateTime.of(erste.getStartdatum(), erste.getBeginn()), true);
        heuteIst("2027-02-10");

        List<NachholenService.Ueberfaellig> offen = nachholen.ueberfaellige(profil);

        long vorHeute = einheiten.stream().filter(e -> e.getStartdatum().isBefore(LocalDate.of(2027, 2, 10))).count();
        assertThat(offen).hasSize((int) vorHeute - 1);
        assertThat(offen).extracting(NachholenService.Ueberfaellig::eintragId).doesNotContain(erste.getId());
        assertThat(offen).allSatisfy(u -> {
            assertThat(u.datum()).isBefore(LocalDate.of(2027, 2, 10));
            assertThat(u.pruefung()).isAfterOrEqualTo(LocalDate.of(2027, 2, 10));
        });
        assertThat(offen).isSortedAccordingTo(java.util.Comparator.comparing(NachholenService.Ueberfaellig::beginn));
    }

    @Test
    void einModulOhneOffenePruefungHatNichtsUeberfaelliges() {
        heuteIst("2027-03-11"); // Mathe (10.3.) ist vorbei, Info (12.3.) noch nicht
        assertThat(nachholen.ueberfaellige(profil)).extracting(NachholenService.Ueberfaellig::modul).containsOnly("Info");
        heuteIst("2027-03-13");
        assertThat(nachholen.ueberfaellige(profil)).as("beide Prüfungen vorbei").isEmpty();
    }

    @Test
    void dieVorschauAendertNichtsUndJederPlatzHaeltDieRegelnUndLiegtVorDerPruefung() {
        heuteIst("2027-02-10");
        Map<Long, LocalDateTime> vorher = einheitenNachId().values().stream()
                .collect(Collectors.toMap(Kalendereintrag::getId, e -> LocalDateTime.of(e.getStartdatum(), e.getBeginn())));

        List<NachholenService.Vorschlag> vorschlaege = nachholen.vorschau(profil);

        assertThat(vorschlaege).isNotEmpty();
        assertThat(einheitenNachId().values().stream().collect(Collectors.toMap(Kalendereintrag::getId, e -> LocalDateTime.of(e.getStartdatum(), e.getBeginn()))))
                .as("nichts wurde verschoben").isEqualTo(vorher);
        LocalDate heute = lernplan.heute();
        LernplanService.Platzkontext kontext = lernplan.platzkontext(profil, heute.minusDays(180), LocalDate.of(2027, 3, 12));
        List<LernplanAnalyse.Einheit> andere = new java.util.ArrayList<>(kontext.einheiten().stream().filter(e -> !e.datum().isBefore(heute)).toList());
        for (NachholenService.Vorschlag v : vorschlaege) {
            if (v.neu() == null) {
                continue;
            }
            assertThat(v.neu().datum()).as("ab heute").isAfterOrEqualTo(heute);
            if (v.neu().datum().equals(heute)) {
                assertThat(v.neu().startMinute()).as("heute nur ab jetzt (12:00)").isGreaterThanOrEqualTo(12 * 60);
            }
            assertThat(v.neu().datum()).as("vor der Prüfung").isBefore(v.einheit().pruefung());
            assertThat(Verteilerregeln.verstoesse(kontext.optionen(), kontext.belegt(), andere, v.neu())).as(v.neu().toString()).isEmpty();
            andere.add(v.neu());
        }
    }

    @Test
    void dieVorschlaegeBelegenDieErstenFreienZeitenAbJetztUndNichtDieAltenPlanTage() {
        heuteIst("2027-02-10");
        LocalDate heute = lernplan.heute();
        List<NachholenService.Vorschlag> vorschlaege = nachholen.vorschau(profil);
        LernplanService.Platzkontext kontext = lernplan.platzkontext(profil, heute.minusDays(180), LocalDate.of(2027, 3, 12));
        LernOptionen o = kontext.optionen();
        List<LernplanAnalyse.Einheit> andere = new java.util.ArrayList<>(kontext.einheiten().stream().filter(e -> !e.datum().isBefore(heute)).toList());
        List<NachholenService.Vorschlag> geordnet = vorschlaege.stream().filter(v -> v.neu() != null)
                .sorted(java.util.Comparator.comparing((NachholenService.Vorschlag v) -> v.einheit().pruefung())
                        .thenComparing(v -> v.einheit().beginn())).toList();
        assertThat(geordnet).isNotEmpty();
        for (NachholenService.Vorschlag v : geordnet) {
            LernplanAnalyse.Einheit neu = v.neu();
            for (LocalDate tag = heute; !tag.isAfter(neu.datum()); tag = tag.plusDays(1)) {
                for (int start = Math.max(o.fensterBeginn() * 60, tag.equals(heute) ? 12 * 60 : 0); start + neu.dauerMinuten() <= o.fensterEnde() * 60; start += 15) {
                    if (tag.equals(neu.datum()) && start >= neu.startMinute()) {
                        break;
                    }
                    var frueher = new LernplanAnalyse.Einheit(neu.modulId(), tag, start, neu.dauerMinuten());
                    assertThat(Verteilerregeln.verstoesse(o, kontext.belegt(), andere, frueher))
                            .as("an einem früheren Tag war kein Platz: " + tag + " " + start + " für " + v.einheit().titel()).isNotEmpty();
                }
            }
            andere.add(neu);
        }
    }

    @Test
    void ueberfaelligesKommtZuerstAufFreieZeitHeuteAbJetztUndSonstAufDieErstenFreienTage() {
        heuteIst("2027-02-10");
        LocalDate heute = lernplan.heute();

        List<NachholenService.Vorschlag> vorschlaege = nachholen.vorschau(profil);

        List<LernplanAnalyse.Einheit> neu = vorschlaege.stream().map(NachholenService.Vorschlag::neu).filter(java.util.Objects::nonNull).toList();
        assertThat(neu).anySatisfy(e -> assertThat(e.datum()).as("mindestens eine Einheit kommt auf heute").isEqualTo(heute));
        assertThat(neu.stream().filter(e -> e.datum().equals(heute))).allSatisfy(e -> assertThat(e.startMinute()).as("heute nur ab jetzt (12:00)").isGreaterThanOrEqualTo(12 * 60));
        assertThat(neu).as("alle liegen ab heute").allSatisfy(e -> assertThat(e.datum()).isAfterOrEqualTo(heute));
    }

    @Test
    void istDerTagSchonVorbeiKommtNichtsAufHeuteSondernAufDieNaechstenTage() {
        BeweglicheUhr.jetzt = Instant.parse("2027-02-10T21:30:00Z"); // nach dem Lernfenster (bis 20 Uhr)
        LocalDate heute = lernplan.heute();

        List<NachholenService.Vorschlag> vorschlaege = nachholen.vorschau(profil);

        assertThat(vorschlaege).isNotEmpty();
        assertThat(vorschlaege.stream().map(NachholenService.Vorschlag::neu).filter(java.util.Objects::nonNull))
                .allSatisfy(e -> assertThat(e.datum()).as("heute ist schon vorbei").isAfter(heute));
    }

    @Test
    void ohneUeberfaelligesIstDieVorschauLeer() {
        assertThat(nachholen.vorschau(profil)).isEmpty();
    }

    @Test
    void verschiebenSetztNurBestaetigteVorschlaegeUmUndBehaeltTitelModulUndPlan() {
        heuteIst("2027-02-10");
        List<NachholenService.Vorschlag> alle = nachholen.vorschau(profil);
        NachholenService.Vorschlag eins = alle.stream().filter(v -> v.neu() != null).findFirst().orElseThrow();
        Kalendereintrag vorher = kalenderRepository.findById(eins.einheit().eintragId()).orElseThrow();
        String titel = vorher.getTitel();
        Long modul = vorher.getModul().getId();
        int ueberfaelligVorher = nachholen.ueberfaellige(profil).size();

        int anzahl = nachholen.verschieben(profil, List.of(eins));

        assertThat(anzahl).isEqualTo(1);
        Kalendereintrag nachher = kalenderRepository.findById(eins.einheit().eintragId()).orElseThrow();
        assertThat(LocalDateTime.of(nachher.getStartdatum(), nachher.getBeginn())).isEqualTo(eins.neuBeginn());
        assertThat(nachher.getTitel()).isEqualTo(titel);
        assertThat(nachher.getModul().getId()).isEqualTo(modul);
        assertThat(nachher.getLernplanId()).isEqualTo(planId);
        assertThat(nachholen.ueberfaellige(profil)).hasSize(ueberfaelligVorher - 1);
        assertThat(nachholen.verschieben(profil, List.of(new NachholenService.Vorschlag(eins.einheit(), null)))).as("ohne Platz wird nichts verschoben").isZero();
    }

    @Test
    void fortschrittNenntDenAktivenPlanUndDieUeberfaelligen() {
        heuteIst("2027-02-10");
        NachholenService.Fortschritt f = nachholen.fortschritt(profil);

        assertThat(f.aktiverPlan()).isTrue();
        assertThat(f.planName()).isEqualTo("Mein Plan");
        assertThat(f.geplantMin()).isPositive();
        assertThat(f.ueberfaellig()).isEqualTo(nachholen.ueberfaellige(profil).size());
        assertThat(f.text()).contains("% erledigt").contains("Stunden");
        assertThat(LernHeuteText.heuteZeile(0, 0)).isEqualTo("Heute keine Lerneinheit geplant.");
        assertThat(LernHeuteText.heuteZeile(3, 1)).isEqualTo("Heute: 1 von 3 Einheiten erledigt.");
    }

    @Test
    void ohneAktivenPlanSagtDieBoxEs() {
        lernplan.loeschen(planId);
        NachholenService.Fortschritt f = nachholen.fortschritt(profil);
        assertThat(f.aktiverPlan()).isFalse();
        assertThat(f.text()).isEqualTo(LernHeuteText.BOX_KEIN_PLAN);
    }
}
