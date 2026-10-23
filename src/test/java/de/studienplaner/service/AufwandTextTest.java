package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AufwandTextTest {

    private static Aufwandsrechnung.Aufwand aufwand(Integer praesenz, Integer eigener, String uebungsCp, Integer handbuch) {
        return Aufwandsrechnung.berechne(6, new ModulInfo(null, null, null, null, null, null, null,
                uebungsCp == null ? null : new BigDecimal(uebungsCp), praesenz, handbuch, eigener));
    }

    @Test
    void lerntempoInEinfacherSpracheMitStufeUndStundenProCp() {
        assertThat(AufwandText.stufeName(Lernstufe.ROOKIE)).isEqualTo("Entspannt (Rookie) · 20 h pro CP");
        assertThat(AufwandText.stufeName(Lernstufe.BOSS)).isEqualTo("Normal (Boss) · 25 h pro CP · Standard");
        assertThat(AufwandText.stufeName(Lernstufe.NERD)).isEqualTo("Gründlich (Nerd) · 30 h pro CP");
        assertThat(AufwandText.SPALTE_TEMPO).isEqualTo("Lerntempo");
        assertThat(AufwandText.SPALTE_GESAMT).isEqualTo("Gesamt");
        assertThat(AufwandText.SPALTE_ALLEIN).isEqualTo("Davon allein lernen");
        assertThat(AufwandText.EINLEITUNG).isEqualTo("So viele Stunden solltest du für dieses Modul einplanen.");
    }

    @Test
    void zahlenMitKommaUndStundenAlsH() {
        assertThat(AufwandText.stunden(new BigDecimal("93.5"))).isEqualTo("94 h"); // HALF_UP
        assertThat(AufwandText.stunden(new BigDecimal("62.666666"))).isEqualTo("63 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("37.5"))).isEqualTo("37,5 h");
        assertThat(AufwandText.stundenGenau(new BigDecimal("75"))).isEqualTo("75 h");
    }

    @Test
    void dieZeilenUnterDemRasterStehenInEinfacherSprache() {
        assertThat(AufwandText.PRAESENZ).isEqualTo("Zeit vor Ort (Vorlesung, Übung)");
        assertThat(AufwandText.UEBUNGEN).isEqualTo("Übungen");
        assertThat(AufwandText.EIGENER_WERT).isEqualTo("Dein eigener Wert");
        assertThat(AufwandText.EIGENER_ERSETZT).isEqualTo("Dein eigener Wert ersetzt die Rechnung.");
        // Laut Handbuch: der Wert allein in der Wertespalte, der Zusatz in der Beschriftung.
        assertThat(AufwandText.handbuchWert(aufwand(56, null, null, 124))).isEqualTo("124 h Selbststudium");
        assertThat(AufwandText.handbuchName(aufwand(56, null, null, 124))).isEqualTo("Laut Modulhandbuch (entspricht Gründlich)");
        assertThat(AufwandText.handbuchName(aufwand(56, null, null, 140))).isEqualTo("Laut Modulhandbuch");
        // Übungen: nur CP, keine Stundenzahl
        assertThat(AufwandText.uebungenWert(aufwand(56, null, "3", null))).isEqualTo("3 CP");
        assertThat(AufwandText.uebungenWert(aufwand(56, null, "1.5", null))).isEqualTo("1,5 CP");
        assertThat(AufwandText.eigenerWert(aufwand(56, 15, null, null))).isEqualTo("15 h");
    }

    @Test
    void tooltipsUndRechenhilfeSindWortgenau() {
        assertThat(AufwandText.TIPP_GESAMT).isEqualTo("Gesamt: Zeit für Vorlesung, Übung und eigenes Lernen zusammen.");
        assertThat(AufwandText.TIPP_ALLEIN).isEqualTo(
                "Davon allein lernen: Gesamtzeit minus die Zeit, die du in Vorlesung und Übung vor Ort bist.");
        assertThat(AufwandText.TIPP_UEBUNGEN)
                .isEqualTo("Die Übungen sind im Aufwand schon enthalten. Sie werden nicht extra addiert.");
        assertThat(AufwandText.LINK_RECHNEN).isEqualTo("So wird gerechnet ›");
        assertThat(AufwandText.RECHNEN_ZEILEN).containsExactly("Gesamt = CP × Stunden pro CP.",
                "Davon allein lernen = Gesamt minus Zeit vor Ort.", "Zeit vor Ort ohne Angabe: geschätzt als CP × 28 ÷ 3 Stunden.");
        assertThat(AufwandText.BLOCK).isEqualTo("Aufwand");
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
