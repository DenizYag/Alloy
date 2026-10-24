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
}
