package de.studienplaner.service;

import de.studienplaner.model.Modulbereich;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Reihenfolge der Bereiche (Position, dann alphabetisch) und die Regeln für das Verschieben. Alles erfunden. */
class BereichsReihenfolgeTest {

    private static Modulbereich b(String name, Integer position) {
        Modulbereich bereich = new Modulbereich(name, 12);
        bereich.setPosition(position);
        return bereich;
    }

    private static List<String> namen(List<Modulbereich> liste) {
        return liste.stream().map(Modulbereich::getName).toList();
    }

    private static List<String> sortiert(Modulbereich... bereiche) {
        List<Modulbereich> liste = new java.util.ArrayList<>(List.of(bereiche));
        Collections.shuffle(liste, new Random(3));
        return namen(BereichsReihenfolge.sortiert(liste));
    }

    @Test
    void mitPositionNachPositionNichtNachAlphabet() {
        assertThat(sortiert(b("Abschlussmodul", 3), b("Pflicht", 1), b("Wahl", 2))).containsExactly("Pflicht", "Wahl", "Abschlussmodul");
    }

    @Test
    void abschlussmodulStehtImmerZuletztAuchMitKleinerPosition() {
        assertThat(sortiert(b("Abschlussmodul", 1), b("Pflicht", 3), b("Wahl", 2), b("Vertiefung", 4)))
                .containsExactly("Wahl", "Pflicht", "Vertiefung", "Abschlussmodul");
    }

    @Test
    void ohnePositionAlphabetischMitDeutschenRegeln() {
        assertThat(sortiert(b("Zeta", null), b("Ökonomie", null), b("Alpha", null), b("Ärzte", null)))
                .containsExactly("Alpha", "Ärzte", "Ökonomie", "Zeta");
    }

    @Test
    void gemischtBereicheOhnePositionKommenNachDenenMitPosition() {
        assertThat(sortiert(b("Alpha", null), b("Zeta", 2), b("Beta", null), b("Omega", 1)))
                .containsExactly("Omega", "Zeta", "Alpha", "Beta");
    }

    @Test
    void gleichePositionenEntscheidetDerName() {
        assertThat(sortiert(b("beta", 1), b("Alpha", 1), b("Gamma", 1))).containsExactly("Alpha", "beta", "Gamma");
    }

    @Test
    void dieNaechsteFreiePositionIstDieGroessteVorhandenePlusEins() {
        assertThat(BereichsPosition.naechste(List.of())).isEqualTo(1);
        assertThat(BereichsPosition.naechste(java.util.Arrays.asList(null, null))).isEqualTo(1);
        assertThat(BereichsPosition.naechste(List.of(1, 2, 3))).isEqualTo(4);
        assertThat(BereichsPosition.naechste(List.of(1, 5))).as("auch bei Lücken ans Ende").isEqualTo(6);
    }

    @Test
    void verschiebenNachObenUntenAnfangEndeUndOhneLuecken() {
        List<String> start = List.of("A", "B", "C", "D", "E");
        assertThat(BereichsPosition.verschieben(start, "D", 2)).containsExactly("A", "D", "B", "C", "E");
        assertThat(BereichsPosition.verschieben(start, "B", 4)).containsExactly("A", "C", "D", "B", "E");
        assertThat(BereichsPosition.verschieben(start, "E", 1)).as("an den Anfang").containsExactly("E", "A", "B", "C", "D");
        assertThat(BereichsPosition.verschieben(start, "A", 5)).as("ans Ende").containsExactly("B", "C", "D", "E", "A");
        assertThat(BereichsPosition.verschieben(start, "A", 99)).as("zu groß = ganz hinten").containsExactly("B", "C", "D", "E", "A");
        assertThat(BereichsPosition.verschieben(start, "C", 0)).as("zu klein = ganz vorn").containsExactly("C", "A", "B", "D", "E");
        assertThat(BereichsPosition.verschieben(start, "C", 3)).as("gleiche Stelle ändert nichts").isEqualTo(start);
        assertThat(BereichsPosition.verschieben(start, "X", 2)).as("unbekanntes Element").isEqualTo(start);
        assertThat(start).as("die Eingabe bleibt unverändert").containsExactly("A", "B", "C", "D", "E");
    }
}
