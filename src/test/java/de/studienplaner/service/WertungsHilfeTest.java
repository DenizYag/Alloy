package de.studienplaner.service;

import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die zentrale Hilfe zur Wertung: Verweis auf die Prüfungsordnung, nichts Studiengang-Spezifisches, Modul-Zusatzzeile. */
class WertungsHilfeTest {

    @Test
    void popoverTextVerweistAufUniPruefungsordnungUndPruefungsamt() {
        String text = String.join(" ", WertungsHilfe.zeilen(false));
        assertThat(text).contains("Uni").contains("Prüfungsordnung").contains("Fachspezifische Bestimmungen").contains("Prüfungsamt")
                .contains("Zählt normal").doesNotContain("Maus");
        assertThat(WertungsHilfe.LINK).isEqualTo("Welche Wertung gilt für meinen Studiengang? ›");
        assertThat(WertungsHilfe.TITEL).isEqualTo("Welche Wertung gilt?");
        assertThat(WertungsHilfe.zeilen(false)).hasSize(4);
    }

    @Test
    void nurDieModulVarianteHatDieZusatzzeile() {
        assertThat(WertungsHilfe.zeilen(false)).doesNotContain(WertungsHilfe.ZEILE_MODUL);
        assertThat(WertungsHilfe.zeilen(true)).hasSize(5).last().isEqualTo(WertungsHilfe.ZEILE_MODUL);
        assertThat(WertungsHilfe.ZEILE_MODUL).contains("Wie der Bereich").contains("Modulbereich");
    }

    @Test
    void keinStudiengangKeinParagraphKeineHochschule() {
        String alle = String.join(" ", WertungsHilfe.zeilen(true)) + WertungsHilfe.TITEL + WertungsHilfe.LINK
                + WertungsHilfe.WIE_BEREICH_TIPP + WertungsHilfe.POPOVER_ZUSATZ + PrognoseText.rechnenZeilen();
        assertThat(alle).doesNotContain("§").doesNotContain("Universität").doesNotContain("TU ")
                .doesNotContain("Wirtschaftsinformatik").doesNotContain("Maus").doesNotContain("MIN ");
    }

    @Test
    void dieVierTooltipsDerEintraege() {
        assertThat(Leistungseinheit.text(Wertung.NORMAL.getErklaerung()))
                .isEqualTo("Die Note geht mit den LP des Moduls in die Gesamtnote ein. Das ist der Normalfall.");
        assertThat(Leistungseinheit.text(Wertung.VIERFACH.getErklaerung())).isEqualTo("Die Note geht mit dem Vierfachen der LP in die Gesamtnote ein, "
                + "wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei der Abschlussarbeit).");
        assertThat(Wertung.OHNE.getErklaerung()).isEqualTo("Die Note geht nicht in die Gesamtnote ein, "
                + "wenn deine Prüfungsordnung das so vorsieht (zum Beispiel bei einem Proseminar).");
        assertThat(WertungsHilfe.WIE_BEREICH_TIPP).isEqualTo("Das Modul nutzt die Wertung seines Modulbereichs.");
    }

    @Test
    void popoverZeileZweiNenntDiePruefungsordnung() {
        assertThat(PrognoseText.rechnenZeilen().get(1))
                .endsWith("Welche Wertung für deine Module gilt, steht in der Prüfungsordnung deiner Uni.");
    }
}
