package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Testet die Texte für Balken, Blöcke, Marker, Tagesliste und Tooltips. */
class KalenderTextTest {

    private static final LocalDateTime MO_8 = LocalDateTime.of(2026, 10, 19, 8, 0);
    private static final LocalDateTime SO_23 = LocalDateTime.of(2026, 10, 25, 23, 59);

    private static KalenderTermin termin(KalenderArt art, LocalDateTime start, LocalDateTime ende, boolean frist) {
        return new KalenderTermin(1L, "Titel", art, art.getAnzeigename(), art.getTyp(), null, null, start, ende,
                frist, 1L, "");
    }

    @Test
    void balkenZeigenNurDenTitel() {
        assertThat(KalenderText.balkenText(termin(KalenderArt.UEBUNG, MO_8.withHour(15), MO_8.withHour(17), false)))
                .isEqualTo("Titel");
        assertThat(KalenderText.balkenText(termin(KalenderArt.UEBUNGSBLATT, MO_8, SO_23, true)))
                .isEqualTo("Titel");
        assertThat(KalenderText.balkenText(termin(KalenderArt.FOLIEN, MO_8, null, false))).isEqualTo("Titel");
    }

    @Test
    void blockZeitZeigtBeginnUndEnde() {
        KalenderTermin t = termin(KalenderArt.UEBUNG, MO_8.withHour(15), MO_8.withHour(17), false);

        assertThat(KalenderText.blockZeit(t)).isEqualTo("15:00–17:00");
    }

    @Test
    void teilTextHatTitelObenUndZeitDarunter() {
        assertThat(KalenderText.teilText("Blatt 3", "ab 08:00")).isEqualTo("Blatt 3\nab 08:00");
        assertThat(KalenderText.teilText("Blatt 3", "bis 23:59")).isEqualTo("Blatt 3\nbis 23:59");
    }

    @Test
    void zeitpunkteNennenBeideZeitpunkte() {
        // 12.10.2026 ist ein Montag, 18.10.2026 ein Sonntag.
        LocalDateTime start = LocalDateTime.of(2026, 10, 12, 8, 0);
        LocalDateTime ende = LocalDateTime.of(2026, 10, 18, 23, 59);

        assertThat(KalenderText.zeitpunkte(termin(KalenderArt.UEBUNGSBLATT, start, ende, true)))
                .isEqualTo("Verfügbar ab Mo 12.10. 08:00 · Frist So 18.10. 23:59");
        assertThat(KalenderText.zeitpunkte(termin(KalenderArt.FOLIEN, start, null, false)))
                .isEqualTo("Verfügbar ab Mo 12.10. 08:00");
        assertThat(KalenderText.zeitpunkte(termin(KalenderArt.HAUSARBEIT, ende, ende, true)))
                .isEqualTo("Frist So 18.10. 23:59");
    }

    @Test
    void zeitpunkteEinerEinmaligenAufgabeMitStart() {
        LocalDateTime start = LocalDateTime.of(2026, 10, 12, 8, 0);
        LocalDateTime frist = LocalDateTime.of(2026, 11, 2, 23, 59);

        assertThat(KalenderText.zeitpunkte(termin(KalenderArt.HAUSARBEIT, start, frist, true)))
                .isEqualTo("Verfügbar ab Mo 12.10. 08:00 · Frist Mo 02.11. 23:59");
    }

    @Test
    void tooltipEinerAufgabeEnthaeltDieZeitpunkte() {
        KalenderTermin t = termin(KalenderArt.UEBUNGSBLATT, MO_8, SO_23, true);

        assertThat(KalenderText.tooltip(t, null)).isEqualTo(
                "Titel\nÜbungsblatt\nVerfügbar ab Mo 19.10. 08:00 · Frist So 25.10. 23:59");
    }

    @Test
    void tagesZeitFuerAlleFormen() {
        assertThat(KalenderText.tagesZeit(termin(KalenderArt.UEBUNG, MO_8.withHour(15), MO_8.withHour(17), false)))
                .isEqualTo("15:00–17:00");
        assertThat(KalenderText.tagesZeit(termin(KalenderArt.FOLIEN, MO_8, null, false))).isEqualTo("ab 08:00");
        LocalDateTime frist = LocalDateTime.of(2027, 2, 15, 23, 59);
        assertThat(KalenderText.tagesZeit(termin(KalenderArt.HAUSARBEIT, frist, frist, true)))
                .isEqualTo("bis 23:59");
        assertThat(KalenderText.tagesZeit(termin(KalenderArt.UEBUNGSBLATT, MO_8, SO_23, true)))
                .isEqualTo("ab Mo 08:00 bis So 23:59");
    }

    @Test
    void infoZeileLaesstFehlendeTeileWeg() {
        assertThat(KalenderText.infoZeile(KalenderArt.VORLESUNG, null, "Hörsaal 3"))
                .isEqualTo("Vorlesung · Hörsaal 3");
        assertThat(KalenderText.infoZeile(KalenderArt.VORLESUNG, "SE1", null)).isEqualTo("Vorlesung · SE1");
        assertThat(KalenderText.infoZeile(KalenderArt.VORLESUNG, "SE1", "Raum 1"))
                .isEqualTo("Vorlesung · SE1 · Raum 1");
        assertThat(KalenderText.infoZeile(KalenderArt.ARBEIT, null, null)).isEqualTo("Arbeit");
    }

    @Test
    void tooltipHatTitelInfoUndZeitplan() {
        KalenderTermin t = termin(KalenderArt.ARBEIT, MO_8, MO_8.withHour(10), false);

        assertThat(KalenderText.tooltip(t, "Mo 08:00–10:00, wöchentlich")).isEqualTo(
                "Titel\nArbeit\nMo 08:00–10:00, wöchentlich");
    }
}
