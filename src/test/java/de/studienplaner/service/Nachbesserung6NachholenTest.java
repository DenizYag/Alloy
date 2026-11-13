package de.studienplaner.service;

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
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 6, Fehler E: der Grund je Wahl (Heute, Morgen, In 3 Tagen, In 1 Woche) im Fenster "Überfälliges nachholen" für "Folien 4 durcharbeiten"
 * (Beispieldatenbanken) im Beispielprofil. Das Profil entsteht am Mi 11.11.2026, geprüft wird am Fr 13.11.2026 12:00. Nur erfundene Daten.
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class,
        Nachbesserung6NachholenTest.Uhr.class})
class Nachbesserung6NachholenTest {

    /** Eine Uhr, die der Test stellt (Anlage am 11.11., Prüfung am 13.11.). */
    static final class StellUhr extends Clock {
        volatile Instant jetzt = Instant.parse("2026-11-11T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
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

    static final StellUhr UHR = new StellUhr();

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock stellUhr() {
            return UHR;
        }
    }

    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 1, 15);
    private static final LocalDate ABGABE = LocalDate.of(2026, 11, 19);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private NachholenService nachholen;

    private NachholenService.Vorschlag folien4(Long profil, NachholenService.Ab ab) {
        return nachholen.vorschau(profil, ab, false).vorschlaege().stream()
                .filter(v -> v.einheit().modul().equals("Beispieldatenbanken") && v.einheit().titel().startsWith("Folien 4")).findFirst().orElseThrow();
    }

    @Test
    void jedeWahlNenntEinenGrundDerZuDenDatenPasst() {
        UHR.jetzt = Instant.parse("2026-11-11T10:00:00Z");
        Long profil = beispiel.anlegen().profilId();
        UHR.jetzt = Instant.parse("2026-11-13T12:00:00Z");

        for (NachholenService.Ab ab : new NachholenService.Ab[] {NachholenService.Ab.HEUTE, NachholenService.Ab.MORGEN, NachholenService.Ab.IN_3_TAGEN}) {
            NachholenService.Vorschlag v = folien4(profil, ab);
            assertThat(v.einheit().pruefung()).isEqualTo(PRUEFUNG);
            assertThat(v.neu()).as(ab + ": bis zur Abgabe alles belegt").isNull();
            // gesucht wurde vom gewählten Tag bis zur Abgabe: der Grund gilt für das ganze Fenster und nennt das Datum
            assertThat(v.grund()).as(ab.name()).isEqualTo(LernHeuteText.grundBisAbgabe(ABGABE));
        }
        NachholenService.Vorschlag woche = folien4(profil, NachholenService.Ab.IN_1_WOCHE);
        assertThat(woche.neu()).isNull();
        assertThat(woche.grund()).as("die Grenze ist die Abgabe, nicht die Prüfung").isEqualTo(LernHeuteText.grundAbgabeVorbei(ABGABE));
        assertThat(woche.grund()).doesNotContain("Prüfung");
    }

    @Test
    void ohneFristGiltDiePruefungUndDerGrundNenntIhrDatum() {
        assertThat(LernHeuteText.grundBisPruefung(PRUEFUNG)).isEqualTo("Bis zur Prüfung am 15.01.2027 ist kein Platz frei.");
        assertThat(LernHeuteText.grundKeinTag(PRUEFUNG)).isEqualTo("Bis zur Prüfung am 15.01.2027 bleibt kein Tag.");
        assertThat(LernHeuteText.grundBisAbgabe(ABGABE)).isEqualTo("Bis zur Abgabe am 19.11.2026 ist kein Platz frei.");
        assertThat(LernHeuteText.grundAbgabeVorbei(ABGABE)).isEqualTo("Die Abgabe am 19.11.2026 liegt vor dem gewählten Tag.");
    }

    @Test
    void untenStehtHoechstensEineSammelzeile() {
        assertThat(LernHeuteText.sammelzeile(1, 0, "Module pro Tag erreicht.")).isEqualTo("⚠ " + LernHeuteText.keinPlatzWarnung(1));
        assertThat(LernHeuteText.sammelzeile(0, 2, "Tageslimit erreicht.")).isEqualTo("⚠ " + LernHeuteText.limitWarnung(2));
        assertThat(LernHeuteText.sammelzeile(0, 0, "Tageslimit erreicht.")).isEqualTo("⚠ " + LernHeuteText.heuteKeinPlatz("Tageslimit erreicht."));
        assertThat(LernHeuteText.sammelzeile(0, 0, null)).isNull();
    }
}
