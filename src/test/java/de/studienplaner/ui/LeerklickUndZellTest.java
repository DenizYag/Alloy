package de.studienplaner.ui;

import de.studienplaner.ui.Leerklick.Art;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reine Logik ohne Oberfläche: Die Entscheidung "bedienbar oder leer" beim Leerklick und die Eingaben beim Bearbeiten
 * in der Tabelle.
 */
class LeerklickUndZellTest {

    // ---------- Leerklick ----------

    @Test
    void labelUndContainerSindLeereFlaeche() {
        // Label -> ScrollPane -> VBox -> BorderPane: alles SONSTIGES
        assertThat(Leerklick.leer(List.of(Art.SONSTIGES, Art.SONSTIGES, Art.SONSTIGES))).isTrue();
        assertThat(Leerklick.leer(List.of())).isTrue();
    }

    @Test
    void bedienbareControlsSindKeineLeereFlaeche() {
        assertThat(Leerklick.leer(List.of(Art.BEDIENBAR, Art.SONSTIGES))).isFalse(); // Knopf, Auswahlliste, Eingabefeld
        assertThat(Leerklick.leer(List.of(Art.SONSTIGES, Art.BEDIENBAR))).isFalse(); // ein Control weiter oben
    }

    @Test
    void inhaltsfelderLoeschenNie() {
        assertThat(Leerklick.leer(List.of(Art.SONSTIGES, Art.INHALTSFELD, Art.SONSTIGES))).isFalse();
    }

    @Test
    void leereTabellenzeilenSindLeereFlaecheAuchWennDieTabelleBedienbarIst() {
        // Zelle -> leere Zeile -> Tabelle (BEDIENBAR): die Zeile entscheidet zuerst.
        assertThat(Leerklick.leer(List.of(Art.SONSTIGES, Art.ZEILE_LEER, Art.BEDIENBAR))).isTrue();
    }

    @Test
    void gefuellteZeilenUndSpaltenkoepfeBleiben() {
        assertThat(Leerklick.leer(List.of(Art.SONSTIGES, Art.ZEILE_GEFUELLT, Art.BEDIENBAR))).isFalse();
        assertThat(Leerklick.leer(List.of(Art.BEDIENBAR, Art.BEDIENBAR))).isFalse(); // Spaltenkopf in der Tabelle
    }

    @Test
    void einKnopfInnerhalbEinesInhaltsfeldsHaeltDieAuswahl() {
        // z. B. "Löschen" im Formular: Der Knopf braucht die Auswahl, sie darf nicht vorher gelöscht werden.
        assertThat(Leerklick.leer(List.of(Art.BEDIENBAR, Art.SONSTIGES, Art.INHALTSFELD))).isFalse();
    }

    // ---------- Ort ----------
    // Lauf Nachbesserung 8: Die Zell-Bearbeitung der Prüfungstermine entfiel (neueWerte); ortLesen bleibt für die Arbeits-Termine.

    @Test
    void ortLeerNormalUndZuLang() {
        assertThat(ZellBearbeitung.ortLesen("  ")).isNull();
        assertThat(ZellBearbeitung.ortLesen(" Hörsaal 3 ")).isEqualTo("Hörsaal 3");
        String hundert = "x".repeat(100);
        assertThat(ZellBearbeitung.ortLesen(hundert)).isEqualTo(hundert);
        assertThatThrownBy(() -> ZellBearbeitung.ortLesen("x".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100");
    }
}
