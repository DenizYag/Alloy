package de.studienplaner.ui;

import de.studienplaner.ui.FormularAuswahl.Antwort;
import de.studienplaner.ui.BearbeitenZustand.Folge;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Zustandslogik des Planers (bearbeitete und ausgewählte Zeile) und die Entscheidung zu "Änderungen speichern?". */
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

    // ---------- Rückfrage "Änderungen speichern?" ----------

    @Test
    void speichernErfolgreichLaesstDieAktionWeiterlaufen() {
        AtomicInteger aufrufe = new AtomicInteger();
        assertThat(FormularAuswahl.entscheiden(Antwort.SPEICHERN, () -> {
            aufrufe.incrementAndGet();
            return true;
        })).isTrue();
        assertThat(aufrufe.get()).isEqualTo(1);
    }

    @Test
    void speichernMitFehlerBleibtImFormular() {
        assertThat(FormularAuswahl.entscheiden(Antwort.SPEICHERN, () -> false)).isFalse();
    }

    @Test
    void abbrechenSpeichertNichtUndBleibtImFormular() {
        AtomicInteger aufrufe = new AtomicInteger();
        assertThat(FormularAuswahl.entscheiden(Antwort.ABBRECHEN, () -> {
            aufrufe.incrementAndGet();
            return true;
        })).isFalse();
        assertThat(aufrufe.get()).isZero();
    }
}
