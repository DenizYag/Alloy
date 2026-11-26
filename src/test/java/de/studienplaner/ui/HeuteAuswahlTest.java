package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.service.AufgabenTeile.Teil;
import de.studienplaner.service.AufgabenTeile.Typ;
import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.TagesZeilen.TagesZeile;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Auswahl in der Info-Box "Heute": Schlüssel und Hintergrund (reine Regeln). */
class HeuteAuswahlTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 10, 15, 12, 0);

    private static KalenderTermin aufgabe(long id) {
        return new KalenderTermin(id, "Blatt", KalenderArt.UEBUNGSBLATT, "Übungsblatt",
                KalenderTyp.WOECHENTLICHE_AUFGABE, null, null, LocalDate.of(2026, 10, 15).atTime(8, 0),
                LocalDate.of(2026, 10, 15).atTime(23, 59), true, id, "ab 08:00");
    }

    private static TagesZeile zeile(KalenderTermin t, Typ typ) {
        Teil teil = typ == null ? null : new Teil(typ, t, t.start().toLocalDate(), "", t.start());
        return new TagesZeile(t, teil, t.start(), false, "", "");
    }

    @Test
    void jedeZeileHatEinenEigenenSchluessel() {
        KalenderTermin t = aufgabe(7);
        assertThat(HeuteAuswahl.schluessel(zeile(t, Typ.START))).isNotEqualTo(HeuteAuswahl.schluessel(zeile(t, Typ.ENDE)));
        assertThat(HeuteAuswahl.schluessel(zeile(t, null))).isNotEqualTo(HeuteAuswahl.schluessel(zeile(t, Typ.START)));
        assertThat(HeuteAuswahl.schluessel(zeile(aufgabe(8), Typ.START)))
                .isNotEqualTo(HeuteAuswahl.schluessel(zeile(t, Typ.START)));
        assertThat(HeuteAuswahl.schluessel(zeile(t, Typ.START))).isEqualTo(HeuteAuswahl.schluessel(zeile(t, Typ.START)));
    }

    @Test
    void gewaehltIstBlauAuchBeiDerFristVonHeute() {
        FristDringlichkeit.Frist heute = FristDringlichkeit.von(aufgabe(1), JETZT);
        assertThat(heute.stufe()).isEqualTo(FristDringlichkeit.Stufe.HEUTE);

        // Runde 10 (Anforderung geändert): Farben als CSS-Token statt Hex; Blau der Auswahl = -gruppe-aktuell-grund
        assertThat(HeuteAuswahl.hintergrund(true, heute)).isEqualTo("-fx-background-color: -gruppe-aktuell-grund;");
        assertThat(HeuteAuswahl.hintergrund(true, null)).isEqualTo("-fx-background-color: -gruppe-aktuell-grund;");
    }

    @Test
    void nichtGewaehltBleibtWieBisherRotBeiHeuteSonstLeer() {
        FristDringlichkeit.Frist heute = FristDringlichkeit.von(aufgabe(1), JETZT);

        // Runde 10 (Anforderung geändert): Farben als CSS-Token statt Hex; Rot der Frist von heute = -karte-minus
        assertThat(HeuteAuswahl.hintergrund(false, heute)).isEqualTo("-fx-background-color: -karte-minus;");
        assertThat(HeuteAuswahl.hintergrund(false, null)).isEmpty();
    }
}
