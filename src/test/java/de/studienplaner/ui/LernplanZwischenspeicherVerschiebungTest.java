package de.studienplaner.ui;

import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.ui.LernplanSeiteTest.Spez;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lern-Planer: Zwischenspeichern und Fortsetzen nehmen im Wochenplan gezogene Einheiten mit (erfundene Module). */
@Tag("ui")
class LernplanZwischenspeicherVerschiebungTest {

    private static LernplanAssistent neu() {
        return new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60))), 1L,
                () -> { }, z -> { });
    }

    @Test
    void dieGezogeneEinheitSteht_nachDemFortsetzenWiederDa() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = neu();
            var original = new LernplanAnalyse.Einheit(1, LernplanSeiteTest.FERN.minusDays(20), 9 * 60, 120);
            var neuer = new LernplanAnalyse.Einheit(1, LernplanSeiteTest.FERN.minusDays(18), 14 * 60 + 15, 120);
            String vorher = a.entwurfAlsText();
            a.entwurfFuerTest().verschiebungSetzen(original, neuer); // so speichert der Wochenplan nach dem Ziehen

            String text = a.entwurfAlsText();
            assertThat(text).as("das Zwischenspeichern schreibt die Verschiebung mit").isNotEqualTo(vorher).contains("verschiebungen");

            LernplanAssistent fortgesetzt = neu();
            assertThat(fortgesetzt.entwurfFuerTest().verschiebungen()).isEmpty();
            fortgesetzt.entwurfLaden(text, 1);
            assertThat(fortgesetzt.entwurfFuerTest().verschiebungen()).as("nach dem Fortsetzen").hasSize(1);
            assertThat(fortgesetzt.entwurfFuerTest().verschiebungen().get(0).neu()).isEqualTo(neuer);
            assertThat(fortgesetzt.entwurfAlsText()).as("gleicher Stand, gleicher Text").isEqualTo(text);
            assertThat(fortgesetzt.hatAenderungen()).as("direkt nach dem Fortsetzen nichts Neues").isFalse();
        });
    }
}
