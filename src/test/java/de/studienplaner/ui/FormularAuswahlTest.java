package de.studienplaner.ui;

import de.studienplaner.service.WarnFeld;
import de.studienplaner.service.Warnung;
import de.studienplaner.ui.FormularAuswahl.Antwort;
import de.studienplaner.ui.FormularAuswahl.Ergebnis;
import de.studienplaner.ui.FormularAuswahl.Folge;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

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

    // ---------- Rückfrage "Änderungen speichern?" (Speichern, Verwerfen, Abbrechen) ----------

    private final AtomicLong zeit = new AtomicLong(1_000_000);
    private final Aenderungswaechter waechter = new Aenderungswaechter(zeit::get);
    private final AtomicInteger gespeichert = new AtomicInteger();
    private final AtomicInteger verworfen = new AtomicInteger();
    private final AtomicInteger gefragt = new AtomicInteger();

    private Ergebnis pruefen(boolean aenderungen, Antwort antwort, boolean speichernGelingt) {
        return FormularAuswahl.pruefen(aenderungen, () -> {
            gefragt.incrementAndGet();
            return antwort;
        }, () -> {
            gespeichert.incrementAndGet();
            return speichernGelingt;
        }, verworfen::incrementAndGet, waechter);
    }

    @Test
    void ohneAenderungenKommtKeinDialog() {
        assertThat(pruefen(false, Antwort.ABBRECHEN, true)).isEqualTo(Ergebnis.KEINE_AENDERUNG);
        assertThat(gefragt.get()).isZero();
        assertThat(Ergebnis.KEINE_AENDERUNG.weiter()).isTrue();
    }

    @Test
    void speichernSpeichertUndLaesstDieAktionWeiterlaufen() {
        assertThat(pruefen(true, Antwort.SPEICHERN, true)).isEqualTo(Ergebnis.GESPEICHERT);
        assertThat(gespeichert.get()).isEqualTo(1);
        assertThat(verworfen.get()).isZero();
        assertThat(Ergebnis.GESPEICHERT.weiter()).isTrue();
    }

    @Test
    void speichernMitFehlerBleibtImFormularUndBrichtDieAktionAb() {
        Ergebnis ergebnis = pruefen(true, Antwort.SPEICHERN, false);

        assertThat(ergebnis).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(ergebnis.weiter()).isFalse();
        assertThat(verworfen.get()).isZero();
        // Nach dem Fehler darf der Nutzer es noch einmal versuchen (keine Freigabe)
        assertThat(pruefen(true, Antwort.SPEICHERN, true)).isEqualTo(Ergebnis.GESPEICHERT);
    }

    @Test
    void verwerfenSetztDasFormularZurueckOhneZuSpeichernUndLaesstDieAktionWeiterlaufen() {
        assertThat(pruefen(true, Antwort.VERWERFEN, true)).isEqualTo(Ergebnis.VERWORFEN);
        assertThat(verworfen.get()).isEqualTo(1);
        assertThat(gespeichert.get()).isZero();
        assertThat(Ergebnis.VERWORFEN.weiter()).isTrue();
    }

    @Test
    void abbrechenAndertNichtsUndBleibtImFormular() {
        assertThat(pruefen(true, Antwort.ABBRECHEN, true)).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(gespeichert.get()).isZero();
        assertThat(verworfen.get()).isZero();
    }

    @Test
    void nachDerAntwortFragtDieselbeAktionNichtNochEinmal() {
        // z. B. erst die Seite, dann das Hauptfenster: Der Nutzer hat schon verworfen.
        assertThat(pruefen(true, Antwort.VERWERFEN, true)).isEqualTo(Ergebnis.VERWORFEN);
        assertThat(pruefen(true, Antwort.VERWERFEN, true)).isEqualTo(Ergebnis.KEINE_AENDERUNG);
        assertThat(gefragt.get()).isEqualTo(1);
        // Später (neue Aktion) gilt die Frage wieder.
        zeit.addAndGet(Aenderungswaechter.FREIGABE_MS + 1);
        assertThat(pruefen(true, Antwort.ABBRECHEN, true)).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(gefragt.get()).isEqualTo(2);
    }

    @Test
    void einAbbruchGibtNichtFreiDieNaechstePruefungFragtWieder() {
        assertThat(pruefen(true, Antwort.ABBRECHEN, true)).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(pruefen(true, Antwort.ABBRECHEN, true)).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(gefragt.get()).isEqualTo(2);
    }

    @Test
    void zweiDialogeGleichzeitigGibtEsNicht() {
        // Während ein Dialog offen ist (showAndWait läuft eine Ereignisschleife), löst z. B. ein Auswahlwechsel die
        // nächste Prüfung aus: Sie erscheint nicht als zweiter Dialog.
        Ergebnis[] innen = new Ergebnis[1];
        Ergebnis aussen = FormularAuswahl.pruefen(true, () -> {
            innen[0] = pruefen(true, Antwort.SPEICHERN, true);
            return Antwort.ABBRECHEN;
        }, () -> true, () -> { }, waechter);

        assertThat(innen[0]).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(aussen).isEqualTo(Ergebnis.BLEIBEN);
        assertThat(gefragt.get()).isZero();
        assertThat(waechter.dialogOffen()).isFalse();
    }

    @Test
    void auchBeiEinerAusnahmeImDialogIstDerWaechterWiederFrei() {
        try {
            FormularAuswahl.pruefen(true, () -> {
                throw new IllegalStateException("kaputt");
            }, () -> true, () -> { }, waechter);
        } catch (IllegalStateException erwartet) {
            // ok
        }
        assertThat(waechter.dialogOffen()).isFalse();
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
