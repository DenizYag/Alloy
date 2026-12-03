package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: Regeln von Gewohnheiten (fällig, Serie, Rekord, Heatmap), Ziel-Fortschritt und Stimmungsverlauf (rein, feste Tage). */
class ZieleRechnungTest {

    /** Ein Mittwoch. */
    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 25);

    private static Set<LocalDate> tage(int... vorHeute) {
        Set<LocalDate> s = new HashSet<>();
        for (int t : vorHeute) {
            s.add(HEUTE.minusDays(t));
        }
        return s;
    }

    @Test
    void wochentageWerdenAlsZiffernGespeichertUndLeerHeisstTaeglich() {
        assertThat(ZieleRechnung.wochentage(List.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))).isEqualTo("135");
        assertThat(ZieleRechnung.wochentage(List.of())).isEmpty();
        assertThat(ZieleRechnung.tage(null)).hasSize(7);
        assertThat(ZieleRechnung.tage("")).hasSize(7);
        assertThat(ZieleRechnung.tage("135")).containsExactly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        assertThat(ZieleRechnung.faellig("135", HEUTE)).isTrue();
        assertThat(ZieleRechnung.faellig("135", HEUTE.plusDays(1))).isFalse();
    }

    @Test
    void dieSerieZaehltTageInFolgeUndHeuteOhneHakenIstNochNichtVerpasst() {
        assertThat(ZieleRechnung.serie(ZieleRechnung.TAEGLICH, Set.of(), HEUTE)).isZero();
        assertThat(ZieleRechnung.serie(ZieleRechnung.TAEGLICH, tage(0, 1, 2), HEUTE)).isEqualTo(3);
        assertThat(ZieleRechnung.serie(ZieleRechnung.TAEGLICH, tage(1, 2), HEUTE)).as("heute noch offen").isEqualTo(2);
        assertThat(ZieleRechnung.serie(ZieleRechnung.TAEGLICH, tage(0, 2, 3), HEUTE)).as("gestern verpasst").isEqualTo(1);
        assertThat(ZieleRechnung.serie(ZieleRechnung.TAEGLICH, tage(2, 3), HEUTE)).as("gestern verpasst, heute offen").isZero();
    }

    @Test
    void freieTageUnterbrechenDieSerieNicht() {
        // Mo, Mi, Fr: heute Mittwoch, Montag und Freitag davor abgehakt; Dienstag, Samstag, Sonntag sind frei
        assertThat(ZieleRechnung.serie("135", tage(0, 2, 5), HEUTE)).isEqualTo(3);
        // Montag verpasst: nur heute zählt
        assertThat(ZieleRechnung.serie("135", tage(0, 5), HEUTE)).isEqualTo(1);
        // ein Haken an einem freien Tag zählt mit
        assertThat(ZieleRechnung.serie("135", tage(0, 1, 2), HEUTE)).isEqualTo(3);
    }

    @Test
    void derRekordIstDieLaengsteSerieUeberhaupt() {
        assertThat(ZieleRechnung.rekord(ZieleRechnung.TAEGLICH, Set.of())).isZero();
        assertThat(ZieleRechnung.rekord(ZieleRechnung.TAEGLICH, tage(10, 11, 12, 13, 0, 1))).isEqualTo(4);
        assertThat(ZieleRechnung.rekord("135", tage(0, 2, 5, 7, 9))).as("Mo Mi Fr ohne Lücke").isEqualTo(5);
    }

    @Test
    void dieHeatmapHatZwoelfWochenAbMontagUndStufenNachAnteil() {
        ZieleRechnung.Plan lesen = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, null, tage(0, 1));
        ZieleRechnung.Plan sport = new ZieleRechnung.Plan("135", HEUTE.minusDays(2), tage(0));
        List<List<ZieleRechnung.Feld>> karte = ZieleRechnung.heatmap(List.of(lesen, sport), HEUTE);
        assertThat(karte).hasSize(ZieleRechnung.WOCHEN).allSatisfy(w -> assertThat(w).hasSize(7));
        assertThat(karte.get(0).get(0).tag().getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        List<ZieleRechnung.Feld> diese = karte.get(ZieleRechnung.WOCHEN - 1);
        ZieleRechnung.Feld heute = diese.get(2);
        assertThat(heute.tag()).isEqualTo(HEUTE);
        assertThat(heute).isEqualTo(new ZieleRechnung.Feld(HEUTE, 2, 2, 4, false));
        // Dienstag: Sport frei, Lesen erledigt
        assertThat(diese.get(1)).isEqualTo(new ZieleRechnung.Feld(HEUTE.minusDays(1), 1, 1, 4, false));
        // Montag: Lesen offen, Sport fällig (ab Montag angelegt), nichts erledigt
        assertThat(diese.get(0)).isEqualTo(new ZieleRechnung.Feld(HEUTE.minusDays(2), 0, 2, 0, false));
        assertThat(diese.get(3).zukunft()).isTrue();
        // vor dem Anlegen ist Sport nicht fällig
        assertThat(karte.get(0).get(0).faellig()).isEqualTo(1);
    }

    @Test
    void dieStufeFolgtDemAnteil() {
        assertThat(ZieleRechnung.stufe(0, 3)).isZero();
        assertThat(ZieleRechnung.stufe(1, 4)).isEqualTo(1);
        assertThat(ZieleRechnung.stufe(1, 3)).isEqualTo(2);
        assertThat(ZieleRechnung.stufe(2, 3)).isEqualTo(2);
        assertThat(ZieleRechnung.stufe(3, 4)).isEqualTo(3);
        assertThat(ZieleRechnung.stufe(3, 3)).isEqualTo(4);
        assertThat(ZieleRechnung.stufe(1, 0)).as("an einem freien Tag erledigt").isEqualTo(4);
    }

    @Test
    void derFortschrittEinesZiels() {
        assertThat(ZieleRechnung.prozent(false, false, 0, 0)).isZero();
        assertThat(ZieleRechnung.prozent(false, false, 1, 3)).isEqualTo(33);
        assertThat(ZieleRechnung.prozent(false, false, 3, 3)).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(true, false, 0, 4)).as("von Hand erreicht").isEqualTo(100);
        assertThat(ZieleRechnung.prozent(false, true, 0, 0)).as("Modul bestanden").isEqualTo(100);
        assertThat(ZieleRechnung.prozent(false, false, 5, 3)).isEqualTo(100);
    }

    @Test
    void gewohnheitsTageZaehlenJedenTagEinmalUndNichtsAusDerZukunft() {
        ZieleRechnung.Plan a = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, null, tage(0, 1, 2));
        ZieleRechnung.Plan b = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, null, Set.of(HEUTE, HEUTE.minusDays(5), HEUTE.plusDays(1)));
        assertThat(ZieleRechnung.tageMitHaken(List.of(a, b), HEUTE)).isEqualTo(4);
    }

    @Test
    void derStimmungsverlaufHatDreissigTageAeltesterZuerst() {
        List<ZieleRechnung.Punkt> v = ZieleRechnung.stimmungsverlauf(Map.of(HEUTE, 4, HEUTE.minusDays(29), 2, HEUTE.minusDays(30), 1), HEUTE);
        assertThat(v).hasSize(ZieleRechnung.STIMMUNG_TAGE);
        assertThat(v.get(0)).isEqualTo(new ZieleRechnung.Punkt(HEUTE.minusDays(29), 2));
        assertThat(v.get(29)).isEqualTo(new ZieleRechnung.Punkt(HEUTE, 4));
        assertThat(v.stream().filter(p -> p.stimmung() != null)).hasSize(2);
    }

    @Test
    void sparzielBestimmtFortschrittWennVerknuepft() {
        assertThat(ZieleRechnung.prozent(false, false, 0.456, 1, 2)).isEqualTo(45); // Sparziel schlägt Teilschritte
        assertThat(ZieleRechnung.prozent(false, false, 1.7, 0, 0)).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(false, false, -0.2, 0, 0)).isZero();
        assertThat(ZieleRechnung.prozent(true, false, 0.1, 0, 0)).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(false, false, null, 1, 2)).isEqualTo(50);
    }
}
