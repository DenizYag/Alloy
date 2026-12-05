package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** (Geld und Arbeit) über dieselben Dienst-Methoden wie die Oberfläche; leeres Profil, erfundene Werte, heute 21.11.2026. */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, SparplanFinanzTest.Uhr.class})
class GeldUndArbeitTest {

    @Autowired
    private LebenService dienst;
    @Autowired
    private JobService jobs;
    @Autowired
    private StudiengangService studiengaenge;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = studiengaenge.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private Long gehaltJob(Gehaltsart art, String betrag, LocalDate seit, LocalDate bis, String soll) {
        return jobs.jobAnlegen(profil, new JobService.JobEingabe("Job " + art, "Firma", Verguetung.GEHALT, null, new BigDecimal(betrag), seit, bis,
                Set.of(), null, null, null, null, null, art, soll == null ? null : new BigDecimal(soll), soll == null ? null : new BigDecimal("4"),
                null)).id();
    }

    /** 1: „Nach Soll-Stunden“: im Feld steht der Stundenlohn (15 €); ein künftiger Monat ist 10 h × 4 Wochen × 15 € = 600 €, nicht 15 €. */
    @Test
    void bruttoNachSollRechnetDasMonatsgehalt() {
        gehaltJob(Gehaltsart.NACH_SOLL_STUNDEN, "15", LocalDate.of(2026, 11, 1), null, "10");
        assertThat(jobs.bruttoJahr(profil, 2026)).hasValue(1_200.0); // November und Dezember
    }

    /** 1: „Nach Stunden“: ein künftiger Monat ist Stundenlohn × geplante Einsätze (3 h × 20 € im Dezember), nicht der Stundenlohn. */
    @Test
    void bruttoNachStundenRechnetDieEinsaetze() {
        Long job = gehaltJob(Gehaltsart.NACH_STUNDEN, "20", LocalDate.of(2026, 11, 1), null, null);
        jobs.terminAnlegen(profil, new JobService.TerminEingabe(job, null, LocalDate.of(2026, 12, 3), LocalTime.of(9, 0), LocalTime.of(12, 0),
                null, false, null, null, null, null));
        assertThat(jobs.bruttoJahr(profil, 2026)).hasValue(60.0);
    }

    /** 7: Festes Gehalt (3.000 €) ab dem 16.11.: November anteilig 15 von 30 Tagen = 1.500 €, wie das Soll; Dezember voll. */
    @Test
    void festesGehaltImErstenMonatAnteilig() {
        gehaltJob(Gehaltsart.FEST, "3000", LocalDate.of(2026, 11, 16), LocalDate.of(2026, 12, 31), null);
        assertThat(jobs.bruttoJahr(profil, 2026)).hasValue(4_500.0);
    }

    /** 3: 1.000 € im Monat ab Oktober sind 3.000 € im Jahr, aber kein Minijob: geteilt wird durch die drei Monate, nicht durch 12. */
    @Test
    void minijobNachDenMonatenMitBeschaeftigung() {
        gehaltJob(Gehaltsart.FEST, "1000", LocalDate.of(2026, 10, 1), null, null);
        dienst.stammdatenSetzen(profil, new Stammdaten(LocalDate.of(1998, 3, 1), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG,
                false, 1, Stammdaten.Krankenversicherung.GESETZLICH, "Beispielkasse", null, null, true, Stammdaten.Studium.VOLLZEIT,
                Stammdaten.Studienart.ERST, Stammdaten.Beschaeftigung.TEILZEIT, null, null, null, null, null, null, null, null, null, false, null, false));
        NettoRechnung.Netto n = dienst.netto(profil, 2026).orElseThrow();
        assertThat(n.brutto()).isEqualTo(3_000.0);
        assertThat(n.hinweise()).noneMatch(h -> h.contains("Minijob:"));
        assertThat(n.kv()).as("über der Minijob-Grenze: Krankenversicherung").isPositive();
    }

    /** 4: Eine monatliche Ausgabe ab Januar zählt für die Steuer in jedem Monat des Jahres (wie in der Monatsansicht der Finanzen). */
    @Test
    void steuerRolltMonatlicheBuchungenAus() {
        dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 1, 15), new BigDecimal("30"), false, "Bildung", "Fachbuch Abo Beispiel", true,
                "Giro P1");
        assertThat(dienst.steuerBuchungen(profil, 2026, "Giro P1")).hasSize(12);
    }

    /** 5: Zwei echte gleiche Buchungen in einer Datei werden beide angelegt; derselbe Import noch einmal legt nichts doppelt an. */
    @Test
    void gleicheBuchungenInEinerDateiZaehlenBeide() {
        String csv = "Buchungstag;Verwendungszweck;Betrag\n02.11.2026;Mensa Beispiel;-4,50\n02.11.2026;Mensa Beispiel;-4,50";
        assertThat(dienst.kontoauszugImportieren(profil, "Giro P1", KontoauszugLeser.lesen(csv).buchungen()))
                .isEqualTo(new LebenService.ImportZahlen(2, 0));
        assertThat(dienst.kontoauszugImportieren(profil, "Giro P1", KontoauszugLeser.lesen(csv).buchungen()))
                .isEqualTo(new LebenService.ImportZahlen(0, 2));
    }
}
