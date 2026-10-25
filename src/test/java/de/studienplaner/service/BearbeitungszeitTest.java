package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BearbeitungszeitTest {

    @Test
    void auswahlHatDieSiebenEintraege() {
        assertThat(Bearbeitungszeit.auswahl()).containsExactly(30, 60, 90, 120, 150, 180, 240);
        assertThat(Bearbeitungszeit.auswahl().stream().map(Bearbeitungszeit::text))
                .containsExactly("0:30 h", "1 h", "1,5 h", "2 h", "2,5 h", "3 h", "4 h");
    }

    @Test
    void einheitsdauerWaehltDenNaechstenEintrag() {
        assertThat(Bearbeitungszeit.naechsterEintrag(60)).isEqualTo(60);
        assertThat(Bearbeitungszeit.naechsterEintrag(90)).isEqualTo(90);
        assertThat(Bearbeitungszeit.naechsterEintrag(75)).isEqualTo(60); // Gleichstand: der kleinere
        assertThat(Bearbeitungszeit.naechsterEintrag(100)).isEqualTo(90);
        assertThat(Bearbeitungszeit.naechsterEintrag(1000)).isEqualTo(240);
        assertThat(Bearbeitungszeit.naechsterEintrag(1)).isEqualTo(30);
    }

    @Test
    void gueltigSindLeerUndDreissigBisVierhundertachtzig() {
        assertThat(Bearbeitungszeit.gueltig(null)).isTrue();
        assertThat(Bearbeitungszeit.gueltig(30)).isTrue();
        assertThat(Bearbeitungszeit.gueltig(480)).isTrue();
        assertThat(Bearbeitungszeit.gueltig(29)).isFalse();
        assertThat(Bearbeitungszeit.gueltig(481)).isFalse();
        assertThat(Bearbeitungszeit.gueltig(0)).isFalse();
        assertThat(Bearbeitungszeit.gueltig(-60)).isFalse();
    }

    @Test
    void wieDieSerieNenntDieZeitDerSerie() {
        assertThat(Bearbeitungszeit.wieDieSerie(60)).isEqualTo("Wie die Serie (1 h)");
        assertThat(Bearbeitungszeit.wieDieSerie(90)).isEqualTo("Wie die Serie (1,5 h)");
        assertThat(Bearbeitungszeit.wieDieSerie(null)).isEqualTo("Nicht festgelegt"); // wählbar, löscht die Ausnahme
        assertThat(Bearbeitungszeit.nichtFestgelegtHinweis(60)).isEqualTo(
                "Nicht festgelegt: Es gilt die Einheitsdauer aus den Allgemeinen Optionen (aktuell 1 h).");
        assertThat(Bearbeitungszeit.nichtFestgelegtHinweis(90)).contains("(aktuell 1,5 h)");
        assertThat(Bearbeitungszeit.tooltip(60)).startsWith(Bearbeitungszeit.HILFE).contains("Einheitsdauer");
    }

    @Test
    void wirksamIstAusnahmeDannSerieDannNichtFestgelegt() {
        assertThat(Bearbeitungszeit.wirksam(120, 60)).isEqualTo(120);
        assertThat(Bearbeitungszeit.wirksam(null, 60)).isEqualTo(60);
        assertThat(Bearbeitungszeit.wirksam(120, null)).isEqualTo(120);
        assertThat(Bearbeitungszeit.wirksam(null, null)).isNull();
    }

    @Test
    void textenFehlenAuslassungspunkte() {
        for (String text : new String[] {Bearbeitungszeit.BESCHRIFTUNG, Bearbeitungszeit.HILFE,
                Bearbeitungszeit.NICHT_FESTGELEGT, Bearbeitungszeit.FEHLER, Bearbeitungszeit.wieDieSerie(60),
                Bearbeitungszeit.wieDieSerie(null)}) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        assertThat(OptionenText.erklaerung(Option.EINHEITSDAUER))
                .isEqualTo("So lang ist eine Lerneinheit im Lernplan. Sie ist auch die Vorbelegung für die Bearbeitungszeit neuer Übungsblätter.");
    }
}
