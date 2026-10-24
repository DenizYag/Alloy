package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ohne die Test-Transaktion: Hier zählt, was nach einem Fehler wirklich in der Datenbank steht. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class})
class ImportServiceRollbackTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;

    private static ImportPaket.Modul modul(int nr, String kuerzel, String name) {
        return new ImportPaket.Modul(nr, kuerzel, name, 6, Semesterlage.UNBEKANNT,
                new ModulInfo(kuerzel, null, null, null, null, null, null, null, null, null, null), Map.of(), false, null, List.of(), null, null);
    }

    @Test
    void einFehlerInDerMitteLaesstKeinHalbesProfilZurueck() {
        int vorher = studiengangService.alleProfile().size();
        // Der zweite Bereich trägt denselben Namen wie der erste: Der Bereichsservice lehnt ihn ab, nachdem Profil, erster Bereich
        // und sein Modul schon angelegt sind.
        ImportPaket paket = new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Grundlagen", 12, false, "BLAU", Wertung.NORMAL, List.of(modul(0, "RB-1", "Eins"))),
                new ImportPaket.Bereich("grundlagen", 12, false, "LILA", Wertung.NORMAL, List.of(modul(1, "RB-2", "Zwei")))), List.of());

        assertThatThrownBy(() -> ImportServiceTest.importPaket(importService, paket)).isInstanceOf(IllegalArgumentException.class);

        assertThat(studiengangService.alleProfile()).hasSize(vorher);
        assertThat(studiengangService.alleProfile()).extracting(p -> p.getName()).doesNotContain("Import-Profil");
    }

    @Test
    void einFehlerBeiDenModulenRolltAuchDieBereicheZurueck() {
        int vorher = studiengangService.alleProfile().size();
        // Zwei Module mit demselben Namen: Der zweite Aufruf scheitert, das Profil und das erste Modul dürfen nicht bleiben.
        ImportPaket paket = new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Grundlagen", 12, false, "BLAU", Wertung.NORMAL,
                        List.of(modul(0, "RB-1", "Gleich"), modul(1, "RB-2", "Gleich")))), List.of());

        assertThatThrownBy(() -> ImportServiceTest.importPaket(importService, paket)).isInstanceOf(IllegalArgumentException.class);

        assertThat(studiengangService.alleProfile()).hasSize(vorher);
    }

    private ImportPaket gueltig() {
        return new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Grundlagen", 12, false, "BLAU", Wertung.NORMAL,
                        List.of(modul(0, "RB-1", "Eins"), modul(1, "RB-2", "Zwei")))), List.of());
    }

    @Test
    void einFehlerBeimErsetzenLaesstDenAltenStandStehen() {
        Long id = importService.importieren(gueltig(), ImportServiceTest.eingabe(gueltig(), "Altes Profil")).profilId();
        // Der Ersatz scheitert beim zweiten Modul (gleicher Name), nachdem das Alte schon gelöscht ist: alles wird zurückgerollt.
        ImportPaket kaputt = new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Neu", 12, false, "BLAU", Wertung.NORMAL,
                        List.of(modul(0, "RN-1", "Gleich"), modul(1, "RN-2", "Gleich")))), List.of());

        assertThatThrownBy(() -> importService.importieren(kaputt, ImportZiel.bestehend(id, ImportZiel.Modus.ERSETZEN)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(modulService.alleModule(id)).extracting(ModulZeile::name).containsExactlyInAnyOrder("Eins", "Zwei");
        assertThat(modulbereichService.modulbereicheVon(id)).extracting(b -> b.getName()).containsExactly("Grundlagen");
    }

    @Test
    void einFehlerBeimErgaenzenMachtAuchDieErgaenzungenRueckgaengig() {
        // Das Profil hat RB-1 ohne Studienleistung; der Import ergänzt sie und scheitert danach an einem Modul ohne Punkte.
        ImportPaket start = new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Grundlagen", 12, false, "BLAU", Wertung.NORMAL, List.of(modul(0, "RB-1", "Eins")))), List.of());
        Long id = importService.importieren(start, ImportServiceTest.eingabe(start, "Altes Profil")).profilId();
        ModulInfo mit = new ModulInfo("RB-1", "Ergänzte Leistung", null, null, null, null, null, null, null, null, null);
        ImportPaket.Modul ergaenzt = new ImportPaket.Modul(0, "RB-1", "Eins", 6, Semesterlage.UNBEKANNT, mit, Map.of(), false, null,
                List.of(), null, null);
        ImportPaket.Modul ohnePunkte = new ImportPaket.Modul(1, "RB-9", "Neun", 0, Semesterlage.UNBEKANNT,
                new ModulInfo("RB-9", null, null, null, null, null, null, null, null, null, null), Map.of(), false, null, List.of(), null,
                null);
        ImportPaket kaputt = new ImportPaket("Beispielkunde", Abschluss.BACHELOR, 60, 2, List.of(
                new ImportPaket.Bereich("Grundlagen", 12, false, "BLAU", Wertung.NORMAL, List.of(ergaenzt, ohnePunkte))), List.of());

        assertThatThrownBy(() -> importService.importieren(kaputt, ImportZiel.bestehend(id, ImportZiel.Modus.ERGAENZEN)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(modulService.alleModule(id)).hasSize(1);
        assertThat(modulService.bestandVon(id).get(0).info().studienleistung()).isNull();
    }
}
