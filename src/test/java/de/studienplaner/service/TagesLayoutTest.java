package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.TagesLayout.Block;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Testet Blöcke und Spaltenverteilung des Zeitrasters ohne JavaFX. */
class TagesLayoutTest {

    private static final LocalDate TAG = LocalDate.of(2026, 10, 15);

    private static LocalDateTime um(int stunde, int minute) {
        return TAG.atTime(LocalTime.of(stunde, minute));
    }

    private static KalenderTermin fest(long id, LocalDateTime start, LocalDateTime ende) {
        return new KalenderTermin(id, "T" + id, KalenderArt.UEBUNG, "Übung", KalenderArt.UEBUNG.getTyp(), null,
                null, start, ende, false, id, "");
    }

    private static KalenderTermin aufgabe(long id, KalenderArt art, LocalDateTime start, LocalDateTime ende) {
        return new KalenderTermin(id, "T" + id, art, art.getAnzeigename(), art.getTyp(), null, null, start, ende,
                ende != null, id, "");
    }

    @Test
    void zweiUeberlappendeBloeckeTeilenSichDieBreite() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(11, 0)),
                fest(2, um(10, 0), um(12, 0))));

        assertThat(blocks).extracting(Block::spalte).containsExactly(0, 1);
        assertThat(blocks).extracting(Block::spaltenAnzahl).containsExactly(2, 2);
    }

    @Test
    void dreiBloeckeInEinemClusterBekommenDreiSpalten() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(12, 0)),
                fest(2, um(10, 0), um(11, 0)), fest(3, um(10, 30), um(11, 30))));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(3);
        assertThat(blocks).extracting(Block::spalte).containsExactly(0, 1, 2);
    }

    @Test
    void spaeterBlockImClusterNutztEineFreieSpalteWieder() {
        // 1 und 2 überlappen, 3 beginnt, wenn 2 zu Ende ist, und liegt noch im Cluster mit 1.
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(13, 0)),
                fest(2, um(10, 0), um(11, 0)), fest(3, um(11, 0), um(12, 0))));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(2);
        assertThat(blocks.get(2).spalte()).isEqualTo(1);
    }

    @Test
    void nichtUeberlappendeBloeckeNehmenDieVolleBreite() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(10, 0)),
                fest(2, um(10, 0), um(11, 0))));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(1);
        assertThat(blocks).extracting(Block::spalte).containsOnly(0);
    }

    @Test
    void sehrKurzerBlockGiltMindestensAlsMindestdauerImLayout() {
        // Der erste Block dauert nur 10 Minuten, belegt im Layout aber 28 Minuten (20 px Mindesthöhe).
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(9, 10)),
                fest(2, um(9, 20), um(10, 0))));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(2);
    }

    @Test
    void groessereMindestdauerLaesstNaheBloeckeNebeneinanderLiegen() {
        // Mit der Standarddauer (28 Minuten) liegen die Blöcke nebeneinander nicht, mit 67 Minuten schon.
        List<KalenderTermin> termine = List.of(fest(1, um(9, 0), um(9, 10)), fest(2, um(10, 0), um(10, 30)));

        assertThat(TagesLayout.tagesLayout(TAG, termine)).extracting(Block::spaltenAnzahl).containsOnly(1);
        assertThat(TagesLayout.tagesLayout(TAG, termine, 67)).extracting(Block::spaltenAnzahl).containsOnly(2);
    }

    @Test
    void festerTerminIstEinBlockMitSeinenMinuten() {
        Block block = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(15, 0), um(17, 0)))).get(0);

        assertThat(block.startMinute()).isEqualTo(15 * 60);
        assertThat(block.endMinute()).isEqualTo(17 * 60);
        assertThat(block.text()).isEqualTo("T1");
    }

    @Test
    void einmaligeFristIstEinMarkerAnDerFristZeitUndEndetUm24Uhr() {
        KalenderTermin frist = aufgabe(1, KalenderArt.HAUSARBEIT, um(23, 59), um(23, 59));

        Block marker = TagesLayout.tagesLayout(TAG, List.of(frist)).get(0);

        assertThat(marker.istMarker()).isTrue();
        assertThat(marker.teil().typ()).isEqualTo(AufgabenTeile.Typ.EINZEL);
        assertThat(marker.startMinute()).isEqualTo(23 * 60 + 59);
        assertThat(marker.endMinute()).isEqualTo(1440);
    }

    @Test
    void folienHabenNurEinenStartMarker() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(aufgabe(1, KalenderArt.FOLIEN, um(11, 30), null)));

        assertThat(blocks).hasSize(1);
        assertThat(blocks.get(0).teil().typ()).isEqualTo(AufgabenTeile.Typ.START);
        assertThat(blocks.get(0).startMinute()).isEqualTo(11 * 60 + 30);
        assertThat(blocks.get(0).endMinute() - blocks.get(0).startMinute()).isEqualTo(TagesLayout.MARKER_MINUTEN);
    }

    @Test
    void uebungsblattHatStartMarkerAmStartTagUndEndeMarkerAmFristTag() {
        KalenderTermin blatt = aufgabe(1, KalenderArt.UEBUNGSBLATT, um(8, 0), um(23, 59).plusDays(3));

        List<Block> start = TagesLayout.tagesLayout(TAG, List.of(blatt));
        List<Block> ende = TagesLayout.tagesLayout(TAG.plusDays(3), List.of(blatt));
        List<Block> dazwischen = TagesLayout.tagesLayout(TAG.plusDays(1), List.of(blatt));

        assertThat(start).extracting(b -> b.teil().typ()).containsExactly(AufgabenTeile.Typ.START);
        assertThat(start.get(0).startMinute()).isEqualTo(8 * 60);
        assertThat(ende).extracting(b -> b.teil().typ()).containsExactly(AufgabenTeile.Typ.ENDE);
        assertThat(ende.get(0).startMinute()).isEqualTo(23 * 60 + 59);
        assertThat(dazwischen).isEmpty();
    }

    @Test
    void markerUndBlockUeberlappenSichUndTeilenDieBreite() {
        KalenderTermin frist = aufgabe(2, KalenderArt.HAUSARBEIT, um(10, 0), um(10, 0));

        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(9, 0), um(11, 0)), frist));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(2);
        assertThat(blocks).extracting(Block::istMarker).containsExactlyInAnyOrder(false, true);
    }

    @Test
    void zweiMarkerZurSelbenZeitTeilenSichDieBreite() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(
                aufgabe(1, KalenderArt.HAUSARBEIT, um(12, 0), um(12, 0)),
                aufgabe(2, KalenderArt.PRAESENTATION, um(12, 10), um(12, 10))));

        assertThat(blocks).extracting(Block::spaltenAnzahl).containsOnly(2);
    }

    @Test
    void festerTerminAnAnderemTagErzeugtKeinenBlock() {
        assertThat(TagesLayout.tagesLayout(TAG.plusDays(1), List.of(fest(1, um(9, 0), um(10, 0))))).isEmpty();
    }

    @Test
    void keinBlockLiegtUeberMitternacht() {
        List<Block> blocks = TagesLayout.tagesLayout(TAG, List.of(fest(1, um(22, 0), um(23, 59)),
                aufgabe(2, KalenderArt.HAUSARBEIT, um(23, 59), um(23, 59))));

        assertThat(blocks).allSatisfy(b -> assertThat(b.endMinute()).isLessThanOrEqualTo(1440));
    }
}
