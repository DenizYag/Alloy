package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 13c: der Inhalt der einen Rückfrage (Titel = Frage, höchstens drei Punkte). */
class DialogFrageTest {

    @Test
    void nullPunkteUndNullzahlenFallenWeg() {
        DialogFrage f = DialogFrage.von("Modul BDB löschen?",
                DialogFrage.zahl(1, "eingeplanter Versuch", "eingeplante Versuche"),
                DialogFrage.zahl(0, "offene Lerneinheit", "offene Lerneinheiten"),
                DialogFrage.punkt(""),
                DialogFrage.leise("Erledigte bleiben im Kalender."));
        assertThat(f.punkte()).hasSize(2);
        assertThat(f.punkte().get(0)).isEqualTo(new DialogFrage.Punkt("1", "eingeplanter Versuch", false));
        assertThat(f.text()).isEqualTo("1 eingeplanter Versuch\nErledigte bleiben im Kalender.");
        assertThat(DialogFrage.zahl(55, "offene Lerneinheit", "offene Lerneinheiten").text()).isEqualTo("offene Lerneinheiten");
    }

    @Test
    void hoechstensDreiPunkte() {
        assertThatThrownBy(() -> DialogFrage.von("X?", DialogFrage.punkt("a"), DialogFrage.punkt("b"), DialogFrage.punkt("c"),
                DialogFrage.punkt("d"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void kurzMachtAusZeilenLeisePunkteUndStuerztNieAb() {
        assertThat(DialogFrage.kurz("X?", "").punkte()).isEmpty();
        assertThat(DialogFrage.kurz("X?", "eins\n\nzwei").punkte()).extracting(DialogFrage.Punkt::text).containsExactly("eins", "zwei");
        assertThat(DialogFrage.kurz("X?", "Liste:\na\nb").punkte()).extracting(DialogFrage.Punkt::text).containsExactly("Liste:\na\nb");
        assertThat(DialogFrage.kurz("X?", "a\n\nb\n\nc\n\nd").punkte()).extracting(DialogFrage.Punkt::text).containsExactly("a", "b", "c\nd");
        assertThat(DialogFrage.kurz("X?", "a").punkte().get(0).leise()).isTrue();
    }
}
