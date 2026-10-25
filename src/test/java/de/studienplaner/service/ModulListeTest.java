package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Modulliste kommt aus dem Service in der Standardreihenfolge: nach Bereich, Semester, Name (mit Datenbank). */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class})
class ModulListeTest {

    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;

    private Long modul(Long profil, String name, Integer semester, Long bereich) {
        return modulService.modulAnlegen(profil, new ModulEingabe(name, 6, semester, bereich, Semesterlage.UNBEKANNT, false, null, null,
                null, null, null)).id();
    }

    @Test
    void dieListeIstNachBereichSemesterUndNameSortiertAuchNachNeuemModul() {
        Long profil = studiengangService.profilAnlegen("Test", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null).getId();
        Long zeta = modulbereichService.modulbereichAnlegen(profil, "Zeta", 12, false, null, null, 0, Wertung.NORMAL, "BLAU").getId();
        Long alpha = modulbereichService.modulbereichAnlegen(profil, "Alpha", 12, false, null, null, 0, Wertung.NORMAL, "LILA").getId();
        modul(profil, "Ohne Bereich", 1, null);
        modul(profil, "Z-Modul", 1, zeta);
        modul(profil, "Spät", 3, alpha);
        modul(profil, "Ärger", 1, alpha);
        modul(profil, "Beta", 1, alpha);
        modul(profil, "Ohne Semester", null, alpha);

        assertThat(modulService.modulListe(profil)).extracting(ModulZeile::name)
                .containsExactly("Z-Modul", "Ärger", "Beta", "Spät", "Ohne Semester", "Ohne Bereich");

        modul(profil, "Anfang", 1, zeta);
        assertThat(modulService.modulListe(profil)).extracting(ModulZeile::name)
                .containsExactly("Anfang", "Z-Modul", "Ärger", "Beta", "Spät", "Ohne Semester", "Ohne Bereich");

        // Der Bereich "Alpha" rückt an die erste Stelle (gespeicherte Position), die Modulliste folgt sofort.
        modulbereichService.positionSetzen(alpha, 1);
        assertThat(modulService.modulListe(profil)).extracting(ModulZeile::name)
                .containsExactly("Ärger", "Beta", "Spät", "Ohne Semester", "Anfang", "Z-Modul", "Ohne Bereich");
    }
}
