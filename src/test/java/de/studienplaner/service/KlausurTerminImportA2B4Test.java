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
 * A2-B4 gegen die Speicher-Datenbank (erfundene Module, fester Tag 10.02.2027, WiSe 26/27 = Semester 1): Versuchsnummer nur angezeigt,
 * Vorschau beim Löschen des Ergebnisses stimmt mit dem überein, was das Übernehmen wirklich tut, Voraussetzungs-Warnung nur bei angelegten
 * Voraussetzungen.
 */
@DataJpaTest
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, KlausurTerminImportA2B4Test.FesteUhr.class})
class KlausurTerminImportA2B4Test {

    private static final LocalDate V_DATUM = LocalDate.of(2027, 2, 15);
    private static final LocalDate G_DATUM = LocalDate.of(2027, 2, 17);
    private static final LocalDate NEU = LocalDate.of(2027, 2, 24);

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
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private Zeile zeile(Long modulId, LocalDate datum) {
        return new Zeile(new KlausurTerminParser.Pruefung("1", "Statistik", "Stat", Pruefungsform.KLAUSUR, datum, LocalTime.of(9, 0), "A"), modulId);
    }

    private List<KlausurTerminPlan.Ergebnis> plan(List<Zeile> zeilen) {
        return KlausurTerminPlan.pruefen(zeilen, dienst.stand(profilId), dienst.regeln(profilId));
    }

    /** Ein Modul mit zwei Terminen im Semester 1: Termin 1 (15.02.) hat Nicht bestanden, Termin 2 (17.02.) ist noch geplant. */
    private Long modulMitErgebnisUndGeplantem() {
        Long id = dienst.modulAnlegen(profilId, "Statistik", "Stat", 6);
        modulService.einplanen(id, 1, 1);
        modulService.einplanen(id, 1, 2);
        entityManager.flush();
        var versuche = modulService.versuche(id);
        Long erster = versuche.stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow().id();
        Long zweiter = versuche.stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();
        klausurService.terminSetzen(zweiter, G_DATUM, null, null);
        klausurService.terminSetzen(erster, V_DATUM, null, null);
        modulService.ergebnisAendern(erster, Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        return id;
    }

    // ---------- 2. Versuchsnummer nur anzeigen ----------

    @Test
    void dieVersuchsnummerEinesVorhandenenEintragsWirdBerechnetAngezeigtUndNichtGespeichert() {
        Long id = modulMitErgebnisUndGeplantem();
        Zeile z = zeile(id, G_DATUM); // der geplante Termin 2 steht schon da
        List<Zeile> zeilen = List.of(z);
        var e = plan(zeilen).get(0);
        assertThat(e.vorhanden()).isTrue();
        assertThat(e.versuchNr()).as("2. Versuch des Moduls (nach Semester und Id)").isEqualTo(2);
        z.versuchNr = 4; // eine alte Eingabe bleibt ohne Wirkung
        e = plan(zeilen).get(0);
        assertThat(e.versuchNr()).isEqualTo(2);
        assertThat(e.versuchFehler()).isNull();
        int vorher = modulService.versuche(id).size();
        dienst.uebernehmen(profilId, zeilen, plan(zeilen), false);
        entityManager.flush();
        assertThat(modulService.versuche(id)).as("kein neuer Versuch, nichts an der Nummer gespeichert").hasSize(vorher);
    }

    // ---------- 3. Ergebnis löschen: Vorschau und Wirkung stimmen überein ----------

    @Test
    void dieVorschauNenntVorherWasDasLoeschenDesErgebnissesMitEinemAnderenTerminMachtUndDasUebernehmenTutGenauDas() {
        Long id = modulMitErgebnisUndGeplantem();
        Zeile z = zeile(id, V_DATUM); // der Eintrag mit Ergebnis
        z.datum = NEU; // neues Datum: Das Ergebnis wird gelöscht, der Versuch ist wieder geplant, der 2. Termin (17.02.) liegt davor
        List<Zeile> zeilen = List.of(z);
        var ergebnisse = plan(zeilen);
        var e = ergebnisse.get(0);
        assertThat(e.ergebnisWirdGeloescht()).isTrue();
        assertThat(e.warnText()).isEqualTo(GeplantText.loeschenFaelltDurch(2, G_DATUM, 1, 4));
        assertThat(e.hatFehler()).isFalse();
        List<String> liste = KlausurTerminPlan.warnliste(zeilen, ergebnisse, dienst.stand(profilId));
        assertThat(liste).contains("Stat: " + e.warnText());

        // Das Übernehmen tut genau das Angekündigte: der 2. Termin fällt durch, der 1. ist wieder geplant am neuen Datum
        dienst.uebernehmen(profilId, 1, zeilen, ergebnisse, false, GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN);
        entityManager.flush();
        var versuche = modulService.versuche(id);
        var zweiter = versuche.stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow();
        var erster = versuche.stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow();
        assertThat(zweiter.ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(erster.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(erster.datum()).isEqualTo(NEU);
    }

    @Test
    void ohneAnderenGeplantenTerminOderMitGleichemDatumGibtEsKeineDurchfallWarnung() {
        Long id = dienst.modulAnlegen(profilId, "Statistik", "Stat", 6);
        modulService.einplanen(id, 1, 1);
        entityManager.flush();
        Long einziger = modulService.versuche(id).get(0).id();
        klausurService.terminSetzen(einziger, V_DATUM, null, null);
        modulService.ergebnisAendern(einziger, Versuchsergebnis.NICHT_BESTANDEN, null);
        entityManager.flush();
        Zeile z = zeile(id, V_DATUM);
        z.datum = NEU;
        var e = plan(List.of(z)).get(0);
        assertThat(e.ergebnisWirdGeloescht()).isTrue();
        assertThat(e.warnText()).as("kein anderer geplanter Termin: es fällt nichts durch").isNull();
        assertThat(klausurService.geplantFolgeNachLoeschen(einziger, NEU).aktion()).isEqualTo(GeplantRegel.Aktion.KEINE);
    }

    // ---------- 4. Voraussetzung ----------

    private void voraussetzungSetzen(Long modulId, String name, Long basis) {
        modulService.modulAendern(modulId, new ModulEingabe(name, 6, 1, null, Semesterlage.BEIDE, false, null, null, null, null, null,
                new VoraussetzungenEingabe(List.of(List.of(basis)), null)));
    }

    @Test
    void dieVoraussetzungsWarnungKommtNurBeiAngelegtenVoraussetzungenUndVerschwindetMitDemBestehen() {
        Long basis = dienst.modulAnlegen(profilId, "Basis", "Bas", 6);
        Long folge = dienst.modulAnlegen(profilId, "Aufbau", "Aufb", 6);
        Long ohne = dienst.modulAnlegen(profilId, "Ohne", "Oh", 6);
        voraussetzungSetzen(folge, "Aufbau", basis);
        entityManager.flush();

        Zeile mitVoraussetzung = zeile(folge, V_DATUM);
        Zeile ohneVoraussetzung = zeile(ohne, V_DATUM);
        var ergebnisse = plan(List.of(mitVoraussetzung, ohneVoraussetzung));
        assertThat(ergebnisse.get(0).aktion()).isEqualTo(Aktion.NEU);
        assertThat(ergebnisse.get(0).voraussetzung()).startsWith("Voraussetzung fehlt").contains("Bas");
        assertThat(ergebnisse.get(0).hatFehler()).as("nur eine Warnung").isFalse();
        assertThat(KlausurTerminPlan.uebernehmbar(List.of(mitVoraussetzung, ohneVoraussetzung), ergebnisse)).isTrue();
        assertThat(ergebnisse.get(1).voraussetzung()).as("Modul ohne angelegte Voraussetzung: keine Warnung").isNull();

        // Dieselbe Regel und derselbe Text wie die Warnung in den Tabellen
        assertThat(ergebnisse.get(0).voraussetzung()).isEqualTo(modulService.voraussetzungsWarnung(folge, 1));

        // Die Voraussetzung ist bestanden: keine Warnung mehr
        modulService.einplanen(basis, 1, 1);
        entityManager.flush();
        Long basisVersuch = modulService.versuche(basis).get(0).id();
        modulService.ergebnisAendern(basisVersuch, Versuchsergebnis.BESTANDEN, 2.0);
        entityManager.flush();
        assertThat(plan(List.of(zeile(folge, V_DATUM))).get(0).voraussetzung()).isNull();
    }
}
