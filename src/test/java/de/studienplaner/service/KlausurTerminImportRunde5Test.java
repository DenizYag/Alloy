package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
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

/**
 * Fixes Runde 5 (Klausur-Termin-Import): keine Sperren außer Datum, Versuchszahl und Modul; Regel X (neuer früherer Termin neben einem späteren) und
 * Regel Y (belegter Termin wird ersetzt); Warnliste; gewähltes Semester. Erfundene Module, feste Uhr 10.02.2027 (Prüfungsphase 15.01. bis 31.03.2027).
 */
@DataJpaTest
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, KlausurTerminImportRunde5Test.FesteUhr.class})
class KlausurTerminImportRunde5Test {

    private static final LocalDate T15 = LocalDate.of(2027, 2, 15);
    private static final LocalDate T16 = LocalDate.of(2027, 2, 16);
    private static final LocalDate T22 = LocalDate.of(2027, 2, 22);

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
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private PlanerService planerService;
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

    private Zeile zeile(Long modulId, LocalDate datum) {
        return new Zeile(new KlausurTerminParser.Pruefung("1", "Statistik", "Stat", Pruefungsform.KLAUSUR, datum, LocalTime.of(9, 0), "Raum 1"), modulId);
    }

    private List<KlausurTerminPlan.Ergebnis> plan(List<Zeile> zeilen) {
        return KlausurTerminPlan.pruefen(zeilen, dienst.stand(profilId), dienst.regeln(profilId));
    }

    private Long versuch(Long modul, int termin) {
        return modulService.versuche(modul).stream().filter(v -> v.terminNr() != null && v.terminNr() == termin).findFirst().orElseThrow().id();
    }

    /** Legt die Termine eines Moduls an (Bestand): erst ohne Datum, dann der spätere und danach der frühere Termin, damit keine Rückfrage kommt. */
    private void termine(Long m, LocalDate erster, LocalDate zweiter) {
        if (erster != null) {
            modulService.einplanen(m, 1, 1);
        }
        if (zweiter != null) {
            modulService.einplanen(m, 1, 2);
        }
        entityManager.flush();
        if (zweiter != null) {
            klausurService.terminSetzen(versuch(m, 2), zweiter, null, null);
        }
        if (erster != null) {
            klausurService.terminSetzen(versuch(m, 1), erster, null, null);
        }
        entityManager.flush();
    }

    @Test
    void einBestandenesModulIstAenderbarUndUebernehmbarMitWarnliste() {
        Long m = modul("Statistik", "Stat");
        termine(m, T15, null);
        modulService.ergebnisAendern(versuch(m, 1), Versuchsergebnis.BESTANDEN, 2.0);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(m, T16));
        var e = plan(zeilen);
        assertThat(e.get(0).sperre()).isNull();
        assertThat(e.get(0).hatFehler()).isFalse();
        assertThat(e.get(0).ergebnisWirdGeloescht()).isTrue();
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, e)).isTrue();
        List<String> liste = KlausurTerminPlan.warnliste(zeilen, e, dienst.stand(profilId));
        assertThat(liste).singleElement().asString().contains("Stat").contains("1. Termin").contains("15.02.2027").contains("Bestanden")
                .contains("16.02.2027").contains("Ergebnis wird gelöscht");
        dienst.uebernehmen(profilId, zeilen, e, false);
        entityManager.flush();
        entityManager.clear();
        var v = modulService.versuche(m);
        assertThat(v).hasSize(1);
        assertThat(v.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(v.get(0).datum()).isEqualTo(T16);
    }

    @Test
    void belegterTerminWirdNachDerWahlErsetztUndDieWarnlisteNenntDenRichtigenEintrag() {
        Long m = modul("Statistik", "Stat");
        termine(m, T15, T22);
        modulService.ergebnisAendern(versuch(m, 1), Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        Zeile z = zeile(m, T16);
        z.termin = 1; // Regel Y: "1. Termin ersetzen?"
        List<Zeile> zeilen = List.of(z);
        var e = plan(zeilen);
        assertThat(e.get(0).terminFehler()).isNull();
        assertThat(e.get(0).vorhanden()).isTrue();
        assertThat(e.get(0).ersetzeVersuchId()).isEqualTo(versuch(m, 1));
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, e)).isTrue();
        assertThat(KlausurTerminPlan.warnliste(zeilen, e, dienst.stand(profilId))).singleElement().asString()
                .contains("1. Termin (15.02.2027, Nicht bestanden)").contains("16.02.2027");
        int versucheVorher = modulService.versuche(m).size();
        dienst.uebernehmen(profilId, zeilen, e, false);
        entityManager.flush();
        entityManager.clear();
        var v = modulService.versuche(m);
        assertThat(v).as("die Zahl der Versuche bleibt (4-Versuche-Zählung)").hasSize(versucheVorher);
        assertThat(v).extracting(x -> x.ergebnis()).containsOnly(Versuchsergebnis.GEPLANT);
        assertThat(modulService.alleModule(profilId).get(0).fehlversuche()).isZero();
        // dieselbe Zeile mit Termin 2 meint den 2. Eintrag
        Zeile z2 = zeile(m, T22.plusDays(1));
        z2.termin = 2;
        assertThat(plan(List.of(z2)).get(0).ersetzeVersuchId()).isEqualTo(versuch(m, 2));
    }

    @Test
    void sindBeideTermineBelegtWaehltDasDatumDenTermin() {
        Long m = modul("Statistik", "Stat");
        termine(m, T15, T22);
        assertThat(plan(List.of(zeile(m, T16))).get(0).ersetzeVersuchId()).isEqualTo(versuch(m, 1)); // vor dem 2. Termin
        assertThat(plan(List.of(zeile(m, LocalDate.of(2027, 3, 1)))).get(0).ersetzeVersuchId()).isEqualTo(versuch(m, 2));
    }

    @Test
    void regelXMitErgebnisImSpaeterenTerminSetztDenNeuenAufNichtBestanden() {
        Long m = modul("Statistik", "Stat");
        termine(m, null, T22);
        modulService.ergebnisAendern(versuch(m, 2), Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(m, T15));
        var e = plan(zeilen).get(0);
        assertThat(e.aktion()).isEqualTo(Aktion.NEU);
        assertThat(e.termin()).isEqualTo(1);
        assertThat(e.neuFehlversuch()).isTrue();
        assertThat(e.warnText()).isEqualTo("Der neue 1. Termin (15.02.2027) wird auf Nicht bestanden gesetzt, weil der spätere Termin schon ein Ergebnis hat. "
                + "Das zählt als Fehlversuch (2 von 4 verbraucht).");
        assertThat(KlausurTerminPlan.warnliste(zeilen, List.of(e), dienst.stand(profilId))).singleElement().asString().contains("2 von 4 verbraucht");
        dienst.uebernehmen(profilId, zeilen, List.of(e), false, true);
        entityManager.flush();
        entityManager.clear();
        assertThat(modulService.versuche(m)).extracting(x -> x.ergebnis()).containsOnly(Versuchsergebnis.NICHT_BESTANDEN).hasSize(2);
        assertThat(modulService.alleModule(profilId).get(0).fehlversuche()).isEqualTo(2);
    }

    @Test
    void regelXAuchBeiBestandenemSpaeterenTermin() {
        Long m = modul("Statistik", "Stat");
        termine(m, null, T22);
        modulService.ergebnisAendern(versuch(m, 2), Versuchsergebnis.BESTANDEN, 3.0);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(m, T15));
        var e = plan(zeilen);
        assertThat(e.get(0).neuFehlversuch()).isTrue();
        assertThat(e.get(0).sperre()).isNull();
        dienst.uebernehmen(profilId, zeilen, e, false, true);
        entityManager.flush();
        entityManager.clear();
        assertThat(modulService.versuche(m)).extracting(x -> x.ergebnis()).containsExactlyInAnyOrder(Versuchsergebnis.NICHT_BESTANDEN,
                Versuchsergebnis.BESTANDEN);
    }

    @Test
    void regelXMitGeplantemSpaeterenTerminZeigtNurDenHinweisUndBeideBleibenGeplant() {
        Long m = modul("Statistik", "Stat");
        termine(m, null, T22);
        entityManager.flush();
        List<Zeile> zeilen = List.of(zeile(m, T15));
        var e = plan(zeilen);
        assertThat(e.get(0).aktion()).isEqualTo(Aktion.NEU);
        assertThat(e.get(0).termin()).isEqualTo(1);
        assertThat(e.get(0).neuFehlversuch()).isFalse();
        assertThat(e.get(0).warnText()).isNull(); // nichts durchgefallen, nichts verschoben
        assertThat(e.get(0).hinweisText()).isEqualTo("Der 2. Termin (22.02.2027) ist noch geplant und liegt nach diesem 1. Termin.");
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, e)).isTrue();
        assertThat(KlausurTerminPlan.warnliste(zeilen, e, dienst.stand(profilId))).isEmpty();
        dienst.uebernehmen(profilId, zeilen, e, false);
        entityManager.flush();
        entityManager.clear();
        var v = modulService.versuche(m);
        assertThat(v).hasSize(2);
        assertThat(v).extracting(x -> x.ergebnis()).containsOnly(Versuchsergebnis.GEPLANT);
        assertThat(v).extracting(x -> x.datum()).containsExactlyInAnyOrder(T15, T22);
        // die Ausnahme von "ein geplanter Versuch je Modul": kein Warnhinweis "früherer Termin noch geplant" im Bestand
        assertThat(v).allSatisfy(x -> assertThat(x.warnungen()).noneMatch(w -> w.contains("noch geplant, obwohl")));
    }

    @Test
    void gesperrtIstNurDatumVersuchszahlUndModul() {
        Long m = modul("Statistik", "Stat");
        entityManager.flush();
        var ausserhalb = plan(List.of(zeile(m, LocalDate.of(2027, 5, 3)))).get(0);
        assertThat(ausserhalb.datumFehler()).isNotNull();
        var ohneModul = plan(List.of(zeile(null, T15))).get(0);
        assertThat(ohneModul.modulFehler()).isEqualTo(KlausurTerminPlan.keinModul("Stat"));
        var viele = KlausurTerminPlan.pruefen(List.of(zeile(1L, T15)), java.util.Map.of(1L, new KlausurTerminPlan.ModulStand(1L, "S", "S", null,
                false, 4, 4, List.of())), new KlausurTerminPlan.Regeln() {
            public String einplanFehler(Long modulId, int termin) {
                return null;
            }

            public String datumFehler(LocalDate datum) {
                return null;
            }
        }).get(0);
        assertThat(viele.versuchFehler()).isEqualTo(KlausurTerminPlan.KEINE_VERSUCHE);
        assertThat(viele.sperre()).isNull();
    }

    @Test
    void derBaumImKlausurPlanerNenntDieSemesterWieDasDropdownMitDerSchmalenMarke() {
        var baum = planerService.knoten(profilId).stream().filter(k -> k.art() == PlanerKnoten.Art.SEMESTER).toList();
        assertThat(baum.get(0).name()).isEqualTo("S1 WiSe 26/27 · aktuell");
        assertThat(baum.get(1).name()).isEqualTo("S2 SoSe 27");
        assertThat(dienst.semester(profilId).get(0).text()).isEqualTo("S1 WiSe 26/27");
    }

    @Test
    void dasGewaehlteSemesterBestimmtPhaseKontextUndStand() {
        var liste = dienst.semester(profilId);
        assertThat(liste).hasSize(6);
        assertThat(liste.stream().filter(KlausurTerminImportService.SemesterWahl::aktuell).map(KlausurTerminImportService.SemesterWahl::nr))
                .containsExactly(1);
        assertThat(liste.get(0).text()).isEqualTo("S1 WiSe 26/27");
        assertThat(dienst.kontext(profilId, 2).semesterName()).isNotEqualTo(dienst.kontext(profilId, 1).semesterName());
        assertThat(dienst.pruefungsphase(profilId, 2).von()).isNotEqualTo(dienst.pruefungsphase(profilId, 1).von());
        // im 2. Semester ist der 15.02. keine erlaubte Prüfungsphase
        assertThat(dienst.regeln(profilId, 2).datumFehler(T15)).isNotNull();
        assertThat(dienst.regeln(profilId, 1).datumFehler(T15)).isNull();
        // ein Termin im 2. Semester landet dort und nicht im aktuellen
        Long m = modul("Statistik", "Stat");
        LocalDate sommer = dienst.pruefungsphase(profilId, 2).von();
        var zeilen = List.of(zeile(m, sommer));
        var e = KlausurTerminPlan.pruefen(zeilen, dienst.stand(profilId, 2), dienst.regeln(profilId, 2));
        assertThat(e.get(0).hatFehler()).isFalse();
        dienst.uebernehmen(profilId, 2, zeilen, e, false, false);
        entityManager.flush();
        assertThat(modulService.versuche(m)).singleElement().extracting(x -> x.semester()).isEqualTo(2);
    }

    @Test
    void derEntwurfSpeichertDasSemesterMitUndAelterEntwuerfeHabenKeins() {
        String json = EntwurfJson.schreiben(KlausurTerminEntwurf.von("WiSe 26/27", 3, List.of(zeile(1L, T15))));
        assertThat(EntwurfJson.lesen(json, KlausurTerminEntwurf.class).zielSemester()).isEqualTo(3);
        String alt = "{\"semester\":\"WiSe 26/27\",\"zeilen\":[]}";
        assertThat(EntwurfJson.lesen(alt, KlausurTerminEntwurf.class).zielSemester()).isNull();
    }
}
