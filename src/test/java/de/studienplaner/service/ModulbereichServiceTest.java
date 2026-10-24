package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den ModulbereichService mit einer Datenbank im Arbeitsspeicher.
 * Den StudiengangService und den FehlversuchService importieren wir mit,
 * um bequem einen Studiengang und Module anzulegen.
 */
@DataJpaTest
@Import({ModulbereichService.class, StudiengangService.class, FehlversuchService.class})
class ModulbereichServiceTest {

    @Autowired
    private ModulbereichService service;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private FehlversuchService fehlversuchService;

    @Autowired
    private StudiengangRepository studiengangRepository;

    @Autowired
    private ModulbereichRepository modulbereichRepository;

    @Autowired
    private ModulRepository modulRepository;

    // Damit leeren wir den JPA-Zwischenspeicher und laden danach wirklich aus der DB.
    @Autowired
    private TestEntityManager entityManager;

    private Long studiengangId;

    @BeforeEach
    void vorbereiten() {
        // Jeder Test bekommt einen frischen Studiengang mit 180 Gesamt-CP.
        studiengangId = studiengangService
                .profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER)
                .getId();
    }

    @Test
    void gueltigerBereichWirdGespeichertUndGefunden() {
        Modulbereich angelegt = service.modulbereichAnlegen(
                studiengangId, " Pflicht ", 90, 10, 12, 0);

        assertThat(angelegt.getId()).isNotNull();

        List<Modulbereich> bereiche = service.modulbereicheVon(studiengangId);
        assertThat(bereiche).hasSize(1);
        assertThat(bereiche.get(0).getName()).isEqualTo("Pflicht"); // Leerzeichen entfernt
        assertThat(bereiche.get(0).getMindestModule()).isEqualTo(10);
        assertThat(bereiche.get(0).getMaximalModule()).isEqualTo(12);
    }

    @Test
    void wertungWirdGespeichertUndBleibtBeimAendernOhneAngabe() {
        Modulbereich angelegt = service.modulbereichAnlegen(studiengangId, "Abschluss", 12, false, null, null, 0,
                de.studienplaner.model.Wertung.VIERFACH);
        entityManager.flush();
        entityManager.clear();
        assertThat(service.modulbereicheVon(studiengangId).get(0).getWertung())
                .isEqualTo(de.studienplaner.model.Wertung.VIERFACH);

        // Die alte Signatur ohne Wertung lässt sie unverändert.
        service.modulbereichAendern(angelegt.getId(), "Abschluss", 12, null, null, 0);
        entityManager.flush();
        entityManager.clear();
        assertThat(service.modulbereicheVon(studiengangId).get(0).getWertung())
                .isEqualTo(de.studienplaner.model.Wertung.VIERFACH);
    }

    @Test
    void wertungSetzenAendertNurDieWertungDesBereichs() {
        Modulbereich angelegt = service.modulbereichAnlegen(studiengangId, "Pflicht", 60, null, null, 0);
        service.wertungSetzen(angelegt.getId(), de.studienplaner.model.Wertung.OHNE);
        entityManager.flush();
        entityManager.clear();
        Modulbereich danach = service.modulbereicheVon(studiengangId).get(0);
        assertThat(danach.getWertung()).isEqualTo(de.studienplaner.model.Wertung.OHNE);
        assertThat(danach.getMindestCp()).isEqualTo(60);
    }

    @Test
    void ohneAngabeZaehltDerBereichNormalBeimAnlegenAendernUndSetzen() {
        Modulbereich angelegt = service.modulbereichAnlegen(studiengangId, "Pflicht", 60, null, null, 0);
        entityManager.flush();
        entityManager.clear();
        assertThat(service.modulbereicheVon(studiengangId).get(0).getWertung())
                .isEqualTo(de.studienplaner.model.Wertung.NORMAL);

        service.modulbereichAendern(angelegt.getId(), "Pflicht", 60, false, null, null, 0, null);
        assertThat(service.modulbereicheVon(studiengangId).get(0).getWertung())
                .isEqualTo(de.studienplaner.model.Wertung.NORMAL);

        service.wertungSetzen(angelegt.getId(), de.studienplaner.model.Wertung.OHNE);
        service.wertungSetzen(angelegt.getId(), null);
        assertThat(service.modulbereicheVon(studiengangId).get(0).getWertung())
                .isEqualTo(de.studienplaner.model.Wertung.NORMAL);
    }

    @Test
    void doppelterNameWirdAbgelehnt() {
        service.modulbereichAnlegen(studiengangId, "Pflicht", 60, null, null, 0);

        // Andere Schreibweise, aber derselbe Name.
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "pflicht", 20, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Studiengang schon");
    }

    @Test
    void mindestModuleGroesserAlsMaximalModuleWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "Wahlpflicht", 30, 5, 3, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Höchstanzahl");
    }

    @Test
    void summeDerMindestCpUeberGesamtCpWirdAbgelehnt() {
        service.modulbereichAnlegen(studiengangId, "Pflicht", 100, null, null, 0);

        // 100 + 90 = 190 > 180
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "Wahlpflicht", 90, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("(190)")
                .hasMessageContaining("(180)");

        // Der abgelehnte Bereich wurde nicht gespeichert.
        assertThat(service.modulbereicheVon(studiengangId))
                .extracting(Modulbereich::getName)
                .containsExactly("Pflicht");
    }

    @Test
    void optionaleModulgrenzenDuerfenFehlen() {
        Modulbereich angelegt = service.modulbereichAnlegen(
                studiengangId, "Wahlbereich", 20, null, null, 0);

        assertThat(angelegt.getMindestModule()).isNull();
        assertThat(angelegt.getMaximalModule()).isNull();
    }

    // ---------- Ändern ----------

    /** Hilfsmethode: legt einen einfachen Bereich ohne Modulgrenzen an und gibt seine Id zurück. */
    private Long bereichAnlegen(String name, int mindestCp) {
        return service.modulbereichAnlegen(studiengangId, name, mindestCp, null, null, 0).getId();
    }

    @Test
    void aendernVonNameUndMindestCpKlappt() {
        Long id = bereichAnlegen("Pflicht", 60);

        Modulbereich geaendert = service.modulbereichAendern(id, "Pflichtmodule", 90, null, null, 10);

        assertThat(geaendert.getName()).isEqualTo("Pflichtmodule");
        assertThat(geaendert.getMindestCp()).isEqualTo(90);
        // Es ist weiterhin nur ein Bereich, kein zusätzlicher.
        assertThat(service.modulbereicheVon(studiengangId))
                .extracting(Modulbereich::getName)
                .containsExactly("Pflichtmodule");
    }

    @Test
    void nameEinesAnderenBereichsWirdAbgelehnt() {
        bereichAnlegen("Pflicht", 60);
        Long wahlId = bereichAnlegen("Wahl", 30);

        assertThatThrownBy(() -> service.modulbereichAendern(wahlId, "pflicht", 30, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Studiengang schon");
    }

    @Test
    void eigenerNameBleibtErlaubtWennNurCpGeaendertWerden() {
        Long id = bereichAnlegen("Pflicht", 60);

        // Gleicher Name wie vorher: Der Bereich darf sich nicht selbst als "doppelt" sehen.
        Modulbereich geaendert = service.modulbereichAendern(id, "Pflicht", 80, null, null, 0);

        assertThat(geaendert.getMindestCp()).isEqualTo(80);
    }

    @Test
    void aenderungUeberGesamtCpWirdAbgelehnt() {
        bereichAnlegen("Pflicht", 100);
        Long wahlId = bereichAnlegen("Wahl", 50);

        // Neu: 100 + 90 = 190 > 180. Der alte Wert 50 zählt nicht mehr mit.
        assertThatThrownBy(() -> service.modulbereichAendern(wahlId, "Wahl", 90, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("(190)");
    }

    @Test
    void aenderungGenauAufGesamtCpIstErlaubt() {
        bereichAnlegen("Pflicht", 100);
        Long wahlId = bereichAnlegen("Wahl", 50);

        // 100 + 80 = 180, genau die Gesamt-CP. Würde der alte Wert 50 mitzählen,
        // wären es 230 und die Änderung würde fälschlich abgelehnt.
        Modulbereich geaendert = service.modulbereichAendern(wahlId, "Wahl", 80, null, null, 0);

        assertThat(geaendert.getMindestCp()).isEqualTo(80);
    }

    @Test
    void unbekannteIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulbereichAendern(999_999L, "Egal", 10, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht gefunden");
    }

    // ---------- Löschen ----------

    /** Hilfsmethode: legt zwei Module im Bereich "Pflicht" an und gibt die Id des Bereichs zurück. */
    private Long bereichMitZweiModulen() {
        Long id = bereichAnlegen("Pflicht", 60);
        Studiengang studiengang = studiengangRepository.findById(studiengangId).orElseThrow();
        Modulbereich pflicht = modulbereichRepository.findById(id).orElseThrow();
        fehlversuchService.erstelleModul(studiengang, "Mathe 1", 8, 1, pflicht);
        fehlversuchService.erstelleModul(studiengang, "Programmieren", 6, 1, pflicht);
        leeren();
        return id;
    }

    /** Schreibt alles in die DB und leert den Zwischenspeicher: danach kommt alles frisch aus der DB. */
    private void leeren() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void bereichLoeschenGibtAnzahlGeloesterModuleZurueck() {
        Long id = bereichMitZweiModulen();

        int geloest = service.modulbereichLoeschen(id);

        leeren();
        assertThat(geloest).isEqualTo(2);
        assertThat(modulbereichRepository.findById(id)).isEmpty();
    }

    @Test
    void bereichLoeschenLaesstModuleOhneBereichBestehen() {
        Long id = bereichMitZweiModulen();

        service.modulbereichLoeschen(id);

        leeren();
        List<Modul> module = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId);
        assertThat(module)
                .extracting(Modul::getName)
                .containsExactly("Mathe 1", "Programmieren");
        // Die Module gibt es noch, nur die Zuordnung zum Bereich ist weg.
        assertThat(module).allSatisfy(modul -> assertThat(modul.getModulbereich()).isNull());
    }

    @Test
    void bereichLoeschenLaesstAndereBereicheUndSenktVerplanteCp() {
        Long pflichtId = bereichAnlegen("Pflicht", 100);
        bereichAnlegen("Wahl", 50);
        leeren();

        service.modulbereichLoeschen(pflichtId);

        leeren();
        List<Modulbereich> uebrig = service.modulbereicheVon(studiengangId);
        assertThat(uebrig).extracting(Modulbereich::getName).containsExactly("Wahl");
        // Wie die Infozeile "Mindest-CP verplant": vorher 150, jetzt nur noch 50.
        int verplant = uebrig.stream().mapToInt(Modulbereich::getMindestCp).sum();
        assertThat(verplant).isEqualTo(50);
    }

    @Test
    void bereichLoeschenMitUnbekannterIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulbereichLoeschen(999_999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht gefunden");
    }

    @Test
    void neueBereicheBekommenNacheinanderFreieFarben() {
        Modulbereich a = service.modulbereichAnlegen(studiengangId, "A", 10, null, null, 0);
        Modulbereich b = service.modulbereichAnlegen(studiengangId, "B", 10, null, null, 0);

        assertThat(a.getFarbe()).isEqualTo("VIOLETT");
        assertThat(b.getFarbe()).isEqualTo("ORCHIDEE");
        assertThat(service.vorgeschlageneFarbe(studiengangId)).isEqualTo("ROSA");
    }

    @Test
    void farbeWirdGespeichertGeaendertUndBleibtOhneAngabe() {
        Modulbereich bereich = service.modulbereichAnlegen(studiengangId, "A", 10, false, null, null, 0, null, "GELB");
        assertThat(bereich.getFarbe()).isEqualTo("GELB");

        service.modulbereichAendern(bereich.getId(), "A", 10, false, null, null, 0, null, "GRAU");
        assertThat(service.modulbereicheVon(studiengangId).get(0).getFarbe()).isEqualTo("GRAU");

        service.modulbereichAendern(bereich.getId(), "A", 10, false, null, null, 0, null, null);
        assertThat(service.modulbereicheVon(studiengangId).get(0).getFarbe()).isEqualTo("GRAU");
    }

    @Test
    void eineFarbeAusserhalbDerPaletteWirdNichtGespeichert() {
        assertThatThrownBy(() -> service.modulbereichAnlegen(studiengangId, "A", 10, false, null, null, 0, null, "#FF0000"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.modulbereicheVon(studiengangId)).isEmpty();

        Modulbereich bereich = service.modulbereichAnlegen(studiengangId, "B", 10, null, null, 0);
        assertThatThrownBy(() -> service.modulbereichAendern(bereich.getId(), "B", 10, false, null, null, 0, null, "NEON"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.modulbereicheVon(studiengangId).get(0).getFarbe()).isEqualTo("VIOLETT");
    }

    @Test
    void ohneGespeicherteFarbeGiltDiePositionUndNichtsWirdGeschrieben() {
        Modulbereich a = service.modulbereichAnlegen(studiengangId, "A", 10, null, null, 0);
        Modulbereich b = service.modulbereichAnlegen(studiengangId, "B", 10, null, null, 0);
        a.setFarbe(null);
        b.setFarbe(null);

        assertThat(BereichsFarbe.wirksam(a)).isEqualTo(BereichsFarbe.VIOLETT);
        assertThat(BereichsFarbe.wirksam(b)).isEqualTo(BereichsFarbe.ORCHIDEE);
        assertThat(b.getFarbe()).isNull();
    }
}
