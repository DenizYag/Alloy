package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15 (10, 11): Heatmap-Stufen und beste Lernzeiten. */
class LernzeitauswertungTest {

    private static final LocalDate VON = LocalDate.of(2026, 10, 1); // ein Donnerstag
    private static final LocalDate BIS = LocalDate.of(2026, 10, 31);

    private static Lernzeitauswertung.Lernzeit l(int tag, int stunde, int minuten) {
        return new Lernzeitauswertung.Lernzeit(LocalDateTime.of(2026, 10, tag, stunde, 0), minuten);
    }

    @Test
    void minutenJeTagHatJedenTagUndSummiert() {
        var m = Lernzeitauswertung.minutenJeTag(List.of(l(1, 9, 20), l(1, 18, 25), l(5, 9, 200),
                new Lernzeitauswertung.Lernzeit(LocalDateTime.of(2026, 11, 3, 9, 0), 50)), VON, BIS);
        assertThat(m).hasSize(31);
        assertThat(m.get(LocalDate.of(2026, 10, 1))).isEqualTo(45);
        assertThat(m.get(LocalDate.of(2026, 10, 5))).isEqualTo(200);
        assertThat(m.get(LocalDate.of(2026, 10, 2))).isZero();
        assertThat(m).as("außerhalb des Zeitraums zählt nicht").doesNotContainKey(LocalDate.of(2026, 11, 3));
    }

    @Test
    void stufenNachMinuten() {
        assertThat(List.of(0, 1, 30, 31, 60, 61, 120, 121, 500).stream().map(Lernzeitauswertung::stufe).toList())
                .containsExactly(0, 1, 1, 2, 2, 3, 3, 4, 4);
    }

    @Test
    void tageszeitNachStartstunde() {
        assertThat(Lernzeitauswertung.Tageszeit.von(5)).isEqualTo(Lernzeitauswertung.Tageszeit.MORGEN);
        assertThat(Lernzeitauswertung.Tageszeit.von(11)).isEqualTo(Lernzeitauswertung.Tageszeit.MITTAG);
        assertThat(Lernzeitauswertung.Tageszeit.von(17)).isEqualTo(Lernzeitauswertung.Tageszeit.ABEND);
        assertThat(Lernzeitauswertung.Tageszeit.von(22)).isEqualTo(Lernzeitauswertung.Tageszeit.NACHT);
        assertThat(Lernzeitauswertung.Tageszeit.von(2)).isEqualTo(Lernzeitauswertung.Tageszeit.NACHT);
    }

    @Test
    void heatmapHatJedenTagMitSpalteUndZeile() {
        Lernzeitauswertung.Ergebnis e = Lernzeitauswertung.auswerten(List.of(l(1, 9, 20), l(1, 18, 20), l(5, 9, 200)), VON, BIS);
        assertThat(e.tage()).hasSize(31);
        Lernzeitauswertung.Tag erster = e.tage().get(0);
        assertThat(erster.minuten()).as("zwei Einheiten am selben Tag").isEqualTo(40);
        assertThat(erster.stufe()).isEqualTo(2);
        assertThat(erster.spalte()).isZero();
        assertThat(erster.zeile()).as("Donnerstag").isEqualTo(3);
        assertThat(e.tage().get(4).spalte()).as("Montag, 5.10. beginnt Woche 2").isEqualTo(1);
        assertThat(e.tage().get(4).stufe()).isEqualTo(4);
        assertThat(e.wochen()).isEqualTo(5);
        assertThat(e.summeMinuten()).isEqualTo(240);
    }

    @Test
    void besterTagUndTageszeitMitBalken() {
        // Dienstag 6.10. und 13.10. abends, Montag 5.10. morgens etwas weniger; außerhalb des Zeitraums zählt nicht
        Lernzeitauswertung.Ergebnis e = Lernzeitauswertung.auswerten(List.of(l(6, 19, 60), l(13, 20, 60), l(13, 8, 30), l(5, 8, 100),
                new Lernzeitauswertung.Lernzeit(LocalDateTime.of(2026, 11, 3, 19, 0), 500)), VON, BIS);
        assertThat(e.besterTag()).isEqualTo(DayOfWeek.TUESDAY);
        assertThat(e.besteZeit()).isEqualTo(Lernzeitauswertung.Tageszeit.ABEND);
        assertThat(LernzeitText.aussage(e.besterTag(), e.besteZeit())).isEqualTo("Du lernst am meisten dienstags abends.");
        assertThat(e.jeTageszeit()).extracting(Lernzeitauswertung.Balken::minuten).containsExactly(130, 0, 120, 0);
        assertThat(e.jeTageszeit().get(0).anteil()).isEqualTo(1.0);
        assertThat(e.jeWochentag().get(1).minuten()).isEqualTo(150);
        assertThat(e.jeWochentag().get(0).anteil()).isEqualTo(100.0 / 150);
    }

    @Test
    void ohneLernzeitKeineAussage() {
        Lernzeitauswertung.Ergebnis e = Lernzeitauswertung.auswerten(List.of(), VON, BIS);
        assertThat(e.leer()).isTrue();
        assertThat(e.besterTag()).isNull();
        assertThat(e.besteZeit()).isNull();
        assertThat(e.jeTageszeit()).extracting(Lernzeitauswertung.Balken::anteil).containsOnly(0.0);
    }
}
