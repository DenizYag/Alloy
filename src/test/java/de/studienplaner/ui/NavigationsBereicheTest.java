package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.Navigationsziel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Wechselweg und ausgeschaltete Bereiche: kein Weg auf eine versteckte Seite; offene versteckte Seite = Menü. */
class NavigationsBereicheTest {

    private final List<String> protokoll = new ArrayList<>();
    private final NavigationsSteuerung nav = new NavigationsSteuerung(() -> true, z -> protokoll.add("reiter " + z));

    private void seite(Navigationsziel ziel) {
        nav.registrieren(ziel, () -> nav.seiteZeigen(ziel, () -> protokoll.add("zeige " + ziel)));
    }

    @AfterEach
    void allesAn() {
        AppBereiche.ausSetzen(Set.of());
    }

    @Test
    void eineSeiteEinesAusgeschaltetenBereichsIstUeberKeinenWegErreichbar() {
        seite(Navigationsziel.MENUE);
        seite(Navigationsziel.ARBEIT_JOBPROFILE);
        seite(Navigationsziel.LERNPLANER);
        AppBereiche.ausSetzen(Set.of("ARBEIT", "STUDIUM")); // Lernen ist damit wirksam aus
        assertThat(nav.geheZu(Navigationsziel.ARBEIT_JOBPROFILE)).isFalse(); // alter Link, Tastatur, Rückweg
        assertThat(nav.geheZu(Navigationsziel.LERNPLANER, "Kontext")).isFalse();
        assertThat(protokoll).isEmpty();
        assertThat(nav.geheZu(Navigationsziel.MENUE)).isTrue();
    }

    @Test
    void wirdDieOffeneSeiteAusgeschaltetGehtEsInsMenue() {
        seite(Navigationsziel.MENUE);
        seite(Navigationsziel.ARBEIT_EINSAETZE);
        nav.geheZu(Navigationsziel.ARBEIT_EINSAETZE);
        protokoll.clear();

        assertThat(nav.unsichtbarVerlassen()).as("Seite sichtbar: nichts passiert").isFalse();
        assertThat(protokoll).isEmpty();

        AppBereiche.ausSetzen(Set.of("ARBEIT"));
        assertThat(nav.unsichtbarVerlassen()).isTrue();
        assertThat(protokoll).containsExactly("zeige MENUE");
        assertThat(nav.aktuell()).isEqualTo(Navigationsziel.MENUE);
        assertThat(nav.unsichtbarVerlassen()).as("das Menü ist immer sichtbar").isFalse();
    }

    @Test
    void festeSeitenBleibenBeiJedemZustandErreichbar() {
        seite(Navigationsziel.KALENDER);
        seite(Navigationsziel.OPTIONEN);
        AppBereiche.ausSetzen(Set.of("ARBEIT", "STUDIUM", "LERNEN"));
        assertThat(nav.geheZu(Navigationsziel.KALENDER)).isTrue();
        assertThat(nav.geheZu(Navigationsziel.OPTIONEN)).isTrue();
    }
}
