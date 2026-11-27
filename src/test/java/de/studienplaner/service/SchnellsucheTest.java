package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchnellsucheTest {

    private static Schnellsuche.Eintrag e(Schnellsuche.Art art, String titel, String zusatz) {
        return new Schnellsuche.Eintrag(art, titel, zusatz, Navigationsziel.MENUE, null);
    }

    @Test
    void normalisiertUmlauteAkzenteGrossschreibungUndLeerraum() {
        assertThat(Schnellsuche.normal("  Übung   Straße Café ")).isEqualTo("uebung strasse cafe");
        assertThat(Schnellsuche.normal(null)).isEmpty();
    }

    @Test
    void anfangVorWortanfangVorMitteUndLeereAnfrageGibtNichts() {
        List<Schnellsuche.Eintrag> alle = List.of(e(Schnellsuche.Art.MODUL, "Lineare Algebra", ""),
                e(Schnellsuche.Art.MODUL, "Algebra II", ""), e(Schnellsuche.Art.MODUL, "Graphalgebra", ""));
        assertThat(Schnellsuche.suche(alle, "alg")).extracting(Schnellsuche.Eintrag::titel)
                .containsExactly("Algebra II", "Lineare Algebra", "Graphalgebra");
        assertThat(Schnellsuche.suche(alle, "  ")).isEmpty();
        assertThat(Schnellsuche.suche(alle, "xyz")).isEmpty();
    }

    @Test
    void findetUeberDenZusatzUndUmlautSchreibweisen() {
        List<Schnellsuche.Eintrag> alle = List.of(e(Schnellsuche.Art.MODUL, "Analysis I", "ANA1"), e(Schnellsuche.Art.TERMIN, "Übungsblatt 3", ""));
        assertThat(Schnellsuche.suche(alle, "ana1")).extracting(Schnellsuche.Eintrag::titel).containsExactly("Analysis I");
        assertThat(Schnellsuche.suche(alle, "ueb")).extracting(Schnellsuche.Eintrag::titel).containsExactly("Übungsblatt 3");
        assertThat(Schnellsuche.suche(alle, "Üb")).hasSize(1);
    }

    @Test
    void hoechstensZwoelfTrefferNachArtGruppiertDieBesteGruppeZuerst() {
        List<Schnellsuche.Eintrag> alle = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            alle.add(e(Schnellsuche.Art.TODO, "Mathe lernen " + i, ""));
        }
        alle.add(e(Schnellsuche.Art.MODUL, "Mathe 1", ""));
        alle.add(e(Schnellsuche.Art.NOTIZ, "Notiz Mathe", ""));
        List<Schnellsuche.Eintrag> treffer = Schnellsuche.suche(alle, "mathe");
        assertThat(treffer).hasSize(Schnellsuche.HOECHSTENS);
        assertThat(treffer.get(0).titel()).isEqualTo("Mathe 1");
        // gruppiert: alle To-dos stehen zusammen hinter dem Modul
        assertThat(treffer.subList(1, treffer.size())).allMatch(t -> t.art() == Schnellsuche.Art.TODO);
    }
}
