package de.studienplaner.ui;

import de.studienplaner.ui.TabellenAufbau.Rolle;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Reihenfolge der Spalten: ⚠ immer links, Aktionen immer rechts (reine Regel ohne JavaFX). */
class TabellenAufbauTest {

    private static final Map<String, Rolle> ROLLEN = Map.of("⚠", Rolle.WARNUNG, "⚠2", Rolle.WARNUNG,
            "Aktionen", Rolle.AKTION);

    private static List<String> ordnen(String... spalten) {
        return TabellenAufbau.reihenfolge(List.of(spalten), s -> ROLLEN.getOrDefault(s, Rolle.INHALT));
    }

    @Test
    void warnspalteHintenWandertNachVorn() {
        assertThat(ordnen("Status", "Titel", "Ort", "⚠", "Aktionen"))
                .containsExactly("⚠", "Status", "Titel", "Ort", "Aktionen");
    }

    @Test
    void aktionenWandernNachHinten() {
        assertThat(ordnen("Aktionen", "⚠", "Name")).containsExactly("⚠", "Name", "Aktionen");
    }

    @Test
    void inhaltsspaltenBehaltenIhreReihenfolge() {
        assertThat(ordnen("C", "A", "B", "⚠")).containsExactly("⚠", "C", "A", "B");
    }

    @Test
    void schonRichtigeTabelleBleibtUnveraendert() {
        assertThat(ordnen("⚠", "Modul", "CP", "Aktionen")).containsExactly("⚠", "Modul", "CP", "Aktionen");
    }

    @Test
    void ohneWarnspalteBleibtDieTabelleWie() {
        assertThat(ordnen("Profil", "Semester", "Aktionen")).containsExactly("Profil", "Semester", "Aktionen");
    }

    @Test
    void mehrereWarnspaltenBleibenInIhrerReihenfolgeVorn() {
        assertThat(ordnen("A", "⚠2", "B", "⚠")).containsExactly("⚠2", "⚠", "A", "B");
    }
}
