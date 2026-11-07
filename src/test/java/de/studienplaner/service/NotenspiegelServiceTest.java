package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den Notenspiegel am Versuch, Einplanen mit Klausurtermin, die Warnung "Keine Uhrzeit" und die
 * Daten für das gemeinsame Versuch-Formular (versuchDetail).
 */
@DataJpaTest
@Import({KlausurService.class, KalenderService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, NotenspiegelServiceTest.FesteUhr.class})
class NotenspiegelServiceTest {

    private static final LocalDate TAG = LocalDate.of(2027, 3, 1);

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
    private KalenderService kalender;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;
    private Long modulId;
    private Long versuchId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        modulId = modulService.modulAnlegen(profilId, "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId, 1);
        entityManager.flush();
        versuchId = modulService.versuche(modulId).get(0).id();
    }

    private static Map<String, Integer> spiegel(int bestnote, int rest) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("1,0", bestnote);
        m.put("2,0", rest);
        return m;
    }

    // ---------- Notenspiegel ----------

    @Test
    void notenspiegelSpeichernLadenUndAendern() {
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 2.0);
        klausurService.notenspiegelSetzen(versuchId, spiegel(10, 90));
        assertThat(klausurService.notenspiegel(versuchId)).containsEntry("1,0", 10).containsEntry("2,0", 90);

        klausurService.notenspiegelSetzen(versuchId, spiegel(20, 80));
        assertThat(klausurService.notenspiegel(versuchId)).containsEntry("1,0", 20).containsEntry("2,0", 80)
                .hasSize(2);

        klausurService.notenspiegelSetzen(versuchId, Map.of());
        assertThat(klausurService.notenspiegel(versuchId)).isEmpty();
    }

    @Test
    void notenspiegelGehtErstMitErgebnis() {
        assertThatThrownBy(() -> klausurService.notenspiegelSetzen(versuchId, spiegel(1, 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nach dem Ergebnis");
    }

    @Test
    void notenspiegelPruftWerteUndNoten() {
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 2.0);
        assertThatThrownBy(() -> klausurService.notenspiegelSetzen(versuchId, Map.of("1,0", -1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> klausurService.notenspiegelSetzen(versuchId, Map.of("1,5", 3)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(klausurService.notenspiegel(versuchId)).isEmpty();
    }

    @Test
    void notenspiegelBleibtBeimZuruecksetzenAufGeplantErhalten() {
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 2.0);
        klausurService.notenspiegelSetzen(versuchId, spiegel(10, 90));

        modulService.ergebnisZuruecksetzen(versuchId, null);
        entityManager.flush();
        entityManager.clear();
        assertThat(modulService.versuche(modulId).get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(klausurService.notenspiegel(versuchId)).containsEntry("1,0", 10).containsEntry("2,0", 90);

        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 1.0);
        entityManager.flush();
        entityManager.clear();
        assertThat(modulService.versuche(modulId).get(0).notenspiegel()).containsEntry("1,0", 10);
    }

    @Test
    void statistikBestandenMitNote() {
        klausurService.terminSetzen(versuchId, TAG, LocalTime.of(9, 0), null);
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 1.0);
        klausurService.notenspiegelSetzen(versuchId, spiegel(10, 80));
        KlausurStatistik s = klausurService.klausurStatistik(versuchId);
        assertThat(s.hatNotenspiegel()).isTrue();
        assertThat(s.semesterTermin()).isEqualTo(SemesterName.name(1, 1, klausurService.heute()) + " · 1. Termin");
        assertThat(s.versuchText()).isEqualTo("Versuch 1 von 4");
        assertThat(s.datum()).isEqualTo(TAG);
        assertThat(s.eigeneNote()).isEqualTo("1,0");
        assertThat(s.teilnehmer()).isEqualTo(90);
        // Top: 10 von 90 Bestandenen = 11,1 % -> aufgerundet 12; besser als: 80 von 90 = 88,9 % -> abgerundet 88
        assertThat(s.topProzent()).isEqualTo(12);
        assertThat(s.besserAlsProzent()).isEqualTo(88);
        assertThat(s.bestandenProzent()).isEqualTo(100);
        assertThat(s.durchschnittAlle()).isEqualByComparingTo("1.88"); // (10 + 160) / 90 = 1,888..
    }

    @Test
    void statistikNichtBestanden() {
        klausurService.terminSetzen(versuchId, TAG, LocalTime.of(9, 0), null);
        modulService.fehlversuchEintragen(versuchId, null);
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("2,0", 60);
        m.put("5,0", 40);
        klausurService.notenspiegelSetzen(versuchId, m);
        KlausurStatistik s = klausurService.klausurStatistik(versuchId);
        assertThat(s.eigeneNote()).isEqualTo("5,0");
        // Bei nicht bestanden steht nichts über Top oder besser als.
        assertThat(s.topProzent()).isNull();
        assertThat(s.besserAlsProzent()).isNull();
        assertThat(s.bestandenProzent()).isEqualTo(60);
        assertThat(s.durchgefallenProzent()).isEqualTo(40);
        assertThat(s.durchgefallen()).isEqualTo(40);
        assertThat(s.eigeneStufe()).isEqualTo("5,0");
    }

    @Test
    void statistikBestandenOhneNoteHatKeinenProzentrang() {
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, null);
        klausurService.notenspiegelSetzen(versuchId, spiegel(10, 90));
        KlausurStatistik s = klausurService.klausurStatistik(versuchId);
        assertThat(s.eigeneNote()).isEqualTo("B");
        assertThat(s.topProzent()).isNull();
        assertThat(s.besserAlsProzent()).isNull();
        assertThat(s.bestandenProzent()).isEqualTo(100);
    }

    @Test
    void leererNotenspiegelBleibtKeiner() {
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 2.0);
        // Alle Felder leer: nichts gespeichert, die Statistik zeigt "Kein Notenspiegel eingetragen."
        klausurService.notenspiegelSetzen(versuchId, Map.of());
        assertThat(klausurService.notenspiegel(versuchId)).isEmpty();
        assertThat(klausurService.klausurStatistik(versuchId).hatNotenspiegel()).isFalse();
        // Auch nur Nullen zählen nicht als Notenspiegel.
        klausurService.notenspiegelSetzen(versuchId, Map.of("1,0", 0, "2,0", 0));
        assertThat(klausurService.klausurStatistik(versuchId).hatNotenspiegel()).isFalse();
    }

    @Test
    void statistikOhneNotenspiegelUndBeiGeplant() {
        KlausurStatistik geplant = klausurService.klausurStatistik(versuchId);
        assertThat(geplant.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(geplant.hatNotenspiegel()).isFalse();
        modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 2.0);
        assertThat(klausurService.klausurStatistik(versuchId).hatNotenspiegel()).isFalse();
    }

    // ---------- Einplanen mit Termin ----------

    @Test
    void einplanenMitDatumUhrzeitUndOrt() {
        Long anderes = modulService.modulAnlegen(profilId, "Physik", 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        modulService.einplanen(anderes, 1, 2, TAG, LocalTime.of(10, 30), "  Raum 5 ");
        entityManager.flush();
        VersuchZeile v = modulService.versuche(anderes).get(0);
        assertThat(v.terminNr()).isEqualTo(2);
        assertThat(v.datum()).isEqualTo(TAG);
        assertThat(v.uhrzeit()).isEqualTo(LocalTime.of(10, 30));
        assertThat(v.ort()).isEqualTo("Raum 5");
    }

    @Test
    void einplanenOhneDatumBleibtOhneTermin() {
        Long anderes = modulService.modulAnlegen(profilId, "Physik", 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        modulService.einplanen(anderes, 1, 1, null, null, null);
        VersuchZeile v = modulService.versuche(anderes).get(0);
        assertThat(v.datum()).isNull();
        assertThat(v.uhrzeit()).isNull();
        assertThat(v.ort()).isNull();
    }

    @Test
    void einplanenMitUhrzeitOhneDatumSpeichertNichts() {
        Long anderes = modulService.modulAnlegen(profilId, "Physik", 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        assertThatThrownBy(() -> modulService.einplanen(anderes, 1, 1, null, LocalTime.of(9, 0), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Datum");
        assertThat(modulService.versuche(anderes)).isEmpty();
    }

    @Test
    void einplanenPrueftWeiterhinDieRegeln() {
        // Semester 1 ist für Mathe schon eingeplant (1. Termin): derselbe Termin wird abgelehnt, nichts gespeichert.
        assertThatThrownBy(() -> modulService.einplanen(modulId, 1, 1, TAG, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(modulService.versuche(modulId)).hasSize(1);
    }

    // ---------- Daten für das gemeinsame Formular ----------

    @Test
    void versuchDetailLiefertModulVersuchUndNummer() {
        modulService.einplanen(modulId, 3);
        entityManager.flush();
        List<VersuchZeile> alle = modulService.versuche(modulId);
        VersuchDetail zweiter = modulService.versuchDetail(alle.get(1).id());
        assertThat(zweiter.nummer()).isEqualTo(2);
        assertThat(zweiter.modul().name()).isEqualTo("Mathe");
        assertThat(zweiter.versuch().semester()).isEqualTo(3);
        assertThat(modulService.versuchDetail(alle.get(0).id()).nummer()).isEqualTo(1);
    }

    // ---------- Keine Warnung "Keine Uhrzeit" in der Klausurübersicht (A2-B3) ----------

    @Test
    void ohneUhrzeitWarntNichtInDerKlausurUebersicht() {
        klausurService.terminSetzen(versuchId, TAG, null, null);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .noneMatch(w -> w.contains("Uhrzeit"));

        klausurService.terminSetzen(versuchId, TAG, LocalTime.MIDNIGHT, null); // 00:00 ist eine echte Uhrzeit
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .noneMatch(w -> w.contains("Uhrzeit"));
    }

    @Test
    void ohneDatumKeineWarnungKeineUhrzeit() {
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .noneMatch(w -> w.contains("Uhrzeit"));
    }

    @Test
    void vergangenerTerminOhneErgebnisWarnt() {
        klausurService.terminSetzen(versuchId, LocalDate.of(2027, 2, 1), LocalTime.of(9, 0), null);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .anyMatch(w -> w.contains("vorbei") && w.contains("Ergebnis"));
    }

    @Test
    void kalenderZeigtWarnzeichenNurBeiGeplanterGanztaegigerKlausur() {
        klausurService.terminSetzen(versuchId, TAG, null, null);
        KalenderTermin ganztags = kalender.termineImZeitraum(profilId, TAG, TAG).get(0);
        assertThat(ganztags.titel()).isEqualTo("⚠ Mathe");
        assertThat(KalenderText.tooltip(ganztags, null)).contains("Keine Uhrzeit eingetragen. Klausuren dauern "
                + "nicht den ganzen Tag.");

        klausurService.terminSetzen(versuchId, TAG, LocalTime.of(9, 0), null);
        assertThat(kalender.termineImZeitraum(profilId, TAG, TAG).get(0).titel()).isEqualTo("Mathe");
    }
}
