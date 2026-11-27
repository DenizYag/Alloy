package de.studienplaner.service;

import de.studienplaner.model.Studiengang;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 10 (Prüfung 26.11.): Ein Profil ohne Studium (aus dem Onboarding) bekommt sein Studium aus dem Stine-Import. Vorher lehnte der
 * Import die Modulbereiche ab (Platzhalter 1 Gesamt-Punkt), und nichts wurde gespeichert. Erfundene Daten.
 */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class, PrognoseService.class, EinstellungService.class, KlausurService.class, PlanerService.class})
class Runde10StudiumTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private StudiengangService studiengaenge;
    @Autowired
    private ModulService module;

    @Test
    void stineImportInEinProfilOhneStudiumLegtDasStudiumAnUndSpeichertAlleModule() {
        Studiengang ohne = studiengaenge.profilOhneStudium("Max Muster", null);
        ImportPaket paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());

        ImportErgebnis e = importService.importieren(paket, ImportZiel.bestehend(ohne.getId(), ImportZiel.Modus.ERGAENZEN));

        assertThat(e.module()).isEqualTo(8);
        assertThat(module.alleModule(ohne.getId())).hasSize(8);
        Studiengang danach = studiengaenge.alleProfile().stream().filter(p -> p.getId().equals(ohne.getId())).findFirst().orElseThrow();
        assertThat(danach.isStudiumAngelegt()).isTrue();
        assertThat(danach.getGesamtCp()).isEqualTo(paket.profilVorschlag().gesamtCp());
        assertThat(danach.getRegelstudienzeit()).isEqualTo(paket.profilVorschlag().regelstudienzeit());
        assertThat(danach.getNutzerName()).isEqualTo("Max Muster");
    }

    /** Der Import nennt Profile so, wie sie heute heißen: mit dem Namen der Person, nicht mit dem Studiengang. */
    @Test
    void derImportNenntProfileMitDemNamenDerPerson() {
        Studiengang ohne = studiengaenge.profilOhneStudium("Max Muster", null);
        ImportPaket paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());

        assertThat(importService.profile()).extracting(ProfilKurz::name).containsExactly("Max Muster");
        ImportErgebnis e = importService.importieren(paket, ImportZiel.bestehend(ohne.getId(), ImportZiel.Modus.ERGAENZEN));
        assertThat(e.profilName()).isEqualTo("Max Muster");
        assertThat(importService.profile()).extracting(ProfilKurz::name).containsExactly("Max Muster");
    }
}
