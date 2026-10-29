package de.studienplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Texte über Lerneinheiten nennen Dauer und Zahl der Einheiten aus der Einheitsdauer des Profils (1 h, 1,5 h, 2 h). */
class EinheitsdauerTextTest {

    @AfterEach
    void zuruecksetzen() {
        Einheitsdauer.zuruecksetzen();
    }

    @Test
    void dieZahlenAendernSichMitDerEinheitsdauer() {
        Object[][] faelle = {{60, "1 h", "40, 56 oder 70"}, {90, "1,5 h", "27, 38 oder 47"}, {120, "2 h", "20, 28 oder 35"}};
        for (Object[] f : faelle) {
            Einheitsdauer.setzen((Integer) f[0]);
            assertThat(LernplanText.stufenErklaerung()).isEqualTo("Rookie, Boss und Nerd sind Lernrhythmen. Für ein Modul mit 6 LP: Rookie etwa 40 h, "
                    + "Boss 56 h, Nerd 70 h. Mit deiner Einheitsdauer von " + f[1] + " sind das " + f[2] + " Lerneinheiten.");
            assertThat(AufwandText.rhythmus()).contains("Mit deiner Einheitsdauer von " + f[1] + " sind das " + f[2] + " Lerneinheiten.")
                    .contains("etwa 40 h, 56 h oder 70 h").doesNotContain("…");
        }
    }

    @Test
    void ungueltigeWerteGebenDenStandardUndKeinFestes2hStehtInDenTexten() {
        Einheitsdauer.setzen(45);
        assertThat(Einheitsdauer.minuten()).isEqualTo(120);
        Einheitsdauer.setzen(60);
        assertThat(LernplanText.stufenErklaerung()).doesNotContain("2 h").doesNotContain("2 Stunden");
        assertThat(OptionenText.erklaerung(Option.LERN_ZIEL_STUFE)).isEqualTo(LernplanText.stufenErklaerung());
    }
}
