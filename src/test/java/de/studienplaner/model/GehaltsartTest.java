package de.studienplaner.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Berechnungsarten des Gehalts: Namen, Erklärungssätze und Reihenfolge stehen genau einmal in der Enum. */
class GehaltsartTest {

    @Test
    void jederEintragHatEinenNamenUndGenauEinenSatz() {
        for (Gehaltsart art : Gehaltsart.values()) {
            assertThat(art.getAnzeigename()).as(art.name()).isNotBlank();
            assertThat(art.getKurzname()).as(art.name()).isNotBlank();
            assertThat(art.getErklaerung()).as(art.name()).isNotBlank().endsWith(".");
            // ein Satz: genau ein Punkt am Ende
            assertThat(art.getErklaerung().chars().filter(c -> c == '.').count()).as(art.name()).isEqualTo(1);
        }
    }

    @Test
    void dasAuswahlmenuHatDieDreiNamenInDieserReihenfolge() {
        assertThat(Gehaltsart.auswahl()).extracting(Gehaltsart::getAnzeigename).containsExactly(
                "Stundenlohn × Soll-Stunden", "Stundenlohn × Ist-Stunden", "Festes Monatsgehalt");
        assertThat(Gehaltsart.auswahl()).containsExactlyInAnyOrder(Gehaltsart.values());
    }

    @Test
    void dieErklaerungenSindDieVereinbartenSaetze() {
        assertThat(Gehaltsart.NACH_SOLL_STUNDEN.getErklaerung())
                .isEqualTo("Jeden Monat gleich viel: Stundenlohn × vereinbarte Wochenstunden × Wochen pro Monat.");
        assertThat(Gehaltsart.NACH_STUNDEN.getErklaerung())
                .isEqualTo("Du wirst für die Stunden bezahlt, die du wirklich arbeitest.");
        assertThat(Gehaltsart.FEST.getErklaerung()).isEqualTo("Jeden Monat derselbe Betrag, den du selbst einträgst.");
    }

    @Test
    void nurDieFesteBerechnungHatKeinenStundenlohn() {
        assertThat(Gehaltsart.FEST.hatStundenlohn()).isFalse();
        assertThat(Gehaltsart.NACH_STUNDEN.hatStundenlohn()).isTrue();
        assertThat(Gehaltsart.NACH_SOLL_STUNDEN.hatStundenlohn()).isTrue();
    }
}
