package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Themenbereich;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den ThemenbereichService mit einer Datenbank im Arbeitsspeicher.
 * Den StudiengangService importieren wir mit, um bequem einen Studiengang anzulegen.
 */
@DataJpaTest
@Import({ThemenbereichService.class, StudiengangService.class})
class ThemenbereichServiceTest {

    @Autowired
    private ThemenbereichService service;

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
        Themenbereich angelegt = service.themenbereichAnlegen(
                studiengangId, " Pflicht ", 90, true, 10, 12, 0);

        assertThat(angelegt.getId()).isNotNull();

        List<Themenbereich> bereiche = service.themenbereicheVon(studiengangId);
        assertThat(bereiche).hasSize(1);
        assertThat(bereiche.get(0).getName()).isEqualTo("Pflicht"); // Leerzeichen entfernt
        assertThat(bereiche.get(0).getMindestModule()).isEqualTo(10);
        assertThat(bereiche.get(0).getMaximalModule()).isEqualTo(12);
    }

    @Test
    void doppelterNameWirdAbgelehnt() {
        service.themenbereichAnlegen(studiengangId, "Pflicht", 60, true, null, null, 0);

        // Andere Schreibweise, aber derselbe Name.
        assertThatThrownBy(() -> service.themenbereichAnlegen(
                studiengangId, "pflicht", 20, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Studiengang schon");
    }

    @Test
    void mindestModuleGroesserAlsMaximalModuleWirdAbgelehnt() {
        assertThatThrownBy(() -> service.themenbereichAnlegen(
                studiengangId, "Wahlpflicht", 30, false, 5, 3, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Höchstanzahl");
    }

    @Test
    void summeDerMindestCpUeberGesamtCpWirdAbgelehnt() {
        service.themenbereichAnlegen(studiengangId, "Pflicht", 100, true, null, null, 0);

        // 100 + 90 = 190 > 180
        assertThatThrownBy(() -> service.themenbereichAnlegen(
                studiengangId, "Wahlpflicht", 90, false, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("(190)")
                .hasMessageContaining("(180)");

        // Der abgelehnte Bereich wurde nicht gespeichert.
        assertThat(service.themenbereicheVon(studiengangId))
                .extracting(Themenbereich::getName)
                .containsExactly("Pflicht");
    }

    @Test
    void optionaleModulgrenzenDuerfenFehlen() {
        Themenbereich angelegt = service.themenbereichAnlegen(
                studiengangId, "Wahlbereich", 20, false, null, null, 0);

        assertThat(angelegt.getMindestModule()).isNull();
        assertThat(angelegt.getMaximalModule()).isNull();
    }
}
