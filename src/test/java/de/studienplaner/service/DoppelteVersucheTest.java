package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.DoppelteVersuche.Eintrag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Doppelte Versuche: Erkennung (reine Klasse), Vorschau und Löschen im Service (Speicher-Datenbank), Sicherung vorher. Fester Tag 10.02.2027,
 * erfundene Daten.
 */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, ModulbereichService.class,
        StatistikService.class, PlanerService.class, DoppelteVersucheTest.FesteUhr.class})
class DoppelteVersucheTest {

    private static final LocalDate TAG = LocalDate.of(2027, 3, 1);
    private static final LocalTime NEUN = LocalTime.of(9, 0);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;
    private Long modulId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Beispielprofil", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modulId = modulService.modulAnlegen(profilId, "Beispielmodul", 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    private Long versuch(int semester, LocalDate datum, LocalTime uhrzeit, Versuchsergebnis ergebnis, Double note) {
        modulService.einplanen(modulId, semester);
        entityManager.flush();
        Long id = modulService.versuche(modulId).stream().filter(v -> v.semester() == semester).findFirst().orElseThrow().id();
        Versuch v = entityManager.find(Versuch.class, id);
        v.setPruefungsdatum(datum);
        v.setPruefungsuhrzeit(uhrzeit);
        v.setErgebnis(ergebnis);
        v.setNote(note);
        entityManager.flush();
        entityManager.clear();
        return id;
    }

    /** Setzt das Ergebnis erst, wenn alle Versuche eingeplant sind (ein bestandenes Modul lässt sich nicht mehr einplanen). */
    private void ergebnis(Long id, Versuchsergebnis ergebnis, Double note) {
        Versuch v = entityManager.find(Versuch.class, id);
        v.setErgebnis(ergebnis);
        v.setNote(note);
        entityManager.flush();
        entityManager.clear();
    }

    // ---------- reine Erkennung ----------

    private static Eintrag e(long id, int semester, LocalDate datum, LocalTime uhr, int termin, Versuchsergebnis erg, Double note, Integer datumSem) {
        return new Eintrag(id, 1L, "M", semester, datum, uhr, termin, erg, note, datumSem);
    }

    @Test
    void gleichesModulTagTerminUndAnderesSemesterIstEinDoppelter() {
        var paare = DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3)));

        assertThat(paare).hasSize(1);
        assertThat(paare.get(0).behalten().id()).as("das Semester des Datums bleibt").isEqualTo(1);
        assertThat(paare.get(0).doppelt().id()).isEqualTo(2);
        assertThat(paare.get(0).loeschbar()).isTrue();
    }

    @Test
    void keinDoppelterBeiAnderemTagTerminUhrzeitOderGleichemSemester() {
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG.plusDays(1), NEUN, 1, Versuchsergebnis.GEPLANT, null, 3)))).as("anderer Tag").isEmpty();
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG, NEUN, 2, Versuchsergebnis.GEPLANT, null, 3)))).as("anderer Termin").isEmpty();
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG, LocalTime.of(14, 0), 1, Versuchsergebnis.GEPLANT, null, 3)))).as("andere Uhrzeit").isEmpty();
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3)))).as("gleiches Semester").isEmpty();
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, null, null, 1, Versuchsergebnis.GEPLANT, null, null)))).as("ohne Datum").isEmpty();
    }

    @Test
    void unbekannteUhrzeitPasstZuJederUhrzeit() {
        assertThat(DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG, null, 1, Versuchsergebnis.GEPLANT, null, 3)))).hasSize(1);
    }

    @Test
    void behaltenWirdDerMitErgebnisDannDerImSemesterDesDatumsDannDerAeltere() {
        var mitErgebnis = DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 3),
                e(2, 4, TAG, NEUN, 1, Versuchsergebnis.BESTANDEN, 2.0, 3)));
        assertThat(mitErgebnis.get(0).behalten().id()).isEqualTo(2);
        assertThat(mitErgebnis.get(0).loeschbar()).as("geplant ohne Note").isTrue();

        var imSemester = DoppelteVersuche.finden(List.of(e(1, 5, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 4),
                e(2, 4, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, 4)));
        assertThat(imSemester.get(0).behalten().id()).isEqualTo(2);

        var aelterer = DoppelteVersuche.finden(List.of(e(7, 5, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, null),
                e(3, 4, TAG, NEUN, 1, Versuchsergebnis.GEPLANT, null, null)));
        assertThat(aelterer.get(0).behalten().id()).isEqualTo(3);
    }

    @Test
    void abweichendeErgebnisseSindNichtLoeschbar() {
        var paare = DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.BESTANDEN, 2.0, 3),
                e(2, 4, TAG, NEUN, 1, Versuchsergebnis.NICHT_BESTANDEN, null, 3)));
        assertThat(paare).hasSize(1);
        assertThat(paare.get(0).loeschbar()).isFalse();

        var gleich = DoppelteVersuche.finden(List.of(e(1, 3, TAG, NEUN, 1, Versuchsergebnis.BESTANDEN, 2.0, 3),
                e(2, 4, TAG, NEUN, 1, Versuchsergebnis.BESTANDEN, 2.0, 3)));
        assertThat(gleich.get(0).loeschbar()).as("dasselbe Ergebnis").isTrue();
    }

    // ---------- Service ----------

    @Test
    void dieVorschauAendertNichts() {
        versuch(1, TAG, NEUN, Versuchsergebnis.GEPLANT, null);
        versuch(2, TAG, NEUN, Versuchsergebnis.GEPLANT, null);

        List<DoppelteVersucheZeile> zeilen = modulService.doppelteVersuche(profilId);

        assertThat(zeilen).hasSize(1);
        assertThat(zeilen.get(0).tag()).isEqualTo("01.03.2027");
        assertThat(zeilen.get(0).loeschbar()).isTrue();
        assertThat(zeilen.get(0).behalten()).contains("Geplant");
        assertThat(modulService.versuche(modulId)).as("nichts gelöscht").hasSize(2);
    }

    @Test
    void loeschenEntferntNurDenGewaehltenLoeschbarenDoppelten() {
        Long a = versuch(1, TAG, NEUN, Versuchsergebnis.GEPLANT, null);
        Long b = versuch(2, TAG, NEUN, Versuchsergebnis.GEPLANT, null);
        Long zeile = modulService.doppelteVersuche(profilId).get(0).versuchId();

        // eine fremde Nummer (der behaltene Versuch) wird nie gelöscht
        Long behalten = zeile.equals(a) ? b : a;
        assertThat(modulService.doppelteVersucheLoeschen(profilId, List.of(behalten))).isZero();
        assertThat(modulService.versuche(modulId)).hasSize(2);

        assertThat(modulService.doppelteVersucheLoeschen(profilId, List.of(zeile))).isEqualTo(1);
        entityManager.flush();
        entityManager.clear();
        assertThat(modulService.versuche(modulId)).extracting(v -> v.id()).containsExactly(behalten);
        assertThat(modulService.doppelteVersuche(profilId)).isEmpty();
    }

    @Test
    void nichtLoeschbareBleibenAuchWennSieGewaehltWerden() {
        Long a = versuch(1, TAG, NEUN, Versuchsergebnis.GEPLANT, null);
        Long b = versuch(2, TAG, NEUN, Versuchsergebnis.GEPLANT, null);
        ergebnis(a, Versuchsergebnis.BESTANDEN, 2.0);
        ergebnis(b, Versuchsergebnis.NICHT_BESTANDEN, null);
        DoppelteVersucheZeile zeile = modulService.doppelteVersuche(profilId).get(0);
        assertThat(zeile.loeschbar()).isFalse();
        assertThat(zeile.hinweis()).isEqualTo(DoppelteVersucheText.HINWEIS_PRUEFEN);

        assertThat(modulService.doppelteVersucheLoeschen(profilId, List.of(zeile.versuchId()))).isZero();
        assertThat(modulService.versuche(modulId)).hasSize(2);
    }

    // ---------- Sicherung vorher ----------

    @Test
    void dieSicherungVorDemLoeschenLiegtImSicherungsordnerUndWirdNieAufgeraeumt(@TempDir Path temp) throws Exception {
        DatenPfad.Ort ort = new DatenPfad.Ort(temp.resolve("data"));
        LocalDateTime jetzt = LocalDateTime.of(2027, 2, 10, 12, 0, 0);

        Optional<Path> datei = DatenExport.vorLoeschen(ort, jetzt, ziel -> {
            try {
                Files.writeString(ziel, "SCRIPT");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });

        assertThat(datei).isPresent();
        assertThat(datei.get().getFileName().toString()).isEqualTo("vor-loeschen-2027-02-10_12-00-00.sql");
        for (int i = 0; i < 8; i++) { // viele Exporte des Beendens: die Aufbewahrung fasst die Sicherung vor dem Löschen nie an
            DatenExport.exportieren(ort, jetzt.plusMinutes(i + 1), false, ziel -> {
                try {
                    Files.writeString(ziel, "x");
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        assertThat(datei.get()).exists();
        assertThat(DatenExport.vorLoeschen(ort, jetzt, ziel -> { })).as("nie überschreiben, leere Datei zählt nicht").isEmpty();
        assertThat(DatenExport.vorLoeschen(ort, jetzt.plusMinutes(30), ziel -> {
            throw new IllegalStateException("kaputt");
        })).as("Fehler: keine Sicherung, also wird nicht gelöscht").isEmpty();
    }
}
