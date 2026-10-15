package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.AufgabenAnzeige.Anzeige;
import de.studienplaner.service.AufgabenTeile.Layout;
import de.studienplaner.service.AufgabenTeile.Teil;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Testet die Begrenzung des Aufgabenbereichs: Wie viele Teile sind sichtbar, welche stehen im "+n"-Popup? */
class AufgabenAnzeigeTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    /** Eine Frist am Montag um die angegebene Stunde (ein EINZEL-Teil). */
    private static KalenderTermin frist(long id, String titel, int stunde) {
        LocalDateTime zeit = MO.atTime(stunde, 0);
        return new KalenderTermin(id, titel, KalenderArt.HAUSARBEIT, "Hausarbeit", KalenderArt.HAUSARBEIT.getTyp(),
                null, null, zeit, zeit, true, id, "");
    }

    private static List<Teil> teile(int anzahl) {
        List<KalenderTermin> termine = new ArrayList<>();
        for (int i = 0; i < anzahl; i++) {
            termine.add(frist(i + 1, "Frist " + (i + 1), 8 + i));
        }
        return AufgabenTeile.teileImZeitraum(termine, MO, MO);
    }

    @Test
    void keinTeilGibtNichtsZumAusblenden() {
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile(0), 2);

        assertThat(anzeige.sichtbar()).isEmpty();
        assertThat(anzeige.versteckt()).isEmpty();
        assertThat(anzeige.anzahlVersteckt()).isZero();
    }

    @Test
    void zweiTeileMitLimitZweiSindAlleSichtbar() {
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile(2), 2);

        assertThat(anzeige.sichtbar()).hasSize(2);
        assertThat(anzeige.versteckt()).isEmpty();
    }

    @Test
    void dreiTeileMitLimitZweiVerstecktEines() {
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile(3), 2);

        assertThat(anzeige.sichtbar()).extracting(t -> t.termin().titel()).containsExactly("Frist 1", "Frist 2");
        assertThat(anzeige.versteckt()).extracting(t -> t.termin().titel()).containsExactly("Frist 3");
        assertThat(anzeige.anzahlVersteckt()).isEqualTo(1);
    }

    @Test
    void neunTeileMitLimitAchtVerstecktEines() {
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile(9), AufgabenAnzeige.LIMIT_TAG);

        assertThat(anzeige.sichtbar()).hasSize(8);
        assertThat(anzeige.versteckt()).hasSize(1);
    }

    @Test
    void achtTeileMitLimitAchtSindAlleSichtbar() {
        Anzeige anzeige = AufgabenAnzeige.begrenzen(teile(8), AufgabenAnzeige.LIMIT_TAG);

        assertThat(anzeige.sichtbar()).hasSize(8);
        assertThat(anzeige.versteckt()).isEmpty();
    }

    @Test
    void reihenfolgeIstUhrzeitDannTitelUnabhaengigVonDerEingabe() {
        List<Teil> durcheinander = new ArrayList<>(teile(4));
        java.util.Collections.reverse(durcheinander);
        // Gleiche Uhrzeit: nach Titel ("Alpha" vor "Beta").
        List<KalenderTermin> gleich = List.of(frist(10, "Beta", 12), frist(11, "Alpha", 12));
        List<Teil> gleicheZeit = AufgabenTeile.teileImZeitraum(gleich, MO, MO);

        Anzeige anzeige = AufgabenAnzeige.begrenzen(durcheinander, 2);

        assertThat(anzeige.sichtbar()).extracting(t -> t.termin().titel()).containsExactly("Frist 1", "Frist 2");
        assertThat(AufgabenAnzeige.begrenzen(gleicheZeit, 1).sichtbar().get(0).termin().titel()).isEqualTo("Alpha");
    }

    @Test
    void versteckteJeTagSindDieNichtPlatziertenTeile() {
        List<KalenderTermin> termine = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            termine.add(frist(i + 1, "Frist " + (i + 1), 8 + i));
        }
        Layout layout = AufgabenTeile.wochenLayout(MO, 7, termine, 0, AufgabenAnzeige.LIMIT_WOCHE);

        Map<LocalDate, List<Teil>> versteckt = AufgabenAnzeige.versteckteJeTag(
                AufgabenTeile.teileImZeitraum(termine, MO, MO.plusDays(6)), layout.teile());

        assertThat(layout.teile()).hasSize(2);
        assertThat(versteckt.get(MO)).extracting(t -> t.termin().titel()).containsExactly("Frist 3", "Frist 4");
        assertThat(layout.ueberlaufProTag().get(0)).isEqualTo(2);
    }
}
