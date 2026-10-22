package de.studienplaner.service;

import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die zentrale Hilfe zur Wertung: sichtbarer Verweis auf die Prüfungsordnung, nichts Studiengang-Spezifisches, keine Mausverweise. */
class WertungsHilfeTest {

    @Test
    void tippZeileVerweistAufDieUniUndDiePruefungsordnung() {
        assertThat(WertungsHilfe.TIPP_BEREICH).contains("Uni").contains("Prüfungsordnung").contains("Fachspezifischen Bestimmungen")
                .contains("Zählt normal").doesNotContain("Maus");
        assertThat(WertungsHilfe.TIPP_MODUL).contains("Wie der Bereich").contains("Prüfungsordnung")
                .contains("Fachspezifische Bestimmungen").doesNotContain("Maus");
    }

    @Test
    void keinStudiengangKeinParagraphKeineHochschuleKeinMausverweis() {
        String alle = WertungsHilfe.TIPP_BEREICH + WertungsHilfe.TIPP_MODUL + WertungsHilfe.WIE_BEREICH_TIPP
                + WertungsHilfe.POPOVER_ZUSATZ + PrognoseText.RECHNEN_ZEILEN;
        assertThat(alle).doesNotContain("§").doesNotContain("Universität").doesNotContain("TU ")
                .doesNotContain("Wirtschaftsinformatik").doesNotContain("Maus").doesNotContain("MIN ");
    }

    @Test
    void dieVierTooltipsDerEintraege() {
        assertThat(Wertung.NORMAL.getErklaerung())
                .isEqualTo("Die Note geht mit den CP des Moduls in die Gesamtnote ein. Das ist der Normalfall.");
        assertThat(Wertung.VIERFACH.getErklaerung()).isEqualTo("Die Note geht mit dem Vierfachen der CP in die Gesamtnote ein, "
                + "wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei der Abschlussarbeit).");
        assertThat(Wertung.OHNE.getErklaerung()).isEqualTo("Die Note geht nicht in die Gesamtnote ein, "
                + "wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei einem Proseminar).");
        assertThat(WertungsHilfe.WIE_BEREICH_TIPP).isEqualTo("Das Modul nutzt die Wertung seines Modulbereichs.");
    }

    @Test
    void popoverZeileZweiNenntDiePruefungsordnung() {
        assertThat(PrognoseText.RECHNEN_ZEILEN.get(1))
                .endsWith("Welche Wertung für deine Module gilt, steht in der Prüfungsordnung deiner Uni.");
    }
}
