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
        assertThat(MaterialplanText.gespeichert(1, 1, 0, null, null)).isEqualTo("Materialplan gespeichert: 1 Termin, 1 Lerneinheit.");
        assertThat(MaterialplanText.gespeichert(7, 5, 0, null, null)).isEqualTo("Materialplan gespeichert: 7 Termine, 5 Lerneinheiten.");
        assertThat(MaterialplanText.gespeichert(0, 0, 0, null, null)).isEqualTo("Materialplan gespeichert: 0 Termine, 0 Lerneinheiten.");
        // Lauf Wiederkehr: "0 Lerneinheiten" nie ohne Erklärung
        assertThat(MaterialplanText.gespeichert(3, 0, 0, null, null)).endsWith(" " + MaterialplanText.ALLES_VORBEI);
    }

    @Test
    void fehlenderPlatzNenntDieZahlUndDenKonkretenGrund() {
        // Lauf Wiederkehr: statt eines allgemeinen Rats der konkrete Grund des ersten Stücks ohne Platz in einem kurzen Satz
        assertThat(MaterialplanText.gespeichert(11, 8, 3, "Blatt 2", VerteilerText.GRUND_TAGESLIMIT)).isEqualTo("Materialplan gespeichert: 11 Termine, 8 Lerneinheiten. "
                + "Kein Platz für 3 Stücke, zuerst Blatt 2: Tageslimit erreicht.");
        assertThat(MaterialplanText.gespeichert(2, 1, 1, "Blatt 1", MaterialplanText.GRUND_FENSTER_LEER)).endsWith("Kein Platz für Blatt 1: " + MaterialplanText.GRUND_FENSTER_LEER);
        assertThat(MaterialplanText.gespeichert(6, 3, 3, "Folien 1", VerteilerText.GRUND_LERNFREI)).doesNotContain("…");
    }
}
