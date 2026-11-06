package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Messung (erfundene Daten, Speicher-Datenbank) zum Verschieben beim Lagenwechsel: Was passiert mit Versuchen, Ergebnis, Note und
 * Versuchsnummer, was mit dem Datum, und wie sieht es danach in der Klausurübersicht aus. Fester Tag: 15.10.2026 (Wintersemester 2026/27).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, ModulbereichService.class, FehlversuchService.class, ModulService.class, StatistikService.class,
        KlausurService.class, LagenMessungTest.FesteUhr.class})
class LagenMessungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulRepository modulRepository;

    @AfterEach
    void aufraeumen() {
        service.alleProfile().forEach(p -> service.profilLoeschen(p.getId()));
    }

    private Long profil(int aktuell) {
        return service.profilAnlegen("Messung", Abschluss.BACHELOR, aktuell, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static ProfilEingabe sommer(int aktuell) {
        return new ProfilEingabe("Messung", Abschluss.BACHELOR, aktuell, 180, 6, 0, 4, Semesterlage.SOMMER, null);
    }

    private Long soSeModul(Long profilId, String name, int... semester) {
        Long id = modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.SOMMER, false, null).id();
        for (int s : semester) {
            modulService.einplanen(id, s);
        }
        return id;
    }

    /** Die Zahlen eines Versuchs: Semester, Ergebnis, Note, Nummer im Modul, Fehlversuche des Moduls. */
    private record Zahlen(Integer semester, Versuchsergebnis ergebnis, Double note, int nummer, int fehlversuche) { }

    private Zahlen zahlen(Long versuchId) {
        VersuchDetail d = modulService.versuchDetail(versuchId);
        return new Zahlen(d.versuch().semester(), d.versuch().ergebnis(), d.versuch().note(), d.nummer(), d.modul().fehlversuche());
    }

    private List<Long> versuchIds(Long modulId) {
        return modulService.versuche(modulId).stream().map(VersuchZeile::id).toList();
    }

    // ---------- a) ein Versuch je Semester, nichts dupliziert ----------

    @Test
    void einModulMitZweiGeplantenVersuchenHatZweiSemesterUndNachDemVerschiebenGenauSoVieleVersuche() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Statistik", 2, 4);
        List<Long> vorher = versuchIds(modulId);
        assertThat(modulService.alleModule(id).get(0).geplanteSemester()).containsExactly(2, 4);

        service.profilAendernMitVerschieben(id, sommer(2));

        assertThat(versuchIds(modulId)).as("dieselben zwei Versuche, keiner dupliziert").containsExactlyElementsOf(vorher);
        assertThat(modulService.alleModule(id)).as("ein Modul im Profil").hasSize(1);
        assertThat(modulService.alleModule(id).get(0).geplanteSemester()).containsExactly(3, 5);
    }

    @Test
    void zweiTermineImSelbenSemesterStehenInDerSemesterSpalteZweimalDasSelbeSemester() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Statistik", 2);
        modulService.einplanen(modulId, 2, 2);
        assertThat(modulService.alleModule(id).get(0).geplanteSemester()).containsExactly(2, 2);
    }

    // ---------- b) Datum ----------

    @Test
    void dasDatumBleibtWeilDasNeueSemesterDieselbePruefungsphaseHat() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Statistik");
        LocalDate datum = SemesterDatum.pruefungsphase(2, 1, HEUTE).von();
        modulService.einplanen(modulId, 2, 1, datum, LocalTime.of(9, 0), null);

        // Mit der neuen Lage heißt das heutige Semester 2; der Versuch rückt von S2 nach S3. Das ist derselbe Kalenderzeitraum:
        assertThat(SemesterDatum.pruefungsphase(3, 2, HEUTE)).isEqualTo(SemesterDatum.pruefungsphase(2, 1, HEUTE));
        assertThat(SemesterDatum.pruefungsphase(3, 2, HEUTE).enthaelt(datum)).isTrue();
        assertThat(service.lagenwechselPlan(id, Semesterlage.SOMMER, 2).eintraege().get(0).datumFaelltWeg()).isFalse();

        service.profilAendernMitVerschieben(id, sommer(2));
        VersuchZeile v = modulService.versuche(modulId).get(0);
        assertThat(v.semester()).isEqualTo(3);
        assertThat(v.datum()).as("das Datum liegt in der Prüfungsphase von S3 und bleibt").isEqualTo(datum);
        assertThat(v.uhrzeit()).isEqualTo(LocalTime.of(9, 0));
    }

    // ---------- c) Ergebnis, Note, Versuchsnummer ----------

    @Test
    void einBestandenerVersuchRuecktMitNoteUndNummer() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Statistik", 2);
        Long versuch = versuchIds(modulId).get(0);
        modulService.ergebnisAendern(versuch, Versuchsergebnis.BESTANDEN, 2.0);
        assertThat(zahlen(versuch)).isEqualTo(new Zahlen(2, Versuchsergebnis.BESTANDEN, 2.0, 1, 0));

        service.profilAendernMitVerschieben(id, sommer(2));

        assertThat(zahlen(versuch)).isEqualTo(new Zahlen(3, Versuchsergebnis.BESTANDEN, 2.0, 1, 0));
    }

    @Test
    void einBestandenerVersuchWirdAnerkanntMitNoteUndNummer() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Spaet", 20);
        Long versuch = versuchIds(modulId).get(0);
        modulService.ergebnisAendern(versuch, Versuchsergebnis.BESTANDEN, 1.7);
        assertThat(zahlen(versuch)).isEqualTo(new Zahlen(20, Versuchsergebnis.BESTANDEN, 1.7, 1, 0));

        service.profilAendernMitVerschieben(id, sommer(2));

        assertThat(zahlen(versuch)).isEqualTo(new Zahlen(null, Versuchsergebnis.BESTANDEN, 1.7, 1, 0));
    }

    @Test
    void einNichtBestandenerVersuchBekommtSemesterFehltUndZaehltWeiter() {
        Long id = profil(1);
        Long modulId = soSeModul(id, "Statistik", 2, 4);
        List<Long> versuche = versuchIds(modulId);
        modulService.ergebnisAendern(versuche.get(0), Versuchsergebnis.NICHT_BESTANDEN, null);
        assertThat(zahlen(versuche.get(0))).isEqualTo(new Zahlen(2, Versuchsergebnis.NICHT_BESTANDEN, null, 1, 1));
        assertThat(zahlen(versuche.get(1))).isEqualTo(new Zahlen(4, Versuchsergebnis.GEPLANT, null, 2, 1));

        service.profilAendernMitVerschieben(id, sommer(2));

        assertThat(zahlen(versuche.get(0))).isEqualTo(new Zahlen(null, Versuchsergebnis.NICHT_BESTANDEN, null, 1, 1));
        assertThat(zahlen(versuche.get(1))).isEqualTo(new Zahlen(5, Versuchsergebnis.GEPLANT, null, 2, 1));
    }

    @Test
    void eineKetteRuecktAlleVersucheBeiGleichenNummern() {
        Long id = profil(1);
        // Altdaten: ein Modul ohne feste Lage hat Versuche in S2 und S3; erst danach bekommt es die feste Lage "nur SoSe".
        Long modulId = modulService.modulAnlegen(id, "Kette", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId, 2);
        modulService.einplanen(modulId, 3);
        modulRepository.save(setzeLage(modulId, Semesterlage.SOMMER));
        List<Long> versuche = versuchIds(modulId);
        assertThat(zahlen(versuche.get(0))).isEqualTo(new Zahlen(2, Versuchsergebnis.GEPLANT, null, 1, 0));
        assertThat(zahlen(versuche.get(1))).isEqualTo(new Zahlen(3, Versuchsergebnis.GEPLANT, null, 2, 0));

        service.profilAendernMitVerschieben(id, sommer(2));

        assertThat(versuchIds(modulId)).containsExactlyElementsOf(versuche);
        assertThat(zahlen(versuche.get(0))).isEqualTo(new Zahlen(3, Versuchsergebnis.GEPLANT, null, 1, 0));
        assertThat(zahlen(versuche.get(1))).as("rückt auf Termin 2 desselben Semesters").isEqualTo(new Zahlen(3, Versuchsergebnis.GEPLANT, null, 2, 0));
        assertThat(modulService.versuche(modulId)).extracting(VersuchZeile::terminNr).containsExactly(1, 2);
    }

    private de.studienplaner.model.Modul setzeLage(Long modulId, Semesterlage lage) {
        de.studienplaner.model.Modul m = modulRepository.findById(modulId).orElseThrow();
        m.setSemesterTyp(lage);
        return m;
    }

    // ---------- d) Klausurübersicht ----------

    @Test
    void einVerschobenerGeplanterVersuchImVergangenenSemesterBehaeltSeinDatumUndHatDieWarnungSemesterVorbei() {
        Long id = profil(7); // heute ist Semester 7; Semester 2 ist längst vorbei
        Long modulId = soSeModul(id, "Alt");
        LocalDate datum = SemesterDatum.pruefungsphase(2, 7, HEUTE).von();
        modulService.einplanen(modulId, 2, 1, datum, LocalTime.of(9, 0), null);

        KlausurZeile vorher = klausurService.klausurUebersicht(id, false).get(0);
        assertThat(vorher.datum()).isEqualTo(datum);
        assertThat(vorher.warnungen()).as("schon vorher: Semester vorbei, Ergebnis fehlt").anyMatch(t -> t.contains("ist vorbei"));

        service.profilAendernMitVerschieben(id, sommer(8));

        KlausurZeile nachher = klausurService.klausurUebersicht(id, false).get(0);
        assertThat(nachher.semester()).isEqualTo(3);
        assertThat(nachher.datum()).as("das Datum liegt in der Phase des neuen Semesters und bleibt").isEqualTo(datum);
        assertThat(nachher.warnungen()).anyMatch(t -> t.contains("ist vorbei"));
        assertThat(KlausurGruppen.stand(nachher.semester(), 8)).isEqualTo(KlausurGruppen.Stand.ABGESCHLOSSEN);
    }
}
