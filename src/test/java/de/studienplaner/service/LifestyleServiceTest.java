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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ernährung, Schritte, Körper und Übersicht über dieselben Dienst-Methoden wie die Oberfläche; erfundene Werte im Beispielprofil. */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, NachholenService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        EinstellungService.class, ModulbereichService.class, LifestyleServiceTest.Uhr.class})
class LifestyleServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LifestyleService dienst;
    @Autowired
    private LebenService leben;
    @Autowired
    private StudiengangService profile;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    @Test
    void essenSpeichernBearbeitenLoeschenUndUnmoeglichesAblehnen() {
        Long id = dienst.essenSpeichern(profil, null, T, "Beispielmüsli", 380, 12.0, null, null);
        dienst.essenSpeichern(profil, null, T, "Beispielsalat", 420, null, null, null);
        dienst.essenSpeichern(profil, id, T, "Beispielmüsli", 400, 12.0, 60.0, 8.0);
        assertThat(dienst.essen(profil)).extracting(Ernaehrung.Eintrag::kcal).containsExactly(400, 420);
        assertThatThrownBy(() -> dienst.essenSpeichern(profil, null, T, "Zu viel", 20000, null, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> dienst.essenSpeichern(profil, null, T, "Beispiel", 100, -1.0, null, null)).isInstanceOf(IllegalArgumentException.class);
        dienst.essenLoeschen(id);
        assertThat(dienst.essen(profil)).hasSize(1);
    }

    @Test
    void tageszielBrauchtKoerperdatenUndGewichtUndRechnetMitDemZiel() {
        assertThat(dienst.tagesziel(profil)).isEmpty();
        leben.koerperSetzen(profil, new LebenService.Koerper(180, 30, LebenRechnung.Geschlecht.MAENNLICH, null));
        leben.gewichtSpeichern(profil, null, T, 80);
        dienst.masseSetzen(profil, new LifestyleService.Masse(null, 85.0, 38.0, null));
        dienst.bewegungSetzen(profil, new LifestyleService.BewegungWahl(KoerperRechner.Alltag.SITZEND, 8000, 180, 90));
        assertThat(dienst.koerperErgebnis(profil)).hasValueSatisfying(e -> assertThat(e.gesamt()).isEqualTo(2704));
        dienst.zielSetzen(profil, Ernaehrung.Ziel.ABNEHMEN, 0.5);
        assertThat(dienst.tagesziel(profil)).contains(2704 - 550);
        assertThatThrownBy(() -> dienst.masseSetzen(profil, new LifestyleService.Masse(80.0, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class);
        // ohne gesetzte Bewegung: Vorschlag aus den Daten (hier keine Daten außer dem Alltag)
        dienst.bewegungSetzen(profil, new LifestyleService.BewegungWahl(null, null, null, null));
        assertThat(dienst.bewegung(profil).kraftMinutenJeWoche()).isZero();
    }

    @Test
    void schritteVonHandEinTagEinEintragImportUeberschreibtNichtsVonHand() {
        dienst.schritteSpeichern(profil, T, 6000);
        dienst.schritteSpeichern(profil, T, 6500);
        assertThat(dienst.schritte(profil)).singleElement().extracting(LifestyleService.SchritteZeile::schritte).isEqualTo(6500);
        LifestyleService.ImportZahlen z = dienst.schritteImportieren(profil, List.of(new Schritte.Tag(T, 9000), new Schritte.Tag(T.minusDays(1), 7000)));
        assertThat(z).isEqualTo(new LifestyleService.ImportZahlen(1, 0));
        assertThat(dienst.schritteImportieren(profil, List.of(new Schritte.Tag(T.minusDays(1), 7100)))).isEqualTo(new LifestyleService.ImportZahlen(0, 1));
        assertThat(dienst.schritteListe(profil)).extracting(Schritte.Tag::schritte).containsExactly(6500, 7100);
        assertThatThrownBy(() -> dienst.schritteSpeichern(profil, T, 999_999)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void uebersichtUndProfilLoeschenNimmtDieNeuenTabellenMit() {
        dienst.essenSpeichern(profil, null, T, "Beispielbrot", 300, null, null, null);
        dienst.schritteSpeichern(profil, T, 5000);
        assertThat(dienst.uebersicht(profil).essen()).hasSize(1);
        assertThat(LifestyleKennzahlen.karten(dienst.uebersicht(profil))).hasSize(8);
        profile.profilLoeschen(profil);
        assertThat(dienst.essen(profil)).isEmpty();
        assertThat(dienst.schritte(profil)).isEmpty();
    }
}
