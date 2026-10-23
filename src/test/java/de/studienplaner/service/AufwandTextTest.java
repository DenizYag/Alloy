package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandTextTest {

    private static Aufwandsrechnung.Aufwand aufwand(int cp, Integer praesenz, Integer eigener) {
        return Aufwandsrechnung.berechne(cp, new ModulInfo(null, null, null, null, null, null, null, null, praesenz, null, eigener));
    }

    @Test
    void dieTemposHabenKurzeNamenUndTooltipsMitErklaerung() {
        assertThat(AufwandText.stufeName(Lernstufe.ROOKIE)).isEqualTo("Rookie");
        assertThat(AufwandText.stufeName(Lernstufe.BOSS)).isEqualTo("Boss · Standard");
        assertThat(AufwandText.stufeName(Lernstufe.NERD)).isEqualTo("Nerd");
        assertThat(AufwandText.stufeTooltip(Lernstufe.ROOKIE)).isEqualTo("Rookie: entspannt, 20 Stunden pro LP.");
        assertThat(AufwandText.stufeTooltip(Lernstufe.BOSS)).isEqualTo("Boss: normal, 25 Stunden pro LP. Das ist der Standard.");
        assertThat(AufwandText.stufeTooltip(Lernstufe.NERD)).isEqualTo("Nerd: gründlich, 30 Stunden pro LP.");
    }

    @Test
    void zahlenMitKommaUndStundenAlsH() {
        assertThat(AufwandText.stunden(new BigDecimal("93.5"))).isEqualTo("94 h"); // HALF_UP
        assertThat(AufwandText.stunden(new BigDecimal("62.666666"))).isEqualTo("63 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("37.5"))).isEqualTo("37,5 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("75"))).isEqualTo("75 h");
    }

    @Test
    void derBlockBeantwortetNurEineFrageUndHatKeineDoppelungen() {
        assertThat(AufwandText.BLOCK).isEqualTo("Aufwand");
        assertThat(AufwandText.UNTERZEILE).isEqualTo("Zeit zum Lernen, je nach Tempo");
        assertThat(AufwandText.PRAESENZ).isEqualTo("Dazu: Vorlesung und Übung");
        assertThat(AufwandText.EIGENER_WERT).isEqualTo("Dein Wert");
        assertThat(AufwandText.eigenerWert(aufwand(6, 56, 15))).isEqualTo("15 h");
        assertThat(AufwandText.LINK_RECHNEN).isEqualTo("Wie wird das gerechnet ›");
    }

    @Test
    void dieRechenerklaerungNenntDieZahlenDesModuls() {
        // 6 LP, 56 h Vorlesung und Übung: 6 × 25 = 150, minus 56 = 94
        assertThat(AufwandText.rechnenSaetze(aufwand(6, 56, null))).containsExactly(
                "Pro LP planst du 20 Stunden (Rookie), 25 Stunden (Boss) oder 30 Stunden (Nerd) ein. "
                        + "Davon geht die Zeit in Vorlesung und Übung ab, den Rest lernst du allein.",
                "Bei diesem Modul: 6 LP × 25 h = 150 h, minus 56 h Vorlesung und Übung = 94 h.");
    }

    @Test
    void ohneGesetzteZeitVorOrtSteheZusaetzlichDieSchaetzung() {
        var saetze = AufwandText.rechnenSaetze(aufwand(6, null, null)); // geschätzt: 6 × 28 ÷ 3 = 56 h
        assertThat(saetze).hasSize(3);
        assertThat(saetze.get(1)).isEqualTo("Bei diesem Modul: 6 LP × 25 h = 150 h, minus 56 h Vorlesung und Übung = 94 h.");
        assertThat(saetze.get(2))
                .isEqualTo("Die Zeit in Vorlesung und Übung ist geschätzt (LP × 28 ÷ 3 Stunden), weil sie im Modul fehlt.");
    }

    @Test
    void miteigenemWertErsetztEinSatzDieRechnung() {
        assertThat(AufwandText.rechnenSaetze(aufwand(6, 56, 15)))
                .containsExactly("Du hast einen eigenen Wert eingetragen. Er ersetzt die Rechnung.");
    }

    @Test
    void festeTexteHabenKeineAuslassungspunkteUndNichtNurInfo() throws IllegalAccessException {
        for (java.lang.reflect.Field feld : AufwandText.class.getFields()) {
            if (feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...")
                        .doesNotContain("nur Info");
            }
        }
    }
}
