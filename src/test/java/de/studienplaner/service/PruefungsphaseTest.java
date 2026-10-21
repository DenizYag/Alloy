package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Prüfungsphase = 2,5 Monate vor Semesterende bis Semesterende (WiSe 15.01.-31.03., SoSe 15.07.-30.09.).
 * Heute ist der 10.02.2027, das aktuelle Fachsemester 1 ist das WiSe 2026/27.
 */
@DataJpaTest
@Import({KlausurService.class, KalenderService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, PruefungsphaseTest.FesteUhr.class})
class PruefungsphaseTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 2, 10);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KlausurService klausurService;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private Long modul(String name) {
        return modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    private Long versuch(Long modulId, int semester) {
        modulService.einplanen(modulId, semester);
        entityManager.flush();
        return modulService.versuche(modulId).stream().filter(v -> v.semester() == semester).findFirst()
                .orElseThrow().id();
    }

    // ---------- reine Rechnung ----------

    @Test
    void phaseWinterUndSommer() {
        SemesterDatum.Pruefungsphase wise = SemesterDatum.pruefungsphase(1, 1, HEUTE);
        assertThat(wise.von()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(wise.bis()).isEqualTo(LocalDate.of(2027, 3, 31));
        SemesterDatum.Pruefungsphase sose = SemesterDatum.pruefungsphase(2, 1, HEUTE);
        assertThat(sose.von()).isEqualTo(LocalDate.of(2027, 7, 15));
        assertThat(sose.bis()).isEqualTo(LocalDate.of(2027, 9, 30));
        // Semester 3 = WiSe 2027/28: die Phase liegt im Januar bis März 2028.
        SemesterDatum.Pruefungsphase wise3 = SemesterDatum.pruefungsphase(3, 1, HEUTE);
        assertThat(wise3.text()).isEqualTo("15.01.2028 – 31.03.2028");
        assertThat(wise3.kurz()).isEqualTo("15.01.–31.03.2028");
    }

    @Test
    void beideGrenzenGehoerenZurPhase() {
        SemesterDatum.Pruefungsphase p = SemesterDatum.pruefungsphase(1, 1, HEUTE);
        assertThat(p.enthaelt(LocalDate.of(2027, 1, 15))).isTrue();
        assertThat(p.enthaelt(LocalDate.of(2027, 3, 31))).isTrue();
        assertThat(p.enthaelt(LocalDate.of(2027, 1, 14))).isFalse();
        assertThat(p.enthaelt(LocalDate.of(2027, 4, 1))).isFalse();
        assertThat(p.enthaelt(null)).isFalse();
    }

    @Test
    void imSommerIstDasAktuelleSemesterDasSommersemester() {
        LocalDate mai = LocalDate.of(2027, 5, 1);
        assertThat(SemesterDatum.pruefungsphase(2, 2, mai).text()).isEqualTo("15.07.2027 – 30.09.2027");
        assertThat(SemesterDatum.pruefungsphase(3, 2, mai).text()).isEqualTo("15.01.2028 – 31.03.2028");
    }

    // ---------- Service ----------

    @Test
    void ersterUndLetzterTagSindErlaubt() {
        Long v = versuch(modul("Mathe"), 1);
        klausurService.terminSetzen(v, LocalDate.of(2027, 1, 15), null, null);
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 31), null, null);
        assertThat(modulService.versuchDetail(v).versuch().datum()).isEqualTo(LocalDate.of(2027, 3, 31));
    }

    @Test
    void einTagDavorUndDanachWirdAbgelehnt() {
        Long v = versuch(modul("Mathe"), 1);
        assertThatThrownBy(() -> klausurService.terminSetzen(v, LocalDate.of(2027, 1, 14), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Datum liegt nicht in der Prüfungsphase (15.01.2027 – 31.03.2027). Wähle ein anderes Datum.");
        assertThatThrownBy(() -> klausurService.terminSetzen(v, LocalDate.of(2027, 4, 1), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prüfungsphase (15.01.2027");
        assertThat(modulService.versuchDetail(v).versuch().datum()).isNull();
    }

    @Test
    void semester6MitDatumMorgenWirdAbgelehnt() {
        Long v = versuch(modul("Mathe"), 6);
        assertThatThrownBy(() -> klausurService.terminSetzen(v, HEUTE.plusDays(1), LocalTime.of(9, 0), "A1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Datum liegt nicht in der Prüfungsphase (15.07.2029 – 30.09.2029). Wähle ein anderes Datum.");
        assertThat(modulService.versuchDetail(v).versuch().datum()).isNull();
        assertThat(modulService.versuchDetail(v).versuch().ort()).isNull();
    }

    @Test
    void ohneSemesterKeinDatum() {
        Long modulId = modul("Mathe");
        modulService.fehlversuchNachtragen(modulId, null, null);
        entityManager.flush();
        Long v = modulService.versuche(modulId).get(0).id();
        assertThat(modulService.versuche(modulId).get(0).semester()).isNull();
        assertThatThrownBy(() -> klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Ohne Semester");
        // Termin entfernen (alles leer) bleibt erlaubt.
        klausurService.terminSetzen(v, null, null, null);
    }

    @Test
    void einplanenPrueftDieDatumsphaseUndSpeichertNichts() {
        Long modulId = modul("Mathe");
        assertThatThrownBy(() -> modulService.einplanen(modulId, 2, 1, LocalDate.of(2027, 3, 1), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prüfungsphase (15.07.2027 – 30.09.2027)");
        assertThat(modulService.versuche(modulId)).isEmpty();
        modulService.einplanen(modulId, 2, 1, LocalDate.of(2027, 7, 15), null, null);
        assertThat(modulService.versuche(modulId)).hasSize(1);
    }

    @Test
    void altesDatumAusserhalbBleibtErhaltenUndBekommtEinenHinweis() {
        Long modulId = modul("Mathe");
        Long v = versuch(modulId, 1);
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), LocalTime.of(9, 0), null);
        // Verschieben in Semester 2 prüft das Datum nicht: Es bleibt unverändert stehen.
        modulService.planungVerschieben(modulId, 1, 2);
        entityManager.flush();
        assertThat(modulService.versuchDetail(v).versuch().datum()).isEqualTo(LocalDate.of(2027, 3, 1));

        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(1);
        assertThat(zeilen.get(0).warnungen()).contains(
                "Das Datum liegt nicht in der Prüfungsphase (15.07.–30.09.2027). Wähle ein anderes Datum.");
        // Das alte Datum bleibt unverändert: Uhrzeit und Ort sind trotzdem änderbar (keine Sackgasse).
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), LocalTime.of(10, 30), "H2");
        assertThat(modulService.versuchDetail(v).versuch().uhrzeit()).isEqualTo(LocalTime.of(10, 30));
        // Ein NEUES Datum muss in der Prüfungsphase liegen (die Meldung nennt den Ausweg).
        assertThatThrownBy(() -> klausurService.terminSetzen(v, LocalDate.of(2027, 3, 2), null, null))
                .hasMessageContaining("Wähle ein anderes Datum");
        klausurService.terminSetzen(v, LocalDate.of(2027, 8, 1), null, null);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .noneMatch(w -> w.startsWith("Das Datum liegt nicht"));
    }

    @Test
    void datumLeerenLeertUhrzeitUndOrt() {
        Long v = versuch(modul("Mathe"), 1);
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), LocalTime.of(9, 0), "A1");
        klausurService.terminSetzen(v, null, null, null);
        VersuchZeile z = modulService.versuchDetail(v).versuch();
        assertThat(z.datum()).isNull();
        assertThat(z.uhrzeit()).isNull();
        assertThat(z.ort()).isNull();
    }

    // ---------- Versuch löschen aus der Klausurübersicht ----------

    @Test
    void versuchOhneDatumWirdGeloescht() {
        Long modulId = modul("Mathe");
        Long v = versuch(modulId, 1);
        assertThat(klausurService.klausurUebersicht(profilId, false)).hasSize(1);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).datum()).isNull();

        modulService.versuchLoeschen(v);
        entityManager.flush();
        assertThat(modulService.versuche(modulId)).isEmpty();
        assertThat(klausurService.klausurUebersicht(profilId, false)).isEmpty();
    }
}
