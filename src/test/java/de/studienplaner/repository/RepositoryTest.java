package de.studienplaner.repository;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Themenbereich;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prüft die Repositories und die Verknüpfungen zwischen den Entities.
 * <p>
 * {@code @DataJpaTest} startet nur die Datenbankschicht (keine Oberfläche) und ersetzt
 * die Datei-Datenbank unter data/ durch eine leere H2-Datenbank im Arbeitsspeicher.
 * Jeder Test läuft in einer Transaktion, die am Ende zurückgerollt wird.
 */
@DataJpaTest
class RepositoryTest {

    @Autowired
    private StudiengangRepository studiengangRepository;

    @Autowired
    private ThemenbereichRepository themenbereichRepository;

    @Autowired
    private ModulRepository modulRepository;

    // Hilfsobjekt für Tests: Damit können wir den Zwischenspeicher von JPA leeren.
    @Autowired
    private TestEntityManager entityManager;

    @Test
    void speichertUndLaedtStudiengangMitThemenbereichUndModulen() {
        // --- Vorbereiten: Testdaten anlegen ---
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Themenbereich pflicht = new Themenbereich("Pflicht", 60, true);
        studiengang.addThemenbereich(pflicht);

        // Absichtlich "falsch herum" anlegen: erst Semester 3, dann Semester 1.
        // So sehen wir, ob die Sortierung wirklich von der Abfrage kommt.
        Modul datenbanken = new Modul("Datenbanken", 5, 3);
        Modul programmierung = new Modul("Programmierung 1", 8, 1);
        studiengang.addModul(datenbanken);
        studiengang.addModul(programmierung);
        pflicht.addModul(datenbanken);
        pflicht.addModul(programmierung);

        // Speichern: cascade speichert Themenbereich und Module automatisch mit.
        studiengangRepository.save(studiengang);
        Long id = studiengang.getId();

        // flush = alles jetzt in die Datenbank schreiben,
        // clear = JPA-Zwischenspeicher leeren. Danach kommt alles wirklich aus der DB.
        entityManager.flush();
        entityManager.clear();

        // --- Prüfen: Themenbereich ---
        List<Themenbereich> bereiche = themenbereichRepository.findByStudiengangId(id);
        assertThat(bereiche).hasSize(1);
        assertThat(bereiche.get(0).getName()).isEqualTo("Pflicht");
        assertThat(bereiche.get(0).getModule()).hasSize(2);

        // --- Prüfen: Module, Sortierung nach Semester ---
        List<Modul> module = modulRepository.findByStudiengangIdOrderBySemesterAscNameAsc(id);
        assertThat(module)
                .extracting(Modul::getName)
                .containsExactly("Programmierung 1", "Datenbanken");

        // --- Prüfen: Verknüpfung Modul -> Themenbereich und Standardwert ---
        for (Modul modul : module) {
            assertThat(modul.getThemenbereich().getName()).isEqualTo("Pflicht");
            assertThat(modul.getSemesterTyp()).isEqualTo(Semesterlage.BEIDE);
        }

        // --- Prüfen: Suche nach Studiengang UND Semester ---
        List<Modul> drittesSemester = modulRepository.findByStudiengangIdAndSemester(id, 3);
        assertThat(drittesSemester)
                .extracting(Modul::getName)
                .containsExactly("Datenbanken");
    }
}
