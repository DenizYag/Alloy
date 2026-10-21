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
            // kurze Sätze, der letzte endet mit einem Punkt; höchstens zwei
            assertThat(art.getErklaerung()).as(art.name()).isNotBlank().endsWith(".");
            assertThat(art.getErklaerung().chars().filter(c -> c == '.').count()).as(art.name()).isBetween(1L, 2L);
        }
    }

    @Test
    void dasAuswahlmenuBietetNurSollUndIstAn() {
        assertThat(Gehaltsart.auswahl()).extracting(Gehaltsart::getAnzeigename).containsExactly(
                "Stundenlohn × Soll-Stunden", "Stundenlohn × Ist-Stunden");
        // "Festes Monatsgehalt" gibt es nur noch im Altbestand und trägt dort den Zusatz "(alt)"
        assertThat(Gehaltsart.auswahl()).doesNotContain(Gehaltsart.FEST);
        assertThat(Gehaltsart.FEST.getAuswahlname()).isEqualTo("Festes Monatsgehalt (alt)");
        assertThat(Gehaltsart.NACH_SOLL_STUNDEN.getAuswahlname()).isEqualTo("Stundenlohn × Soll-Stunden");
    }

    @Test
    void dieErklaerungenSindDieVereinbartenSaetze() {
        assertThat(Gehaltsart.NACH_SOLL_STUNDEN.getErklaerung())
                .isEqualTo("Du sollst auf deine vereinbarten Stunden kommen. Dafür gibt es jeden Monat gleich viel Gehalt.");
        assertThat(Gehaltsart.NACH_STUNDEN.getErklaerung())
                .isEqualTo("Du bekommst Geld für die Stunden, die du wirklich arbeitest.");
        assertThat(Gehaltsart.FEST.getErklaerung()).isEqualTo("Du bekommst jeden Monat denselben Betrag.");
    }

    @Test
    void nurDieFesteBerechnungHatKeinenStundenlohn() {
        assertThat(Gehaltsart.FEST.hatStundenlohn()).isFalse();
        assertThat(Gehaltsart.NACH_STUNDEN.hatStundenlohn()).isTrue();
        assertThat(Gehaltsart.NACH_SOLL_STUNDEN.hatStundenlohn()).isTrue();
    }
}
