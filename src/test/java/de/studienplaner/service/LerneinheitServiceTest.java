package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Lerneinheit (Lauf C1) im KalenderService mit Test-Datenbank: Einzeltermin mit Modul, Standardname, Abhaken wie beim Übungsblatt.
 * Jetzt ist Donnerstag, der 15.10.2026, 12:00 Uhr (UTC).
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KalenderServiceTest.Uhr.class})
class LerneinheitServiceTest {

    private static final LocalDate DO = LocalDate.of(2026, 10, 15);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private KalenderService service;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private Long mitKuerzel;
    private Long ohneKuerzel;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mitKuerzel = modulService.modulAnlegen(profilId, new ModulEingabe("Analysis", 6, null, null, Semesterlage.UNBEKANNT, false,
                null, null, null, new ModulInfo("MA-1", null, null, null, null, null, null, null, null, null, null), null)).id();
        ohneKuerzel = modulService.modulAnlegen(profilId, "Algebra", 6, null, null, Semesterlage.UNBEKANNT, false, null).id();
    }

    private KalenderEingabe lerneinheit(String titel, Long modul, LocalDate tag, LocalTime von, LocalTime bis) {
        return new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, "Kapitel 3", null, Set.of(tag.getDayOfWeek()), von, bis, tag,
                tag, null, null, null, null, null, null);
    }

    @Test
    void eineLerneinheitIstEinEinzeltermitMitModulDatumUhrzeitUndNotiz() {
        EintragZeile zeile = service.eintragAnlegen(profilId, lerneinheit("Kapitel lesen", mitKuerzel, DO, LocalTime.of(9, 0),
                LocalTime.of(10, 30)));

        assertThat(zeile.art()).isEqualTo(KalenderArt.LERNEINHEIT);
        assertThat(zeile.titel()).isEqualTo("Kapitel lesen");
        List<KalenderTermin> termine = service.termineImZeitraum(profilId, DO, DO);
        assertThat(termine).hasSize(1);
        KalenderTermin t = termine.get(0);
        assertThat(t.start()).isEqualTo(DO.atTime(9, 0));
        assertThat(t.ende()).isEqualTo(DO.atTime(10, 30));
        assertThat(t.modulName()).isEqualTo("Analysis");
        assertThat(t.hatErledigtHaken()).isTrue();
        assertThat(service.istSerie(zeile.id())).isFalse();
    }

    @Test
    void ohneTitelHeisstSieLerneinheitMitKuerzelSonstMitModulname() {
        assertThat(service.eintragAnlegen(profilId, lerneinheit("", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))).titel())
                .isEqualTo("Lerneinheit MA-1");
        assertThat(service.eintragAnlegen(profilId, lerneinheit(null, ohneKuerzel, DO, LocalTime.of(11, 0), LocalTime.of(12, 0))).titel())
                .isEqualTo("Lerneinheit Algebra");
        // beim Ändern gilt dasselbe
        EintragZeile zeile = service.eintragAnlegen(profilId, lerneinheit("Eigener Name", mitKuerzel, DO, LocalTime.of(13, 0),
                LocalTime.of(14, 0)));
        assertThat(service.eintragAendern(zeile.id(), lerneinheit("  ", ohneKuerzel, DO, LocalTime.of(13, 0), LocalTime.of(14, 0))).titel())
                .isEqualTo("Lerneinheit Algebra");
    }

    @Test
    void ohneModulOderMitMehrerenTagenWirdSieAbgelehnt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, lerneinheit("Lernen", null, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))))
                .hasMessage(LernplanText.MODUL_FEHLT);
        KalenderEingabe mehrere = new KalenderEingabe(KalenderArt.LERNEINHEIT, "Lernen", mitKuerzel, null, null,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), DO, DO, null, null, null, null,
                null, null);
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, mehrere)).hasMessage(LernplanText.EIN_TAG);
        KalenderEingabe serie = lerneinheit("Lernen", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0));
        KalenderEingabe bis = new KalenderEingabe(KalenderArt.LERNEINHEIT, "Lernen", mitKuerzel, null, null, serie.wochentage(),
                serie.beginn(), serie.ende(), DO, DO.plusWeeks(4), null, null, null, null, null, null);
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, bis)).hasMessage(LernplanText.EIN_TAG);
        KalenderEingabe falscherTag = new KalenderEingabe(KalenderArt.LERNEINHEIT, "Lernen", mitKuerzel, null, null,
                Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), DO, DO, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, falscherTag)).hasMessage(LernplanText.EIN_TAG);
        // ein Ort ist nicht erlaubt (wie bei der Aufgabe)
        KalenderEingabe mitOrt = new KalenderEingabe(KalenderArt.LERNEINHEIT, "Lernen", mitKuerzel, null, "H1", serie.wochentage(),
                serie.beginn(), serie.ende(), DO, DO, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, mitOrt)).hasMessage("Bei dieser Art gibt es keinen Ort.");
    }

    @Test
    void sieLaesstSichWieEinUebungsblattAbhakenUndWiederOeffnen() {
        Long id = service.eintragAnlegen(profilId, lerneinheit("Lernen", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))).id();

        service.erledigtSetzen(id, DO.atTime(9, 0), true);
        service.erledigtSetzen(id, DO.atTime(9, 0), true); // idempotent
        assertThat(service.erledigteVorkommen(id)).containsExactly(DO.atTime(9, 0));
        assertThat(service.termineImZeitraum(profilId, DO, DO).get(0).abgehakt()).isTrue();

        service.erledigtSetzen(id, DO.atTime(9, 0), false);
        assertThat(service.erledigteVorkommen(id)).isEmpty();
        assertThat(service.termineImZeitraum(profilId, DO, DO).get(0).abgehakt()).isFalse();
        assertThatThrownBy(() -> service.erledigtSetzen(id, DO.atTime(10, 0), true)).hasMessage("Dieses Vorkommen gibt es nicht.");
    }

    @Test
    void andereFesteTermineLassenSichWeiterhinNichtAbhaken() {
        Long vorlesung = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.VORLESUNG, "Vorlesung", null, null, null,
                Set.of(DayOfWeek.THURSDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), DO, null, null, null, null, null, null, null)).id();
        assertThatThrownBy(() -> service.erledigtSetzen(vorlesung, DO.atTime(9, 0), true))
                .hasMessage("Nur Aufgaben, Fristen und Lerneinheiten lassen sich abhaken.");
        assertThat(service.termineImZeitraum(profilId, DO, DO).get(0).hatErledigtHaken()).isFalse();
    }

    @Test
    void verschobeneLerneinheitBehaeltIhrenHakenAmUrsprung() {
        Long id = service.eintragAnlegen(profilId, lerneinheit("Lernen", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))).id();
        service.vorkommenVerschieben(id, DO, DO.plusDays(2));
        service.erledigtSetzen(id, DO.atTime(9, 0), true);

        KalenderTermin t = service.termineImZeitraum(profilId, DO, DO.plusDays(3)).get(0);
        assertThat(t.start().toLocalDate()).isEqualTo(DO.plusDays(2));
        assertThat(t.abgehakt()).isTrue();
    }

    @Test
    void einAenderndesNotizOderTitelBehaeltDenHakenEineAndereUhrzeitVerwirftIhn() {
        Long id = service.eintragAnlegen(profilId, lerneinheit("Lernen", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))).id();
        service.erledigtSetzen(id, DO.atTime(9, 0), true);

        service.eintragAendern(id, lerneinheit("Anderer Name", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 30)));
        assertThat(service.erledigteVorkommen(id)).as("Name und Ende ändern den Beginn nicht").containsExactly(DO.atTime(9, 0));

        service.eintragAendern(id, lerneinheit("Anderer Name", mitKuerzel, DO, LocalTime.of(14, 0), LocalTime.of(15, 0)));
        assertThat(service.erledigteVorkommen(id)).as("ein neuer Beginn ist ein neues Vorkommen").isEmpty();
    }

    @Test
    void loeschenEntferntDieLerneinheitMitIhremHaken() {
        Long id = service.eintragAnlegen(profilId, lerneinheit("Lernen", mitKuerzel, DO, LocalTime.of(9, 0), LocalTime.of(10, 0))).id();
        service.erledigtSetzen(id, DO.atTime(9, 0), true);

        service.eintragLoeschen(id);

        assertThat(service.termineImZeitraum(profilId, DO, DO)).isEmpty();
        assertThat(service.erledigteVorkommen(id)).isEmpty();
    }
}
