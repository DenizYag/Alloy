package de.studienplaner.service;

import de.studienplaner.model.ZielArt;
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
    void xMalProWocheZaehltSerieInWochenAbXHaken() {
        // Woche ab Mo 23.11. (heute Mi 25.): 2 von 3, die laufende Woche beendet die Serie nicht; davor zwei geschaffte Wochen
        Set<LocalDate> haken = tage(2, 1, 9, 7, 5, 16, 15, 14);
        ZieleRechnung.Plan plan = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, 3, null, haken);
        assertThat(plan.serie(HEUTE)).isEqualTo(2);
        assertThat(plan.rekord()).isEqualTo(2);
        assertThat(ZieleRechnung.hakenDieseWoche(haken, HEUTE)).isEqualTo(2);

        haken.add(HEUTE); // dritter Haken: die laufende Woche ist geschafft
        assertThat(plan.serie(HEUTE)).isEqualTo(3);
        assertThat(plan.rekord()).isEqualTo(3);
    }

    @Test
    void xMalProWocheEineVerfehlteWocheBeendetDieSerieUndDenLauf() {
        Set<LocalDate> haken = tage(0, 16, 15, 14, 13); // Woche 9.-15.: 4 Haken; Woche 16.-22.: keine; laufende Woche: 1
        ZieleRechnung.Plan plan = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, 3, null, haken);
        assertThat(plan.serie(HEUTE)).isZero();
        assertThat(plan.rekord()).isEqualTo(1);
        assertThat(new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, 3, null, Set.of()).serie(HEUTE)).isZero();
    }

    @Test
    void xMalProWocheIstFaelligSolangeDieWocheNichtGeschafftIst() {
        ZieleRechnung.Plan plan = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, 2, null, tage(2, 1)); // Mo und Di abgehakt
        assertThat(plan.faellig(HEUTE.minusDays(2))).isTrue(); // Mo: noch nichts davor
        assertThat(plan.faellig(HEUTE.minusDays(1))).isTrue(); // Di: ein Haken davor
        assertThat(plan.faellig(HEUTE)).isFalse(); // Mi: Woche geschafft
        assertThat(plan.faellig(HEUTE.minusDays(7))).isTrue(); // Vorwoche ohne Haken
        ZieleRechnung.Feld mittwoch = ZieleRechnung.heatmap(List.of(plan), HEUTE).get(ZieleRechnung.WOCHEN - 1).get(2);
        assertThat(mittwoch.faellig()).isZero();
        ZieleRechnung.Feld dienstag = ZieleRechnung.heatmap(List.of(plan), HEUTE).get(ZieleRechnung.WOCHEN - 1).get(1);
        assertThat(dienstag.stufe()).isEqualTo(4);
    }

    @Test
    void festeTageUndTaeglichRechnenWieBisher() {
        ZieleRechnung.Plan taeglich = new ZieleRechnung.Plan(ZieleRechnung.TAEGLICH, null, tage(0, 1, 2));
        assertThat(taeglich.serie(HEUTE)).isEqualTo(3);
        ZieleRechnung.Plan moMiFr = new ZieleRechnung.Plan("135", null, tage(0, 2, 4));        assertThat(moMiFr.faellig(HEUTE)).isTrue();
        assertThat(moMiFr.faellig(HEUTE.minusDays(1))).isFalse();
    }

    private static ZieleRechnung.Stand stand(int erledigt, int schritte, int ist, int soll, int manuell, boolean bestanden, Integer lernE, Integer lernG,
                                             Double spar) {
        return new ZieleRechnung.Stand(erledigt, schritte, ist, soll, manuell, bestanden, lernE, lernG, spar);
    }

    @Test
    void zielFortschrittNachArt() {
        // Teilschritte: erledigt durch alle
        assertThat(ZieleRechnung.prozent(ZielArt.TEILSCHRITTE, false, stand(1, 3, 0, 0, 0, false, null, null, null))).isEqualTo(33);
        assertThat(ZieleRechnung.prozent(ZielArt.TEILSCHRITTE, false, stand(0, 0, 0, 0, 0, false, null, null, null))).isZero();
        // Zähler: Ist durch Soll, höchstens 100, Soll 0 = 0
        assertThat(ZieleRechnung.prozent(ZielArt.ZAEHLER, false, stand(0, 0, 3, 10, 0, false, null, null, null))).isEqualTo(30);
        assertThat(ZieleRechnung.prozent(ZielArt.ZAEHLER, false, stand(0, 0, 12, 10, 0, false, null, null, null))).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(ZielArt.ZAEHLER, false, stand(0, 0, 3, 0, 0, false, null, null, null))).isZero();
        // Manuell: der gesetzte Wert, begrenzt auf 0 bis 100
        assertThat(ZieleRechnung.prozent(ZielArt.MANUELL, false, stand(1, 1, 0, 0, 65, false, null, null, null))).isEqualTo(65);
        assertThat(ZieleRechnung.prozent(ZielArt.MANUELL, false, stand(0, 0, 0, 0, 140, false, null, null, null))).isEqualTo(100);
        // Modul: bestanden = 100, sonst Lerneinheiten im Plan, ohne Plan die Teilschritte
        assertThat(ZieleRechnung.prozent(ZielArt.MODUL, false, stand(0, 2, 0, 0, 0, true, 1, 10, null))).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(ZielArt.MODUL, false, stand(0, 2, 0, 0, 0, false, 6, 10, null))).isEqualTo(60);
        assertThat(ZieleRechnung.prozent(ZielArt.MODUL, false, stand(0, 2, 0, 0, 0, false, 14, 10, null))).isEqualTo(100);
        assertThat(ZieleRechnung.prozent(ZielArt.MODUL, false, stand(1, 2, 0, 0, 0, false, null, null, null))).isEqualTo(50);
        assertThat(ZieleRechnung.prozent(ZielArt.MODUL, false, stand(1, 4, 0, 0, 0, false, 0, 0, null))).isEqualTo(25);
        // Sparziel: dessen Anteil, ohne Stand die Teilschritte
        assertThat(ZieleRechnung.prozent(ZielArt.SPARZIEL, false, stand(1, 2, 0, 0, 0, false, null, null, 0.456))).isEqualTo(45);
        assertThat(ZieleRechnung.prozent(ZielArt.SPARZIEL, false, stand(1, 2, 0, 0, 0, false, null, null, null))).isEqualTo(50);
        // Von Hand erreicht = 100 bei jeder Art
        for (ZielArt art : ZielArt.values()) {
            assertThat(ZieleRechnung.prozent(art, true, stand(0, 2, 0, 5, 0, false, 0, 10, 0.0))).isEqualTo(100);
        }
    }

    @Test
    void dieRechnungsZeileNenntQuelleUndFormel() {
        assertThat(ZieleText.rechnung(ZielArt.MODUL, false, stand(0, 0, 0, 0, 0, false, 6, 10, null), "BSY"))
                .isEqualTo("So rechnet sich das: Modul BSY: 6 von 10 Lerneinheiten im Lernplan erledigt.");
        assertThat(ZieleText.rechnung(ZielArt.ZAEHLER, false, stand(0, 0, 3, 10, 0, false, null, null, null), null)).contains("3 von 10");
        assertThat(ZieleText.rechnung(ZielArt.TEILSCHRITTE, false, stand(1, 4, 0, 0, 0, false, null, null, null), null)).contains("1 von 4 Teilschritten");
        assertThat(ZieleText.rechnung(ZielArt.MODUL, false, stand(1, 4, 0, 0, 0, false, null, null, null), "BSY")).contains("keinem aktiven Lernplan");
        assertThat(ZieleText.rechnung(ZielArt.MANUELL, true, stand(0, 0, 0, 0, 20, false, null, null, null), null)).contains("erreicht").contains("100 %");
        assertThat(ZieleText.rechnung(ZielArt.SPARZIEL, false, stand(0, 0, 0, 0, 0, false, null, null, 0.5), null)).contains("50 %");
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
