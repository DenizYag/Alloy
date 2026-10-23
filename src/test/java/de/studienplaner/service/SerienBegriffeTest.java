package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Beschriftungen der Serien-Bearbeitung passen zur Art. */
class SerienBegriffeTest {

    @Test
    void arbeitHeisstEinsatz() {
        assertThat(SerienBegriffe.nurDieser(KalenderArt.ARBEIT)).isEqualTo("Nur diesen Einsatz");
        assertThat(SerienBegriffe.alle(KalenderArt.ARBEIT)).isEqualTo("Alle Einsätze der Serie");
    }

    @Test
    void festeTermineHeissenTermin() {
        for (KalenderArt art : new KalenderArt[] {KalenderArt.VORLESUNG, KalenderArt.UEBUNG, KalenderArt.SONSTIGES_TERMIN}) {
            assertThat(SerienBegriffe.nurDieser(art)).as(art.name()).isEqualTo("Nur diesen Termin");
            assertThat(SerienBegriffe.alle(art)).as(art.name()).isEqualTo("Alle Termine der Serie");
        }
    }

    @Test
    void aufgabenHeissenAufgabe() {
        for (KalenderArt art : new KalenderArt[] {KalenderArt.UEBUNGSBLATT, KalenderArt.FOLIEN}) {
            assertThat(SerienBegriffe.nurDieser(art)).as(art.name()).isEqualTo("Nur diese Aufgabe");
            assertThat(SerienBegriffe.alle(art)).as(art.name()).isEqualTo("Alle Aufgaben der Serie");
        }
    }

    @Test
    void sperrgrundUndHinweisNennenDieWahlDerArt() {
        assertThat(SerienBegriffe.gesperrtGrund(KalenderArt.VORLESUNG))
                .isEqualTo("Das gilt für die ganze Serie. Wähle oben 'Alle Termine der Serie'.");
        assertThat(SerienBegriffe.gesperrtGrund(KalenderArt.ARBEIT))
                .isEqualTo("Das gilt für die ganze Serie. Wähle oben 'Alle Einsätze der Serie'.");
        assertThat(SerienBegriffe.hinweis(KalenderArt.UEBUNGSBLATT, true, "12.10.2026"))
                .isEqualTo("Gilt nur für diesen Tag (12.10.2026). Die Serie bleibt.");
        assertThat(SerienBegriffe.hinweis(KalenderArt.UEBUNGSBLATT, false, "12.10.2026"))
                .isEqualTo("Gilt für alle Aufgaben der Serie. Ausnahmen einzelner Tage bleiben erhalten.");
    }

    @Test
    void loeschenNurDieserSetztBeiArbeitAusgefallenSonstEntfaellt() {
        assertThat(SerienBegriffe.nurDieserLoeschen(KalenderArt.ARBEIT)).contains("Ausgefallen");
        assertThat(SerienBegriffe.nurDieserLoeschen(KalenderArt.VORLESUNG)).contains("entfällt");
    }

    @Test
    void jedeArtHatBeschriftungen() {
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(SerienBegriffe.nurDieser(art)).as(art.name()).startsWith("Nur diese");
            assertThat(SerienBegriffe.alle(art)).as(art.name()).startsWith("Alle ").endsWith(" der Serie");
        }
    }
}
