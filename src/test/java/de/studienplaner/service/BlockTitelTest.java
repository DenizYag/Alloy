package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Nachbesserung 7, Fehler B: kurze Blocktitel für die Wochenansichten (Reine Logik, erfundene Namen). */
class BlockTitelTest {

    @Test
    void lerneinheitWirdLEUndDasKuerzel() {
        assertThat(BlockTitel.kurz("Lerneinheit Bei-1k", null)).isEqualTo("LE Bei-1k");
        assertThat(BlockTitel.kurz("Lerneinheit Beispielmodul Alpha", "BeA")).as("das Modulkürzel hat Vorrang").isEqualTo("LE BeA");
        assertThat(BlockTitel.kurz("Lerneinheit", null)).isEqualTo("LE");
    }

    @Test
    void materialStueckeWerdenBuchstabeUndNummer() {
        assertThat(BlockTitel.kurz("Blatt 4", "BeA")).isEqualTo("B4");
        assertThat(BlockTitel.kurz("Folien 4", "BeA")).isEqualTo("F4");
        assertThat(BlockTitel.kurz("Skript 2", "BeA")).isEqualTo("Sk2");
        assertThat(BlockTitel.kurz("Praktikum 12", "BeA")).as("Sonstiges: erster Buchstabe des eigenen Namens plus Nummer").isEqualTo("P12");
        assertThat(BlockTitel.kurz("Übung 3", null)).isEqualTo("Ü3");
    }

    @Test
    void dieEinheitZuEinemStueckHatDasKuerzelDesStuecks() {
        assertThat(BlockTitel.kurz("Blatt 4 bearbeiten", null)).isEqualTo("B4");
        assertThat(BlockTitel.kurz("Folien 3 durcharbeiten", null)).isEqualTo("F3");
        assertThat(BlockTitel.kurz("Blatt 4 nachholen", null)).isEqualTo("B4");
    }

    @Test
    void andereTitelBleibenUnveraendertUndNieMitAuslassungspunkten() {
        assertThat(BlockTitel.kurz("Vorlesung Statistik", "Sta")).isEqualTo("Vorlesung Statistik");
        assertThat(BlockTitel.kurz("Lerneinheitenplan", null)).isEqualTo("Lerneinheitenplan");
        assertThat(BlockTitel.kurz(null, null)).isEmpty();
        assertThat(BlockTitel.kurz("Lerneinheit Bei-1k", null)).doesNotContain("…");
    }

    @org.junit.jupiter.api.Test
    void importierteTitelBleibenImmerStehenNieLeOderBlatt() {
        assertThat(BlockTitel.kurz(de.studienplaner.model.KalenderArt.LEHRVERANSTALTUNG, "Blatt 4", "PRG")).isEqualTo("Blatt 4");
        assertThat(BlockTitel.kurz(de.studienplaner.model.KalenderArt.MOODLE_FRIST, "Lerneinheit Bei", "PRG")).isEqualTo("Lerneinheit Bei");
        assertThat(BlockTitel.kurz(de.studienplaner.model.KalenderArt.LERNEINHEIT, "Lerneinheit Bei", "Bei")).isEqualTo("LE Bei");
        assertThat(BlockTitel.kurz(de.studienplaner.model.KalenderArt.UEBUNGSBLATT, "Blatt 4", null)).isEqualTo("B4");
    }
}
