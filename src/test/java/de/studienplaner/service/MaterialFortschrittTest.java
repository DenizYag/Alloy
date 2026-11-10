package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Material zählt im Fortschritt: ein abgehaktes Stück (Folien, Skript, Sonstiges, Übungsblatt) erhöht Prozent und Stunden des Plans, die Bilanz, die Menü-Box
 * und "Heute: x von y", jedes Stück einmal, auch mit Arbeits-Einheit. Erfundene Daten, feste Uhr mitten im Semester.
 */
@DataJpaTest
@Import({NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, MaterialFortschrittTest.Uhr.class})
class MaterialFortschrittTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FortschrittAbhakenTest.FesteUhr();
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);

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

    private Long profil;
    private Long mathe;
    private int dauer;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Mathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        lernplan.speichern(profil, e, null);
        KalenderTermin erste = kalender.termineImZeitraum(profil, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT).findFirst().orElseThrow();
        dauer = (int) Duration.between(erste.start(), erste.ende()).toMinutes();
    }

    private void stueckAnlegen(KalenderArt art, String titel, LocalDate frei, LocalDate faellig) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(art, titel, mathe, null, null, null, null, null, null, null, null, LocalTime.of(10, 0), null, null,
                faellig, LocalTime.of(10, 0), frei));
    }

    private List<KalenderTermin> termine(KalenderArt art) {
        return kalender.termineImZeitraum(profil, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31)).stream().filter(t -> t.art() == art).toList();
    }

    private void haken(KalenderTermin t) {
        kalender.erledigtSetzen(t.eintragId(), t.ursprungStart(), true);
    }

    @Test
    void abgehakteStueckeZaehlenInPlanBilanzMenuBoxUndHeute() {
        int vorher = lernplan.plaene(profil).get(0).module().get(0).erledigtMin();
        assertThat(vorher).isZero();
        stueckAnlegen(KalenderArt.UEBUNGSBLATT, "Blatt 1", HEUTE.minusDays(6), HEUTE);          // fällig heute
        stueckAnlegen(KalenderArt.FOLIEN, "Folien 1", HEUTE.minusDays(6), HEUTE.plusDays(1));
        stueckAnlegen(KalenderArt.FOLIEN, "Skript 1", HEUTE.minusDays(6), HEUTE.plusDays(1));
        termine(KalenderArt.UEBUNGSBLATT).forEach(this::haken);
        termine(KalenderArt.FOLIEN).stream().filter(t -> "Folien 1".equals(t.titel())).forEach(this::haken);

        assertThat(lernplan.plaene(profil).get(0).module().get(0).erledigtMin()).as("Plan: Blatt und Folien, das Skript ist offen").isEqualTo(2 * dauer);
        assertThat(lernplan.lernbilanz(profil, 3).get(mathe).erledigtMin()).as("Bilanz").isEqualTo(2 * dauer);
        NachholenService.Fortschritt box = nachholen.fortschritt(profil);
        assertThat(box.erledigtMin()).as("Menü-Box: Stunden").isEqualTo(2 * dauer);
        assertThat(box.prozent()).as("Menü-Box: Prozent").isPositive();
        assertThat(box.heuteGeplant()).as("Heute zählt das Blatt (Ende heute)").isGreaterThanOrEqualTo(1);
        assertThat(box.heuteErledigt()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void einStueckMitAbgehakterArbeitsEinheitZaehltNurEinmal() {
        stueckAnlegen(KalenderArt.UEBUNGSBLATT, "Blatt 1", HEUTE.minusDays(6), HEUTE.plusDays(3));
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, "Blatt 1 bearbeiten", mathe, null, null,
                java.util.Set.of(HEUTE.minusDays(2).getDayOfWeek()), LocalTime.of(14, 0), LocalTime.of(14, 0).plusMinutes(dauer), HEUTE.minusDays(2),
                HEUTE.minusDays(2), null, null, null, null, null, null), true);
        haken(termine(KalenderArt.UEBUNGSBLATT).get(0));
        termine(KalenderArt.LERNEINHEIT).stream().filter(t -> "Blatt 1 bearbeiten".equals(t.titel())).forEach(this::haken);

        assertThat(lernplan.plaene(profil).get(0).module().get(0).erledigtMin()).as("das Blatt einmal, nicht Blatt und Einheit").isEqualTo(dauer);
        assertThat(lernplan.lernbilanz(profil, 3).get(mathe).erledigtMin()).isEqualTo(dauer);
    }
}
