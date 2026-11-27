package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VersuchLoeschenText;
import de.studienplaner.service.VersuchZeile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** "Versuch löschen" im Fenster "Prüfungsversuch bearbeiten": Rückfrage, dann ist der Versuch weg (früher schloss der Knopf nur das Fenster). */
@DataJpaTest
@Import({KlausurService.class, KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class})
class VersuchDialogLoeschenTest {

    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private TestEntityManager entityManager;

    private VersuchZeile versuch(Long[] modulId) {
        Long profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modulId[0] = modulService.modulAnlegen(profilId, "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId[0], 1);
        entityManager.flush();
        return modulService.versuche(modulId[0]).get(0);
    }

    @Test
    void loeschenNachRueckfrageEntferntDenVersuch() {
        Long[] modul = new Long[1];
        VersuchZeile v = versuch(modul);
        assertThat(VersuchDialog.loeschen(modulService, v, () -> true)).isTrue();
        entityManager.flush();
        assertThat(modulService.versuche(modul[0])).isEmpty();
    }

    @Test
    void ohneBestaetigungBleibtDerVersuch() {
        Long[] modul = new Long[1];
        VersuchZeile v = versuch(modul);
        assertThat(VersuchDialog.loeschen(modulService, v, () -> false)).isFalse();
        assertThat(modulService.versuche(modul[0])).hasSize(1);
    }

    @Test
    void dieFrageIstEinheitlich() {
        // Runde 13c: neuer Dialogtext (Frage als Titel, Folge als Punkt darunter)
        assertThat(VersuchLoeschenText.frage(false).titel()).isEqualTo("Versuch löschen?");
        assertThat(VersuchLoeschenText.frage(false).punkte()).isEmpty();
        assertThat(VersuchLoeschenText.frage(true).titel()).isEqualTo("Versuch löschen?");
        assertThat(VersuchLoeschenText.frage(true).text()).contains("Ergebnis");
    }
}
