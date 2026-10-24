package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Job;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.model.Wertung;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Import in ein bestehendes Profil (Ergänzen und Ersetzen) mit erfundenen Daten in einer Speicher-Datenbank. */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        EinstellungService.class})
class ImportZielTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private StudiengangRepository studiengangRepository;
    @Autowired
    private ModulRepository modulRepository;
    @Autowired
    private KalendereintragRepository kalenderRepository;
    @Autowired
    private JobRepository jobRepository;

    private ImportPaket paket;

    @BeforeEach
    void vorbereiten() {
        paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());
    }

    private Long neuesProfil() {
        return importService.importieren(paket, ImportServiceTest.eingabe(paket, "Import-Profil")).profilId();
    }

    private ImportErgebnis ergaenzen(Long profilId, ImportPaket p) {
        return importService.importieren(p, ImportZiel.bestehend(profilId, ImportZiel.Modus.ERGAENZEN));
    }

    private ImportErgebnis ersetzen(Long profilId, ImportPaket p) {
        return importService.importieren(p, ImportZiel.bestehend(profilId, ImportZiel.Modus.ERSETZEN));
    }

    private ModulBestand modul(Long profilId, String kuerzel) {
        return modulService.bestandVon(profilId).stream().filter(m -> kuerzel.equalsIgnoreCase(m.kuerzel())).findFirst().orElseThrow();
    }

    /** Ein leeres Profil mit einem Bereich und einem eigenen Modul QQ-A (alle weiteren Angaben leer, bis auf das, was angegeben wird). */
    private Long profilMitEigenemModul(ModulInfo info, boolean bestanden, Double note) {
        Long id = studiengangService.profilAnlegen(ImportServiceTest.eingabe(paket, "Mein Profil")).getId();
        Modulbereich b = modulbereichService.modulbereichAnlegen(id, "Wirtschaftsinformatik Pflichtmodule", 24, true, null, null, 0,
                Wertung.VIERFACH, "GRUEN");
        modulService.modulAnlegen(id, new ModulEingabe("Alpha eigen", 6, null, b.getId(), Semesterlage.UNBEKANNT, bestanden, note, null,
                null, info == null ? new ModulInfo("QQ-A", null, null, null, null, null, null, null, null, null, null) : info, null));
        return id;
    }

    // ---------------------------------------------------------------- Ergänzen

    @Test
    void zweimalDasselbeErgaenztErgibtKeineDublettenUndImZweitenLaufIstAllesSchonVorhanden() {
        Long id = neuesProfil();
        int module = modulService.alleModule(id).size();
        int bereiche = modulbereichService.modulbereicheVon(id).size();

        ImportErgebnis erster = ergaenzen(id, paket);
        ImportErgebnis zweiter = ergaenzen(id, paket);

        assertThat(erster.module()).isZero();
        assertThat(erster.ergaenzteModule()).isZero();
        assertThat(erster.vorhandeneModule()).isEqualTo(paket.anzahlModule());
        assertThat(zweiter.module()).isZero();
        assertThat(zweiter.vorhandeneModule()).isEqualTo(paket.anzahlModule());
        assertThat(modulService.alleModule(id)).hasSize(module);
        assertThat(modulbereichService.modulbereicheVon(id)).hasSize(bereiche);
        assertThat(modulService.bestandVon(id).stream().mapToInt(ModulBestand::versuche).sum()).isEqualTo(2);
    }

    @Test
    void ergaenzenFuegtNeuesHinzuUndLaesstVorhandenesUnveraendert() {
        Long id = profilMitEigenemModul(new ModulInfo("QQ-A", "meine Studienleistung", null, null, null, null, null, null, null, null,
                null), false, null);
        ModulBestand vorher = modul(id, "QQ-A");
        int module = paket.anzahlModule();

        ImportErgebnis e = ergaenzen(id, paket);

        assertThat(e.profilId()).isEqualTo(id);
        assertThat(e.module()).as("alle außer QQ-A sind neu").isEqualTo(module - 1);
        assertThat(e.ergaenzteModule()).isEqualTo(1);
        ModulBestand nachher = modul(id, "QQ-A");
        // nichts Gefülltes wird überschrieben ...
        assertThat(nachher.name()).isEqualTo("Alpha eigen");
        assertThat(nachher.cp()).isEqualTo(6);
        assertThat(nachher.info().studienleistung()).isEqualTo("meine Studienleistung");
        assertThat(nachher.bereichId()).isEqualTo(vorher.bereichId());
        // ... nur Leeres kommt aus dem Handbuch, mit Herkunft
        ImportPaket.Modul quelle = paket.bereiche().stream().flatMap(b -> b.module().stream()).filter(m -> "QQ-A".equals(m.kuerzel()))
                .findFirst().orElseThrow();
        assertThat(quelle.info().praesenzStunden()).isNotNull();
        assertThat(nachher.info().praesenzStunden()).isEqualTo(quelle.info().praesenzStunden());
        assertThat(nachher.herkunft().get(ModulFeld.PRAESENZ)).isEqualTo(Herkunft.PDF);
        assertThat(nachher.herkunft().get(ModulFeld.STUDIENLEISTUNG)).as("bleibt eigene Eingabe").isEqualTo(Herkunft.MANUELL);
        assertThat(nachher.herkunft().get(ModulFeld.KUERZEL)).isEqualTo(Herkunft.MANUELL);
        // der Bereich bleibt, wie er ist (Farbe, Wertung, Pflicht-Punkte), und es kommen nur neue Bereiche dazu
        Modulbereich wi = modulbereichService.modulbereicheVon(id).stream().filter(b -> b.getName().startsWith("Wirtschaft")).findFirst()
                .orElseThrow();
        assertThat(wi.getFarbe()).isEqualTo("GRUEN");
        assertThat(wi.getWertung()).isEqualTo(Wertung.VIERFACH);
        assertThat(wi.getMindestCp()).isEqualTo(24);
        assertThat(modulbereichService.modulbereicheVon(id)).hasSize(paket.bereiche().size());
        assertThat(e.warnungen()).anyMatch(w -> w.stufe() == ImportWarnung.Stufe.INFO && w.text().contains("24")
                && w.text().contains("Wirtschaftsinformatik Pflichtmodule"));
        // das neue Modul QQ-B liegt im vorhandenen Bereich
        assertThat(modul(id, "QQ-B").bereichId()).isEqualTo(wi.getId());
    }

    @Test
    void derStandAusDemKontoWirdNurBeiEinemModulOhneVersuchNachgetragen() {
        // QQ-A steht im Konto als bestanden (Note 2,0)
        Long id = profilMitEigenemModul(null, false, null);
        ergaenzen(id, paket);
        ModulBestand a = modul(id, "QQ-A");
        assertThat(a.versuche()).isEqualTo(1);
        assertThat(a.bestandene()).isEqualTo(1);
        assertThat(a.nachgetragen()).isTrue();
        assertThat(modulService.alleModule(id).stream().filter(m -> m.name().equals("Alpha eigen")).findFirst().orElseThrow().note())
                .isEqualTo(2.0);
    }

    @Test
    void einSchonBestandenerVersuchBleibtUnveraendert() {
        Long id = profilMitEigenemModul(new ModulInfo("QQ-A", null, null, null, null, null, null, null, null, null, null), true, 1.0);

        ImportErgebnis e = ergaenzen(id, paket);

        ModulBestand a = modul(id, "QQ-A");
        assertThat(a.versuche()).isEqualTo(1);
        assertThat(modulService.alleModule(id).stream().filter(m -> m.name().equals("Alpha eigen")).findFirst().orElseThrow().note())
                .as("die eigene Note 1,0 bleibt").isEqualTo(1.0);
        assertThat(e.warnungen()).noneMatch(w -> w.text().contains("nichts geändert"));
    }

    @Test
    void einVorhandenerNichtBestandenerOderGeplanterVersuchErzeugtEinenHinweisStattEinerAenderung() {
        Long id = profilMitEigenemModul(new ModulInfo("QQ-A", null, null, null, null, null, null, null, null, null, null), false, null);
        modulService.einplanen(modul(id, "QQ-A").id(), 3); // geplant, nicht bestanden

        ImportErgebnis e = ergaenzen(id, paket);

        ModulBestand a = modul(id, "QQ-A");
        assertThat(a.versuche()).isEqualTo(1);
        assertThat(a.bestandene()).isZero();
        assertThat(a.geplanteVersuche()).isEqualTo(1);
        assertThat(e.warnungen()).anyMatch(w -> w.stufe() == ImportWarnung.Stufe.PRUEFEN && w.text().contains("QQ-A")
                && w.text().contains("Alpha eigen") && w.text().contains("nichts geändert"));
    }

    @Test
    void voraussetzungenKommenNurWennDasModulNochKeineHat() {
        Long id = neuesProfil();
        ModulBestand b = modul(id, "QQ-B"); // hat im Import die Voraussetzung QQ-A
        assertThat(b.hatVoraussetzungen()).isTrue();
        // ein Profil, in dem QQ-B schon da ist, aber ohne Voraussetzung, bekommt sie; QQ-ABS hat eigene und behält sie
        Long zweites = studiengangService.profilAnlegen(ImportServiceTest.eingabe(paket, "Zweites")).getId();
        Modulbereich bereich = modulbereichService.modulbereichAnlegen(zweites, "Sonstiges", 0, false, null, null, 0, Wertung.NORMAL, "BLAU");
        modulService.modulAnlegen(zweites, new ModulEingabe("Beta alt", 6, null, bereich.getId(), Semesterlage.UNBEKANNT, false, null,
                null, null, new ModulInfo("QQ-B", null, null, null, null, null, null, null, null, null, null), null));
        modulService.modulAnlegen(zweites, new ModulEingabe("Abschluss alt", 6, null, bereich.getId(), Semesterlage.UNBEKANNT, false,
                null, null, null, new ModulInfo("QQ-ABS", null, null, null, null, null, null, null, null, null, null), null));
        Long abs = modul(zweites, "QQ-ABS").id();
        Long w1 = modulService.modulAnlegen(zweites, new ModulEingabe("Eigene Voraussetzung", 6, null, bereich.getId(),
                Semesterlage.UNBEKANNT, false, null, null, null, null, null)).id();
        modulService.modulAendern(abs, new ModulEingabe("Abschluss alt", 6, null, bereich.getId(), Semesterlage.UNBEKANNT, false, null,
                null, null, null, null, new VoraussetzungenEingabe(List.of(List.of(w1)), null)));

        ergaenzen(zweites, paket);

        assertThat(modul(zweites, "QQ-B").hatVoraussetzungen()).isTrue();
        var detailB = modulService.detail(modul(zweites, "QQ-B").id()).voraussetzungen();
        assertThat(detailB.gruppen()).hasSize(1);
        assertThat(detailB.gruppen().get(0).get(0).kuerzel()).isEqualTo("QQ-A");
        var detailAbs = modulService.detail(abs).voraussetzungen();
        assertThat(detailAbs.gruppen()).as("die vorhandene Voraussetzung bleibt, es kommt nichts dazu").hasSize(1);
        assertThat(detailAbs.gruppen().get(0).get(0).name()).isEqualTo("Eigene Voraussetzung");
    }

    @Test
    void einNeuesModulMitSchonVergebenemNamenBekommtEinenZusatzStattEinesAbbruchs() {
        Long id = profilMitEigenemModul(null, false, null);
        // im Profil gibt es schon ein Modul "Beta" mit einem anderen Kürzel
        modulService.modulAnlegen(id, new ModulEingabe("Beta", 6, null, null, Semesterlage.UNBEKANNT, false, null, null, null,
                new ModulInfo("ZZ-9", null, null, null, null, null, null, null, null, null, null), null));

        ImportErgebnis e = ergaenzen(id, paket);

        assertThat(modul(id, "QQ-B").name()).isEqualTo("Beta (2)");
        assertThat(e.warnungen()).anyMatch(w -> w.text().contains("Beta (2)"));
    }

    @Test
    void derPlanZeigtNeuErgaenztUndVorhandenOhneDasProfilZuVeraendern() {
        Long id = profilMitEigenemModul(null, false, null);
        int vorher = modulService.alleModule(id).size();

        ImportErgaenzen.Plan plan = importService.ergaenzenPlan(paket, id);

        assertThat(modulService.alleModule(id)).hasSize(vorher);
        assertThat(plan.anzahl(ImportErgaenzen.Status.NEU)).isEqualTo(paket.anzahlModule() - 1);
        assertThat(plan.anzahl(ImportErgaenzen.Status.ERGAENZT)).isEqualTo(1);
        assertThat(plan.anzahl(ImportErgaenzen.Status.VORHANDEN)).isZero();
        ImportErgaenzen.ModulPlan a = plan.modul(paket.bereiche().get(0).module().get(0).nr());
        assertThat(a.status()).isEqualTo(ImportErgaenzen.Status.ERGAENZT);
        assertThat(a.felder()).isNotEmpty();
        assertThat(plan.bereiche().get(0).status()).isEqualTo(ImportErgaenzen.Status.VORHANDEN);
        assertThat(plan.bereiche().get(1).status()).isEqualTo(ImportErgaenzen.Status.NEU);
    }

    private ImportErgebnis ergaenzenMitModul(String kuerzel, String name) {
        Long id = studiengangService.profilAnlegen(ImportServiceTest.eingabe(paket, "Titel-Profil")).getId();
        modulService.modulAnlegen(id, new ModulEingabe(name, 6, null, null, Semesterlage.UNBEKANNT, false, null, null, null,
                new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null), null));
        return ergaenzen(id, paket);
    }

    @Test
    void einGleicherTitelErzeugtKeinenHinweisEinAbweichenderSchon() {
        // "alpha" statt "Alpha": gleicher normalisierter Titel
        assertThat(ergaenzenMitModul("QQ-A", " alpha ").warnungen()).noneMatch(w -> w.text().contains("Titel weicht ab"));

        ImportErgebnis e = ergaenzenMitModul("QQ-A", "Alpha eigen");
        assertThat(e.warnungen()).anyMatch(w -> w.stufe() == ImportWarnung.Stufe.PRUEFEN && w.text().contains("Titel weicht ab")
                && w.text().contains("QQ-A") && w.text().contains("Alpha eigen") && w.text().contains("Alpha“"));
    }

    @Test
    void auchEinSelbstVergebenesFreiwahlKuerzelMitAnderemTitelGibtDenHinweis() {
        // Das Modul ohne Kürzel im Konto bekommt vom Import FW-1; im Profil gibt es FW-1 schon, aber mit anderem Titel.
        ImportErgebnis e = ergaenzenMitModul("FW-1", "Etwas ganz anderes");
        assertThat(e.warnungen()).anyMatch(w -> w.text().contains("Titel weicht ab") && w.text().contains("FW-1")
                && w.text().contains("Etwas ganz anderes"));
    }

    @Test
    void beiAbweichendemTitelBleibtDasModulUnveraendertUndDerPlanZeigtDenStatus() {
        Long id = profilMitEigenemModul(null, false, null);
        var plan = importService.ergaenzenPlan(paket, id);
        var a = plan.modul(paket.bereiche().get(0).module().get(0).nr());
        assertThat(a.titelAbweicht()).isTrue();

        ergaenzen(id, paket);

        assertThat(modul(id, "QQ-A").name()).isEqualTo("Alpha eigen");
    }

    // ---------------------------------------------------------------- Ersetzen

    @Test
    void ersetzenLoeschtDieStudiumsdatenMitFolgenUndLegtSieNeuAnUndLaesstAllesAndereStehen() {
        Long id = neuesProfil();
        Long qqA = modul(id, "QQ-A").id();
        Long qqB = modul(id, "QQ-B").id();
        modulService.einplanen(qqB, 3);
        var profil = studiengangRepository.getReferenceById(id);
        Kalendereintrag aufgabe = new Kalendereintrag(profil, KalenderArt.UEBUNGSBLATT, "Blatt 1");
        aufgabe.setModul(modulRepository.getReferenceById(qqA));
        Long eintragId = kalenderRepository.save(aufgabe).getId();
        Job job = jobRepository.save(new Job(profil, "Nebenjob", Verguetung.LOHN, LocalDate.of(2026, 1, 1)));
        einstellungService.setzen(id, Option.EINHEITSDAUER, 90);
        ErsetzenFolgen folgen = importService.ersetzenFolgen(id);
        String profilName = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow().getName();

        ImportErgebnis e = ersetzen(id, paket);

        assertThat(folgen.bereiche()).isEqualTo(5);
        assertThat(folgen.module()).isEqualTo(8);
        assertThat(folgen.versuche()).isEqualTo(3);
        assertThat(folgen.semesterplanEintraege()).isEqualTo(1);
        assertThat(folgen.kalenderOhneModulbezug()).isEqualTo(1);
        // alles neu angelegt, ohne Dubletten: dieselbe Anzahl wie vorher, aber neue Ids
        assertThat(e.profilId()).isEqualTo(id);
        assertThat(e.module()).isEqualTo(8);
        assertThat(modulService.alleModule(id)).hasSize(8);
        assertThat(modulbereichService.modulbereicheVon(id)).hasSize(5);
        assertThat(modul(id, "QQ-A").id()).isNotEqualTo(qqA);
        assertThat(modulService.bestandVon(id).stream().mapToInt(ModulBestand::geplanteVersuche).sum())
                .as("der alte Eintrag im Semesterplan ist weg").isZero();
        // nach den bestehenden Löschregeln: der Kalendereintrag bleibt, verliert nur den Modulbezug
        assertThat(kalenderRepository.findById(eintragId)).isPresent();
        assertThat(kalenderRepository.findById(eintragId).orElseThrow().getModul()).isNull();
        // Arbeit, Einstellungen und Profildaten bleiben
        assertThat(jobRepository.findById(job.getId())).isPresent();
        assertThat(einstellungService.wert(id, Option.EINHEITSDAUER)).isEqualTo(90);
        assertThat(studiengangService.alleProfile()).extracting(p -> p.getName()).contains(profilName);
        // eine Voraussetzung zeigt auf das NEUE Modul
        var voraus = modulService.detail(modul(id, "QQ-B").id()).voraussetzungen();
        assertThat(voraus.gruppen().get(0).get(0).id()).isEqualTo(modul(id, "QQ-A").id());
        assertThat(modulService.alleModule(id).stream().filter(m -> m.status() == ModulStatus.BESTANDEN)).hasSize(2);
    }

    @Test
    void ersetzenLaesstEinAnderesProfilUnberuehrt() {
        Long id = neuesProfil();
        Long anderes = importService.importieren(paket, ImportServiceTest.eingabe(paket, "Anderes Profil")).profilId();

        ersetzen(id, paket);

        assertThat(modulService.alleModule(anderes)).hasSize(8);
        assertThat(modulbereichService.modulbereicheVon(anderes)).hasSize(5);
    }

    @Test
    void ersetzenFolgenZaehltNichtsBeiEinemLeerenProfil() {
        Long id = studiengangService.profilAnlegen(ImportServiceTest.eingabe(paket, "Leer")).getId();

        ErsetzenFolgen folgen = importService.ersetzenFolgen(id);

        assertThat(folgen.leer()).isTrue();
        assertThat(folgen).isEqualTo(new ErsetzenFolgen(0, 0, 0, 0, 0));
    }

    @Test
    void dieFolgenWerdenAusDenModulenGezaehlt() {
        var info = ModulInfo.LEER;
        ModulBestand a = new ModulBestand(1L, "A", "A", 6, null, null, Semesterlage.UNBEKANNT, false, 2, 1, 1, false, info, Map.of(), null);
        ModulBestand b = new ModulBestand(2L, "B", "B", 6, null, null, Semesterlage.UNBEKANNT, false, 1, 0, 1, false, info, Map.of(), null);

        assertThat(ErsetzenFolgen.aus(2, List.of(a, b), 4)).isEqualTo(new ErsetzenFolgen(2, 2, 3, 2, 4));
        assertThat(ErsetzenFolgen.aus(2, List.of(a, b), 4).leer()).isFalse();
    }

    @Test
    void dasNeueProfilVerhaeltSichWieBisher() {
        ImportErgebnis e = importService.importieren(paket, ImportZiel.neuesProfil(ImportServiceTest.eingabe(paket, "Neues Profil")));

        assertThat(e.profilName()).isEqualTo("Neues Profil");
        assertThat(e.module()).isEqualTo(8);
        assertThat(e.ergaenzteModule()).isZero();
        assertThat(e.vorhandeneModule()).isZero();
        assertThat(modulService.alleModule(e.profilId())).hasSize(8);
    }
}
