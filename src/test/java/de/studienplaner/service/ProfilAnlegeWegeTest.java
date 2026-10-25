package de.studienplaner.service;

import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Alle Wege, auf denen ein Profil entsteht oder verändert wird (von Hand, Import als neues Profil, Import Ersetzen, Import Ergänzen),
 * setzen dieselben Standardwerte: keine eigenen Optionen, Lernplaner-Optionen auf Standard, und ein vorhandener Nutzername bleibt.
 * Die Weisheit des Tages hängt nur davon ab, dass der linke Kopf des Menüs sie nicht verdrängt (siehe ZitatSichtbarTest), nicht von
 * einem gespeicherten Wert pro Profil.
 */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        EinstellungService.class})
class ProfilAnlegeWegeTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private StudiengangRepository studiengangRepository;

    private void gleicheStandards(Long id, String weg) {
        assertThat(einstellungService.alle(id)).as(weg).allMatch(EinstellungService.OptionsZeile::istStandard);
        assertThat(einstellungService.lernOptionen(id)).as(weg).isEqualTo(LernOptionen.standard());
        assertThat(einstellungService.tippsAn(id)).as(weg).isTrue();
        assertThat(Leistungseinheit.Bezeichnung.von(einstellungService.wert(id, Option.EINHEIT_BEZEICHNUNG))).as(weg)
                .isEqualTo(Leistungseinheit.Bezeichnung.von(0));
    }

    @Test
    void jederAnlegeWegSetztDieselbenStandardwerteUndLaesstDenNutzernamenStehen() {
        ImportPaket paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());

        Long manuell = studiengangService.profilAnlegen(ImportServiceTest.eingabe(paket, "Von Hand")).getId();
        gleicheStandards(manuell, "von Hand");

        Long importiert = importService.importieren(paket, ImportServiceTest.eingabe(paket, "Importiert")).profilId();
        gleicheStandards(importiert, "Import als neues Profil");

        Studiengang profil = studiengangRepository.findById(manuell).orElseThrow();
        profil.setNutzerName("Alex");
        studiengangRepository.save(profil);
        importService.importieren(paket, ImportZiel.bestehend(manuell, ImportZiel.Modus.ERSETZEN));
        gleicheStandards(manuell, "Import Ersetzen");
        assertThat(studiengangRepository.findById(manuell).orElseThrow().getNutzerName()).isEqualTo("Alex");

        importService.importieren(paket, ImportZiel.bestehend(manuell, ImportZiel.Modus.ERGAENZEN));
        gleicheStandards(manuell, "Import Ergänzen");
        assertThat(studiengangRepository.findById(manuell).orElseThrow().getNutzerName()).isEqualTo("Alex");

        // Vorhandene Nutzerwahlen werden nie überschrieben
        einstellungService.setzen(manuell, Option.LERN_TAGESLIMIT, 8);
        importService.importieren(paket, ImportZiel.bestehend(manuell, ImportZiel.Modus.ERGAENZEN));
        assertThat(einstellungService.wert(manuell, Option.LERN_TAGESLIMIT)).isEqualTo(8);
    }
}
