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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 3, P7: Die Karte "Heute" und die Box "Lernfortschritt" zählen überfällige Lerneinheiten UND Übungsblätter (Frist vorbei, nicht abgehakt);
 * "Überfälliges nachholen" verschiebt nur Lerneinheiten, Blätter bleiben liegen. Erfundene Daten, feste Uhr (09.11.2026, 12:00).
 */
@DataJpaTest
@Import({NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, UeberfaelligeBlaetterTest.Uhr.class})
class UeberfaelligeBlaetterTest {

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
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Long profil;
    private Long mathe;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Mathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
    }

    private void blatt(String titel, int fristVorTagen) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, mathe, null, null, null, null, null, null, null, null,
                LocalTime.of(10, 0), null, null, HEUTE.minusDays(fristVorTagen), LocalTime.of(10, 0), HEUTE.minusDays(fristVorTagen + 7)));
    }

    private void einheit(String titel, int vorTagen) {
        LocalDate tag = HEUTE.minusDays(vorTagen);
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, mathe, null, null, Set.of(tag.getDayOfWeek()), LocalTime.of(9, 0),
                LocalTime.of(10, 30), tag, tag, null, null, null, null, null, null), true);
    }

    @Test
    void ueberfaelligeBlaetterUndLerneinheitenStehenInDerKarteDieBoxZaehltBeideUndNachholenVerschiebtNurEinheiten() {
        blatt("Blatt 1", 3);
        einheit("Wiederholung A", 2);

        List<String> karte = nachholen.ueberfaelligeZeilen(profil).stream().map(TagesZeilen.TagesZeile::titel).toList();
        NachholenService.Fortschritt f = nachholen.fortschritt(profil);

        assertThat(karte).as("Abschnitt Überfällig der Karte Heute").containsExactlyInAnyOrder("Blatt 1", "Wiederholung A");
        assertThat(nachholen.ueberfaelligeBlaetter(profil)).isEqualTo(1);
        assertThat(f.ueberfaellig()).as("die Box zählt beide").isEqualTo(2);
        assertThat(LernHeuteText.ueberfaelligZeile(f.ueberfaellig())).isEqualTo("2 überfällig");
        assertThat(nachholen.ueberfaellige(profil)).as("Nachholen: nur die Lerneinheit").extracting(NachholenService.Ueberfaellig::titel).containsExactly("Wiederholung A");
        assertThat(nachholen.vorschau(profil)).as("Nachbesserung 4: die Einheit und eine neue Einheit für das Blatt").hasSize(2);
        assertThat(LernHeuteText.blaetterHinweis(1)).isEqualTo("1 Blatt: Frist vorbei, das Blatt bleibt am Datum liegen.");
        assertThat(LernHeuteText.blaetterHinweis(3)).startsWith("3 Blätter: Frist vorbei");
    }

    @Test
    void einAbgehaktesBlattOderEinBlattMitFristInDerZukunftIstNichtUeberfaellig() {
        blatt("Blatt alt", 3);
        blatt("Blatt neu", -4);
        KalenderTermin alt = kalender.ueberfaelligeZeilen(profil).get(0).termin();

        kalender.erledigtSetzen(alt.eintragId(), alt.ursprungStart(), true);

        assertThat(kalender.ueberfaelligeZeilen(profil)).as("abgehakt und Zukunft: nichts überfällig").isEmpty();
        assertThat(nachholen.ueberfaelligeBlaetter(profil)).isZero();
        assertThat(nachholen.fortschritt(profil).ueberfaellig()).isZero();
    }

    @Test
    void dieZeilenStehenMitDerAeltestenFristZuerst() {
        blatt("Blatt jung", 1);
        blatt("Blatt alt", 5);

        assertThat(kalender.ueberfaelligeZeilen(profil)).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Blatt alt", "Blatt jung");
    }
}
