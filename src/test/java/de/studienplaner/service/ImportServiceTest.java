package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Import in eine Speicher-Datenbank mit erfundenen Daten; geprüft wird auch, wie die Anzeigen mit Versuchen ohne Semester umgehen. */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class, PrognoseService.class, EinstellungService.class, KlausurService.class, PlanerService.class})
class ImportServiceTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PrognoseService prognoseService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private PlanerService planerService;

    private ImportVorschau vorschau;

    @BeforeEach
    void vorbereiten() {
        vorschau = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch());
    }

    /** Die bestätigten Profilangaben für ein Paket (der Vorschlag mit einem eingegebenen Namen). */
    static ProfilEingabe eingabe(ImportPaket paket, String name) {
        ProfilEingabe v = paket.profilVorschlag();
        return new ProfilEingabe(name, v.abschluss(), v.aktuellesSemester(), v.gesamtCp(), v.regelstudienzeit(), v.erreichteCp(),
                v.erlaubteVersuche(), v.ersteSemesterLage(), v.nutzerName());
    }

    static ImportErgebnis importPaket(ImportService service, ImportPaket paket) {
        return service.importieren(paket, eingabe(paket, "Import-Profil"));
    }

    private ImportErgebnis importieren() {
        return importPaket(importService, vorschau.paket(new ImportAuswahl()));
    }

    private ModulZeile zeile(Long profilId, String kuerzelOderName) {
        return modulService.alleModule(profilId).stream().filter(m -> m.name().equals(kuerzelOderName)).findFirst().orElseThrow();
    }

    @Test
    void vollstaendigerImportLegtEinNeuesProfilAn() {
        ImportErgebnis e = importieren();

        assertThat(e.profilName()).isEqualTo("Import-Profil");
        assertThat(e.bereiche()).isEqualTo(5);
        assertThat(e.module()).isEqualTo(8);
        assertThat(e.bestandenMitNote()).isEqualTo(1);
        assertThat(e.bestandenOhneNote()).isEqualTo(1);
        assertThat(e.voraussetzungen()).isEqualTo(2);
        assertThat(e.warnungen()).isNotEmpty();

        var profil = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(e.profilId())).findFirst().orElseThrow();
        assertThat(profil.getGesamtCp()).isEqualTo(27);
        assertThat(profil.getAbschluss()).isEqualTo(Abschluss.BACHELOR);
        assertThat(profil.getErreichteCp()).isZero();

        List<Modulbereich> bereiche = modulbereichService.modulbereicheVon(e.profilId());
        assertThat(bereiche).extracting(Modulbereich::getName).containsExactlyInAnyOrder("Wirtschaftsinformatik Pflichtmodule",
                "Wahlpflichtbereich", "Freier Wahlbereich", "Abschlussmodul", "Nicht zugeordnet");
        Modulbereich wi = bereiche.stream().filter(b -> b.getName().startsWith("Wirtschaft")).findFirst().orElseThrow();
        Modulbereich frei = bereiche.stream().filter(b -> b.getName().startsWith("Freier")).findFirst().orElseThrow();
        Modulbereich abschluss = bereiche.stream().filter(b -> b.getName().startsWith("Abschluss")).findFirst().orElseThrow();
        assertThat(wi.getFarbe()).isEqualTo("LILA");
        assertThat(frei.getFarbe()).isEqualTo("ROSA");
        assertThat(abschluss.getFarbe()).isEqualTo("ORANGE");
        assertThat(wi.getWertung()).isEqualTo(Wertung.NORMAL);
        assertThat(frei.getWertung()).isEqualTo(Wertung.OHNE);
        assertThat(abschluss.getWertung()).isEqualTo(Wertung.VIERFACH);
        assertThat(wi.getMindestCp()).isEqualTo(12);
        assertThat(modulService.alleModule(e.profilId())).hasSize(8);
    }

    @Test
    void modulfelderHerkunftUndFreiwahlOhneHandbuchfelder() {
        ImportErgebnis e = importieren();

        ModulZeile alpha = zeile(e.profilId(), "Alpha");
        ModulDetail detail = modulService.detail(alpha.id());
        assertThat(detail.info().kuerzel()).isEqualTo("QQ-A");
        assertThat(detail.info().praesenzStunden()).isEqualTo(56);
        assertThat(detail.info().selbststudiumStunden()).isEqualTo(124);
        assertThat(detail.info().pruefungMinuten()).isEqualTo(90);
        assertThat(detail.semesterTyp()).isEqualTo(Semesterlage.WINTER);
        assertThat(detail.herkunft()).containsEntry(ModulFeld.PRAESENZ, Herkunft.PDF).containsEntry(ModulFeld.KUERZEL, Herkunft.PDF);

        ModulZeile frei = zeile(e.profilId(), "Kurs ohne Kürzel");
        ModulDetail freiDetail = modulService.detail(frei.id());
        assertThat(freiDetail.info().kuerzel()).isEqualTo("FW-1");
        assertThat(freiDetail.herkunft()).containsEntry(ModulFeld.KUERZEL, Herkunft.VORSCHLAG);
        assertThat(freiDetail.semesterTyp()).isEqualTo(Semesterlage.BEIDE);
        assertThat(freiDetail.info().praesenzStunden()).isNull();
        assertThat(freiDetail.info().pruefungMinuten()).isNull();
        assertThat(freiDetail.info().pruefungsform()).isNull();
    }

    @Test
    void voraussetzungenSindAlsEigeneEintraegeAngelegt() {
        ImportErgebnis e = importieren();

        VoraussetzungenDetail beta = modulService.detail(zeile(e.profilId(), "Beta").id()).voraussetzungen();
        assertThat(beta.gruppen()).hasSize(1);
        assertThat(beta.gruppen().get(0)).extracting(VoraussetzungenDetail.Ziel::name).containsExactly("Alpha");
        VoraussetzungenDetail abschluss = modulService.detail(zeile(e.profilId(), "Abschluss").id()).voraussetzungen();
        assertThat(abschluss.gruppen()).isEmpty();
        assertThat(abschluss.mindestCp()).isEqualTo(120);
    }

    @Test
    void bestandeneModuleHabenEinenVersuchOhneSemesterUndAlleAnzeigenKommenDamitKlar() {
        ImportErgebnis e = importieren();
        Long id = e.profilId();

        ModulZeile alpha = zeile(id, "Alpha");
        assertThat(alpha.nachgetragen()).isTrue();
        assertThat(alpha.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(alpha.note()).isEqualTo(2.0);
        assertThat(alpha.bestandenSemester()).isNull();
        assertThat(zeile(id, "Fremdes Fach").note()).isNull();
        assertThat(zeile(id, "Beta").status()).isNotEqualTo(ModulStatus.BESTANDEN);

        // Statistik: bestandene Punkte zählen, die Note geht ein; das freie Wahlmodul zählt nicht in die Note
        Statistik statistik = statistikService.statistikVon(id);
        assertThat(statistik.erreichteCp()).isEqualTo(9);
        assertThat(statistik.notenschnitt()).isEqualByComparingTo(new BigDecimal("2.00"));
        assertThat(statistik.bestandeneCpJeSemester()).isEmpty();
        assertThat(statistikService.modulUebersichtVon(id)).isNotNull();

        // Prognose: Gesamtnote aus der einen benoteten Wertung
        PrognoseDaten daten = prognoseService.datenVon(id);
        assertThat(prognoseService.aktuelleGesamtnote(daten)).isPresent();
        assertThat(prognoseService.wertungenVon(id)).isNotEmpty();

        // Klausurübersicht: Versuche ohne Semester stehen unter "ohne Semester", ohne Ausnahme und mit Ergebnis
        List<KlausurZeile> klausuren = klausurService.klausurUebersicht(id, true);
        assertThat(klausuren).hasSize(2);
        assertThat(klausuren).allMatch(k -> k.semester() == null && k.ergebnis() == Versuchsergebnis.BESTANDEN);
        assertThat(klausurService.klausurUebersicht(id, false)).isEmpty();

        // Planer: Knoten ohne Ausnahme, die nachgetragenen Module stehen unter "Anerkannt"
        var knoten = planerService.knoten(id);
        assertThat(knoten).isNotEmpty();
        assertThat(knoten).filteredOn(k -> k.art() == PlanerKnoten.Art.ANERKANNT).isNotEmpty();
        assertThat(modulService.versucheImSemester(id, 1)).isEmpty();
        assertThat(modulService.einplanbareModule(id)).extracting(ModulZeile::name).doesNotContain("Alpha", "Fremdes Fach");
    }

    @Test
    void jederImportLegtEinWeiteresProfilMitDemEingegebenenNamenAn() {
        ImportPaket paket = vorschau.paket(new ImportAuswahl());
        ImportErgebnis erster = importService.importieren(paket, eingabe(paket, "Erstes Studium"));
        ImportErgebnis zweiter = importService.importieren(paket, eingabe(paket, "Zweites Studium"));

        assertThat(erster.profilName()).isEqualTo("Erstes Studium");
        assertThat(zweiter.profilName()).isEqualTo("Zweites Studium");
        assertThat(modulService.alleModule(erster.profilId())).hasSize(8);
        assertThat(modulService.alleModule(zweiter.profilId())).hasSize(8);
        assertThat(zeile(zweiter.profilId(), "Alpha").id()).isNotEqualTo(zeile(erster.profilId(), "Alpha").id());
    }

    @Test
    void dasProfilTraegtDieBestaetigtenAngabenUndDieGesamtPunkteAusDemKonto() {
        ImportPaket paket = vorschau.paket(new ImportAuswahl());
        ProfilEingabe vorschlag = paket.profilVorschlag();
        assertThat(vorschlag.name()).isEqualTo("Beispielkunde");
        assertThat(vorschlag.gesamtCp()).isEqualTo(27);
        ProfilEingabe eingabe = new ProfilEingabe("Mein Weg", Abschluss.BACHELOR, 3, vorschlag.gesamtCp(), 8, 0, 3,
                Semesterlage.SOMMER, "Test");

        Long id = importService.importieren(paket, eingabe).profilId();
        var profil = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();

        assertThat(profil.getName()).isEqualTo("Mein Weg");
        assertThat(profil.getAktuellesSemester()).isEqualTo(3);
        assertThat(profil.getGesamtCp()).isEqualTo(27);
        assertThat(profil.getRegelstudienzeit()).isEqualTo(8);
        assertThat(profil.getErlaubteVersuche()).isEqualTo(3);
        assertThat(profil.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(profil.getNutzerName()).isEqualTo("Test");
    }

    @Test
    void ungueltigeProfilangabenWerdenAbgelehntOhneEtwasZuSpeichern() {
        ImportPaket paket = vorschau.paket(new ImportAuswahl());
        int vorher = studiengangService.alleProfile().size();
        ProfilEingabe leer = eingabe(paket, " ");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> studiengangService.profilPruefen(leer))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Namen");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> importService.importieren(paket, leer))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(studiengangService.alleProfile()).hasSize(vorher);
    }

    @Test
    void einVorhandenesProfilBleibtUnveraendert() {
        Long vorhanden = studiengangService.profilAnlegen("Mein Profil", Abschluss.MASTER, 3, 120, 4, 10, 3, Semesterlage.SOMMER).getId();
        Long bereich = modulbereichService.modulbereichAnlegen(vorhanden, "Eigener Bereich", 30, null, null, 0).getId();
        modulService.modulAnlegen(vorhanden, "Alpha", 6, null, bereich, Semesterlage.BEIDE, false, null);

        ImportErgebnis e = importieren();

        assertThat(e.profilId()).isNotEqualTo(vorhanden);
        assertThat(studiengangService.alleProfile()).extracting(p -> p.getName()).contains("Mein Profil", "Import-Profil");
        var profil = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(vorhanden)).findFirst().orElseThrow();
        assertThat(profil.getGesamtCp()).isEqualTo(120);
        assertThat(profil.getErreichteCp()).isEqualTo(10);
        assertThat(profil.getAbschluss()).isEqualTo(Abschluss.MASTER);
        assertThat(modulbereichService.modulbereicheVon(vorhanden)).extracting(Modulbereich::getName).containsExactly("Eigener Bereich");
        assertThat(modulService.alleModule(vorhanden)).hasSize(1);
        // derselbe Modulname in zwei Profilen ist kein Konflikt
        assertThat(modulService.alleModule(e.profilId())).extracting(ModulZeile::name).contains("Alpha");
    }

    @Test
    void abgewaehlteModuleUndBereicheFehlenImProfil() {
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.modulWaehlen(vorschau.module().stream().filter(m -> "QQ-W2".equals(m.kuerzel())).findFirst().orElseThrow().id(), false);
        auswahl.bereichWaehlen(3, false);

        ImportErgebnis e = importPaket(importService, vorschau.paket(auswahl));

        assertThat(e.bereiche()).isEqualTo(4);
        assertThat(e.module()).isEqualTo(6);
        assertThat(modulService.alleModule(e.profilId())).extracting(ModulZeile::name).doesNotContain("Wahl zwei", "Abschluss");
        assertThat(modulbereichService.modulbereicheVon(e.profilId())).extracting(Modulbereich::getName)
                .doesNotContain("Abschlussmodul");
    }

    @Test
    void ohneErgebnisseGibtEsKeineNachgetragenenModule() {
        ImportAuswahl auswahl = new ImportAuswahl();
        auswahl.ergebnisseUebernehmen(false);

        ImportErgebnis e = importPaket(importService, vorschau.paket(auswahl));

        assertThat(e.bestandenMitNote() + e.bestandenOhneNote()).isZero();
        assertThat(modulService.alleModule(e.profilId())).noneMatch(ModulZeile::nachgetragen);
        assertThat(statistikService.statistikVon(e.profilId()).erreichteCp()).isZero();
    }

    @Test
    void unmoeglicheHandbuchangabenWerdenMitHinweisWeggelassenStattDenImportZuStoppen() {
        // 3 Punkte, aber 9 Übungspunkte laut Handbuch: unmöglich, wird nicht gespeichert
        var h = new HandbuchModul("QQ-X", "Seltsam", HandbuchModul.Typ.PFLICHT, null, new BigDecimal("3"), new BigDecimal("9"), 10, 10,
                "Keine", List.of(), false, null, null, null, null, null, null, Semesterlage.WINTER, false, java.util.Map.of(), 3);
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(new LeistungskontoErgebnis.Bereich("Grundlagen",
                new BigDecimal("3"), null, "Offen", List.of(new LeistungskontoErgebnis.Modul("QQ-X", "Seltsam", false, null, null, false,
                "Offen", 5)), 2)), null, new BigDecimal("3"), null, List.of());
        var v = ImportVorschau.erstellen(konto, new HandbuchErgebnis("Beispielkunde", null, false, List.of(h), List.of()));

        ImportErgebnis e = importPaket(importService, v.paket(new ImportAuswahl()));

        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("nicht übernommen"));
        assertThat(modulService.detail(zeile(e.profilId(), "Seltsam").id()).info().uebungsCp()).isNull();
        assertThat(modulService.detail(zeile(e.profilId(), "Seltsam").id()).info().kuerzel()).isEqualTo("QQ-X");
    }

    @Test
    void dieGesamtnoteDesImportiertenProfilsIstDieDesKontos() {
        var module = List.of(
                new LeistungskontoErgebnis.Modul("ZA-1", "Erstes", false, new BigDecimal("6"), new BigDecimal("1.0"), false, "Bestanden", 5),
                new LeistungskontoErgebnis.Modul("ZA-2", "Zweites", false, new BigDecimal("3"), new BigDecimal("2.0"), false, "Bestanden", 6),
                new LeistungskontoErgebnis.Modul("ZA-3", "Drittes", false, new BigDecimal("3"), null, true, "Bestanden", 7));
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(new LeistungskontoErgebnis.Bereich("Grundlagen Pflicht",
                new BigDecimal("12"), new BigDecimal("12"), "Offen", module, 2)), new BigDecimal("12"), new BigDecimal("12"),
                new BigDecimal("1.33"), List.of());
        var handbuch = new HandbuchErgebnis("Bachelor Beispielkunde", null, false, List.of(), List.of());

        ImportErgebnis e = importPaket(importService, ImportVorschau.erstellen(konto, handbuch).paket(new ImportAuswahl()));

        // (6 x 1,0 + 3 x 2,0) / 9 = 1,33; das Modul mit "b" zählt zu den Punkten, nicht zur Note
        assertThat(prognoseService.aktuelleGesamtnote(prognoseService.datenVon(e.profilId()))).contains(konto.gesamtnote());
        assertThat(statistikService.statistikVon(e.profilId()).erreichteCp()).isEqualTo(12);
    }
}
