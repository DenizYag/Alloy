package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Meldung nach dem Speichern des Materialplans: richtiger Singular und Plural, klarer Satz bei fehlendem Platz (reine Texte). */
class MaterialplanMeldungTest {

    @Test
    void zahlwoerterStehenImSingularPluralUndBeiNull() {
        assertThat(MaterialplanText.termine(0)).isEqualTo("0 Termine");
        assertThat(MaterialplanText.termine(1)).isEqualTo("1 Termin");
        assertThat(MaterialplanText.termine(7)).isEqualTo("7 Termine");
        assertThat(MaterialplanText.lerneinheiten(0)).isEqualTo("0 Lerneinheiten");
        assertThat(MaterialplanText.lerneinheiten(1)).isEqualTo("1 Lerneinheit");
        assertThat(MaterialplanText.lerneinheiten(2)).isEqualTo("2 Lerneinheiten");
        assertThat(MaterialplanText.blaetter(0)).isEqualTo("0 Blätter");
        assertThat(MaterialplanText.blaetter(1)).isEqualTo("1 Blatt");
        assertThat(MaterialplanText.blaetter(3)).isEqualTo("3 Blätter");
        assertThat(MaterialplanText.stuecke(1)).isEqualTo("1 Stück");
        assertThat(MaterialplanText.stuecke(2)).isEqualTo("2 Stücke");
    }

    @Test
    void ohneFehlendenPlatzStehtNurDerErsteSatz() {
        assertThat(MaterialplanText.gespeichert(1, 1, 0, 0)).isEqualTo("Materialplan gespeichert: 1 Termin, 1 Lerneinheit.");
        assertThat(MaterialplanText.gespeichert(7, 5, 0, 0)).isEqualTo("Materialplan gespeichert: 7 Termine, 5 Lerneinheiten.");
        assertThat(MaterialplanText.gespeichert(0, 0, 0, 0)).isEqualTo("Materialplan gespeichert: 0 Termine, 0 Lerneinheiten.");
    }

    @Test
    void fehlenderPlatzNenntDieZahlDenGrundUndDenRat() {
        assertThat(MaterialplanText.gespeichert(11, 8, 3, 0)).isEqualTo("Materialplan gespeichert: 11 Termine, 8 Lerneinheiten. "
                + "Für 3 Blätter gab es vor der Abgabe keinen freien Platz. Verlängere die Frist oder ändere die lernfreie Zeit.");
        assertThat(MaterialplanText.gespeichert(2, 1, 1, 0)).contains("Für 1 Blatt gab es vor der Abgabe keinen freien Platz.");
        assertThat(MaterialplanText.gespeichert(4, 3, 0, 1)).endsWith("Für 1 Stück gab es vor dem nächsten Termin keinen freien Platz. Ändere die lernfreie Zeit.");
        assertThat(MaterialplanText.gespeichert(6, 3, 2, 1)).contains("Für 2 Blätter gab es").contains("Für 1 weiteres Stück gab es");
        assertThat(MaterialplanText.gespeichert(6, 3, 1, 2)).contains("Für 2 weitere Stücke gab es");
        assertThat(MaterialplanText.gespeichert(6, 3, 1, 2)).doesNotContain("…");
    }
}
