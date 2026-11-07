package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.service.KlausurTerminPlan.ModulStand;
import de.studienplaner.service.KlausurTerminPlan.Zeile;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B5: Derselbe Termin (Datum, Uhrzeit) steht bei zwei Versuchen desselben Moduls in verschiedenen Semestern. Das ist NUR eine orange
 * Warnung in der Zelle Datum (Klausurübersicht und Vorschau des Klausur-Termin-Imports); nichts blockiert, nichts wird gelöscht oder geändert.
 * Fester Tag 10.02.2027, erfundene Daten, Datenbank im Arbeitsspeicher.
 */
@DataJpaTest
@Import({KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, GleicherTerminTest.FesteUhr.class})
class GleicherTerminTest {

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
    private KlausurService klausurService;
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

    /** Ein geplanter Versuch im Semester mit Datum und Uhrzeit (direkt gesetzt: so entstehen auch alte Daten außerhalb der Prüfungsphase). */
    private Long versuch(int semester, LocalDate datum, LocalTime uhrzeit) {
        modulService.einplanen(modulId, semester);
        entityManager.flush();
        Long id = modulService.versuche(modulId).stream().filter(v -> v.semester() == semester).findFirst().orElseThrow().id();
        Versuch v = entityManager.find(Versuch.class, id);
        v.setPruefungsdatum(datum);
        v.setPruefungsuhrzeit(uhrzeit);
        entityManager.flush();
        entityManager.clear();
        return id;
    }

    private List<String> datumWarnungen(Long versuchId) {
        return klausurService.klausurUebersicht(profilId, true).stream().filter(z -> z.versuchId().equals(versuchId))
                .flatMap(z -> z.markierungen().stream()).filter(w -> w.feld() == WarnFeld.DATUM).map(Warnung::text)
                .filter(t -> t.startsWith("Dieser Termin steht schon in ")).toList();
    }

    @Test
    void gleicherTerminInZweiSemesternWarntBeideZeilenInDerZelleDatum() {
        Long s1 = versuch(1, TAG, NEUN);
        Long s2 = versuch(2, TAG, NEUN);

        assertThat(datumWarnungen(s1)).hasSize(1).first().asString().contains(SemesterName.name(2, 1, LocalDate.of(2027, 2, 10)))
                .endsWith("Prüfe, ob ein Eintrag doppelt ist.");
        assertThat(datumWarnungen(s2)).hasSize(1).first().asString().contains(SemesterName.name(1, 1, LocalDate.of(2027, 2, 10)));
        // die Warnung steht auch in der Warnliste der Versuchstabelle
        assertThat(modulService.versuche(modulId)).allSatisfy(v -> assertThat(v.warnungen()).anyMatch(t -> t.startsWith("Dieser Termin steht schon in ")));
    }

    @Test
    void nichtsWirdGeaendertOderGeloescht() {
        versuch(1, TAG, NEUN);
        versuch(2, TAG, NEUN);
        klausurService.klausurUebersicht(profilId, true);

        List<VersuchZeile> nachher = modulService.versuche(modulId);
        assertThat(nachher).hasSize(2).allSatisfy(v -> {
            assertThat(v.datum()).isEqualTo(TAG);
            assertThat(v.uhrzeit()).isEqualTo(NEUN);
        });
    }

    @Test
    void andereUhrzeitAnderesDatumOderDasselbeSemesterWarnenNicht() {
        Long a = versuch(1, TAG, NEUN);
        Long b = versuch(2, TAG, LocalTime.of(14, 0)); // andere Uhrzeit
        assertThat(datumWarnungen(a)).isEmpty();
        assertThat(datumWarnungen(b)).isEmpty();

        Long c = versuch(3, LocalDate.of(2027, 3, 2), NEUN); // anderes Datum
        assertThat(datumWarnungen(c)).isEmpty();

        // zwei Termine im SELBEN Semester gehören nicht hierher
        modulService.einplanen(modulId, 3, 2);
        entityManager.flush();
        Long zweiter = modulService.versuche(modulId).stream().filter(v -> v.semester() == 3 && v.terminNr() != null && v.terminNr() == 2)
                .findFirst().orElseThrow().id();
        Versuch v = entityManager.find(Versuch.class, zweiter);
        v.setPruefungsdatum(LocalDate.of(2027, 3, 2));
        v.setPruefungsuhrzeit(NEUN);
        entityManager.flush();
        entityManager.clear();
        assertThat(datumWarnungen(c)).isEmpty();
        assertThat(datumWarnungen(zweiter)).isEmpty();
    }

    @Test
    void eineUnbekannteUhrzeitZaehltAlsGleichUndEinVersuchOhneSemesterWarntNie() {
        Long a = versuch(1, TAG, null);
        versuch(2, TAG, NEUN);
        assertThat(datumWarnungen(a)).hasSize(1);

        // fehlendes Semester: nie eine Warnung (die Regel braucht beide Semester)
        assertThat(GeplantRegel.gleicherTermin(entityManager.find(Versuch.class, a).getModul(), null, null, TAG, NEUN)).isNull();
    }

    @Test
    void einplanenBlockiertWegenEinesDoppeltenTerminsNie() {
        // Alte Daten: derselbe Termin in zwei Semestern. Ein weiterer Versuch lässt sich daneben einplanen; der doppelte Termin
        // ist nur eine Warnung (die Prüfungsphase des Semesters bleibt die einzige harte Grenze für ein Datum).
        versuch(1, TAG, NEUN);
        versuch(2, TAG, NEUN);
        modulService.einplanen(modulId, 3);
        assertThat(modulService.versuche(modulId)).hasSize(3);
        assertThat(datumWarnungen(modulService.versuche(modulId).stream().filter(v -> v.semester() == 3).findFirst().orElseThrow().id())).isEmpty();
    }

    @Test
    void dieVorschauWarntInDerZelleDatumUndSperrtNie() {
        Zeile z = new Zeile(new KlausurTerminParser.Pruefung("1", "Beispielmodul", "Bsp", Pruefungsform.KLAUSUR, TAG, NEUN, "A"), 1L);
        ModulStand m = new ModulStand(1L, "Beispielmodul", "Bsp", Pruefungsform.KLAUSUR, false, 1, 4, List.of());
        KlausurTerminPlan.Regeln regeln = new KlausurTerminPlan.Regeln() {
            public String einplanFehler(Long id, int termin) {
                return null;
            }

            public String datumFehler(LocalDate datum) {
                return null;
            }

            @Override
            public String gleicherTermin(Long id, LocalDate datum, LocalTime uhrzeit) {
                return GeplantText.gleicherTermin("S2 SoSe 27 · 1. Termin");
            }
        };

        KlausurTerminPlan.Ergebnis e = KlausurTerminPlan.pruefen(List.of(z), Map.of(1L, m), regeln).get(0);

        assertThat(e.hatFehler()).isFalse();
        assertThat(e.sperre()).isNull();
        assertThat(e.warnungen()).extracting(Warnung::feld).containsExactly(WarnFeld.DATUM);
        assertThat(e.warnungen().get(0).text()).isEqualTo("Dieser Termin steht schon in S2 SoSe 27 · 1. Termin. Prüfe, ob ein Eintrag doppelt ist.");
        assertThat(e.aktion()).isEqualTo(KlausurTerminPlan.Aktion.NEU);
    }
}
