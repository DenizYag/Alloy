package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die zentrale Hilfe zur Wertung: alle drei Wertungen, der Weg zur Antwort, nichts Studiengang-Spezifisches. */
class WertungsHilfeTest {

    @Test
    void tooltipNenntAlleDreiWertungenUndDenWegZurPruefungsordnung() {
        assertThat(WertungsHilfe.TOOLTIP).contains("Zählt normal").contains("Zählt vierfach").contains("Zählt nicht")
                .contains("Prüfungsordnung").contains("Fachspezifischen Bestimmungen").contains("Prüfungsamt");
    }

    @Test
    void keinStudiengangKeinParagraphKeineHochschule() {
        String alle = WertungsHilfe.TOOLTIP + WertungsHilfe.TIPP_BEREICH + WertungsHilfe.TIPP_MODUL + WertungsHilfe.tippSeite();
        assertThat(alle).doesNotContain("§").doesNotContain("Universität").doesNotContain("TU ").doesNotContain("Wirtschaftsinformatik")
                .doesNotContain("MIN");
    }

    @Test
    void tippZeilenSindKurzUndVerweisenAufDenTooltip() {
        assertThat(WertungsHilfe.TIPP_BEREICH).isEqualTo(
                "Welche Wertung gilt, hängt von deinem Studiengang ab. Fahre mit der Maus darüber für Details.");
        assertThat(WertungsHilfe.TIPP_MODUL).isEqualTo("Meist gilt „Wie der Bereich“. Fahre mit der Maus darüber für Details.");
        assertThat(WertungsHilfe.tippSeite()).startsWith("Änderungen werden sofort gespeichert.").endsWith("für Details.");
    }
}
