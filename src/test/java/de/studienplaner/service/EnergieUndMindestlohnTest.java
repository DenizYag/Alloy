package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Reine Regeln: Energie in kJ und der Mindestlohn eines fehlenden Jahres (erfundene Werte). */
class EnergieUndMindestlohnTest {

    /** 6: Die Spalte „Energie (kJ)“ sind Kilojoule: 2.092 kJ sind 500 kcal. */
    @Test
    void energieInKilojouleWirdUmgerechnet() {
        List<Ernaehrung.Eintrag> e = ErnaehrungImport.csv("Datum;Mahlzeit;Energie (kJ)\n02.11.2026;Mittag;2092");
        assertThat(e).singleElement().extracting(Ernaehrung.Eintrag::kcal).isEqualTo(500);
        assertThat(ErnaehrungImport.csv("Datum;Mahlzeit;Energie (kcal)\n02.11.2026;Mittag;500")).singleElement()
                .extracting(Ernaehrung.Eintrag::kcal).isEqualTo(500);
    }

    /** 6: Fehlt der Mindestlohn eines Jahres, nennt der Satz das Jahr, dessen Mindestlohn auch gerechnet wird. */
    @Test
    void mindestlohnUndTextAusDemselbenJahr() {
        assertThat(SteuerWerte.mindestlohnFehltText(2028)).hasValue("Werte für 2028 fehlen, gerechnet mit 2027.");
        assertThat(SteuerWerte.fuer(2028).mindestlohn()).isEqualTo(SteuerWerte.fuer(2027).mindestlohn());
    }
}
