package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modulbereich;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den ModulbereichService mit einer Datenbank im Arbeitsspeicher.
 * Den StudiengangService importieren wir mit, um bequem einen Studiengang anzulegen.
 */
@DataJpaTest
@Import({ModulbereichService.class, StudiengangService.class})
class ModulbereichServiceTest {

    @Autowired
    private ModulbereichService service;

    @Autowired
    private StudiengangService studiengangService;

    private Long studiengangId;

    @BeforeEach
    void vorbereiten() {
        // Jeder Test bekommt einen frischen Studiengang mit 180 Gesamt-CP.
        studiengangId = studiengangService
                .profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4)
                .getId();
    }

    @Test
    void gueltigerBereichWirdGespeichertUndGefunden() {
        Modulbereich angelegt = service.modulbereichAnlegen(
                studiengangId, " Pflicht ", 90, true, 10, 12, 0);

        assertThat(angelegt.getId()).isNotNull();

        List<Modulbereich> bereiche = service.modulbereicheVon(studiengangId);
        assertThat(bereiche).hasSize(1);
        assertThat(bereiche.get(0).getName()).isEqualTo("Pflicht"); // Leerzeichen entfernt
        assertThat(bereiche.get(0).getMindestModule()).isEqualTo(10);
        assertThat(bereiche.get(0).getMaximalModule()).isEqualTo(12);
    }

    @Test
    void doppelterNameWirdAbgelehnt() {
        service.modulbereichAnlegen(studiengangId, "Pflicht", 60, true, null, null, 0);

        // Andere Schreibweise, aber derselbe Name.
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "pflicht", 20, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Studiengang schon");
    }

    @Test
    void mindestModuleGroesserAlsMaximalModuleWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "Wahlpflicht", 30, false, 5, 3, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Höchstanzahl");
    }

    @Test
    void summeDerMindestCpUeberGesamtCpWirdAbgelehnt() {
        service.modulbereichAnlegen(studiengangId, "Pflicht", 100, true, null, null, 0);

        // 100 + 90 = 190 > 180
        assertThatThrownBy(() -> service.modulbereichAnlegen(
                studiengangId, "Wahlpflicht", 90, false, null, null, 0))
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
                studiengangId, "Wahlbereich", 20, false, null, null, 0);

        assertThat(angelegt.getMindestModule()).isNull();
        assertThat(angelegt.getMaximalModule()).isNull();
    }

    // ---------- Ändern ----------

    /** Hilfsmethode: legt einen einfachen Bereich ohne Modulgrenzen an und gibt seine Id zurück. */
    private Long bereichAnlegen(String name, int mindestCp) {
        return service.modulbereichAnlegen(studiengangId, name, mindestCp, false, null, null, 0).getId();
    }

    @Test
    void aendernVonNameUndMindestCpKlappt() {
        Long id = bereichAnlegen("Pflicht", 60);

        Modulbereich geaendert = service.modulbereichAendern(id, "Pflichtmodule", 90, true, null, null, 10);

        assertThat(geaendert.getName()).isEqualTo("Pflichtmodule");
        assertThat(geaendert.getMindestCp()).isEqualTo(90);
        assertThat(geaendert.isPflichtbereich()).isTrue();
        // Es ist weiterhin nur ein Bereich, kein zusätzlicher.
        assertThat(service.modulbereicheVon(studiengangId))
                .extracting(Modulbereich::getName)
                .containsExactly("Pflichtmodule");
    }

    @Test
    void nameEinesAnderenBereichsWirdAbgelehnt() {
        bereichAnlegen("Pflicht", 60);
        Long wahlId = bereichAnlegen("Wahl", 30);

        assertThatThrownBy(() -> service.modulbereichAendern(wahlId, "pflicht", 30, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Studiengang schon");
    }

    @Test
    void eigenerNameBleibtErlaubtWennNurCpGeaendertWerden() {
        Long id = bereichAnlegen("Pflicht", 60);

        // Gleicher Name wie vorher: Der Bereich darf sich nicht selbst als "doppelt" sehen.
        Modulbereich geaendert = service.modulbereichAendern(id, "Pflicht", 80, false, null, null, 0);

        assertThat(geaendert.getMindestCp()).isEqualTo(80);
    }

    @Test
    void aenderungUeberGesamtCpWirdAbgelehnt() {
        bereichAnlegen("Pflicht", 100);
        Long wahlId = bereichAnlegen("Wahl", 50);

        // Neu: 100 + 90 = 190 > 180. Der alte Wert 50 zählt nicht mehr mit.
        assertThatThrownBy(() -> service.modulbereichAendern(wahlId, "Wahl", 90, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("(190)");
    }

    @Test
    void aenderungGenauAufGesamtCpIstErlaubt() {
        bereichAnlegen("Pflicht", 100);
        Long wahlId = bereichAnlegen("Wahl", 50);

        // 100 + 80 = 180, genau die Gesamt-CP. Würde der alte Wert 50 mitzählen,
        // wären es 230 und die Änderung würde fälschlich abgelehnt.
        Modulbereich geaendert = service.modulbereichAendern(wahlId, "Wahl", 80, false, null, null, 0);

        assertThat(geaendert.getMindestCp()).isEqualTo(80);
    }

    @Test
    void unbekannteIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulbereichAendern(999_999L, "Egal", 10, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht gefunden");
    }
}
