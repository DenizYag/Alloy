package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.KlausurTerminPlan.Aktion;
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

import static org.assertj.core.api.Assertions.assertThat;

/** Der Klausur-Termin-Import gegen die Datenbank, mit festem "Heute" (10.02.2027, WiSe 26/27) und erfundenen Modulen. */
@DataJpaTest
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, KlausurTerminImportServiceTest.FesteUhr.class})
class KlausurTerminImportServiceTest {

    private static final LocalDate TAG = LocalDate.of(2027, 2, 15);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulRepository modulRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private Long modul(String name, String kuerzel) {
        return dienst.modulAnlegen(profilId, name, kuerzel, 6);
    }

    private Zeile zeile(Long modulId, LocalDate datum, Pruefungsform art) {
        var p = new KlausurTerminParser.Pruefung("1", "Statistik", "Stat", art, datum, LocalTime.of(9, 0), "Hörsaal A");
        return new Zeile(p, modulId);
    }

    private List<KlausurTerminPlan.Ergebnis> plan(List<Zeile> zeilen) {
        return KlausurTerminPlan.pruefen(zeilen, dienst.stand(profilId), dienst.regeln(profilId));
    }

    @Test
    void kontextNenntDasAktuelleSemester() {
        assertThat(dienst.kontext(profilId).semesterName()).isEqualTo("WiSe 26/27");
    }

    private static KlausurTerminParser.Pruefung gelesen(String nummer, String name, String klammer, String datum) {
        String text = String.join("\n", nummer + "\t", name, klammer == null ? "" : klammer, "Klausur\t" + datum + "\t");
        return KlausurTerminParser.lesen(text).zeilen().get(0);
    }

    @Test
    void zuordnungUeberKuerzelDannNummerDannName() {
        Long id = modul("Statistik", "Stat");
        Long nummer = modul("Mathe", "InfB-BSP 1");
        Long name = modul("Beispiel Recht", "REC");
        var module = dienst.module(profilId);
        assertThat(KlausurTerminImportService.modulFinden(module, gelesen("12-1", "Statistik", "(stat Statistik)", "Mo, 15. Feb. 2027")))
                .isEqualTo(id);
        assertThat(KlausurTerminImportService.modulFinden(module, gelesen("InfB-BSP 1", "Ganz anders", null, "Mo, 15. Feb. 2027")))
                .isEqualTo(nummer);
        assertThat(KlausurTerminImportService.modulFinden(module, gelesen("12-9", "Beispiel-Recht - Z2", null, "Mo, 15. Feb. 2027")))
                .isEqualTo(name);
        assertThat(KlausurTerminImportService.modulFinden(module, gelesen("12-2", "Unbekannt", "(xyz Unbekannt)", "Mo, 15. Feb. 2027"))).isNull();
    }

    @Test
    void neuerTerminWirdUebernommenMitUhrzeitOrtUndArt() {
        Long id = modul("Statistik", "Stat");
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.KLAUSUR));
        var ergebnisse = plan(zeilen);
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, ergebnisse)).isTrue();
        var z = dienst.uebernehmen(profilId, zeilen, ergebnisse, false);
        assertThat(z.uebernommen()).isEqualTo(1);
        entityManager.flush();
        var versuch = modulService.versuche(id).get(0);
        assertThat(versuch.datum()).isEqualTo(TAG);
        assertThat(versuch.uhrzeit()).isEqualTo(LocalTime.of(9, 0));
        assertThat(versuch.ort()).isEqualTo("Hörsaal A");
        assertThat(klausurService.art(versuch.id())).isEqualTo(Pruefungsform.KLAUSUR);
    }

    @Test
    void artUnterschiedPasstDieModulArtAnNurBeiWeiter() {
        Long id = modul("Statistik", "Stat");
        modulRepository.findById(id).orElseThrow().setPruefungsform(Pruefungsform.MUENDLICH);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.REFERAT_AUSARBEITUNG));
        var ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(0).artAbweichung()).isTrue();
        assertThat(KlausurTerminPlan.artAbweichungen(zeilen, ergebnisse)).hasSize(1);
        dienst.uebernehmen(profilId, zeilen, ergebnisse, true);
        assertThat(modulRepository.findById(id).orElseThrow().getPruefungsform()).isEqualTo(Pruefungsform.REFERAT_AUSARBEITUNG);
        entityManager.flush();
        var versuch = modulService.versuche(id).get(0);
        assertThat(klausurService.art(versuch.id())).isEqualTo(Pruefungsform.REFERAT_AUSARBEITUNG);
    }

    @Test
    void nochmalBearbeitenAendertNichtsAmModul() {
        Long id = modul("Statistik", "Stat");
        modulRepository.findById(id).orElseThrow().setPruefungsform(Pruefungsform.MUENDLICH);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.KLAUSUR));
        // "Nochmal bearbeiten": Die Oberfläche ruft uebernehmen gar nicht auf; das Modul bleibt, wie es war.
        assertThat(KlausurTerminPlan.artAbweichungen(zeilen, plan(zeilen))).hasSize(1);
        assertThat(modulRepository.findById(id).orElseThrow().getPruefungsform()).isEqualTo(Pruefungsform.MUENDLICH);
    }

    @Test
    void gleichesDatumGeplantErsetztNurUhrzeitUndOrt() {
        Long id = modul("Statistik", "Stat");
        modulService.einplanen(id, 1, 1, TAG, LocalTime.of(14, 0), "Alter Raum");
        entityManager.flush();
        Zeile z = zeile(id, TAG, Pruefungsform.KLAUSUR);
        List<Zeile> zeilen = List.of(z);
        var ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(0).frageErsetzen()).isTrue();
        assertThat(dienst.uebernehmen(profilId, zeilen, ergebnisse, false).uebersprungen()).isEqualTo(1); // Standard: aus
        z.ersetzen = true;
        ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(0).aktion()).isEqualTo(Aktion.ERSETZEN);
        dienst.uebernehmen(profilId, zeilen, ergebnisse, false);
        var versuche = modulService.versuche(id);
        assertThat(versuche).hasSize(1);
        assertThat(versuche.get(0).uhrzeit()).isEqualTo(LocalTime.of(9, 0));
        assertThat(versuche.get(0).ort()).isEqualTo("Hörsaal A");
    }

    @Test
    void gleichesDatumMitErgebnisOhneAenderungBleibtUnberuehrt() {
        Long id = modul("Statistik", "Stat");
        modulService.einplanen(id, 1, 1, TAG, LocalTime.of(14, 0), "Alter Raum");
        entityManager.flush();
        modulService.ergebnisAendern(modulService.versuche(id).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.KLAUSUR));
        var ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(0).sperre()).isNull(); // Regel "Ergebnis ändern": keine Sperre mehr, aber ohne Änderung bleibt alles
        assertThat(ergebnisse.get(0).aktion()).isEqualTo(Aktion.KEINE);
        var z = dienst.uebernehmen(profilId, zeilen, ergebnisse, false);
        assertThat(z.uebernommen()).isZero();
        assertThat(modulService.versuche(id).get(0).ort()).isEqualTo("Alter Raum");
    }

    @Test
    void neuerVersuchNachFehlversuchBekommtDenFreienTermin() {
        Long id = modul("Statistik", "Stat");
        modulService.einplanen(id, 1, 1, LocalDate.of(2027, 1, 20), null, null);
        entityManager.flush();
        modulService.ergebnisAendern(modulService.versuche(id).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.KLAUSUR));
        var ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(0).termin()).isEqualTo(2);
        assertThat(ergebnisse.get(0).versuchNr()).isEqualTo(2);
        dienst.uebernehmen(profilId, zeilen, ergebnisse, false);
        assertThat(modulService.versuche(id)).hasSize(2);
    }

    @Test
    void zweiZeilenDesselbenModulsSindErlaubtUndBeideBleibenGeplantDieDritteScheitertAnZweiTerminen() {
        Long id = modul("Statistik", "Stat");
        List<Zeile> zeilen = List.of(zeile(id, TAG, Pruefungsform.KLAUSUR), zeile(id, TAG.plusDays(7), Pruefungsform.KLAUSUR),
                zeile(id, TAG.plusDays(14), Pruefungsform.KLAUSUR));
        var ergebnisse = plan(zeilen);
        assertThat(ergebnisse.get(1).terminFehler()).as("zwei geplante Versuche sind erlaubt").isNull();
        assertThat(ergebnisse.get(2).terminFehler()).as("höchstens zwei Termine je Semester").isEqualTo(KlausurTerminPlan.ZU_VIELE_TERMINE);
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, ergebnisse)).isFalse();
        zeilen.get(2).gewaehlt = false;
        ergebnisse = plan(zeilen);
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, ergebnisse)).isTrue();
        assertThat(dienst.uebernehmen(profilId, zeilen, ergebnisse, false).uebernommen()).isEqualTo(2);
        assertThat(modulService.versuche(id)).hasSize(2).allMatch(v -> v.ergebnis() == Versuchsergebnis.GEPLANT);
        assertThat(dienst.zweiGeplant(zeilen, ergebnisse)).containsExactly("Stat hat 2 geplante Versuche");
    }

    @Test
    void bestandenesModulIstNichtGesperrt() {
        Long id = dienst.modulAnlegen(profilId, "Alt", "Alt", 6);
        Modul m = modulRepository.findById(id).orElseThrow();
        Versuch v = new Versuch(null);
        v.setErgebnis(Versuchsergebnis.BESTANDEN);
        m.addVersuch(v);
        entityManager.flush();
        var ergebnisse = plan(List.of(zeile(id, TAG, Pruefungsform.KLAUSUR)));
        assertThat(ergebnisse.get(0).sperre()).isNull(); // keine Sperre mehr (nur Datum, Versuchszahl, Modul)
        assertThat(ergebnisse.get(0).hatFehler()).isFalse();
    }

    @Test
    void datumAusserhalbDerPruefungsphaseIstEinFehler() {
        Long id = modul("Statistik", "Stat");
        var ergebnisse = plan(List.of(zeile(id, LocalDate.of(2027, 4, 20), Pruefungsform.KLAUSUR)));
        assertThat(ergebnisse.get(0).datumFehler()).isNotNull();
    }

    @Test
    void schnellAnlegenPrueftWieDasModulFormular() {
        modul("Statistik", "Stat");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> dienst.modulAnlegen(profilId, "Statistik", "X", 6));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> dienst.modulAnlegen(profilId, "Neu", "Stat", 6));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> dienst.modulAnlegen(profilId, "Neu", "N", 0));
    }

    @Test
    void derEntwurfEnthaeltWederTextNochNamen() {
        Long id = modul("Statistik", "Stat");
        String text = String.join("\n", "Prüfungen von Erika Beispiel", "WiSe 26/27", "12-1\t", "Statistik", "(Stat Statistik)",
                "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");
        var gelesen = KlausurTerminParser.lesen(text);
        List<Zeile> zeilen = gelesen.zeilen().stream().map(p -> new Zeile(p, id)).toList();
        String json = EntwurfJson.schreiben(KlausurTerminEntwurf.von(gelesen.semester(), zeilen));
        assertThat(json).doesNotContain("Erika").doesNotContain("Beispiel").doesNotContain("Prüfungen von");
        var zurueck = EntwurfJson.lesen(json, KlausurTerminEntwurf.class).zeilenBauen();
        assertThat(zurueck).hasSize(1);
        assertThat(zurueck.get(0).datum).isEqualTo(TAG);
        assertThat(zurueck.get(0).modulId).isEqualTo(id);
    }
}
