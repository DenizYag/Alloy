package de.studienplaner.service;

import org.junit.jupiter.api.AfterEach;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 2 (Gruppe C): Schnellsuche, Vorbelegung der Schnellerfassung, Monatsabschluss und Erinnerungen über die Dienst-Methoden, die die
 * Oberfläche ruft, mit dem Beispielprofil (heute 2.11.2026: die Checkliste gilt für Oktober).
 */
@DataJpaTest
@Import({BeispielProfil.class, EffizienzService.class, ProduktivService.class, LebenService.class, MaterialplanService.class, NachholenService.class,
        LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, EinstellungService.class, ModulbereichService.class, KarteikartenService.class, ZieleService.class, KarriereService.class, WunschService.class,
        LernTimerService.class, EffizienzServiceTest.Uhr.class})
class EffizienzServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-02T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private EffizienzService dienst;
    @Autowired
    private EinstellungService einstellungen;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        AppBereiche.ausSetzen(Set.of());
        profil = beispiel.anlegenMitFinanzen().profilId();
    }

    @AfterEach
    void aufraeumen() {
        AppBereiche.ausSetzen(Set.of());
    }

    @Test
    void dieSucheFindetSeitenJobProfileUndModuleUndLaesstAusgeschalteteBereicheWeg() {
        var alle = dienst.suchEintraege(profil);
        assertThat(Schnellsuche.suche(alle, "kalender")).extracting(Schnellsuche.Eintrag::ziel).contains(Navigationsziel.KALENDER);
        assertThat(Schnellsuche.suche(alle, "beispielcafe")).anyMatch(e -> e.art() == Schnellsuche.Art.JOB);
        assertThat(alle).anyMatch(e -> e.art() == Schnellsuche.Art.MODUL && e.kontext() instanceof Long);
        assertThat(alle).anyMatch(e -> e.art() == Schnellsuche.Art.BUCHUNG);
        assertThat(alle).filteredOn(e -> e.art() == Schnellsuche.Art.BUCHUNG).extracting(Schnellsuche.Eintrag::titel).doesNotHaveDuplicates();

        AppBereiche.ausSetzen(Set.of("LEBEN", "ARBEIT"));
        var ohne = dienst.suchEintraege(profil);
        assertThat(ohne).noneMatch(e -> e.art() == Schnellsuche.Art.BUCHUNG || e.art() == Schnellsuche.Art.JOB);
        assertThat(ohne).noneMatch(e -> e.ziel() == Navigationsziel.FINANZEN || e.ziel() == Navigationsziel.ARBEIT_EINSAETZE);
    }

    @Test
    void dieVorbelegungKenntHeuteKategorienJobProfilUndModul() {
        var v = dienst.vorbelegung(profil);
        assertThat(v.heute()).hasToString("2026-11-02");
        assertThat(v.kategorien()).isNotEmpty();
        assertThat(v.letzterJob()).isNotNull();
        assertThat(v.jobs()).extracting(EffizienzService.Wahl::id).contains(v.letzterJob());
        assertThat(v.naechstesModul()).isNotNull();
        AppBereiche.ausSetzen(Set.of("LEBEN"));
        assertThat(dienst.vorbelegung(profil).kategorien()).isEmpty();
    }

    @Test
    void derMonatsabschlussGiltFuerOktoberUndBleibtNachDemSchliessenZu() {
        var stand = dienst.monatsabschluss(profil).orElseThrow();
        assertThat(stand.monat()).isEqualTo(YearMonth.of(2026, 10));
        assertThat(stand.punkte()).extracting(Monatsabschluss.Punkt::art).contains(Monatsabschluss.Art.EINSAETZE, Monatsabschluss.Art.LOHN);
        assertThat(stand.punkte()).allMatch(p -> !p.text().contains("€"));
        dienst.abschlussMerken(profil, stand.monat(), Monatsabschluss.Art.LOHN.name(), true);
        assertThat(dienst.monatsabschluss(profil).orElseThrow().punkte()).filteredOn(p -> p.art() == Monatsabschluss.Art.LOHN)
                .allMatch(Monatsabschluss.Punkt::erledigt);
        dienst.abschlussMerken(profil, stand.monat(), Monatsabschluss.ZU, true);
        assertThat(dienst.monatsabschluss(profil).orElseThrow().zeigen()).isFalse();
    }

    @Test
    void erinnerungenKommenHoechstensEinmalUndNieMitAusgeschalteterOption() {
        // Runde 14: Standard aus (kein Tray-Symbol ohne aktives Einschalten)
        assertThat(dienst.erinnerungenAn(profil)).as("Standard aus").isFalse();
        assertThat(dienst.erinnerungenMelden(profil)).isEmpty();
        einstellungen.setzen(profil, Option.ERINNERUNGEN, 1);
        dienst.erinnerungenMelden(profil);
        assertThat(dienst.erinnerungenMelden(profil)).as("schon gemeldet").isEmpty();
        einstellungen.setzen(profil, Option.ERINNERUNGEN, 0);
        assertThat(dienst.erinnerungenAn(profil)).isFalse();
        assertThat(dienst.erinnerungenMelden(profil)).isEmpty();
    }

    /** Runde 15 (12): das Streaming-Abo des Beispielprofils ist ein Vertrag, kündbar in drei Wochen: einmal im Tray, ohne Betrag. */
    @Test
    void kuendigungsfristKommtEinmalAlsErinnerung() {
        einstellungen.setzen(profil, Option.ERINNERUNGEN, 1);
        assertThat(dienst.erinnerungenMelden(profil)).filteredOn(e -> e.schluessel().startsWith("V")).singleElement()
                .satisfies(e -> assertThat(e.text()).contains("kündbar bis").contains("in 20 Tagen").doesNotContain("€"));
        assertThat(dienst.erinnerungenMelden(profil)).noneMatch(e -> e.schluessel().startsWith("V"));
        AppBereiche.ausSetzen(Set.of("LEBEN"));
        einstellungen.datenSetzen(profil, Erinnerungen.MERKER, "");
        assertThat(dienst.erinnerungenMelden(profil)).as("Lifestyle aus").noneMatch(e -> e.schluessel().startsWith("V"));
    }
}
