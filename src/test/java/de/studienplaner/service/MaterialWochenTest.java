package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lauf Material-Wochen: Frist pro Blatt (Abweichung bleibt beim erneuten Speichern, Plan-Frist gilt für alle ohne Abweichung). Beispielprofil (erfundene Daten),
 * Heute Do 12.11.2026, über dieselben Dienst-Methoden wie die Oberfläche (Materialplan speichern, Eintrag im Kalender ändern).
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, MaterialWochenTest.Uhr.class})
class MaterialWochenTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T17:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 12);
    private static final LocalTime ZEHN = LocalTime.of(10, 0);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;

    private Long profil;
    private Long duplikat;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
        duplikat = modulService.alleModule(profil).stream().filter(m -> "Beispielduplikat".equals(m.name())).findFirst().orElseThrow().id();
    }

    private Materialtermine.Eingabe plan(int blaetter, int fristTage) {
        return new Materialtermine.Eingabe(HEUTE, LocalDate.of(2027, 2, 18), 1, fristTage,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, blaetter, DayOfWeek.MONDAY, ZEHN)), List.of());
    }

    /** Titel und Abgabe aller Blätter des Moduls. */
    private Map<String, LocalDateTime> abgaben() {
        Map<String, LocalDateTime> karte = new LinkedHashMap<>();
        kalender.termineImZeitraum(profil, HEUTE.minusDays(30), HEUTE.plusDays(400)).stream()
                .filter(t -> t.art() == KalenderArt.UEBUNGSBLATT && "Beispielduplikat".equals(t.modulName()))
                .sorted(java.util.Comparator.comparing(KalenderTermin::start)).forEach(t -> karte.put(t.titel(), t.ende()));
        return karte;
    }

    /** Wie das Kalender-Formular: ein einzelnes Blatt bekommt eine neue Abgabe. */
    private void fristSetzen(String titel, int tageSpaeter) {
        KalenderTermin t = kalender.termineImZeitraum(profil, HEUTE.minusDays(30), HEUTE.plusDays(400)).stream()
                .filter(x -> x.art() == KalenderArt.UEBUNGSBLATT && titel.equals(x.titel()) && "Beispielduplikat".equals(x.modulName())).findFirst().orElseThrow();
        kalender.eintragAendern(t.eintragId(), new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, duplikat, null, null, null, null, null, null, null, null,
                ZEHN, null, null, t.ende().toLocalDate().plusDays(tageSpaeter), ZEHN, t.start().toLocalDate()));
    }

    @Test
    void fristEinesBlattsAendernAendertKeinAnderes() {
        material.speichern(profil, duplikat, plan(14, 1));
        Map<String, LocalDateTime> vorher = abgaben();

        fristSetzen("Blatt 3", 3);

        Map<String, LocalDateTime> nachher = abgaben();
        assertThat(nachher.get("Blatt 3")).isEqualTo(vorher.get("Blatt 3").plusDays(3));
        vorher.remove("Blatt 3");
        nachher.remove("Blatt 3");
        assertThat(nachher).isEqualTo(vorher);
    }

    @Test
    void materialplanErneutSpeichernBehaeltDieAbweichungDiesesBlatts() {
        material.speichern(profil, duplikat, plan(14, 1));
        LocalDateTime vorher = abgaben().get("Blatt 3");
        fristSetzen("Blatt 3", 3);

        material.speichern(profil, duplikat, plan(14, 1));

        Map<String, LocalDateTime> nachher = abgaben();
        assertThat(nachher).hasSize(14);
        assertThat(nachher.get("Blatt 3")).as("eigene Frist bleibt").isEqualTo(vorher.plusDays(3));
        assertThat(nachher.get("Blatt 4")).as("die übrigen haben die Frist des Plans").isEqualTo(LocalDate.of(2026, 12, 8).atTime(ZEHN));
    }

    @Test
    void planFristAendernGiltFuerAlleBlaetterOhneAbweichung() {
        material.speichern(profil, duplikat, plan(14, 1));
        fristSetzen("Blatt 3", 3);
        Map<String, LocalDateTime> vorher = abgaben();

        material.speichern(profil, duplikat, plan(14, 2));

        Map<String, LocalDateTime> nachher = abgaben();
        assertThat(nachher.get("Blatt 3")).as("Blatt mit Abweichung bleibt").isEqualTo(vorher.get("Blatt 3"));
        vorher.remove("Blatt 3");
        vorher.forEach((titel, abgabe) -> assertThat(nachher.get(titel)).as(titel).isEqualTo(abgabe.plusDays(1)));
    }

    @Test
    void blattOhneAbweichungBleibtBeiNeuemPlanOhneBlattEntfernt() {
        material.speichern(profil, duplikat, plan(14, 1));
        fristSetzen("Blatt 13", 3);

        material.speichern(profil, duplikat, plan(5, 1));

        assertThat(abgaben().keySet()).as("Blatt 13 kennt der Plan nicht mehr").containsExactly("Blatt 1", "Blatt 2", "Blatt 3", "Blatt 4", "Blatt 5");
    }
}
