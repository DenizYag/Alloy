package de.studienplaner.ui;

import de.studienplaner.ui.BearbeitenZustand.Folge;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Zustandslogik des Planers (bearbeitete und ausgewählte Zeile) (die Rückfrage testet FormularAuswahlTest). */
class BearbeitenZustandTest {

    @Test
    void doppelklickLaedtUndMerktDieZeile() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<Long>();
        assertThat(z.bearbeiteteId()).isNull();
        assertThat(z.doppelklick(5L, false)).isEqualTo(Folge.LADEN);
        z.geladen(5L);
        assertThat(z.bearbeitetWird(5L)).isTrue();
        assertThat(z.bearbeitetWird(6L)).isFalse();
    }

    @Test
    void einzelklickAufAndereZeileAendertNichts() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<Long>();
        z.geladen(5L);
        assertThat(z.einzelklick(6L)).isEqualTo(Folge.NICHTS);
        assertThat(z.bearbeiteteId()).isEqualTo(5L);
    }

    @Test
    void leerklickBeendetNurImBearbeitenModus() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<Long>();
        assertThat(z.leerklick(true)).isEqualTo(Folge.NICHTS); // Erstellen-Modus bleibt offen
        z.geladen(5L);
        assertThat(z.leerklick(false)).isEqualTo(Folge.BEENDEN);
        z.beendet();
        assertThat(z.bearbeiteteId()).isNull();
    }

    @Test
    void doppelklickAufAndereZeileLaedtDieseOderFragt() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<Long>();
        z.geladen(5L);
        assertThat(z.doppelklick(6L, false)).isEqualTo(Folge.LADEN);
        assertThat(z.doppelklick(6L, true)).isEqualTo(Folge.FRAGEN_UND_LADEN);
        assertThat(z.doppelklick(5L, true)).isEqualTo(Folge.NICHTS); // dieselbe Zeile
    }

    @Test
    void ungespeicherteAenderungenLoesenBeimLeerklickDieRueckfrageAus() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<Long>();
        z.geladen(5L);
        assertThat(z.leerklick(true)).isEqualTo(Folge.FRAGEN_UND_BEENDEN);
    }

    @Test
    void doppelklickAufDenselbenEintragMitAenderungenTutNichts() {
        BearbeitenZustand<String> z = new BearbeitenZustand<>();
        z.geladen("klausur-7");
        z.aenderungenSetzen(true);
        assertThat(z.doppelklick("klausur-7")).isEqualTo(Folge.NICHTS);
        assertThat(z.bearbeiteteId()).isEqualTo("klausur-7");
        assertThat(z.aenderungen()).isTrue(); // die Eingaben bleiben erhalten
    }

    @Test
    void doppelklickAufAnderenEintragMitAenderungenFragtErst() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<>();
        z.geladen(1L);
        z.aenderungenSetzen(true);
        assertThat(z.doppelklick(2L)).isEqualTo(Folge.FRAGEN_UND_LADEN);
        z.aenderungenSetzen(false);
        assertThat(z.doppelklick(2L)).isEqualTo(Folge.LADEN);
    }

    @Test
    void leerklickMitAenderungenFragtOhneAenderungenBeendet() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<>();
        z.geladen(1L);
        assertThat(z.leerklick()).isEqualTo(Folge.BEENDEN);
        z.aenderungenSetzen(true);
        assertThat(z.leerklick()).isEqualTo(Folge.FRAGEN_UND_BEENDEN);
    }

    @Test
    void nachSpeichernUndAbbrechenWiederAusgangszustand() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<>();
        z.geladen(1L);
        z.aenderungenSetzen(true);
        z.speichern();
        assertThat(z.bearbeiteteId()).isNull();
        assertThat(z.aenderungen()).isFalse();
        z.geladen(2L);
        z.aenderungenSetzen(true);
        z.abbrechen();
        assertThat(z.bearbeiteteId()).isNull();
        assertThat(z.leerklick()).isEqualTo(Folge.NICHTS);
    }

    @Test
    void auchImNeuModusFragtEinDoppelklickBeiEingaben() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<>();
        // nichts bearbeitet (Neu-Modus), aber im Formular stehen Eingaben
        assertThat(z.doppelklick(2L, true)).isEqualTo(Folge.FRAGEN_UND_LADEN);
        assertThat(z.doppelklick(2L, false)).isEqualTo(Folge.LADEN);
    }

    @Test
    void doppelklickAufEinenAnderenTagDerselbenGeoeffnetenSerieLaedtNichtsNeu() {
        // Die Serie ist durch ihre Eintrag-Id gekennzeichnet; alle Tage gehören dazu (egal ob Änderungen da sind).
        BearbeitenZustand<String> z = new BearbeitenZustand<>();
        z.geladen("7");
        assertThat(z.doppelklick("7", false)).isEqualTo(Folge.NICHTS);
        assertThat(z.doppelklick("7", true)).isEqualTo(Folge.NICHTS);
        assertThat(VorkommenAuswahl.gehoertZu("7|2026-10-12T09:00", "7")).isTrue();
        assertThat(VorkommenAuswahl.gehoertZu("7|2026-10-19T09:00", "7")).isTrue();
        // ein anderer Eintrag lädt oder fragt wie bisher
        assertThat(z.doppelklick("8", true)).isEqualTo(Folge.FRAGEN_UND_LADEN);
    }

    @Test
    void anderesVorkommenDerselbenSerieLaedtNeuNurDerselbeTagNicht() {
        BearbeitenZustand<String> zustand = new BearbeitenZustand<>();
        java.time.LocalDate montag = java.time.LocalDate.of(2026, 10, 19);
        zustand.geladen("7", montag);

        // Derselbe Eintrag, derselbe Tag: nichts neu laden. Anderer Tag derselben Serie: neu laden.
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("7", montag, false))
                .isEqualTo(BearbeitenZustand.Folge.NICHTS);
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("7", montag.plusWeeks(1), false))
                .isEqualTo(BearbeitenZustand.Folge.LADEN);
        // Mit ungespeicherten Änderungen erst die Rückfrage.
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("7", montag.plusWeeks(1), true))
                .isEqualTo(BearbeitenZustand.Folge.FRAGEN_UND_LADEN);
        // Anderer Eintrag: wie bisher.
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("8", montag, false))
                .isEqualTo(BearbeitenZustand.Folge.LADEN);
        // Nach dem Beenden zählt das Vorkommen nicht mehr.
        zustand.beendet();
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("7", montag, false))
                .isEqualTo(BearbeitenZustand.Folge.LADEN);
        // Einträge ohne Vorkommen (null) verhalten sich wie vorher.
        zustand.geladen("9");
        org.assertj.core.api.Assertions.assertThat(zustand.doppelklick("9", false)).isEqualTo(BearbeitenZustand.Folge.NICHTS);
    }
}
