package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9 (6a, 6b): Lifestyle-Teile als Unterbereiche, Stammdaten-Felder je Bereich an einer Stelle. */
class StammdatenFelderTest {

    /** Runde 10 (Anforderung geändert): Lifestyle ist alles oder nichts, ein Schalter ohne Unterbereiche. */
    @Test
    void lifestyleIstEinSchalter() {
        assertThat(AppBereiche.unterbereiche(AppBereiche.LEBEN)).isEmpty();
        assertThat(AppBereiche.sichtbar(Navigationsziel.FINANZEN, Set.of("LEBEN"))).isFalse();
        assertThat(AppBereiche.sichtbar(Navigationsziel.FITNESS, Set.of())).isTrue();
        assertThat(AppBereiche.eintraege(NavigationsGruppe.LEBEN, Set.of())).containsExactly(Navigationsziel.LIFESTYLE,
                Navigationsziel.FITNESS, Navigationsziel.GEWICHT, Navigationsziel.ERNAEHRUNG, Navigationsziel.SCHLAF, Navigationsziel.FINANZEN);
    }

    @Test
    void felderFolgenDenBereichen() {
        assertThat(StammdatenFelder.sichtbar(Set.of())).containsExactly(StammdatenFelder.Abschnitt.values());
        assertThat(StammdatenFelder.sichtbar(Set.of("ARBEIT", "LEBEN"))).containsExactly(StammdatenFelder.Abschnitt.PERSON,
                StammdatenFelder.Abschnitt.STUDIUM);
        // Runde 10 (Anforderung geändert): Körper und Finanzen folgen dem einen Schalter Lifestyle
        assertThat(StammdatenFelder.sichtbar(Set.of("STUDIUM", "LEBEN"))).doesNotContain(StammdatenFelder.Abschnitt.KOERPER,
                StammdatenFelder.Abschnitt.FINANZEN, StammdatenFelder.Abschnitt.STUDIUM);
        assertThat(StammdatenFelder.Abschnitt.ARBEIT.sichtbarBei(Set.of("STUDIUM"))).isFalse();
        assertThat(StammdatenFelder.felder(StammdatenFelder.Abschnitt.STUDIUM)).contains(StammdatenFelder.Feld.HOCHSCHULE,
                StammdatenFelder.Feld.ABSCHLUSS, StammdatenFelder.Feld.STUDIENBEGINN);
        // Runde 10 (Anforderung geändert): Wohnort und Bundesland stehen bei der Person, dazu die Wohnsituation
        assertThat(StammdatenFelder.felder(StammdatenFelder.Abschnitt.PERSON)).containsExactly(StammdatenFelder.Feld.NAME,
                StammdatenFelder.Feld.GEBURTSDATUM, StammdatenFelder.Feld.WOHNORT, StammdatenFelder.Feld.BUNDESLAND,
                StammdatenFelder.Feld.WOHNSITUATION);
    }
}
