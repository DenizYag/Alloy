package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 8, Finanzen über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil und erfundenen Werten. */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, Runde8FinanzTest.Uhr.class})
class Runde8FinanzTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-20T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate T = LocalDate.of(2026, 11, 20);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService dienst;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    private LebenRechnung.Buchung buchung(Long id) {
        return dienst.buchungen(profil).stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
    }

    /** Punkt 8: Kategorie mit „Fix“ (Groß/klein egal, auch im Namen) setzt den Haken; von Hand nimmt man ihn wieder. */
    @Test
    void kategorieMitFixSetztDenHakenUndVonHandGehtErWeg() {
        Long miete = dienst.buchungSpeichern(profil, null, T, new BigDecimal("450"), false, "Fixkosten", "Miete Beispiel", false);
        Long abo = dienst.buchungSpeichern(profil, null, T, new BigDecimal("9.99"), false, "Sonstiges", "Abo Beispiel", false);
        assertThat(buchung(miete).fix()).isTrue();
        assertThat(buchung(abo).fix()).isFalse();
        dienst.kategorieSetzen(profil, abo, "wohnen FIX");
        assertThat(buchung(abo).fix()).isTrue();
        dienst.fixSetzen(profil, abo, false);
        assertThat(buchung(abo).fix()).as("von Hand genommen").isFalse();
        dienst.buchungSpeichern(profil, abo, T, new BigDecimal("9.99"), false, "wohnen FIX", "Abo Beispiel", false);
        assertThat(buchung(abo).fix()).as("gleiche Kategorie: der Haken bleibt weg").isFalse();
    }

    /** Punkt 11: Zeiträume nur mit Daten: letzte 3/6/12 Monate, Jahre, einzelne Monate. */
    @Test
    void zeitraeumeDerAuswertungNurMitDaten() {
        java.util.List<LebenRechnung.Buchung> b = java.util.List.of(
                new LebenRechnung.Buchung(1L, T.minusDays(3), new BigDecimal("10"), false, "Essen", "Laden Beispiel", false),
                new LebenRechnung.Buchung(2L, LocalDate.of(2025, 3, 5), new BigDecimal("20"), false, "Essen", "Laden Beispiel", false));
        assertThat(FinanzMuster.auswertungZeitraeume(b, T)).extracting(Zeitraeume.Zeitraum::text)
                .containsExactly("Letzte 3 Monate", "Letzte 6 Monate", "Letzte 12 Monate", "2026", "2025", "November 2026", "März 2025");
        assertThat(FinanzMuster.auswertungZeitraeume(java.util.List.of(), T)).isEmpty();
    }

    /** Punkt 14: Umbenennen und Entfernen bleiben gespeichert; entfernt rückt der nächstgrößte nach. */
    @Test
    void groessteAusgabenUmbenennenUndEntfernen() {
        java.util.List<LebenRechnung.Buchung> b = java.util.List.of(
                new LebenRechnung.Buchung(1L, T.minusDays(1), new BigDecimal("300"), false, "Freizeit", "Beispielreisen", false),
                new LebenRechnung.Buchung(2L, T.minusDays(2), new BigDecimal("200"), false, "Essen", "Beispielmarkt", false),
                new LebenRechnung.Buchung(3L, T.minusDays(3), new BigDecimal("100"), false, "Technik", "Beispieltechnik", false));
        String erster = FinanzMuster.groessteAusgaben(b, T, 30, 2).get(0).name();
        assertThat(FinanzMuster.groessteAusgaben(b, T, 30, 2, java.util.Set.of(erster))).hasSize(2)
                .extracting(FinanzMuster.Empfaenger::name).doesNotContain(erster);

        dienst.ausgabeUmbenennen(profil, "Beispielmarkt", "Wocheneinkauf");
        dienst.ausgabeEntfernen(profil, "Beispielreisen");
        assertThat(dienst.ausgabenNamen(profil)).containsEntry("Beispielmarkt", "Wocheneinkauf");
        assertThat(dienst.ausgabenOhne(profil)).containsExactly("Beispielreisen");
        dienst.ausgabeUmbenennen(profil, "Beispielmarkt", "");
        assertThat(dienst.ausgabenNamen(profil)).as("leer nimmt die Umbenennung zurück").isEmpty();
        dienst.ausgabenZurueckholen(profil);
        assertThat(dienst.ausgabenOhne(profil)).isEmpty();
    }

    /** Punkt 13: die Blase eines Bündels nennt jeden Posten mit Betrag. */
    @Test
    void inhaltEinesBuendels() {
        Long a = dienst.buchungSpeichern(profil, null, T, new BigDecimal("12"), false, "Tier", "Futterladen Beispiel", false);
        Long c = dienst.buchungSpeichern(profil, null, T, new BigDecimal("8"), false, "Tier", "Streu Beispiel", false);
        dienst.buendeln(profil, java.util.List.of(a, c), "Katze", FinanzMuster.Rhythmus.MONATLICH);
        java.util.List<LebenRechnung.Buchung> alle = dienst.buchungen(profil);
        FinanzFix.Buendel b = FinanzFix.buendel(alle).get(0);
        assertThat(FinanzFix.inhalt(b, alle)).hasSize(2).allSatisfy(z -> assertThat(z).contains("−").contains("€"));
    }

    /** Punkt 15: „Ohne die 100,00 € wärst du erst im … schuldenfrei.“ in drei Teilen (der Monat rot). */
    @Test
    void ohneZusatzbetragSpaeterSchuldenfrei() {
        FinanzPrognose.Gesamt ohne = FinanzPrognose.tilgen(java.util.List.of(new FinanzPrognose.Kredit("Beispielkredit", 1200, 0, 100)), 0);
        // Runde 9 (E1, Anforderung geändert): kürzer, Ergebnis zuerst
        assertThat(FinanzPrognose.ohneZusatzSatz(ohne, 100, T)).containsExactly("Ohne die 100,00 € erst im ", "November 2027", ".");
    }

    /** Punkt 10: Einnahmen sind nie Fixkosten, weder von Hand noch über die Kategorie. */
    @Test
    void einnahmenSindNieFixkosten() {
        Long lohn = dienst.buchungSpeichern(profil, null, T, new BigDecimal("900"), true, "Fixkosten", "Lohn Beispiel", false);
        assertThat(buchung(lohn).fix()).isFalse();
        assertThatThrownBy(() -> dienst.fixSetzen(profil, lohn, true)).hasMessageContaining("keine Fixkosten");
        assertThat(buchung(lohn).fix()).isFalse();
    }
}
