package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fehlermeldungen für unbekannte Datensätze nennen keine Id (F30). */
@DataJpaTest
@Import({KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, WinterUhr.class})
class NichtGefundenTextTest {

    @Autowired private ModulService modulService;
    @Autowired private StudiengangService studiengangService;
    @Autowired private ModulbereichService modulbereichService;
    @Autowired private KlausurService klausurService;

    @Test
    void meldungenOhneId() {
        assertThatThrownBy(() -> studiengangService.profilLoeschen(999L)).hasMessage("Das Profil wurde nicht gefunden.");
        assertThatThrownBy(() -> modulService.modulLoeschen(999L)).hasMessage("Das Modul wurde nicht gefunden.");
        assertThatThrownBy(() -> modulService.versuchLoeschen(999L)).hasMessage("Der Versuch wurde nicht gefunden.");
        assertThatThrownBy(() -> modulbereichService.modulbereichLoeschen(999L))
                .hasMessage("Der Modulbereich wurde nicht gefunden.");
        assertThatThrownBy(() -> klausurService.zweiGeplantText(999L)).hasMessage("Der Versuch wurde nicht gefunden.");
    }
}
