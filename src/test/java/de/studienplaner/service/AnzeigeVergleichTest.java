package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 7: Tabellenspalten mit fertigen Texten sortieren nach Datum, Zeit und Zahl statt nach Buchstaben. Erfundene Werte. */
class AnzeigeVergleichTest {

    private static List<String> sortiert(String... texte) {
        List<String> l = new ArrayList<>(List.of(texte));
        l.sort(AnzeigeVergleich.TEXTE);
        return l;
    }

    @Test
    void datumNachTagNichtNachText() {
        assertThat(sortiert("10.10.2026", "30.09.2026", "01.01.2027", "14.11.2025")).containsExactly("14.11.2025", "30.09.2026", "10.10.2026", "01.01.2027");
    }

    @Test
    void zahlenMitVorzeichenTausenderpunktUndEinheit() {
        assertThat(sortiert("10,00 km", "5,02 km", "21,1 km")).containsExactly("5,02 km", "10,00 km", "21,1 km");
        assertThat(sortiert("+1.234,50 €", "−847,80 €", "12,00 €", "-3,00 €")).containsExactly("−847,80 €", "-3,00 €", "12,00 €", "+1.234,50 €");
        assertThat(sortiert("▲ 1,0 kg", "▼ 2,0 kg")).containsExactly("▼ 2,0 kg", "▲ 1,0 kg");
    }

    @Test
    void zeitenUndDauern() {
        assertThat(sortiert("1:02:00", "25:30", "9:58 /km")).containsExactly("9:58 /km", "25:30", "1:02:00");
    }

    @Test
    void textOhneZahlNachAlphabetUndLeeresAmEnde() {
        assertThat(sortiert("–", "miete", "Amazon", "")).containsExactly("Amazon", "miete", "–", "");
    }
}
