package de.studienplaner.ui;

import de.studienplaner.service.WarnFeld;
import de.studienplaner.service.Warnung;
import de.studienplaner.ui.FormularAuswahl.Folge;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Reine Logik: Das Formular im Bearbeiten-Modus gehört zur Auswahl der Tabelle; dazu die Warn-Tooltips. */
class FormularAuswahlTest {

    @Test
    void ohneOffenesFormularPassiertNichts() {
        assertThat(FormularAuswahl.folge(false, null, 5L, false)).isEqualTo(Folge.NICHTS);
        assertThat(FormularAuswahl.folge(false, 3L, null, true)).isEqualTo(Folge.NICHTS);
    }

    @Test
    void aufgehobeneAuswahlBeendetDenBearbeitenModus() {
        assertThat(FormularAuswahl.folge(true, 3L, null, false)).isEqualTo(Folge.ZURUECKSETZEN);
    }

    @Test
    void andereZeileBeendetDenBearbeitenModus() {
        assertThat(FormularAuswahl.folge(true, 3L, 4L, false)).isEqualTo(Folge.ZURUECKSETZEN);
    }

    @Test
    void dieselbeZeileLaesstDasFormularOffen() {
        assertThat(FormularAuswahl.folge(true, 3L, 3L, true)).isEqualTo(Folge.NICHTS);
    }

    @Test
    void ungespeicherteAenderungenFuehrenZurFrage() {
        assertThat(FormularAuswahl.folge(true, 3L, null, true)).isEqualTo(Folge.FRAGEN);
        assertThat(FormularAuswahl.folge(true, 3L, 4L, true)).isEqualTo(Folge.FRAGEN);
    }

    @Test
    void neuModusBleibtBeiLeerklickOffenUndFragtBeiZeilenwechsel() {
        // Neu-Modus: bearbeitet == null. Ein Leerklick (Auswahl null) ändert nichts.
        assertThat(FormularAuswahl.folge(true, null, null, true)).isEqualTo(Folge.NICHTS);
        // Ein Klick auf eine Zeile ersetzt das Formular; mit Eingaben vorher die Frage.
        assertThat(FormularAuswahl.folge(true, null, 4L, false)).isEqualTo(Folge.ZURUECKSETZEN);
        assertThat(FormularAuswahl.folge(true, null, 4L, true)).isEqualTo(Folge.FRAGEN);
    }

    // ---------- Warn-Tooltips ----------

    @Test
    void zelleZeigtNurIhreWarnungOhnePraefix() {
        assertThat(Formularbausteine.zellText(List.of("Der Termin ist vorbei. Trage das Ergebnis ein.")))
                .isEqualTo("Der Termin ist vorbei. Trage das Ergebnis ein.");
        assertThat(Formularbausteine.zellText(List.of("Erste.", "Zweite."))).isEqualTo("• Erste.\n• Zweite.");
    }

    @Test
    void warnSpalteListetAlleWarnungenMitSpaltenname() {
        List<Warnung> liste = List.of(
                new Warnung(WarnFeld.DATUM, "Das Datum liegt nicht in der Prüfungsphase (15.07.–30.09.2027). "
                        + "Wähle ein anderes Datum."),
                new Warnung(WarnFeld.ERGEBNIS, "Der Termin ist vorbei. Trage das Ergebnis ein oder verschiebe "
                        + "den Termin."));
        assertThat(Formularbausteine.warnListe(liste)).isEqualTo(
                "• Datum: Das Datum liegt nicht in der Prüfungsphase (15.07.–30.09.2027). Wähle ein anderes Datum.\n"
                        + "• Ergebnis: Der Termin ist vorbei. Trage das Ergebnis ein oder verschiebe den Termin.");
        assertThat(Formularbausteine.warnListe(List.of())).isEmpty();
    }
}
