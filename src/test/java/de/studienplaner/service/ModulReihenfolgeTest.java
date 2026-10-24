package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Standardreihenfolge der Modulliste: Bereich, empfohlenes Semester, Name (deutsche Regeln). Alles erfunden. */
class ModulReihenfolgeTest {

    private static ModulZeile z(long id, String name, Integer semester, Long bereich) {
        return new ModulZeile(id, name, 6, semester, List.of(), Semesterlage.UNBEKANNT, bereich, bereich == null ? null : "B" + bereich,
                null, ModulStatus.OFFEN, null, 0, 4, false, 1, Warnstufe.KEINE, "", false, null, 0, null, Wertung.NORMAL, null);
    }

    private static List<String> sortiert(List<Long> bereiche, ModulZeile... module) {
        List<ModulZeile> liste = new ArrayList<>(List.of(module));
        // Die Eingabereihenfolge darf keine Rolle spielen.
        Collections.shuffle(liste, new Random(5));
        return liste.stream().sorted(ModulReihenfolge.komparator(bereiche)).map(ModulZeile::name).toList();
    }

    @Test
    void mehrereBereicheInDerReihenfolgeDerModulbereicheOhneBereichZuletzt() {
        assertThat(sortiert(List.of(7L, 3L, 9L), z(1, "Ohne", 1, null), z(2, "Neun", 1, 9L), z(3, "Drei", 1, 3L), z(4, "Sieben", 1, 7L)))
                .containsExactly("Sieben", "Drei", "Neun", "Ohne");
    }

    @Test
    void innerhalbDesBereichsNachSemesterOhneAngabeZuletztDannNachName() {
        assertThat(sortiert(List.of(1L), z(1, "Zeta", 3, 1L), z(2, "Beta", null, 1L), z(3, "Alpha", 3, 1L), z(4, "Gamma", 1, 1L),
                z(5, "Alpha ohne", null, 1L)))
                .containsExactly("Gamma", "Alpha", "Zeta", "Alpha ohne", "Beta");
    }

    @Test
    void gleicheSemesterUndGrossKleinschreibungOhneVorrang() {
        assertThat(sortiert(List.of(1L), z(1, "beta", 2, 1L), z(2, "Alpha", 2, 1L), z(3, "alpha 2", 2, 1L), z(4, "Beta 1", 2, 1L)))
                .containsExactly("Alpha", "alpha 2", "beta", "Beta 1");
    }

    @Test
    void umlauteSortierenWieIhreGrundbuchstaben() {
        assertThat(sortiert(List.of(1L), z(1, "Zahlen", 1, 1L), z(2, "Ökonomie", 1, 1L), z(3, "Analysis", 1, 1L), z(4, "Ärzte", 1, 1L),
                z(5, "Organisation", 1, 1L), z(6, "Übung", 1, 1L), z(7, "Ulme", 1, 1L)))
                .containsExactly("Analysis", "Ärzte", "Ökonomie", "Organisation", "Übung", "Ulme", "Zahlen");
    }

    @Test
    void einBereichOhneEintragInDerReihenfolgeKommtVorDenModulenOhneBereich() {
        assertThat(sortiert(List.of(1L), z(1, "Ohne", 1, null), z(2, "Fremd", 1, 99L), z(3, "Eigen", 1, 1L)))
                .containsExactly("Eigen", "Fremd", "Ohne");
    }

    @Test
    void gleicheNamenBleibenStabilNachId() {
        List<ModulZeile> liste = new ArrayList<>(List.of(z(2, "Gleich", 1, 1L), z(1, "Gleich", 1, 1L)));
        liste.sort(ModulReihenfolge.komparator(List.of(1L)));
        assertThat(liste).extracting(ModulZeile::id).containsExactly(1L, 2L);
    }
}
