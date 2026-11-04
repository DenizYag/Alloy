package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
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
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pläne speichern, ändern, aktiv setzen und löschen: die Lerneinheiten entstehen und verschwinden im Kalender (erfundene Daten, feste Uhr). */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, LernplanSpeichernTest.Uhr.class})
class LernplanSpeichernTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-01-25T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate PRUEFUNG_A = LocalDate.of(2027, 2, 10);
    private static final LocalDate PRUEFUNG_B = LocalDate.of(2027, 2, 12);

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
    @Autowired
    private LernplanRepository lernplanRepository;
    @Autowired
    private LernplanModulRepository lernplanModulRepository;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modul("Mathe", PRUEFUNG_A);
        modul("Info", PRUEFUNG_B);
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

    private static int dauerErste(Kalendereintrag e) {
        return (int) java.time.Duration.between(e.getBeginn(), e.getEnde()).toMinutes();
    }

    private List<Kalendereintrag> einheiten(Long planId) {
        return kalenderRepository.findByLernplanId(planId);
    }

    @Test
    void planNamenImSemesterNenntDenPlanDerAngehaktenModuleNurFuerDasSemesterDesPlans() {
        LernplanEntwurf e = entwurf();
        LernplanPlan plan = lernplan.speichern(profil, e, null);
        assertThat(lernplan.planNamenImSemester(profil, e.semester().nummer())).isNotEmpty().values().containsOnly("Mein Plan");
        assertThat(lernplan.planNamenImSemester(profil, e.semester().nummer() + 7)).isEmpty();
        lernplan.loeschen(plan.id());
    }

    @Test
    void lernfreieZeitenWerdenMitDemPlanGespeichertGeladenUndBlockierenDieTage() {
        LernplanEntwurf e = entwurf();
        e.setLernfrei(List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 1, 28), LocalDate.of(2027, 1, 31)),
                new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 2), LocalDate.of(2027, 2, 2))));
        LernplanPlan plan = lernplan.speichern(profil, e, null);
        assertThat(einheiten(plan.id())).allSatisfy(x -> assertThat(LernfreieZeit.enthaelt(e.lernfrei(), x.getStartdatum())).isFalse());

        LernplanEntwurf geladen = lernplan.entwurfVon(plan.id());
        assertThat(geladen.lernfrei()).containsExactlyElementsOf(e.lernfrei());
        // Bearbeiten ersetzt die Zeiten, Löschen räumt sie weg
        geladen.setLernfrei(List.of());
        lernplan.speichern(profil, geladen, null);
        assertThat(lernplan.entwurfVon(plan.id()).lernfrei()).isEmpty();
        lernplan.loeschen(plan.id());
    }

    @Test
    void dieUebersichtStimmtMitDenEinheitenDesPlansUeberein() {
        LernplanEntwurf e = entwurf();
        LernplanUebersicht u = lernplan.uebersicht(profil, e);
        LernplanAnalyse.Ergebnis analyse = lernplan.analyse(profil, e);
        assertThat(u.zeilen()).hasSize(2);
        assertThat(u.einheiten()).isEqualTo(analyse.einheiten().size());
        assertThat(u.minuten()).isEqualTo(analyse.einheiten().stream().mapToInt(LernplanAnalyse.Einheit::dauerMinuten).sum());
    }

    @Test
    void speichernLegtGenauDieEinheitenDesVorschlagsImKalenderAn() {
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Ergebnis vorschlag = lernplan.analyse(profil, e);
        assertThat(vorschlag.einheiten()).isNotEmpty();

        LernplanPlan plan = lernplan.speichern(profil, e, null);

        List<Kalendereintrag> angelegt = einheiten(plan.id());
        assertThat(angelegt).hasSameSizeAs(vorschlag.einheiten());
        Set<String> erwartet = vorschlag.einheiten().stream()
                .map(x -> x.modulId() + "|" + x.datum() + "|" + x.beginn() + "|" + x.ende()).collect(Collectors.toSet());
        Set<String> tatsaechlich = angelegt.stream().map(x -> x.getModul().getId() + "|" + x.getStartdatum() + "|" + x.getBeginn() + "|" + x.getEnde())
                .collect(Collectors.toSet());
        assertThat(tatsaechlich).isEqualTo(erwartet);
        assertThat(angelegt).allSatisfy(x -> {
            assertThat(x.getArt()).isEqualTo(KalenderArt.LERNEINHEIT);
            assertThat(x.getTitel()).startsWith("Lerneinheit ");
            assertThat(x.getLernplanId()).isEqualTo(plan.id());
        });
        assertThat(plan.name()).isEqualTo("Mein Plan");
        assertThat(plan.semester()).isEqualTo("S1 WiSe 26/27");
        assertThat(plan.aktiv()).as("der erste Plan ist aktiv").isTrue();
        assertThat(plan.module()).extracting(LernplanPlan.ModulFortschritt::modul).containsExactlyInAnyOrder("Mathe", "Info");
        assertThat(plan.module()).allSatisfy(m -> assertThat(m.ziel()).isEqualTo(Lernstufe.ROOKIE));
        assertThat(plan.offeneEinheiten()).isEqualTo(vorschlag.einheiten().size());
        assertThat(lernplanModulRepository.findByLernplanId(plan.id())).hasSize(2);
    }

    @Test
    void derFortschrittIstErledigteStundenVonGeplantenUndLoeschenEntferntNurOffeneEinheiten() {
        LernplanPlan plan = lernplan.speichern(profil, entwurf(), null);
        List<Kalendereintrag> alle = einheiten(plan.id());
        Kalendereintrag erste = alle.get(0);
        int dauer = (int) java.time.Duration.between(erste.getBeginn(), erste.getEnde()).toMinutes();
        kalender.erledigtSetzen(erste.getId(), LocalDateTime.of(erste.getStartdatum(), erste.getBeginn()), true);

        LernplanPlan neu = lernplan.plaene(profil).get(0);
        assertThat(neu.module().stream().mapToInt(LernplanPlan.ModulFortschritt::erledigtMin).sum()).isEqualTo(dauer);
        assertThat(neu.module().stream().mapToInt(LernplanPlan.ModulFortschritt::geplantMin).sum())
                .isEqualTo(alle.stream().mapToInt(x -> (int) java.time.Duration.between(x.getBeginn(), x.getEnde()).toMinutes()).sum());
        assertThat(neu.offeneEinheiten()).isEqualTo(alle.size() - 1);
        assertThat(neu.prozent()).isBetween(1, 100);

        lernplan.loeschen(plan.id());

        assertThat(lernplan.plaene(profil)).isEmpty();
        assertThat(lernplanModulRepository.findByLernplanId(plan.id())).isEmpty();
        List<Kalendereintrag> uebrig = kalenderRepository.findByStudiengangId(profil).stream().filter(x -> x.getArt() == KalenderArt.LERNEINHEIT)
                .toList();
        assertThat(uebrig).as("nur die erledigte Einheit bleibt, ohne Planbezug").hasSize(1);
        assertThat(uebrig.get(0).getId()).isEqualTo(erste.getId());
        assertThat(uebrig.get(0).getLernplanId()).isNull();
    }

    @Test
    void ersetzenEntferntNurDieOffenenEinheitenDesAltenPlansZusaetzlichBehaeltBeide() {
        LernplanPlan alt = lernplan.speichern(profil, entwurf(), null);
        assertThat(lernplan.planFuerSemester(profil, 1, null)).isPresent();
        assertThat(lernplan.planFuerSemester(profil, 1, alt.id())).as("außer sich selbst").isEmpty();
        assertThat(lernplan.planFuerSemester(profil, 2, null)).isEmpty();

        LernplanPlan ersatz = lernplan.speichern(profil, entwurf(), alt.id());

        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::id).containsExactly(ersatz.id());
        assertThat(einheiten(alt.id())).isEmpty();
        assertThat(ersatz.aktiv()).as("der Ersatz übernimmt den aktiven Platz").isTrue();

        LernplanPlan zusaetzlich = lernplan.speichern(profil, entwurf(), null);
        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::id).containsExactly(ersatz.id(), zusaetzlich.id());
        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::aktiv).containsExactly(true, false);
    }

    @Test
    void immerGenauEinPlanIstAktivAuchNachDemLoeschenDesAktiven() {
        LernplanPlan a = lernplan.speichern(profil, entwurf(), null);
        LernplanPlan b = lernplan.speichern(profil, entwurf(), null);
        LernplanPlan c = lernplan.speichern(profil, entwurf(), null);
        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::aktiv).containsExactly(true, false, false);

        lernplan.aktivSetzen(b.id());
        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::aktiv).containsExactly(false, true, false);

        lernplan.loeschen(b.id());
        assertThat(lernplan.plaene(profil)).extracting(LernplanPlan::id).containsExactly(a.id(), c.id());
        assertThat(lernplan.plaene(profil).stream().filter(LernplanPlan::aktiv)).hasSize(1);
    }

    @Test
    void bearbeitenErsetztDieOffenenEinheitenAbHeuteUndZaehltSieNichtDoppelt() {
        LernplanPlan plan = lernplan.speichern(profil, entwurf(), null);
        int vorher = einheiten(plan.id()).size();
        Kalendereintrag erste = einheiten(plan.id()).get(0);
        kalender.erledigtSetzen(erste.getId(), LocalDateTime.of(erste.getStartdatum(), erste.getBeginn()), true);

        LernplanEntwurf bearbeiten = lernplan.entwurfVon(plan.id());
        assertThat(bearbeiten.planId()).isEqualTo(plan.id());
        assertThat(bearbeiten.name()).isEqualTo("Mein Plan");
        assertThat(bearbeiten.zielStufe()).isEqualTo(Lernstufe.ROOKIE);
        assertThat(bearbeiten.semester().nummer()).isEqualTo(1);
        // Die eigenen offenen Einheiten zählen im Entwurf nicht als schon geplant (sonst gäbe es kaum neue Einheiten); die erledigte zählt als erledigt
        LernplanAnalyse.Ergebnis vorschau = lernplan.analyse(profil, bearbeiten);
        assertThat(vorschau.module().stream().mapToInt(LernplanAnalyse.ModulErgebnis::erledigtMin).sum()).isEqualTo(dauerErste(erste));
        assertThat(vorschau.module().stream().mapToInt(LernplanAnalyse.ModulErgebnis::geplantMin).sum()).isZero();
        assertThat(vorschau.einheiten().size()).isGreaterThanOrEqualTo(vorher - 1);
        bearbeiten.setName("Neuer Name");

        LernplanPlan neu = lernplan.speichern(profil, bearbeiten, null);

        assertThat(neu.id()).isEqualTo(plan.id());
        assertThat(neu.name()).isEqualTo("Neuer Name");
        assertThat(lernplan.plaene(profil)).hasSize(1);
        assertThat(einheiten(plan.id()).stream().filter(x -> x.getId().equals(erste.getId()))).as("erledigte Einheit bleibt").hasSize(1);
        assertThat(einheiten(plan.id())).as("die erledigte plus die neuen Einheiten").hasSize(1 + vorschau.einheiten().size());
    }

    @Test
    void ohneNameWirdNichtGespeichertUndEsEntstehtNichts() {
        LernplanEntwurf e = entwurf();
        e.setName("  ");
        assertThatThrownBy(() -> lernplan.speichern(profil, e, null)).hasMessage("Gib dem Lernplan einen Namen.");
        assertThat(lernplanRepository.findByStudiengangIdOrderByIdAsc(profil)).isEmpty();
        assertThat(kalenderRepository.findByStudiengangId(profil).stream().filter(x -> x.getArt() == KalenderArt.LERNEINHEIT)).isEmpty();
    }

    @Test
    void dieZusammenfassungNenntAnzahlZeitraumModuleUndZiel() {
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Ergebnis vorschlag = lernplan.analyse(profil, e);
        String text = lernplan.zusammenfassung(profil, e);

        assertThat(text).startsWith("Es werden " + vorschlag.einheiten().size() + " Lerneinheiten vom ");
        assertThat(text).endsWith(" im Kalender angelegt. Dein Plan: 2 Module, Ziel Rookie.");
        assertThat(LernplanText.zusammenfassung(1, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 1), 1, Lernstufe.BOSS))
                .isEqualTo("Es wird 1 Lerneinheit am 01.02. im Kalender angelegt. Dein Plan: 1 Modul, Ziel Boss.");
        assertThat(LernplanText.zusammenfassung(0, null, null, 3, null))
                .isEqualTo("Es werden keine neuen Lerneinheiten angelegt. Dein Plan: 3 Module, verschiedene Ziele.");
        assertThat(LernplanText.zusammenfassung(84, LocalDate.of(2026, 11, 12), LocalDate.of(2027, 2, 20), 3, Lernstufe.BOSS))
                .isEqualTo("Es werden 84 Lerneinheiten vom 12.11. bis 20.02. im Kalender angelegt. Dein Plan: 3 Module, Ziel Boss.");
    }

    @Test
    void profilLoeschenRaeumtDiePlaeneAuf() {
        lernplan.speichern(profil, entwurf(), null);
        studiengangService.profilLoeschen(profil);
        assertThat(lernplanRepository.findByStudiengangIdOrderByIdAsc(profil)).isEmpty();
        assertThat(lernplanModulRepository.findAll()).isEmpty();
    }

    // ---------------------------------------------------------------- ein Modul = ein Lernplan, Fortschritt aus dem Kalender

    @Test
    void einModulStehtInHoechstensEinemPlanDerZweiteEntwurfSiehtEsNichtMehr() {
        LernplanEntwurf erster = entwurf();
        LernplanPlan plan = lernplan.speichern(profil, erster, null);
        assertThat(plan.module()).hasSize(2);

        LernplanEntwurf zweiter = entwurf();
        zweiter.setName("Zweiter Plan");
        assertThat(lernplan.analyse(profil, zweiter).module()).as("beide Module sind vergeben").isEmpty();
        assertThat(lernplan.ausschluesse(profil, zweiter)).extracting(LernplanService.Ausschluss::modul).containsExactly("Info", "Mathe");
        assertThat(lernplan.ausschluesse(profil, zweiter)).extracting(LernplanService.Ausschluss::plan).containsOnly("Mein Plan");

        // Bearbeiten des ersten Plans behält die eigenen Module
        LernplanEntwurf bearbeiten = lernplan.entwurfVon(plan.id());
        assertThat(lernplan.analyse(profil, bearbeiten).module()).extracting(LernplanAnalyse.ModulErgebnis::name)
                .containsExactlyInAnyOrder("Mathe", "Info");
        assertThat(lernplan.ausschluesse(profil, bearbeiten)).isEmpty();

        // Auch der Service lehnt die Doppelbelegung ab (Schutz, falls der Entwurf veraltet ist)
        LernplanEntwurf veraltet = entwurf();
        veraltet.setName("Doppelt");
        assertThat(lernplan.speichern(profil, veraltet, null).module()).as("nichts Freies übrig: ein leerer Plan").isEmpty();

        // Nach dem Löschen sind die Module wieder frei
        lernplan.loeschen(plan.id());
        assertThat(lernplan.analyse(profil, entwurf()).module()).hasSize(2);
        assertThat(lernplanModulRepository.findByModulId(1L)).isEmpty();
    }

    @Test
    void esGibtGenauEinenPlanNameFuerDasModulImKalenderFormular() {
        LernplanPlan plan = lernplan.speichern(profil, entwurf(), null);
        Long mathe = modulService.alleModule(profil).stream().filter(m -> m.name().equals("Mathe")).findFirst().orElseThrow().id();
        assertThat(kalender.lernplanNameFuerModul(mathe)).contains("Mein Plan");
        assertThat(kalender.lernplanNameFuerModul(null)).isEmpty();
        lernplan.loeschen(plan.id());
        assertThat(kalender.lernplanNameFuerModul(mathe)).isEmpty();
    }

    @Test
    void derFortschrittZaehltAlleErledigtenLerneinheitenAuchVonHandUndMitBonus() {
        LernplanPlan plan = lernplan.speichern(profil, entwurf(), null);
        Long mathe = modulService.alleModule(profil).stream().filter(m -> m.name().equals("Mathe")).findFirst().orElseThrow().id();
        int geplant = plan.module().stream().filter(m -> m.modul().equals("Mathe")).findFirst().orElseThrow().geplantMin();
        assertThat(plan.module().stream().filter(m -> m.modul().equals("Mathe")).findFirst().orElseThrow().erledigtMin()).isZero();

        // eine von Hand angelegte, erledigte Einheit im Semester des Plans zählt; eine nicht erledigte nicht; eine aus dem Semester davor nicht
        LocalDate tag = LocalDate.of(2027, 1, 27);
        handEinheit(mathe, tag, true);
        handEinheit(mathe, tag.plusDays(1), false);
        handEinheit(mathe, LocalDate.of(2026, 9, 30), true);
        LernplanPlan danach = lernplan.plaene(profil).get(0);
        var mathe1 = danach.module().stream().filter(m -> m.modul().equals("Mathe")).findFirst().orElseThrow();
        assertThat(mathe1.erledigtMin()).isEqualTo(90);
        assertThat(mathe1.bonusMin()).isZero();

        // über das Ziel hinaus: der Rest ist Bonus, der Balken bleibt bei 100 %
        for (int i = 0; i < 40; i++) {
            handEinheit(mathe, LocalDate.of(2027, 1, 28).plusDays(i % 10), true);
        }
        var viel = lernplan.plaene(profil).get(0).module().stream().filter(m -> m.modul().equals("Mathe")).findFirst().orElseThrow();
        assertThat(viel.erledigtMin()).isEqualTo(geplant);
        assertThat(viel.bonusMin()).isEqualTo(90 + 40 * 90 - geplant);
        assertThat(viel.prozent()).isEqualTo(100);
    }

    private void handEinheit(Long modul, LocalDate tag, boolean erledigt) {
        var eintrag = kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, null, modul, null, null,
                Set.of(tag.getDayOfWeek()), LocalTime.of(7, 0), LocalTime.of(8, 30), tag, tag, null, null, null, null, null, null), true);
        if (erledigt) {
            kalender.erledigtSetzen(eintrag.id(), LocalDateTime.of(tag, LocalTime.of(7, 0)), true);
        }
    }
}
