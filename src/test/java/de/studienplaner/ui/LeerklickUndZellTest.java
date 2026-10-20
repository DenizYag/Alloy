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

    // ---------- Zellbearbeitung ----------

    @Test
    void gueltigesDatumWirdGelesen() {
        Object[] neu = ZellBearbeitung.neueWerte("Datum", "01.03.2027", null, LocalTime.of(9, 0), "A1");
        assertThat(neu[0]).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(neu[1]).isEqualTo(LocalTime.of(9, 0));
        assertThat(neu[2]).isEqualTo("A1");
    }

    @Test
    void ungueltigesDatumWirdAbgelehnt() {
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Datum", "32.01.2027", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Datum", "morgen", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void leeresDatumLoeschtAuchUhrzeitUndOrt() {
        Object[] neu = ZellBearbeitung.neueWerte("Datum", "", LocalDate.of(2027, 3, 1), LocalTime.of(9, 0), "A1");
        assertThat(neu[0]).isNull();
        assertThat(neu[1]).isNull();
        assertThat(neu[2]).isNull();
    }

    @Test
    void uhrzeitLeerNullNullUndUngueltig() {
        LocalDate datum = LocalDate.of(2027, 3, 1);
        assertThat(ZellBearbeitung.neueWerte("Uhrzeit", "", datum, LocalTime.of(9, 0), null)[1]).isNull();
        assertThat(ZellBearbeitung.neueWerte("Uhrzeit", "00:00", datum, null, null)[1]).isEqualTo(LocalTime.MIDNIGHT);
        assertThat(ZellBearbeitung.neueWerte("Uhrzeit", "1530", datum, null, null)[1]).isEqualTo(LocalTime.of(15, 30));
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Uhrzeit", "25:99", datum, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ungültig");
    }

    @Test
    void ortLeerNormalUndZuLang() {
        LocalDate datum = LocalDate.of(2027, 3, 1);
        assertThat(ZellBearbeitung.neueWerte("Ort", "  ", datum, null, "A1")[2]).isNull();
        assertThat(ZellBearbeitung.neueWerte("Ort", " Hörsaal 3 ", datum, null, null)[2]).isEqualTo("Hörsaal 3");
        String hundert = "x".repeat(100);
        assertThat(ZellBearbeitung.neueWerte("Ort", hundert, datum, null, null)[2]).isEqualTo(hundert);
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Ort", "x".repeat(101), datum, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100");
    }

    @Test
    void andereSpaltenSindNichtBearbeitbar() {
        assertThatThrownBy(() -> ZellBearbeitung.neueWerte("Modul", "x", null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
