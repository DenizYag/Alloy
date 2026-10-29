package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandTextTest {

    private static Aufwandsrechnung.Aufwand aufwand(int cp, Integer eigener) {
        return Aufwandsrechnung.berechne(cp, new ModulInfo(null, null, null, null, null, null, null, null, null, null, eigener));
    }

    @Test
    void dieTemposHabenKurzeNamenUndTooltipsMitErklaerung() {
        assertThat(AufwandText.stufeName(Lernstufe.ROOKIE)).isEqualTo("Rookie");
        assertThat(AufwandText.stufeName(Lernstufe.BOSS)).isEqualTo("Boss · Standard");
        assertThat(AufwandText.stufeName(Lernstufe.NERD)).isEqualTo("Nerd");
        assertThat(AufwandText.stufeTooltip(Lernstufe.ROOKIE)).isEqualTo("Rookie: entspannt, etwa 40 h bei 6 LP.");
        assertThat(AufwandText.stufeTooltip(Lernstufe.BOSS)).isEqualTo("Boss: normal, etwa 56 h bei 6 LP. Das ist der Standard.");
        assertThat(AufwandText.stufeTooltip(Lernstufe.NERD)).isEqualTo("Nerd: gründlich, etwa 70 h bei 6 LP.");
    }

    @Test
    void stundenWerdenAlsGanzeStundenMitHGezeigt() {
        assertThat(AufwandText.stunden(new BigDecimal("75"))).isEqualTo("75 h");
        assertThat(AufwandText.stunden(new BigDecimal("93.5"))).isEqualTo("94 h"); // HALF_UP
    }

    @Test
    void derBlockBeantwortetNurEineFrage() {
        assertThat(AufwandText.BLOCK).isEqualTo("Aufwand");
        assertThat(AufwandText.UNTERZEILE).isEqualTo("Empfohlene Zeitspannen zum Lernen");
        assertThat(AufwandText.EIGENER_WERT).isEqualTo("Dein Wert");
        assertThat(AufwandText.LINK_RECHNEN).isEqualTo("Wie wird das gerechnet ›");
    }

    @Test
    void dieRechenerklaerungNenntDieZahlenDesModulsUndDassAllesEnthaltenIst() {
        assertThat(AufwandText.rechnenSaetze(aufwand(6, null))).containsExactly(
                "Rookie, Boss und Nerd sind Lernrhythmen. Bei 6 LP sind das etwa 40 h, 56 h oder 70 h. "
                        + "Mit deiner Einheitsdauer von 2 h sind das 20, 28 oder 35 Lerneinheiten. Größere Module brauchen mehr, kleinere weniger.",
                "In dieser Zeit ist alles enthalten: Vorlesungen, Übungen, Nacharbeit und Prüfungsvorbereitung. Wie du die "
                        + "Vorlesungen bearbeitest, entscheidest du selbst. Ob vor Ort, nebenbei oder zu Hause mit den Folien: "
                        + "Die Zeit zählt immer mit.",
                "Bei diesem Modul: 6 LP mit Boss ergeben 56 h.");
        assertThat(AufwandText.rechnenSaetze(aufwand(3, null)).get(2)).isEqualTo("Bei diesem Modul: 3 LP mit Boss ergeben 28 h.");
    }

    @Test
    void miteigenemWertErsetztEinSatzDieRechnung() {
        assertThat(AufwandText.rechnenSaetze(aufwand(6, 15)))
                .containsExactly("Du hast einen eigenen Wert eingetragen. Er ersetzt die Rechnung.");
    }

    @Test
    void esGibtKeinePraesenzTexteMehrUndKeineAuslassungspunkte() throws IllegalAccessException {
        for (java.lang.reflect.Field feld : AufwandText.class.getFields()) {
            if (feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...")
                        .doesNotContain("nur Info").doesNotContain("Vorlesung und Übung ab").doesNotContain("geschätzt");
            }
        }
        assertThat(String.join(" ", AufwandText.rechnenSaetze(aufwand(6, null)))).doesNotContain("geschätzt").doesNotContain("28 ÷ 3")
                .doesNotContain("minus");
    }
}