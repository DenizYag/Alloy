package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet Anlegen, Prüfen, Ändern, Löschen und die Termin-Berechnung der Kalendereinträge.
 * Der 19.10.2026 ist ein Montag.
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KalenderServiceTest.Uhr.class})
class KalenderServiceTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    /** Uhr, deren Datum der Test setzen kann (Standard 15.10.2026). */
    static class VeraenderlicheUhr extends Clock {
        private Instant jetzt = Instant.parse("2026-10-15T12:00:00Z");

        void setzen(String instant) {
            jetzt = Instant.parse(instant);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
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

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        VeraenderlicheUhr veraenderlicheUhr() {
            return new VeraenderlicheUhr();
        }
    }

    @Autowired
    private VeraenderlicheUhr uhr;

    @Autowired
    private KalenderService service;

    @Autowired
    private ModulService modulService;

    @Autowired
    private de.studienplaner.repository.KalendereintragRepository eintragRepository;

    @Autowired
    private de.studienplaner.repository.ModulRepository modulRepository;

    @Autowired
    private de.studienplaner.repository.StudiengangRepository studiengangRepository;

    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    // ---------- Hilfen zum Bauen der Eingaben ----------

    private static KalenderEingabe fester(String titel, Set<DayOfWeek> tage, LocalTime beginn, LocalTime ende,
                                          LocalDate start, LocalDate endeDatum) {
        return new KalenderEingabe(KalenderArt.UEBUNG, titel, null, null, null, tage, beginn, ende, start, endeDatum,
                null, null, null, null, null, null);
    }

    private static KalenderEingabe blatt(KalenderArt art, DayOfWeek verfuegbar, LocalTime uhr, DayOfWeek frist,
                                         LocalTime fristUhr, LocalDate start, LocalDate ende) {
        return new KalenderEingabe(art, "Blatt", null, null, null, null, null, null, start, ende, verfuegbar, uhr,
                frist, fristUhr, null, null);
    }

    private static KalenderEingabe frist(String titel, LocalDate datum, LocalTime uhr) {
        return new KalenderEingabe(KalenderArt.HAUSARBEIT, titel, null, null, null, null, null, null, null, null, null,
                null, null, null, datum, uhr);
    }

    private KalenderEingabe diMi() {
        return fester("Übung SE1", Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), LocalTime.of(15, 0),
                LocalTime.of(17, 0), LocalDate.of(2026, 10, 20), LocalDate.of(2027, 1, 29));
    }

    // ---------- Anlegen ----------

    @Test
    void festerTerminWirdAngelegt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, diMi());

        assertThat(zeile.id()).isNotNull();
        assertThat(zeile.artName()).isEqualTo("Übung");
        assertThat(zeile.typName()).isEqualTo("Fester Termin");
        assertThat(service.alleEintraege(profilId)).hasSize(1);
    }

    @Test
    void aufgabeWirdAngelegt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY,
                LocalTime.of(11, 30), DayOfWeek.SUNDAY, LocalTime.of(22, 0), MO, null));

        assertThat(zeile.typName()).isEqualTo("Wöchentliche Aufgabe");
    }

    @Test
    void fristWirdAngelegt() {
        EintragZeile zeile = service.eintragAnlegen(profilId,
                frist("Hausarbeit SE", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        assertThat(zeile.typName()).isEqualTo("Einmalige Frist");
    }

    // ---------- Fehlerfälle ----------

    @Test
    void leererTitelWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId,
                frist("  ", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59))))
                .hasMessage("Gib einen Titel ein.");
    }

    @Test
    void titelMitEinundachtzigZeichenWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId,
                frist("x".repeat(81), LocalDate.of(2027, 2, 15), LocalTime.of(23, 59))))
                .hasMessage("Der Titel darf höchstens 80 Zeichen haben.");
    }

    @Test
    void kommentarMitUeber300ZeichenWirdAbgelehnt() {
        KalenderEingabe e = new KalenderEingabe(KalenderArt.HAUSARBEIT, "A", null, "k".repeat(301), null, null, null,
                null, null, null, null, null, null, null, LocalDate.of(2027, 2, 15), LocalTime.of(23, 59));

        assertThatThrownBy(() -> service.eintragAnlegen(profilId, e)).hasMessageContaining("Kommentar");
    }

    @Test
    void keinWochentagWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, fester("A", Set.of(), LocalTime.of(9, 0),
                LocalTime.of(10, 0), MO, null)))
                .hasMessage("Wähle mindestens einen Wochentag.");
    }

    @Test
    void endeVorBeginnWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, fester("A", Set.of(DayOfWeek.MONDAY),
                LocalTime.of(10, 0), LocalTime.of(9, 0), MO, null)))
                .hasMessage("Das Ende muss nach dem Beginn liegen.");
    }

    @Test
    void fristOhneUhrzeitWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT,
                DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY, null, MO, null)))
                .hasMessage("Eine Frist braucht Wochentag und Uhrzeit.");
    }

    @Test
    void folienMitFristWerdenAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, blatt(KalenderArt.FOLIEN,
                DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(22, 0), MO, null)))
                .hasMessage("Folien haben keine Frist.");
    }

    @Test
    void enddatumVorStartdatumWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, fester("A", Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(10, 0), MO, MO.minusDays(1))))
                .hasMessage("Das Enddatum darf nicht vor dem Startdatum liegen.");
    }

    @Test
    void datumVor2000WirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId,
                frist("A", LocalDate.of(1990, 1, 1), LocalTime.of(12, 0))))
                .hasMessage("Das Datum ist ungültig.");
    }

    @Test
    void mischfelderWerdenAbgelehnt() {
        // Fester Termin mit Frist-Feld.
        KalenderEingabe e = new KalenderEingabe(KalenderArt.UEBUNG, "A", null, null, null, Set.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(10, 0), MO, null, null, null, null, null,
                LocalDate.of(2027, 1, 1), null);

        assertThatThrownBy(() -> service.eintragAnlegen(profilId, e)).hasMessageContaining("passen nicht");
    }

    @Test
    void fremdesModulWirdAbgelehnt() {
        Long anderesProfil = studiengangService.profilAnlegen("Mathe", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        Long fremdesModul = modulService.modulAnlegen(anderesProfil, "Analysis", 6, null, null,
                Semesterlage.BEIDE, false, null).id();
        KalenderEingabe e = new KalenderEingabe(KalenderArt.HAUSARBEIT, "A", fremdesModul, null, null, null, null, null,
                null, null, null, null, null, null, LocalDate.of(2027, 2, 15), LocalTime.of(23, 59));

        assertThatThrownBy(() -> service.eintragAnlegen(profilId, e))
                .hasMessage("Das Modul gehört nicht zu diesem Profil.");
    }

    // ---------- Termine im Zeitraum ----------

    @Test
    void festerTerminDiMiUeberZweiWochenErgibtVierTermine() {
        service.eintragAnlegen(profilId, diMi());

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(13));

        assertThat(termine).hasSize(4);
        assertThat(termine.get(0).start()).isEqualTo(LocalDateTime.of(2026, 10, 20, 15, 0));
        assertThat(termine.get(0).ende()).isEqualTo(LocalDateTime.of(2026, 10, 20, 17, 0));
        assertThat(termine.get(0).zeitText()).isEqualTo("15:00–17:00");
        assertThat(termine.get(3).start()).isEqualTo(LocalDateTime.of(2026, 10, 28, 15, 0));
    }

    @Test
    void enddatumBegrenztFesteTermine() {
        service.eintragAnlegen(profilId, fester("A", Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
                LocalTime.of(15, 0), LocalTime.of(17, 0), LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 21)));

        assertThat(service.termineImZeitraum(profilId, MO, MO.plusDays(13))).hasSize(2);
    }

    @Test
    void startdatumBegrenztFesteTermine() {
        service.eintragAnlegen(profilId, fester("A", Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
                LocalTime.of(15, 0), LocalTime.of(17, 0), LocalDate.of(2026, 10, 27), null));

        assertThat(service.termineImZeitraum(profilId, MO, MO.plusDays(13))).hasSize(2);
    }

    @Test
    void uebungsblattMontagBisSonntagDerselbenWoche() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY, LocalTime.of(11, 30),
                DayOfWeek.SUNDAY, LocalTime.of(22, 0), MO, null));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(6));

        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).start()).isEqualTo(LocalDateTime.of(2026, 10, 19, 11, 30));
        assertThat(termine.get(0).ende()).isEqualTo(LocalDateTime.of(2026, 10, 25, 22, 0));
        assertThat(termine.get(0).hatFrist()).isTrue();
    }

    @Test
    void fristVorVerfuegbarWochentagEndetInDerFolgewoche() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.FRIDAY, LocalTime.of(10, 0),
                DayOfWeek.MONDAY, LocalTime.of(12, 0), MO, null));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(6));

        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).start()).isEqualTo(LocalDateTime.of(2026, 10, 23, 10, 0));
        assertThat(termine.get(0).ende()).isEqualTo(LocalDateTime.of(2026, 10, 26, 12, 0));
    }

    @Test
    void folienHabenKeinEndeUndKeineFrist() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.FOLIEN, DayOfWeek.MONDAY, LocalTime.of(11, 30), null,
                null, MO, null));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(6));

        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).ende()).isNull();
        assertThat(termine.get(0).hatFrist()).isFalse();
        assertThat(termine.get(0).zeitText()).isEqualTo("ab 11:30");
    }

    @Test
    void einmaligeFristNurImZeitraumMitDemDatum() {
        service.eintragAnlegen(profilId, frist("Hausarbeit", LocalDate.of(2026, 10, 22), LocalTime.of(23, 59)));

        assertThat(service.termineImZeitraum(profilId, MO, MO.plusDays(6))).hasSize(1);
        assertThat(service.termineImZeitraum(profilId, MO.plusDays(7), MO.plusDays(13))).isEmpty();
        assertThat(service.termineImZeitraum(profilId, MO, MO.plusDays(6)).get(0).zeitText())
                .isEqualTo("Frist 23:59");
    }

    @Test
    void terminAusDerVorwocheRagtInDenZeitraumHinein() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY, LocalTime.of(11, 30),
                DayOfWeek.SUNDAY, LocalTime.of(22, 0), MO, null));

        // Die folgende Woche beginnt am 26.10.; das Blatt der Vorwoche läuft bis Sonntag 25.10.
        List<KalenderTermin> termine = service.termineImZeitraum(profilId, LocalDate.of(2026, 10, 25),
                LocalDate.of(2026, 10, 25));

        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).start().toLocalDate()).isEqualTo(MO);
    }

    @Test
    void termineSindNachStartUndTitelSortiert() {
        service.eintragAnlegen(profilId, frist("B", LocalDate.of(2026, 10, 22), LocalTime.of(12, 0)));
        service.eintragAnlegen(profilId, frist("A", LocalDate.of(2026, 10, 22), LocalTime.of(12, 0)));
        service.eintragAnlegen(profilId, frist("C", LocalDate.of(2026, 10, 21), LocalTime.of(12, 0)));

        List<String> titel = service.termineImZeitraum(profilId, MO, MO.plusDays(6)).stream()
                .map(KalenderTermin::titel).toList();

        assertThat(titel).containsExactly("C", "A", "B");
    }

    // ---------- Tag und heute ----------

    @Test
    void heuteKommtAusDerUhr() {
        assertThat(service.heute()).isEqualTo(LocalDate.of(2026, 10, 15));
    }

    @Test
    void mehrtaegigerEintragErscheintAnAllenTagenDerSpanne() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY, LocalTime.of(8, 0),
                DayOfWeek.SUNDAY, LocalTime.of(23, 59), MO, null));

        for (int tag = 0; tag < 7; tag++) {
            assertThat(service.termineAmTag(profilId, MO.plusDays(tag))).hasSize(1);
        }
        assertThat(service.termineAmTag(profilId, MO.minusDays(1))).isEmpty();
    }

    @Test
    void einmaligeFristErscheintNurAmFaelligkeitstag() {
        service.eintragAnlegen(profilId, frist("Hausarbeit", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        assertThat(service.termineAmTag(profilId, LocalDate.of(2027, 2, 15))).hasSize(1);
        assertThat(service.termineAmTag(profilId, LocalDate.of(2027, 2, 14))).isEmpty();
        assertThat(service.termineAmTag(profilId, LocalDate.of(2027, 2, 16))).isEmpty();
    }

    // ---------- Einmalige Aufgaben (Haken "Wöchentlich" aus) ----------

    private KalenderEingabe einmalig(KalenderArt art, LocalDate verfuegbar, LocalTime verfuegbarUhr, LocalDate frist,
                                     LocalTime fristUhr) {
        return new KalenderEingabe(art, "Aufgabe", null, null, null, null, null, null, null, null, null,
                verfuegbarUhr, null, null, frist, fristUhr, verfuegbar);
    }

    @Test
    void typLeitetSichAusDemHakenAb() {
        // Haken an: Wochentag bei "Verfügbar ab" -> wöchentlich.
        assertThat(blatt(KalenderArt.HAUSARBEIT, DayOfWeek.MONDAY, LocalTime.of(8, 0), null, null, MO, null).typ())
                .isEqualTo(de.studienplaner.model.KalenderTyp.WOECHENTLICHE_AUFGABE);
        // Haken aus: Frist als Datum -> einmalig.
        assertThat(einmalig(KalenderArt.UEBUNGSBLATT, null, null, LocalDate.of(2026, 11, 2), LocalTime.of(23, 59))
                .typ()).isEqualTo(de.studienplaner.model.KalenderTyp.EINMALIGE_FRIST);
        assertThat(fester("A", Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), MO, null).typ())
                .isEqualTo(de.studienplaner.model.KalenderTyp.FESTER_TERMIN);
    }

    @Test
    void einUebungsblattKannEinmaligSein() {
        EintragZeile zeile = service.eintragAnlegen(profilId, einmalig(KalenderArt.UEBUNGSBLATT, null, null,
                LocalDate.of(2026, 11, 2), LocalTime.of(23, 59)));

        assertThat(zeile.typName()).isEqualTo("Einmalige Frist");
        assertThat(zeile.woechentlichText()).isEqualTo("–");
    }

    @Test
    void einmaligeAufgabeUeberZweiWochenErscheintInBeidenWochen() {
        service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT, LocalDate.of(2026, 10, 22),
                LocalTime.of(8, 0), LocalDate.of(2026, 11, 2), LocalTime.of(23, 59)));

        List<KalenderTermin> woche1 = service.termineImZeitraum(profilId, MO, MO.plusDays(6));
        List<KalenderTermin> woche2 = service.termineImZeitraum(profilId, MO.plusWeeks(1), MO.plusWeeks(1).plusDays(6));
        List<KalenderTermin> woche3 = service.termineImZeitraum(profilId, MO.plusWeeks(2), MO.plusWeeks(2).plusDays(6));
        List<KalenderTermin> woche4 = service.termineImZeitraum(profilId, MO.plusWeeks(3), MO.plusWeeks(3).plusDays(6));

        assertThat(woche1).hasSize(1);
        assertThat(woche2).hasSize(1);
        assertThat(woche3).hasSize(1);
        assertThat(woche4).isEmpty();
        assertThat(woche1.get(0).start()).isEqualTo(LocalDateTime.of(2026, 10, 22, 8, 0));
        assertThat(woche1.get(0).ende()).isEqualTo(LocalDateTime.of(2026, 11, 2, 23, 59));
    }

    @Test
    void einmaligeAufgabeMitStartInDerVorwocheErscheintInDerFristWoche() {
        service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT, MO.minusDays(5), LocalTime.of(8, 0),
                MO.plusDays(2), LocalTime.of(12, 0)));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(6));

        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).start().toLocalDate()).isEqualTo(MO.minusDays(5));
    }

    @Test
    void einmaligeAufgabeOhneStartHatStartGleichFrist() {
        service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT, null, null, MO.plusDays(2),
                LocalTime.of(12, 0)));

        KalenderTermin t = service.termineImZeitraum(profilId, MO, MO.plusDays(6)).get(0);

        assertThat(t.start()).isEqualTo(t.ende());
    }

    @Test
    void fristVorVerfuegbarAbWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT,
                LocalDate.of(2026, 11, 2), LocalTime.of(12, 0), LocalDate.of(2026, 11, 2), LocalTime.of(11, 59))))
                .hasMessage("Die Frist darf nicht vor 'Verfügbar ab' liegen.");
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT,
                LocalDate.of(2026, 11, 3), LocalTime.of(8, 0), LocalDate.of(2026, 11, 2), LocalTime.of(23, 59))))
                .hasMessage("Die Frist darf nicht vor 'Verfügbar ab' liegen.");
    }

    @Test
    void verfuegbarAbOhneUhrzeitWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, einmalig(KalenderArt.HAUSARBEIT,
                LocalDate.of(2026, 11, 1), null, LocalDate.of(2026, 11, 2), LocalTime.of(23, 59))))
                .hasMessage("Gib die Uhrzeit für 'Verfügbar ab' an.");
    }

    @Test
    void hakenWechselVonWoechentlichZuEinmaligBleibtMoeglich() {
        Long id = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), MO, null)).id();

        EintragZeile zeile = service.eintragAendern(id, einmalig(KalenderArt.UEBUNGSBLATT, LocalDate.of(2026, 10, 20),
                LocalTime.of(8, 0), LocalDate.of(2026, 10, 30), LocalTime.of(23, 59)));

        assertThat(zeile.typName()).isEqualTo("Einmalige Frist");
        assertThat(zeile.eingabe().verfuegbarWochentag()).isNull();
        assertThat(zeile.eingabe().startdatum()).isNull();
        assertThat(zeile.zeitplanText()).isEqualTo(
                "Verfügbar ab 20.10.2026 08:00, Frist 30.10.2026 23:59");
    }

    // ---------- Zeitplantext ----------

    @Test
    void zeitplanTextFuerAlleDreiTypen() {
        EintragZeile fester = service.eintragAnlegen(profilId, diMi());
        EintragZeile blatt = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), LocalDate.of(2026, 10, 15),
                LocalDate.of(2027, 3, 31)));
        EintragZeile folien = service.eintragAnlegen(profilId, blatt(KalenderArt.FOLIEN, DayOfWeek.MONDAY,
                LocalTime.of(11, 30), null, null, MO, null));
        EintragZeile frist = service.eintragAnlegen(profilId,
                frist("Hausarbeit", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        assertThat(fester.zeitplanText()).isEqualTo("Di, Mi 15:00–17:00, wöchentlich ab 20.10.2026 bis 29.01.2027");
        assertThat(blatt.zeitplanText()).isEqualTo(
                "Verfügbar ab Mo 08:00, Frist So 23:59, wöchentlich ab 15.10.2026 bis 31.03.2027");
        assertThat(folien.zeitplanText()).isEqualTo("Verfügbar ab Mo 11:30, wöchentlich ab 19.10.2026 ohne Ende");
        assertThat(frist.zeitplanText()).isEqualTo("Fällig 15.02.2027 23:59");
    }

    @Test
    void tabellenTexteProTyp() {
        EintragZeile fester = service.eintragAnlegen(profilId, diMi());
        EintragZeile blatt = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), MO, null));
        EintragZeile frist = service.eintragAnlegen(profilId,
                frist("Hausarbeit", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        assertThat(fester.wochentageText()).isEqualTo("Di, Mi");
        assertThat(fester.woechentlichText()).isEqualTo("✓");
        assertThat(fester.uhrzeitText()).isEqualTo("15:00–17:00");
        assertThat(fester.fristText()).isEqualTo("–");
        assertThat(blatt.wochentageText()).isEqualTo("Mo");
        assertThat(blatt.woechentlichText()).isEqualTo("✓");
        assertThat(blatt.uhrzeitText()).isEqualTo("ab 08:00");
        assertThat(blatt.fristText()).isEqualTo("So 23:59");
        assertThat(blatt.bisText()).isEqualTo("–");
        assertThat(frist.wochentageText()).isEqualTo("–");
        assertThat(frist.woechentlichText()).isEqualTo("–");
        assertThat(frist.uhrzeitText()).isEqualTo("23:59");
        assertThat(frist.fristText()).isEqualTo("15.02.2027");
        assertThat(frist.abText()).isEqualTo("–");
    }

    // ---------- Modul und Ort je Art ----------

    private KalenderEingabe mitModulUndOrt(KalenderArt art, Long modulId, String ort) {
        return switch (art.getTyp()) {
            case FESTER_TERMIN -> new KalenderEingabe(art, "T", modulId, null, ort, Set.of(DayOfWeek.MONDAY),
                    LocalTime.of(9, 0), LocalTime.of(10, 0), MO, null, null, null, null, null, null, null);
            case WOECHENTLICHE_AUFGABE -> new KalenderEingabe(art, "T", modulId, null, ort, null, null, null, MO,
                    null, DayOfWeek.MONDAY, LocalTime.of(8, 0), null, null, null, null);
            case EINMALIGE_FRIST -> new KalenderEingabe(art, "T", modulId, null, ort, null, null, null, null,
                    null, null, null, null, null, LocalDate.of(2027, 2, 15), LocalTime.of(23, 59));
        };
    }

    private Long modulId() {
        return modulService.modulAnlegen(profilId, "SE1", 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    @Test
    void modulBeiArbeitSonstigemTerminUndSonstigerFristWirdAbgelehnt() {
        Long modul = modulId();
        for (KalenderArt art : List.of(KalenderArt.ARBEIT, KalenderArt.SONSTIGES_TERMIN,
                KalenderArt.SONSTIGE_FRIST)) {
            assertThatThrownBy(() -> service.eintragAnlegen(profilId, mitModulUndOrt(art, modul, null)))
                    .hasMessage("Dieser Eintrag kann keinem Modul zugeordnet werden.");
        }
    }

    @Test
    void modulBeiVorlesungIstErlaubt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.VORLESUNG, modulId(), null));

        assertThat(zeile.modulName()).isEqualTo("SE1");
    }

    @Test
    void ortBeiUebungsblattFolienUndHausarbeitWirdAbgelehnt() {
        for (KalenderArt art : List.of(KalenderArt.UEBUNGSBLATT, KalenderArt.FOLIEN, KalenderArt.HAUSARBEIT)) {
            assertThatThrownBy(() -> service.eintragAnlegen(profilId, mitModulUndOrt(art, null, "Raum 1")))
                    .hasMessage("Bei dieser Art gibt es keinen Ort.");
        }
    }

    @Test
    void ortBeiSonstigemTerminIstErlaubtUndWirdGespeichert() {
        EintragZeile zeile = service.eintragAnlegen(profilId,
                mitModulUndOrt(KalenderArt.SONSTIGES_TERMIN, null, " Büro "));

        assertThat(zeile.ort()).isEqualTo("Büro");
    }

    @Test
    void neuerArbeitsEintragOhneTaetigkeitWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.ARBEIT, null, "Büro")))
                .hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
        // Auch der Wechsel einer bestehenden Art zu Arbeit braucht eine Job-Profil.
        Long id = service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.SONSTIGES_TERMIN, null, "Büro")).id();
        assertThatThrownBy(() -> service.eintragAendern(id, mitModulUndOrt(KalenderArt.ARBEIT, null, "Büro")))
                .hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
    }

    @Test
    void ortMitEinhunderteinsZeichenWirdAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId,
                mitModulUndOrt(KalenderArt.ARBEIT, null, "o".repeat(101))))
                .hasMessage("Der Ort darf höchstens 100 Zeichen haben.");
    }

    // ---------- Semester ----------

    @Test
    void semesterOptionenImWinterSemester() {
        List<SemesterDatum> semester = service.semesterOptionen(profilId);

        SemesterDatum aktuell = semester.stream().filter(SemesterDatum::aktuell).findFirst().orElseThrow();
        assertThat(aktuell.nummer()).isEqualTo(1);
        assertThat(aktuell.name()).isEqualTo("Semester 1 (WiSe)");
        assertThat(aktuell.start()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(aktuell.ende()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(semester.get(1).name()).isEqualTo("Semester 2 (SoSe)");
        assertThat(semester.get(1).ende()).isEqualTo(LocalDate.of(2027, 9, 30));
        // Regelstudienzeit 6: bis max(6, 2) + 2 = 8
        assertThat(semester).hasSize(8);
    }

    @Test
    void semesterOptionenImSommerSemester() {
        uhr.setzen("2027-05-15T12:00:00Z");

        SemesterDatum aktuell = service.semesterOptionen(profilId).stream().filter(SemesterDatum::aktuell)
                .findFirst().orElseThrow();

        assertThat(aktuell.start()).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(aktuell.ende()).isEqualTo(LocalDate.of(2027, 9, 30));
        assertThat(aktuell.name()).isEqualTo("Semester 1 (SoSe)");
    }

    @Test
    void semesterOptionenMitAktuellemSemesterDreiLiegtSemesterEinsZweiHalbjahreDavor() {
        Long profil3 = studiengangService.profilAnlegen("Mathe", Abschluss.BACHELOR, 3, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();

        List<SemesterDatum> semester = service.semesterOptionen(profil3);

        // Heute (15.10.2026) liegt in Semester 3; Semester 1 begann zwei Halbjahre früher.
        assertThat(semester.get(0).nummer()).isEqualTo(1);
        assertThat(semester.get(0).start()).isEqualTo(LocalDate.of(2025, 10, 1));
        assertThat(semester.get(2).aktuell()).isTrue();
        assertThat(semester.get(2).start()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    @Test
    void semesterFolgenImWinterSemesterWechselnZwischenWiSeUndSoSe() {
        // Heute 15.10.2026 (WiSe), das Profil steht im 6. Semester.
        Long profil6 = studiengangService.profilAnlegen("Sechs", Abschluss.BACHELOR, 6, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();

        List<SemesterDatum> semester = service.semesterOptionen(profil6);

        SemesterDatum aktuell = semester.get(5);
        assertThat(aktuell.aktuell()).isTrue();
        assertThat(aktuell.bezeichnung()).isEqualTo("6 (WiSe)");
        assertThat(aktuell.start()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(semester.get(6).bezeichnung()).isEqualTo("7 (SoSe)");
        assertThat(semester.get(6).start()).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(semester.get(6).ende()).isEqualTo(LocalDate.of(2027, 9, 30));
        assertThat(semester.get(7).bezeichnung()).isEqualTo("8 (WiSe)");
        assertThat(semester.get(7).ende()).isEqualTo(LocalDate.of(2028, 3, 31));
    }

    @Test
    void semesterFolgenImSommerSemesterBeginnenMitSoSe() {
        // Heute 15.05.2027 (SoSe), das Profil steht im 7. Semester: nie fest "WiSe".
        uhr.setzen("2027-05-15T12:00:00Z");
        Long profil7 = studiengangService.profilAnlegen("Sieben", Abschluss.BACHELOR, 7, 180, 6, 0, 4,
                Semesterlage.SOMMER).getId();

        List<SemesterDatum> semester = service.semesterOptionen(profil7);

        SemesterDatum aktuell = semester.stream().filter(SemesterDatum::aktuell).findFirst().orElseThrow();
        assertThat(aktuell.bezeichnung()).isEqualTo("7 (SoSe)");
        assertThat(aktuell.start()).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(aktuell.ende()).isEqualTo(LocalDate.of(2027, 9, 30));
        SemesterDatum naechstes = semester.get(7);
        assertThat(naechstes.bezeichnung()).isEqualTo("8 (WiSe)");
        assertThat(naechstes.start()).isEqualTo(LocalDate.of(2027, 10, 1));
        assertThat(naechstes.ende()).isEqualTo(LocalDate.of(2028, 3, 31));
        assertThat(semester.get(8).bezeichnung()).isEqualTo("9 (SoSe)");
        assertThat(semester.get(8).ende()).isEqualTo(LocalDate.of(2028, 9, 30));
    }

    @Test
    void woechentlichesUebungsblattWirdFuerDenGanzenSichtbarenZeitraumGeladen() {
        // Start Do, Frist Sa, fünf Wochen: Jede Woche hat ihren Termin, auch die Randwochen des Rasters.
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.THURSDAY, LocalTime.of(8, 0),
                DayOfWeek.SATURDAY, LocalTime.of(23, 59), MO, null));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusWeeks(5).minusDays(1));

        assertThat(termine).hasSize(5);
        assertThat(termine).allSatisfy(t -> assertThat(t.start().getDayOfWeek()).isEqualTo(DayOfWeek.THURSDAY));
    }

    // ---------- Art wechseln und Sortierung ----------

    @Test
    void artWechselVonSonstigemTerminZuUebungsblattSetztFelderUndLoeschtAndere() {
        Long id = service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.SONSTIGES_TERMIN, null, "Büro")).id();
        KalenderEingabe neu = blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY, LocalTime.of(8, 0),
                DayOfWeek.SUNDAY, LocalTime.of(23, 59), MO, null);

        EintragZeile zeile = service.eintragAendern(id, neu);

        assertThat(zeile.art()).isEqualTo(KalenderArt.UEBUNGSBLATT);
        assertThat(zeile.ort()).isNull();
        assertThat(zeile.eingabe().wochentage()).isNull();
        assertThat(zeile.eingabe().beginn()).isNull();
        assertThat(zeile.eingabe().verfuegbarWochentag()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(zeile.fristText()).isEqualTo("So 23:59");
    }

    @Test
    void artWechselZurEinmaligenFristLoeschtDenZeitraum() {
        Long id = service.eintragAnlegen(profilId, diMi()).id();

        EintragZeile zeile = service.eintragAendern(id,
                frist("Übung SE1", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        assertThat(zeile.abText()).isEqualTo("–");
        assertThat(zeile.eingabe().startdatum()).isNull();
        assertThat(zeile.eingabe().wochentage()).isNull();
    }

    @Test
    void alleEintraegeSortiertNachTypArtUndTitel() {
        service.eintragAnlegen(profilId, frist("Zebra", LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));
        service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.SONSTIGES_TERMIN, null, null));
        service.eintragAnlegen(profilId, blatt(KalenderArt.FOLIEN, DayOfWeek.MONDAY, LocalTime.of(8, 0), null,
                null, MO, null));
        service.eintragAnlegen(profilId, fester("beta", Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0),
                LocalTime.of(10, 0), MO, null));
        service.eintragAnlegen(profilId, fester("Alpha", Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0),
                LocalTime.of(10, 0), MO, null));

        List<String> reihenfolge = service.alleEintraege(profilId).stream()
                .map(z -> z.artName() + ":" + z.titel()).toList();

        assertThat(reihenfolge).containsExactly("Übung:Alpha", "Übung:beta", "Sonstiger Termin:T", "Folien:Blatt",
                "Hausarbeit:Zebra");
    }

    // ---------- Ändern und Löschen ----------

    @Test
    void eintragAendernUebernimmtDieFelder() {
        Long id = service.eintragAnlegen(profilId, diMi()).id();
        KalenderEingabe neu = fester("Übung SE2", Set.of(DayOfWeek.FRIDAY), LocalTime.of(8, 0),
                LocalTime.of(9, 30), MO, null);

        EintragZeile geaendert = service.eintragAendern(id, neu);

        assertThat(geaendert.titel()).isEqualTo("Übung SE2");
        assertThat(geaendert.zeitplanText()).isEqualTo("Fr 08:00–09:30, wöchentlich ab 19.10.2026 ohne Ende");
        assertThat(service.alleEintraege(profilId)).hasSize(1);
    }

    @Test
    void eintragLoeschenEntferntDenEintrag() {
        Long id = service.eintragAnlegen(profilId, diMi()).id();

        service.eintragLoeschen(id);

        assertThat(service.alleEintraege(profilId)).isEmpty();
    }

    @Test
    void moduleLoeschenLoestNurDenBezug() {
        Long modulId = modulService.modulAnlegen(profilId, "SE1", 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.HAUSARBEIT, "A", modulId, null, null, null,
                null, null, null, null, null, null, null, null, LocalDate.of(2027, 2, 15), LocalTime.of(23, 59)));

        modulService.modulLoeschen(modulId);

        List<EintragZeile> eintraege = service.alleEintraege(profilId);
        assertThat(eintraege).hasSize(1);
        assertThat(eintraege.get(0).modulName()).isNull();
    }

    // ---------- Anstehend und Mein Tag ----------

    private static final LocalDate DO = LocalDate.of(2026, 10, 15); // heute, 12:00 Uhr

    private KalenderEingabe einmalig(String titel, DayOfWeek tag, LocalDate datum, LocalTime beginn, LocalTime ende) {
        return fester(titel, Set.of(tag), beginn, ende, datum, datum);
    }

    @Test
    void anstehendIstSortiertUndLaesstVergangenesWeg() {
        service.eintragAnlegen(profilId, einmalig("Morgens", DayOfWeek.THURSDAY, DO, LocalTime.of(8, 0), LocalTime.of(9, 0)));
        service.eintragAnlegen(profilId, einmalig("Nachmittags", DayOfWeek.THURSDAY, DO, LocalTime.of(14, 0), LocalTime.of(15, 0)));
        service.eintragAnlegen(profilId, einmalig("Freitag", DayOfWeek.FRIDAY, DO.plusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 0)));
        service.eintragAnlegen(profilId, frist("Abgabe", LocalDate.of(2026, 10, 20), LocalTime.of(23, 59)));

        List<TagesZeilen.TagesZeile> liste = service.anstehend(profilId, service.jetzt(), 30, 20);
        // "Morgens" liegt vor der aktuellen Uhrzeit (12:00) und fällt heraus.
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Nachmittags", "Freitag", "Abgabe");
        assertThat(liste.get(0).anstehendText(DO)).isEqualTo("Heute · 14:00");
        assertThat(liste.get(1).anstehendText(DO)).isEqualTo("Morgen · 09:00");
        assertThat(liste.get(2).anstehendText(DO)).isEqualTo("Di 20.10. · bis 23:59");
    }

    @Test
    void anstehendBeachtetLimitUndDreissigTageGrenze() {
        for (int i = 0; i < 5; i++) {
            LocalDate tag = DO.plusDays(1 + i);
            service.eintragAnlegen(profilId, einmalig("T" + i, tag.getDayOfWeek(), tag, LocalTime.of(10, 0), LocalTime.of(11, 0)));
        }
        service.eintragAnlegen(profilId, frist("Zu weit", DO.plusDays(40), LocalTime.of(12, 0)));
        assertThat(service.anstehend(profilId, service.jetzt(), 30, 3)).extracting(TagesZeilen.TagesZeile::titel)
                .containsExactly("T0", "T1", "T2");
        assertThat(service.anstehend(profilId, service.jetzt(), 30, 20)).extracting(TagesZeilen.TagesZeile::titel)
                .doesNotContain("Zu weit").hasSize(5);
    }

    @Test
    void anstehendZeigtStartUndEndeEinerAufgabeAlsEinzelneEintraege() {
        service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, DayOfWeek.MONDAY, LocalTime.of(11, 30),
                DayOfWeek.SUNDAY, LocalTime.of(22, 0), MO, MO.plusDays(6)));
        List<TagesZeilen.TagesZeile> liste = service.anstehend(profilId, service.jetzt(), 30, 20);
        assertThat(liste).hasSize(2);
        assertThat(liste.get(0).zeit()).isEqualTo("ab 11:30");
        assertThat(liste.get(1).zeit()).isEqualTo("bis 22:00");
        assertThat(liste.get(0).anstehendText(DO)).isEqualTo("Mo 19.10. · ab 11:30");
    }

    @Test
    void tagesZeilenSortierenUndZeigenZeitModulOrt() {
        service.eintragAnlegen(profilId, einmalig("Spät", DayOfWeek.FRIDAY, DO.plusDays(1), LocalTime.of(16, 0), LocalTime.of(17, 0)));
        service.eintragAnlegen(profilId, einmalig("Früh", DayOfWeek.FRIDAY, DO.plusDays(1), LocalTime.of(8, 0), LocalTime.of(9, 30)));
        service.eintragAnlegen(profilId, frist("Abgabe", DO.plusDays(1), LocalTime.of(23, 59)));
        List<TagesZeilen.TagesZeile> tag = service.tagesZeilen(profilId, DO.plusDays(1));
        // Die Frist von morgen ist dringend (MORGEN) und steht innerhalb des Tages oben, dann nach Uhrzeit.
        assertThat(tag).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Abgabe", "Früh", "Spät");
        assertThat(tag.get(1).detailText()).isEqualTo("08:00–09:30");
        assertThat(tag.get(0).detailText()).isEqualTo("bis 23:59");
        assertThat(service.tagesZeilen(profilId, DO.plusDays(3))).isEmpty();
    }

    // ---------- Abgeschlossene Module ----------

    private Long bestandenesModul(String name) {
        return modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.BEIDE, true, 2.0).id();
    }

    @Test
    void neuerEintragZuEinemBestandenenModulWirdAbgelehnt() {
        Long bestanden = bestandenesModul("Mathe");

        assertThatThrownBy(() -> service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.VORLESUNG, bestanden, null)))
                .hasMessage("Dieses Modul ist bereits bestanden.");
        // ein offenes Modul ist weiter erlaubt
        assertThat(service.eintragAnlegen(profilId, mitModulUndOrt(KalenderArt.VORLESUNG, modulId(), null)).modulName())
                .isEqualTo("SE1");
    }

    @Test
    void vorhandenerEintragZuEinemBestandenenModulBleibtBearbeitbarAberDasModulLaesstSichNichtWechseln() {
        Long bestanden = bestandenesModul("Mathe");
        Long anderesBestanden = bestandenesModul("Physik");
        Kalendereintrag vorhanden = new Kalendereintrag(studiengangRepository.getReferenceById(profilId),
                KalenderArt.VORLESUNG, "Mathe-Vorlesung");
        vorhanden.setModul(modulRepository.getReferenceById(bestanden));
        vorhanden.setWochentage(Set.of(DayOfWeek.MONDAY));
        vorhanden.setBeginn(LocalTime.of(9, 0));
        vorhanden.setEnde(LocalTime.of(10, 0));
        vorhanden.setStartdatum(MO);
        Long id = eintragRepository.save(vorhanden).getId();

        // Titel ändern, Modul bleibt: erlaubt
        KalenderEingabe gleichesModul = new KalenderEingabe(KalenderArt.VORLESUNG, "Mathe 2", bestanden, null, null,
                Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), MO, null, null, null, null, null, null,
                null);
        assertThat(service.eintragAendern(id, gleichesModul).titel()).isEqualTo("Mathe 2");
        // auf ein anderes bestandenes Modul wechseln: abgelehnt
        KalenderEingabe anderes = new KalenderEingabe(KalenderArt.VORLESUNG, "Mathe 2", anderesBestanden, null, null,
                Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), MO, null, null, null, null, null, null,
                null);
        assertThatThrownBy(() -> service.eintragAendern(id, anderes)).hasMessage("Dieses Modul ist bereits bestanden.");
    }
}
