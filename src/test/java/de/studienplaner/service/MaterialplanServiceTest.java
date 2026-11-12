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

    private static List<Materialtermine.Zeile> zeilen(int folien, int skript, int blaetter) {
        LocalTime zehn = LocalTime.of(10, 0);
        return new java.util.ArrayList<>(List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, folien, DayOfWeek.MONDAY, zehn),
                Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, skript, DayOfWeek.MONDAY, zehn),
                Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, blaetter, DayOfWeek.MONDAY, zehn)));
    }

    private Materialtermine.Eingabe eingabe(int folien, int blaetter) {
        return new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, 7, zeilen(folien, 0, blaetter),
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
        assertThat(ergebnis.material()).isEqualTo(7);
        assertThat(ergebnis.meldung()).startsWith("Materialplan gespeichert: 7 Termine,");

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
        // Lauf Wiederkehr: Das Fenster beginnt mit dem Freigabe-Zeitpunkt (1.2. 10:00), wie im Lern-Planer; vorher erst am Folgetag.
        assertThat(folie1.getStartdatum().atTime(folie1.getBeginn())).as("nicht vor der Freigabe am 1.2. 10:00").isAfterOrEqualTo(MONTAG.atTime(10, 0));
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

        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 1 von 3, Blätter 0 von 3");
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
        material.speichern(profil, modul, new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(7 * 45), 1, 7, zeilen(40, 0, 40), List.of()));
        long ms = (System.nanoTime() - start) / 1_000_000;

        assertThat(titel(KalenderArt.FOLIEN)).hasSize(40);
        assertThat(titel(KalenderArt.UEBUNGSBLATT)).hasSize(40);
        assertThat(ms).as("Dauer in ms").isLessThan(15_000);
    }

    @Test
    void skriptUndEigeneZeilenBekommenEintraegeUndLerneinheitenNachDerFreigabe() {
        List<Materialtermine.Zeile> zeilen = zeilen(0, 2, 0);
        zeilen.set(1, Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 2, DayOfWeek.WEDNESDAY, LocalTime.of(14, 30)));
        zeilen.add(Materialtermine.Zeile.sonstiges("Praktikum", 2, DayOfWeek.THURSDAY, LocalTime.of(9, 0)));
        Materialtermine.Eingabe e = new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, 7, zeilen, List.of());

        MaterialplanService.Ergebnis ergebnis = material.speichern(profil, modul, e);

        assertThat(ergebnis.material()).isEqualTo(4);
        assertThat(titel(KalenderArt.FOLIEN)).containsExactly("Praktikum 1", "Praktikum 2", "Skript 1", "Skript 2");
        assertThat(titel(KalenderArt.LERNEINHEIT)).containsExactly("Praktikum 1 durcharbeiten", "Praktikum 2 durcharbeiten", "Skript 1 durcharbeiten",
                "Skript 2 durcharbeiten");
        Kalendereintrag skript1 = eintraege().stream().filter(x -> "Skript 1".equals(x.getTitel())).findFirst().orElseThrow();
        assertThat(skript1.getVerfuegbarDatum()).as("Mittwoch nach dem 1.2.").isEqualTo(LocalDate.of(2027, 2, 3));
        assertThat(skript1.getVerfuegbarUhrzeit()).isEqualTo(LocalTime.of(14, 30));
        Kalendereintrag lernen = eintraege().stream().filter(x -> "Skript 1 durcharbeiten".equals(x.getTitel())).findFirst().orElseThrow();
        assertThat(lernen.getStartdatum().atTime(lernen.getBeginn())).as("nicht vor der Freigabe (Zeitpunkt)")
                .isAfterOrEqualTo(skript1.getVerfuegbarDatum().atTime(skript1.getVerfuegbarUhrzeit()));
        assertThat(material.laden(modul)).hasValue(e);
        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Skript 0 von 2, Praktikum 0 von 2");
    }

    @Test
    void derFortschrittZaehltJedeZeileFuerSich() {
        List<Materialtermine.Zeile> zeilen = zeilen(2, 2, 2);
        zeilen.add(Materialtermine.Zeile.sonstiges("Labor", 2, DayOfWeek.MONDAY, LocalTime.of(10, 0)));
        material.speichern(profil, modul, new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, 7, zeilen, List.of()));
        for (String titel : List.of("Skript 1", "Labor 1", "Labor 2", "Blatt 1")) {
            Kalendereintrag e = eintraege().stream().filter(x -> titel.equals(x.getTitel())).findFirst().orElseThrow();
            LocalDateTime beginn = kalender.termineImZeitraum(profil, MONTAG, MONTAG.plusDays(30)).stream()
                    .filter(t -> t.eintragId().equals(e.getId())).findFirst().orElseThrow().start();
            kalender.erledigtSetzen(e.getId(), beginn, true);
        }

        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 0 von 2, Skript 1 von 2, Blätter 1 von 2, Labor 2 von 2");
    }

    @Test
    void ohneFristGiltEinBlattBisZurNaechstenFreigabeUndNurBlaetterHabenEineFrist() {
        List<Materialtermine.Zeile> zeilen = zeilen(1, 1, 1);
        material.speichern(profil, modul, new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, 3, zeilen, List.of()));
        Kalendereintrag blatt = eintraege().stream().filter(x -> "Blatt 1".equals(x.getTitel())).findFirst().orElseThrow();
        Kalendereintrag folie = eintraege().stream().filter(x -> "Folien 1".equals(x.getTitel())).findFirst().orElseThrow();
        assertThat(blatt.getFaelligDatum()).as("Frist 3 Tage").isEqualTo(MONTAG.plusDays(3));
        assertThat(folie.getFaelligDatum()).as("Folien: bis zur nächsten Freigabe").isEqualTo(MONTAG.plusDays(7));

        material.speichern(profil, modul, new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, null, zeilen, List.of()));
        Kalendereintrag ohne = eintraege().stream().filter(x -> "Blatt 1".equals(x.getTitel())).findFirst().orElseThrow();
        assertThat(ohne.getFaelligDatum()).as("ohne Frist: bis zur nächsten Freigabe").isEqualTo(MONTAG.plusDays(7));
        assertThat(material.laden(modul).orElseThrow().fristTage()).isNull();
    }

    @Test
    void einAelterGespeicherterPlanWirdUebernommenWochentagUndUhrzeitGeltenFuerFolienUndBlaetter() {
        de.studienplaner.model.Materialplan alt = new de.studienplaner.model.Materialplan(profil, modul);
        alt.setFolien(3);
        alt.setBlaetter(2);
        alt.setErstesDatum(MONTAG);
        alt.setLetztesDatum(LocalDate.of(2027, 3, 1));
        alt.setWochentag(DayOfWeek.TUESDAY.getValue());
        alt.setUhrzeit(LocalTime.of(8, 15));
        alt.setRhythmusWochen(2);
        alt.setFristTage(5);
        repository.saveAndFlush(alt);

        Materialtermine.Eingabe e = material.laden(modul).orElseThrow();

        assertThat(e.zeile(Materialtermine.Art.FOLIEN).orElseThrow()).isEqualTo(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 3, DayOfWeek.TUESDAY, LocalTime.of(8, 15)));
        assertThat(e.zeile(Materialtermine.Art.BLAETTER).orElseThrow()).isEqualTo(Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 2, DayOfWeek.TUESDAY, LocalTime.of(8, 15)));
        assertThat(e.zeile(Materialtermine.Art.SKRIPT).orElseThrow().anzahl()).isZero();
        assertThat(e.zeilen()).hasSize(3);
        assertThat(e.rhythmWochen()).isEqualTo(2);
        assertThat(e.fristTage()).isEqualTo(5);
        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 0 von 3, Blätter 0 von 2");
    }

    @Test
    void eigeneZeilenUeberstehenDasSpeichernAuchMitSonderzeichenImNamen() {
        List<Materialtermine.Zeile> zeilen = zeilen(1, 0, 0);
        zeilen.add(Materialtermine.Zeile.sonstiges("Übung; Labor/Gruppe", 1, DayOfWeek.FRIDAY, LocalTime.of(16, 45)));
        Materialtermine.Eingabe e = new Materialtermine.Eingabe(MONTAG, LocalDate.of(2027, 3, 1), 1, 7, zeilen, List.of());

        material.speichern(profil, modul, e);

        assertThat(material.laden(modul)).hasValue(e);
    }

    @Test
    void ausfallTextRoundtrip() {
        var liste = List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 14)), new LernfreieZeit.Zeitraum(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 1)));
        assertThat(MaterialplanService.ausfallLesen(MaterialplanService.ausfallText(liste))).isEqualTo(liste);
        assertThat(MaterialplanService.ausfallLesen(null)).isEmpty();
        assertThat(MaterialplanService.ausfallLesen("kaputt;2027-02-01/2027-02-02")).hasSize(1);
    }
}
