package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EinsatzAbweichungRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ausnahmen einzelner Tage gelten für ALLE wiederholenden Einträge (feste Termine und wöchentliche Aufgaben, nicht nur
 * Arbeit): anderer Titel, andere Uhrzeiten, oder das Vorkommen entfällt. Der 19.10.2026 ist ein Montag.
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KalenderServiceTest.Uhr.class})
class SerienAusnahmenTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);
    private static final LocalDate DI = LocalDate.of(2026, 10, 20);
    private static final LocalDate MI = LocalDate.of(2026, 10, 21);
    private static final LocalDate DI_2 = LocalDate.of(2026, 10, 27);
    private static final LocalDate MO_2 = LocalDate.of(2026, 10, 26);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private KalenderService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinsatzAbweichungRepository abweichungRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    /** Übung Di und Mi, 15 bis 17 Uhr, vom 20.10. bis 11.11. */
    private KalenderEingabe uebung(String titel) {
        return new KalenderEingabe(KalenderArt.UEBUNG, titel, null, "Kommentar", "Raum 1",
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), LocalTime.of(15, 0), LocalTime.of(17, 0), DI,
                LocalDate.of(2026, 11, 11), null, null, null, null, null, null);
    }

    /** Übungsblatt jeden Montag ab 08:00, Frist Sonntag 23:59, vom 19.10. bis 9.11. */
    private KalenderEingabe blatt(String titel) {
        return new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, null, null, null, null, null, null, MO,
                LocalDate.of(2026, 11, 9), DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59),
                null, null);
    }

    private KalenderTermin einziger(Long id, LocalDate tag) {
        return service.termineAmTag(profilId, tag).stream().filter(t -> t.eintragId().equals(id)
                && t.start().toLocalDate().equals(tag)).findFirst().orElseThrow();
    }

    // ---------- Termin (fester Termin) ----------

    @Test
    void ausnahmeFuerEinenTerminAendertNurDiesenTag() {
        Long id = service.eintragAnlegen(profilId, uebung("Übung SE1")).id();

        service.abweichungSetzen(id, DI, new VorkommenZusammenbau.Werte("Übung SE1", LocalTime.of(10, 0),
                LocalTime.of(12, 0), "Raum 2", "Kommentar"));

        KalenderTermin geaendert = einziger(id, DI);
        assertThat(geaendert.start()).isEqualTo(LocalDateTime.of(DI, LocalTime.of(10, 0)));
        assertThat(geaendert.ende()).isEqualTo(LocalDateTime.of(DI, LocalTime.of(12, 0)));
        assertThat(geaendert.ort()).isEqualTo("Raum 2");
        // alle anderen Tage unverändert
        for (LocalDate tag : List.of(MI, DI_2)) {
            KalenderTermin t = einziger(id, tag);
            assertThat(t.start().toLocalTime()).as(tag.toString()).isEqualTo(LocalTime.of(15, 0));
            assertThat(t.ort()).isEqualTo("Raum 1");
        }
        assertThat(service.istSerie(id)).isTrue();
    }

    @Test
    void serieAendernLaesstAusnahmenBestehen() {
        Long id = service.eintragAnlegen(profilId, uebung("Übung SE1")).id();
        service.abweichungSetzen(id, DI, new VorkommenZusammenbau.Werte("Übung SE1", LocalTime.of(10, 0),
                LocalTime.of(12, 0), "Raum 1", "Kommentar"));
        service.entfaelltSetzen(id, MI, true);

        // neue Serie: anderer Titel und andere Zeiten für alle
        service.eintragAendern(id, new KalenderEingabe(KalenderArt.UEBUNG, "Übung SE2", null, "Kommentar", "Raum 1",
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), LocalTime.of(16, 0), LocalTime.of(18, 0), DI,
                LocalDate.of(2026, 11, 11), null, null, null, null, null, null));

        assertThat(einziger(id, DI_2).titel()).isEqualTo("Übung SE2");
        assertThat(einziger(id, DI_2).start().toLocalTime()).isEqualTo(LocalTime.of(16, 0));
        // die Ausnahme bleibt: Beginn 10:00 gilt weiter, das Ende folgt der neuen Serie (der Wert 12:00 stand in der Ausnahme)
        assertThat(einziger(id, DI).start().toLocalTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(einziger(id, DI).titel()).isEqualTo("Übung SE2");
        // und der entfallene Tag bleibt entfallen
        assertThat(service.entfaellt(id, MI)).isTrue();
        assertThat(service.termineAmTag(profilId, MI)).noneMatch(t -> t.eintragId().equals(id));
    }

    @Test
    void entfaelltBlendetNurEinVorkommenAus() {
        Long id = service.eintragAnlegen(profilId, uebung("Übung SE1")).id();

        service.entfaelltSetzen(id, DI, true);

        assertThat(service.termineAmTag(profilId, DI)).noneMatch(t -> t.eintragId().equals(id));
        assertThat(einziger(id, MI)).isNotNull();
        assertThat(einziger(id, DI_2)).isNotNull();
        assertThat(service.termineImZeitraum(profilId, DI, LocalDate.of(2026, 11, 11)).stream()
                .filter(t -> t.eintragId().equals(id))).hasSize(7); // 8 Tage (Di und Mi, vier Wochen) minus der entfallene

        // zurückholen
        service.entfaelltSetzen(id, DI, false);
        assertThat(einziger(id, DI)).isNotNull();
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
    }

    @Test
    void entfaelltUndAusnahmeAmSelbenTagVertragenSich() {
        Long id = service.eintragAnlegen(profilId, uebung("Übung SE1")).id();
        service.abweichungSetzen(id, DI, new VorkommenZusammenbau.Werte("Sonderübung", LocalTime.of(15, 0),
                LocalTime.of(17, 0), "Raum 1", "Kommentar"));
        service.entfaelltSetzen(id, DI, true);
        // die Ausnahme bleibt erhalten, auch wenn das Vorkommen zurückgeholt wird
        service.entfaelltSetzen(id, DI, false);

        assertThat(einziger(id, DI).titel()).isEqualTo("Sonderübung");
    }

    @Test
    void loeschenDerSerieRaeumtAlleAusnahmenAuf() {
        Long id = service.eintragAnlegen(profilId, uebung("Übung SE1")).id();
        service.abweichungSetzen(id, DI, new VorkommenZusammenbau.Werte("X", LocalTime.of(15, 0), LocalTime.of(17, 0),
                "Raum 1", "Kommentar"));
        service.entfaelltSetzen(id, MI, true);
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(2);

        service.eintragLoeschen(id);

        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
        assertThat(service.alleEintraege(profilId)).isEmpty();
    }

    // ---------- Aufgabe (wöchentlich, mit Frist) ----------

    @Test
    void ausnahmeFuerEineAufgabeAendertNurDiesesVorkommen() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt")).id();

        service.abweichungSetzen(id, MO_2, new VorkommenZusammenbau.Werte("Blatt Sonder", LocalTime.of(10, 0),
                LocalTime.of(18, 0), null, null));

        KalenderTermin geaendert = einziger(id, MO_2);
        assertThat(geaendert.titel()).isEqualTo("Blatt Sonder");
        assertThat(geaendert.start()).isEqualTo(LocalDateTime.of(MO_2, LocalTime.of(10, 0)));
        // Frist am Sonntag danach, jetzt um 18:00
        assertThat(geaendert.ende()).isEqualTo(LocalDateTime.of(LocalDate.of(2026, 11, 1), LocalTime.of(18, 0)));
        KalenderTermin normal = einziger(id, MO);
        assertThat(normal.titel()).isEqualTo("Blatt");
        assertThat(normal.start().toLocalTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(normal.ende().toLocalTime()).isEqualTo(LocalTime.of(23, 59));
    }

    @Test
    void ausnahmeEinerAufgabeWirdGeprueft() {
        Long ohneFrist = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.FOLIEN, "Folien", null, null,
                null, null, null, null, MO, LocalDate.of(2026, 11, 9), DayOfWeek.MONDAY, LocalTime.of(8, 0), null, null,
                null, null)).id();

        assertThatThrownBy(() -> service.abweichungSetzen(ohneFrist, MO, new VorkommenZusammenbau.Werte("Folien",
                LocalTime.of(9, 0), LocalTime.of(18, 0), null, null))).hasMessage("Diese Aufgabe hat keine Frist.");
        assertThatThrownBy(() -> service.abweichungSetzen(ohneFrist, MO, new VorkommenZusammenbau.Werte("Folien", null,
                null, null, null))).hasMessage("Gib die Uhrzeit für 'Verfügbar ab' an.");
        assertThatThrownBy(() -> service.abweichungSetzen(ohneFrist, DI, new VorkommenZusammenbau.Werte("Folien",
                LocalTime.of(9, 0), null, null, null))).hasMessage("Dieses Vorkommen gibt es nicht.");
    }

    @Test
    void entfaelltBeiEinerAufgabeBlendetNurDiesesVorkommenAus() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt")).id();

        service.entfaelltSetzen(id, MO_2, true);

        assertThat(service.termineImZeitraum(profilId, MO, LocalDate.of(2026, 11, 9)).stream()
                .filter(t -> t.eintragId().equals(id)).map(t -> t.start().toLocalDate()))
                .containsExactly(MO, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 9));
    }

    @Test
    void erledigtMarkierungFaelltWegWennDieAusnahmeDenBeginnVerschiebt() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt")).id();
        service.erledigtSetzen(id, LocalDateTime.of(MO_2, LocalTime.of(8, 0)), true);
        service.erledigtSetzen(id, LocalDateTime.of(MO, LocalTime.of(8, 0)), true);

        service.abweichungSetzen(id, MO_2, new VorkommenZusammenbau.Werte("Blatt", LocalTime.of(10, 0),
                LocalTime.of(23, 59), null, null));

        // Das verschobene Vorkommen ist ein neues und wieder offen; das andere bleibt abgehakt.
        assertThat(service.erledigteVorkommen(id)).containsExactly(LocalDateTime.of(MO, LocalTime.of(8, 0)));
    }

    @Test
    void einmaligeFristenUndArbeitHabenKeinEntfaellt() {
        Long frist = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.HAUSARBEIT, "Arbeit schreiben",
                null, null, null, null, null, null, null, null, null, null, null, null, MO, LocalTime.of(23, 59))).id();

        assertThat(service.istSerie(frist)).isFalse();
        assertThatThrownBy(() -> service.entfaelltSetzen(frist, MO, true))
                .hasMessage("Nur bei wiederholenden Einträgen kann ein einzelner Tag entfallen.");
        assertThatThrownBy(() -> service.abweichungSetzen(frist, MO, new VorkommenZusammenbau.Werte("x", null, null,
                null, null))).hasMessage("Nur bei wiederholenden Einträgen lässt sich ein einzelner Tag ändern.");
    }

    @Test
    void einEinzelnerTerminIstKeineSerie() {
        Long einzeln = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.VORLESUNG, "Einmal", null, null,
                null, Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), MO, MO, null, null, null, null,
                null, null)).id();

        assertThat(service.istSerie(einzeln)).isFalse();
    }
}
