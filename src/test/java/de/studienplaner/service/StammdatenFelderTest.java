package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9 (6a, 6b): Lifestyle-Teile als Unterbereiche, Stammdaten-Felder je Bereich an einer Stelle. */
class StammdatenFelderTest {

    @Test
    void lifestyleTeileSindUnterbereiche() {
        assertThat(AppBereiche.unterbereiche(AppBereiche.LEBEN)).extracting(AppBereich::name).containsExactly("Sport", "Gewicht", "Schlaf", "Finanzen");
        assertThat(AppBereiche.abschaltbare()).doesNotContain(AppBereiche.SPORT);
        assertThat(AppBereiche.oberbereich(AppBereiche.FINANZEN_BEREICH)).contains(AppBereiche.LEBEN);
        assertThat(AppBereiche.sichtbar(Navigationsziel.FINANZEN, Set.of("FINANZEN"))).isFalse();
        assertThat(AppBereiche.sichtbar(Navigationsziel.GEWICHT, Set.of("FINANZEN"))).isTrue();
        assertThat(AppBereiche.sichtbar(Navigationsziel.FITNESS, Set.of("LEBEN"))).as("ohne Lifestyle kein Teil").isFalse();
        assertThat(AppBereiche.eintraege(NavigationsGruppe.LEBEN, Set.of("SCHLAF"))).containsExactly(Navigationsziel.LIFESTYLE,
                Navigationsziel.FITNESS, Navigationsziel.GEWICHT, Navigationsziel.ERNAEHRUNG, Navigationsziel.FINANZEN);
    }

    @Test
    void felderFolgenDenBereichen() {
        assertThat(StammdatenFelder.sichtbar(Set.of())).containsExactly(StammdatenFelder.Abschnitt.values());
        assertThat(StammdatenFelder.sichtbar(Set.of("ARBEIT", "LEBEN"))).containsExactly(StammdatenFelder.Abschnitt.PERSON,
                StammdatenFelder.Abschnitt.STUDIUM);
        assertThat(StammdatenFelder.sichtbar(Set.of("STUDIUM", "SPORT", "GEWICHT"))).as("Schlaf allein reicht für Körper")
                .contains(StammdatenFelder.Abschnitt.KOERPER).doesNotContain(StammdatenFelder.Abschnitt.STUDIUM);
        assertThat(StammdatenFelder.Abschnitt.ARBEIT.sichtbarBei(Set.of("STUDIUM"))).isFalse();
        assertThat(StammdatenFelder.felder(StammdatenFelder.Abschnitt.STUDIUM)).contains(StammdatenFelder.Feld.HOCHSCHULE,
                StammdatenFelder.Feld.ABSCHLUSS, StammdatenFelder.Feld.STUDIENBEGINN);
        assertThat(StammdatenFelder.felder(StammdatenFelder.Abschnitt.PERSON)).containsExactly(StammdatenFelder.Feld.NAME,
                StammdatenFelder.Feld.GEBURTSDATUM);
    }
}
