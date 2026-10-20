package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Jede vorhandene Art hat ein Symbol und einen Tooltip-Namen (Aufzählung geprüft). */
class KalenderSymboleTest {

    @Test
    void jedeArtHatEinSymbolUndEinenNamen() {
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(KalenderSymbole.pfad(art)).as(art.name()).isNotBlank().startsWith("M");
            assertThat(KalenderSymbole.name(art)).as(art.name()).isEqualTo(art.getAnzeigename());
        }
    }

    @Test
    void dieGruppenHabenVerschiedeneSymbole() {
        Set<String> verschieden = new HashSet<>();
        for (KalenderArt art : new KalenderArt[] {KalenderArt.ARBEIT, KalenderArt.VORLESUNG, KalenderArt.UEBUNG,
                KalenderArt.SONSTIGES_TERMIN, KalenderArt.UEBUNGSBLATT, KalenderArt.ONLINE_TEST, KalenderArt.FOLIEN,
                KalenderArt.HAUSARBEIT, KalenderArt.KLAUSUR}) {
            assertThat(verschieden.add(KalenderSymbole.pfad(art))).as(art.name()).isTrue();
        }
        // Nur die Fristen teilen sich die Flagge; Übungsblatt, Online-Test und Folien haben je ein eigenes Symbol.
        assertThat(KalenderSymbole.pfad(KalenderArt.PRAESENTATION)).isEqualTo(KalenderSymbole.pfad(KalenderArt.HAUSARBEIT));
        assertThat(KalenderSymbole.pfad(KalenderArt.SONSTIGE_FRIST)).isEqualTo(KalenderSymbole.pfad(KalenderArt.HAUSARBEIT));
    }

    @Test
    void groessenSindKlein() {
        assertThat(KalenderSymbole.GROESSE).isBetween(12.0, 14.0);
        assertThat(KalenderSymbole.GROESSE_CHIP).isEqualTo(11.0);
    }
}
