package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.AufgabenTeile.Layout;
import de.studienplaner.service.AufgabenTeile.Platziert;
import de.studienplaner.service.AufgabenTeile.Teil;
import de.studienplaner.service.AufgabenTeile.Typ;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Testet, welche Puzzle-Teile (START, ENDE, EINZEL) es in einem Zeitraum gibt. Der 19.10.2026 ist ein Montag. */
class AufgabenTeileTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    private static KalenderTermin termin(long id, KalenderArt art, LocalDateTime start, LocalDateTime ende) {
        return new KalenderTermin(id, "T" + id, art, art.getAnzeigename(), art.getTyp(), null, null, start, ende,
                ende != null, id, "");
    }

    private static KalenderTermin blatt(long id, LocalDateTime start, LocalDateTime ende) {
        return termin(id, KalenderArt.UEBUNGSBLATT, start, ende);
    }

    @Test
    void montagBisSonntagInEinerWocheErgibtStartUndEnde() {
        KalenderTermin t = blatt(1, MO.atTime(8, 0), MO.plusDays(6).atTime(23, 59));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(t), 0, 3);

        assertThat(layout.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.START, Typ.ENDE);
        assertThat(layout.teile()).extracting(Platziert::spalte).containsExactly(0, 6);
        assertThat(layout.teile()).extracting(p -> p.teil().zeit()).containsExactly("ab 08:00", "bis 23:59");
        assertThat(layout.linien()).hasSize(1);
        assertThat(layout.linien().get(0).spalteVon()).isEqualTo(0);
        assertThat(layout.linien().get(0).spalteBis()).isEqualTo(6);
        // Beide Teile liegen in derselben Zeile.
        assertThat(layout.teile()).extracting(Platziert::lane).containsOnly(0);
    }

    @Test
    void startInDerVorwocheZeigtNurDenEndeTeil() {
        KalenderTermin t = blatt(1, MO.minusDays(3).atTime(8, 0), MO.plusDays(2).atTime(23, 59));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(t), 0, 3);

        assertThat(layout.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.ENDE);
        assertThat(layout.teile().get(0).spalte()).isEqualTo(2);
        assertThat(layout.linien()).isEmpty();
    }

    @Test
    void endeInDerFolgewocheZeigtNurDenStartTeil() {
        KalenderTermin t = blatt(1, MO.plusDays(4).atTime(10, 0), MO.plusDays(8).atTime(12, 0));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(t), 0, 3);

        assertThat(layout.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.START);
        assertThat(layout.teile().get(0).spalte()).isEqualTo(4);
        assertThat(layout.linien()).isEmpty();
    }

    @Test
    void startUndEndeAmSelbenTagSindEinEinzelTeil() {
        KalenderTermin t = blatt(1, MO.atTime(8, 0), MO.atTime(23, 59));

        List<Teil> teile = AufgabenTeile.teile(t);

        assertThat(teile).hasSize(1);
        assertThat(teile.get(0).typ()).isEqualTo(Typ.EINZEL);
        assertThat(teile.get(0).zeit()).isEqualTo("ab 08:00 · bis 23:59");
    }

    @Test
    void nurEineFristIstEinEinzelTeilMitBis() {
        KalenderTermin frist = termin(1, KalenderArt.HAUSARBEIT, MO.atTime(23, 59), MO.atTime(23, 59));

        List<Teil> teile = AufgabenTeile.teile(frist);

        assertThat(teile).hasSize(1);
        assertThat(teile.get(0).typ()).isEqualTo(Typ.EINZEL);
        assertThat(teile.get(0).zeit()).isEqualTo("bis 23:59");
        assertThat(teile.get(0).tag()).isEqualTo(MO);
    }

    @Test
    void aufgabeOhneFristHatNurDenStartTeil() {
        KalenderTermin folien = termin(1, KalenderArt.FOLIEN, MO.atTime(11, 30), null);

        List<Teil> teile = AufgabenTeile.teile(folien);

        assertThat(teile).hasSize(1);
        assertThat(teile.get(0).typ()).isEqualTo(Typ.START);
        assertThat(teile.get(0).zeit()).isEqualTo("ab 11:30");
    }

    @Test
    void festeTermineHabenKeineTeile() {
        KalenderTermin fest = termin(1, KalenderArt.UEBUNG, MO.atTime(9, 0), MO.atTime(10, 0));

        assertThat(AufgabenTeile.teile(fest)).isEmpty();
    }

    @Test
    void teileImZeitraumFiltertNachTag() {
        KalenderTermin t = blatt(1, MO.atTime(8, 0), MO.plusDays(6).atTime(23, 59));

        assertThat(AufgabenTeile.teileImZeitraum(List.of(t), MO, MO)).extracting(Teil::typ).containsExactly(Typ.START);
        assertThat(AufgabenTeile.teileImZeitraum(List.of(t), MO.plusDays(1), MO.plusDays(5))).isEmpty();
        assertThat(AufgabenTeile.teileImZeitraum(List.of(t), MO, MO.plusDays(6))).hasSize(2);
    }

    @Test
    void zweiAufgabenBekommenVerschiedeneZeilen() {
        KalenderTermin a = blatt(1, MO.atTime(8, 0), MO.plusDays(6).atTime(23, 59));
        KalenderTermin b = blatt(2, MO.atTime(9, 0), MO.plusDays(3).atTime(23, 59));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(a, b), 0, 3);

        assertThat(layout.teile()).hasSize(4);
        assertThat(layout.teile().stream().filter(p -> p.teil().termin().eintragId() == 1).findFirst().orElseThrow()
                .lane()).isEqualTo(0);
        assertThat(layout.teile().stream().filter(p -> p.teil().termin().eintragId() == 2).findFirst().orElseThrow()
                .lane()).isEqualTo(1);
    }

    @Test
    void ueberzaehligeAufgabenFallenInDenUeberlauf() {
        List<KalenderTermin> termine = List.of(
                blatt(1, MO.atTime(8, 0), MO.plusDays(6).atTime(23, 59)),
                blatt(2, MO.atTime(9, 0), MO.plusDays(6).atTime(22, 0)),
                blatt(3, MO.atTime(10, 0), MO.plusDays(6).atTime(21, 0)),
                blatt(4, MO.atTime(11, 0), MO.plusDays(6).atTime(20, 0)));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, termine, 0, 3);

        assertThat(layout.teile()).hasSize(6);
        // Der vierte Eintrag hat zwei Teile (Montag und Sonntag), die im Überlauf gezählt werden.
        assertThat(layout.ueberlaufProTag().get(0)).isEqualTo(1);
        assertThat(layout.ueberlaufProTag().get(6)).isEqualTo(1);
        assertThat(layout.ueberlaufProTag().get(3)).isEqualTo(0);
    }

    @Test
    void laneOffsetSchiebtAufgabenNachUnten() {
        KalenderTermin a = blatt(1, MO.atTime(8, 0), MO.plusDays(1).atTime(23, 59));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(a), 1, 3);

        assertThat(layout.teile()).extracting(Platziert::lane).containsOnly(1);
    }

    @Test
    void einmaligeAufgabeUeberZweiWochenHatStartUndEndeInVerschiedenenWochen() {
        // Hausarbeit mit "Verfügbar ab" Do 15.10. und Frist 02.11. (einmalig, Typ EINMALIGE_FRIST).
        KalenderTermin t = termin(1, KalenderArt.HAUSARBEIT, LocalDate.of(2026, 10, 22).atTime(8, 0),
                LocalDate.of(2026, 11, 2).atTime(23, 59));

        List<Teil> teile = AufgabenTeile.teile(t);
        Layout ersteWoche = AufgabenTeile.wochenLayout(MO, 7, List.of(t), 0, 2);
        Layout dritteWoche = AufgabenTeile.wochenLayout(MO.plusWeeks(2), 7, List.of(t), 0, 2);

        assertThat(teile).extracting(Teil::typ).containsExactly(Typ.START, Typ.ENDE);
        assertThat(ersteWoche.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.START);
        assertThat(ersteWoche.teile().get(0).spalte()).isEqualTo(3);
        assertThat(dritteWoche.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.ENDE);
        assertThat(dritteWoche.teile().get(0).spalte()).isEqualTo(0);
    }

    @Test
    void einmaligeAufgabeMitStartInDerVorwocheZeigtNurDenEndeTeil() {
        KalenderTermin t = termin(1, KalenderArt.PRAESENTATION, MO.minusDays(5).atTime(8, 0),
                MO.plusDays(2).atTime(12, 0));

        Layout layout = AufgabenTeile.wochenLayout(MO, 7, List.of(t), 0, 2);

        assertThat(layout.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.ENDE);
        assertThat(layout.teile().get(0).teil().zeit()).isEqualTo("bis 12:00");
        assertThat(layout.linien()).isEmpty();
    }

    @Test
    void einmaligeAufgabeOhneStartIstNurEinEinzelTeilAnDerFrist() {
        // Ohne "Verfügbar ab" haben Start und Ende denselben Zeitpunkt.
        KalenderTermin t = termin(1, KalenderArt.SONSTIGE_FRIST, MO.plusDays(3).atTime(18, 0),
                MO.plusDays(3).atTime(18, 0));

        List<Teil> teile = AufgabenTeile.teile(t);

        assertThat(teile).hasSize(1);
        assertThat(teile.get(0).typ()).isEqualTo(Typ.EINZEL);
        assertThat(teile.get(0).tag()).isEqualTo(MO.plusDays(3));
    }

    @Test
    void reihenfolgeIstUhrzeitDannTitel() {
        KalenderTermin spaet = termin(1, KalenderArt.HAUSARBEIT, MO.atTime(20, 0), MO.atTime(20, 0));
        KalenderTermin frueh = termin(2, KalenderArt.HAUSARBEIT, MO.atTime(9, 0), MO.atTime(9, 0));

        List<Teil> teile = AufgabenTeile.teileImZeitraum(List.of(spaet, frueh), MO, MO);

        assertThat(teile).extracting(t -> t.termin().eintragId()).containsExactly(2L, 1L);
    }

    @Test
    void tagesansichtZeigtNurDieTeileDesTages() {
        KalenderTermin t = blatt(1, MO.atTime(8, 0), MO.plusDays(6).atTime(23, 59));

        Layout layout = AufgabenTeile.wochenLayout(MO.plusDays(6), 1, List.of(t), 0, 3);

        assertThat(layout.teile()).extracting(p -> p.teil().typ()).containsExactly(Typ.ENDE);
        assertThat(layout.teile().get(0).spalte()).isEqualTo(0);
    }
}
