package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Nur lokal (-Dstine.probe=true und die echten Dateien in docs/intern): Importiert in eine Speicher-Datenbank (nicht data/, keine
 * Dateien) und gibt NUR Zahlen sowie Bereichsnamen mit Farb- und Wertungsvorschlag aus.
 * Befehl: mvn test -Dtest=StineProbeImportTest -Dstine.probe=true
 */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class, PrognoseService.class, EinstellungService.class})
class StineProbeImportTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PrognoseService prognoseService;
    @Autowired
    private ModulService modulService;

    @Test
    void importZahlenAusgeben() throws IOException {
        Path pdf = Path.of("docs/intern/Modulhandbuch.pdf");
        Path konto = Path.of("docs/intern/leistungskonto-original.txt");
        Assumptions.assumeTrue(Boolean.getBoolean("stine.probe") && Files.exists(pdf) && Files.exists(konto));

        var k = LeistungskontoParser.lesen(Files.readString(konto));
        var h = HandbuchParser.lesen(HandbuchTextQuelle.seiten(pdf));
        var vorschau = ImportVorschau.erstellen(k, h);
        var ohneKonto = ImportVorschau.erstellen(null, h);
        System.out.println("PROBE Ohne Konto: Bereiche=" + ohneKonto.bereiche().size() + ", Module=" + ohneKonto.module().size()
                + ", Module in Nicht zugeordnet=" + ohneKonto.module().stream()
                        .filter(m -> ohneKonto.bereiche().get(m.bereichIndex()).fehlt()).count());
        for (var b : vorschau.bereiche()) {
            System.out.println("PROBE Bereich: " + b.name() + " -> Farbe " + b.farbe().getAnzeigename() + ", Wertung "
                    + b.wertung().getKurzname() + ", Pflicht-Punkte " + b.mindestCp() + (b.ergaenzt() ? " (von der App ergaenzt)" : ""));
        }
        var aus = vorschau.module();
        System.out.println("PROBE Vorschau: Module=" + aus.size() + ", aus Handbuch=" + aus.stream().filter(m -> m.handbuch() != null).count()
                + ", aus Konto zusaetzlich=" + aus.stream().filter(m -> m.handbuch() == null).count()
                + ", bestanden mit Note=" + aus.stream().filter(m -> m.bestanden() && m.note() != null).count()
                + ", bestanden nur b=" + aus.stream().filter(m -> m.bestanden() && m.note() == null).count()
                + ", in Nicht zugeordnet=" + aus.stream().filter(m -> vorschau.bereiche().get(m.bereichIndex()).fehlt()).count()
                + ", mit Fehlt-Angaben=" + aus.stream().filter(m -> !m.fehlt().isEmpty()).count()
                + ", Hinweise=" + vorschau.warnungen().size());
        ImportErgebnis e = ImportServiceTest.importPaket(importService, vorschau.paket(new ImportAuswahl()));
        var module = modulService.alleModule(e.profilId());
        var statistik = statistikService.statistikVon(e.profilId());
        var daten = prognoseService.datenVon(e.profilId());
        System.out.println("PROBE Import: Bereiche=" + e.bereiche() + ", Module=" + e.module()
                + ", Versuche bestanden mit Note=" + e.bestandenMitNote() + ", nur b=" + e.bestandenOhneNote()
                + ", Voraussetzungen=" + e.voraussetzungen() + ", Hinweise=" + e.warnungen().size()
                + ", Summe bestandener Punkte=" + statistik.erreichteCp()
                + ", Gesamtnote importiertes Profil=" + prognoseService.aktuelleGesamtnote(daten).orElse(null)
                + ", Gesamtnote laut Konto=" + k.gesamtnote()
                + ", Module im Profil=" + module.size());
        for (Modulbereich b : modulbereichService.modulbereicheVon(e.profilId())) {
            System.out.println("PROBE importiert: " + b.getName() + " Farbe=" + b.getFarbe() + " Wertung=" + b.getWertung()
                    + " Pflichtbereich=" + b.isPflichtbereich() + " Module=" + b.getModule().size());
        }
    }
}
