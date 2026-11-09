package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.MaterialplanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** B6: Materialplan speichern, ersetzen, abhaken, löschen; die Einträge im Kalender. Erfundene Daten, feste Uhr 25.01.2027. */
@DataJpaTest
@Import({MaterialplanService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, MaterialplanServiceTest.Uhr.class})
class MaterialplanServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-01-25T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate MONTAG = LocalDate.of(2027, 2, 1);

    @Autowired
    private MaterialplanService material;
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
    private MaterialplanRepository repository;

    private Long profil;
    private Long modul;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modul = modulService.modulAnlegen(profil, "Mathe", 6, 1, null, Semesterlage.BEIDE, false, null).id();
    }

    private Materialtermine.Eingabe eingabe(int folien, int blaetter) {
        return new Materialtermine.Eingabe(folien, blaetter, MONTAG, LocalDate.of(2027, 3, 1), DayOfWeek.MONDAY, LocalTime.of(10, 0), 1, 7,
                List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 14))));
    }

    private List<Kalendereintrag> eintraege() {
        Long planId = repository.findByModulId(modul).orElseThrow().getId();
        return kalenderRepository.findByMaterialplanId(planId);
    }

    private List<String> titel(KalenderArt art) {
        return eintraege().stream().filter(e -> e.getArt() == art).map(Kalendereintrag::getTitel).sorted().collect(Collectors.toList());
    }

    @Test
    void speichernLegtFoliensaetzeBlaetterUndLerneinheitenImKalenderAn() {
        MaterialplanService.Ergebnis ergebnis = material.speichern(profil, modul, eingabe(4, 3));

        assertThat(titel(KalenderArt.FOLIEN)).containsExactly("Folien 1", "Folien 2", "Folien 3", "Folien 4");
        assertThat(titel(KalenderArt.UEBUNGSBLATT)).containsExactly("Blatt 1", "Blatt 2", "Blatt 3");
        assertThat(titel(KalenderArt.LERNEINHEIT)).hasSize(7).contains("Folien 1 durcharbeiten", "Blatt 3 bearbeiten");
        assertThat(ergebnis.einheiten() + ergebnis.ohnePlatz()).isEqualTo(7);
        assertThat(ergebnis.meldung()).startsWith("Materialplan gespeichert: 4 Foliensätze, 3 Übungsblätter,");

        // Ausfallwoche 8. bis 14.2. übersprungen: Blatt 2 wird am 15.2. freigegeben, Frist 7 Tage später
        Kalendereintrag blatt2 = eintraege().stream().filter(e -> "Blatt 2".equals(e.getTitel())).findFirst().orElseThrow();
        assertThat(blatt2.getVerfuegbarDatum()).isEqualTo(LocalDate.of(2027, 2, 15));
        assertThat(blatt2.getFaelligDatum()).isEqualTo(LocalDate.of(2027, 2, 22));
        assertThat(blatt2.getFaelligUhrzeit()).isEqualTo(LocalTime.of(10, 0));
        assertThat(blatt2.getModul().getId()).isEqualTo(modul);
    }

    @Test
    void lerneinheitenLiegenNachDerFreigabeHaltenDieRegelnUndSindNieInDerVergangenheit() {
        material.speichern(profil, modul, eingabe(4, 3));
        LocalDate heute = lernplan.heute();
        LernplanService.Platzkontext kontext = lernplan.platzkontext(profil, MONTAG, LocalDate.of(2027, 3, 20));

        List<LernplanAnalyse.Einheit> einheiten = kontext.einheiten();
        assertThat(einheiten).hasSize(7);
        for (LernplanAnalyse.Einheit e : einheiten) {
            assertThat(e.datum()).as("nie in der Vergangenheit").isAfterOrEqualTo(heute);
            List<LernplanAnalyse.Einheit> andere = einheiten.stream().filter(x -> x != e).toList();
            assertThat(Verteilerregeln.verstoesse(kontext.optionen(), kontext.belegt(), andere, e)).as(e.toString()).isEmpty();
        }
        Kalendereintrag folie1 = eintraege().stream().filter(x -> "Folien 1 durcharbeiten".equals(x.getTitel())).findFirst().orElseThrow();
        assertThat(folie1.getStartdatum()).as("nach der Freigabe am 1.2.").isAfter(MONTAG);
    }

    @Test
    void zuWenigeTermineSpeichernNichts() {
        assertThatThrownBy(() -> material.speichern(profil, modul, eingabe(9, 0))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Nur 4 Freigabetermine möglich").hasMessageContaining("9");
        assertThat(repository.findByModulId(modul)).isEmpty();
        assertThat(kalenderRepository.findAll()).isEmpty();
    }

    @Test
    void ladenGibtDieGespeicherteEingabeZurueck() {
        assertThat(material.laden(modul)).isEmpty();
        material.speichern(profil, modul, eingabe(2, 2));

        assertThat(material.laden(modul)).hasValue(eingabe(2, 2));
    }

    @Test
    void erneutesSpeichernErsetztNurNichtAbgehaktesUndDoppeltNichts() {
        material.speichern(profil, modul, eingabe(2, 2));
        Kalendereintrag blatt1 = eintraege().stream().filter(e -> "Blatt 1".equals(e.getTitel())).findFirst().orElseThrow();
        LocalDateTime beginn = kalender.termineImZeitraum(profil, MONTAG, MONTAG.plusDays(1)).stream()
                .filter(t -> t.eintragId().equals(blatt1.getId())).findFirst().orElseThrow().start();
        kalender.erledigtSetzen(blatt1.getId(), beginn, true);

        material.speichern(profil, modul, eingabe(3, 2));

        assertThat(titel(KalenderArt.UEBUNGSBLATT)).as("das abgehakte Blatt 1 bleibt, nichts doppelt").containsExactly("Blatt 1", "Blatt 2");
        assertThat(titel(KalenderArt.FOLIEN)).containsExactly("Folien 1", "Folien 2", "Folien 3");
        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 0 von 3, Blätter 1 von 2");
    }

    @Test
    void fortschrittZaehltAbgehakteFoliensaetzeUndBlaetter() {
        material.speichern(profil, modul, eingabe(3, 3));
        Kalendereintrag folie1 = eintraege().stream().filter(e -> "Folien 1".equals(e.getTitel())).findFirst().orElseThrow();
        LocalDateTime beginn = kalender.termineImZeitraum(profil, MONTAG, MONTAG.plusDays(1)).stream()
                .filter(t -> t.eintragId().equals(folie1.getId())).findFirst().orElseThrow().start();
        kalender.erledigtSetzen(folie1.getId(), beginn, true);

        assertThat(material.fortschritt(modul).orElseThrow()).isEqualTo(new MaterialplanService.Fortschritt(1, 3, 0, 3));
        assertThat(material.fortschritt(-1L)).isEmpty();
    }

    @Test
    void loeschenRaeumtNichtAbgehaktesWegUndLaesstAbgehaktesOhnePlanStehen() {
        material.speichern(profil, modul, eingabe(2, 2));
        Kalendereintrag folie1 = eintraege().stream().filter(e -> "Folien 1".equals(e.getTitel())).findFirst().orElseThrow();
        LocalDateTime beginn = kalender.termineImZeitraum(profil, MONTAG, MONTAG.plusDays(1)).stream()
                .filter(t -> t.eintragId().equals(folie1.getId())).findFirst().orElseThrow().start();
        kalender.erledigtSetzen(folie1.getId(), beginn, true);

        material.loeschen(modul);

        assertThat(repository.findByModulId(modul)).isEmpty();
        List<Kalendereintrag> uebrig = kalenderRepository.findAll();
        assertThat(uebrig).extracting(Kalendereintrag::getTitel).containsExactly("Folien 1");
        assertThat(uebrig.get(0).getMaterialplanId()).isNull();
    }

    @Test
    void vierzigFoliensaetzeUndVierzigBlaetterSpeichernSchnell() {
        long start = System.nanoTime();
        material.speichern(profil, modul, new Materialtermine.Eingabe(40, 40, MONTAG, MONTAG.plusDays(7 * 45), DayOfWeek.MONDAY, LocalTime.of(10, 0), 1, 7, List.of()));
        long ms = (System.nanoTime() - start) / 1_000_000;

        assertThat(titel(KalenderArt.FOLIEN)).hasSize(40);
        assertThat(titel(KalenderArt.UEBUNGSBLATT)).hasSize(40);
        assertThat(ms).as("Dauer in ms").isLessThan(15_000);
    }

    @Test
    void ausfallTextRoundtrip() {
        var liste = List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 14)), new LernfreieZeit.Zeitraum(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 1)));
        assertThat(MaterialplanService.ausfallLesen(MaterialplanService.ausfallText(liste))).isEqualTo(liste);
        assertThat(MaterialplanService.ausfallLesen(null)).isEmpty();
        assertThat(MaterialplanService.ausfallLesen("kaputt;2027-02-01/2027-02-02")).hasSize(1);
    }
}
