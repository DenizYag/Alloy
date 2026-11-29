package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Phase 2 (Gruppe A): Lern-Serie, Erfolge, Wochenrückblick und nächster Schritt (reine Logik, feste Tage). */
class MotivationLogikTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 25); // Mittwoch

    private static LernSerie.Einheit timer(LocalDate tag, int minuten) {
        return new LernSerie.Einheit(tag, minuten, false);
    }

    private static LernSerie.Einheit plan(LocalDate tag) {
        return new LernSerie.Einheit(tag, 15, true);
    }

    // ---------- Lern-Serie

    @Test
    void serieZaehltHeuteMitWennErfuellt() {
        var e = LernSerie.berechnen(List.of(plan(HEUTE), plan(HEUTE.minusDays(1)), timer(HEUTE.minusDays(2), 30)), HEUTE, 0);
        assertThat(e.aktuell()).isEqualTo(3);
        assertThat(e.heuteErfuellt()).isTrue();
        assertThat(e.rekord()).isEqualTo(3);
    }

    @Test
    void ohneHeuteZaehltDieSerieBisGestern() {
        var e = LernSerie.berechnen(List.of(plan(HEUTE.minusDays(1)), plan(HEUTE.minusDays(2))), HEUTE, 0);
        assertThat(e.aktuell()).isEqualTo(2);
        assertThat(e.heuteErfuellt()).isFalse();
    }

    @Test
    void ohneGesternIstDieSerieGebrochen() {
        var e = LernSerie.berechnen(List.of(plan(HEUTE.minusDays(2)), plan(HEUTE.minusDays(3))), HEUTE, 0);
        assertThat(e.aktuell()).isZero();
        assertThat(e.rekord()).isEqualTo(2);
    }

    @Test
    void freieLernzeitZaehltErstAbFuenfundzwanzigMinutenJeTag() {
        assertThat(LernSerie.erfuellteTage(List.of(timer(HEUTE, 24)))).isEmpty();
        assertThat(LernSerie.erfuellteTage(List.of(timer(HEUTE, 10), timer(HEUTE, 15)))).containsExactly(HEUTE);
        assertThat(LernSerie.erfuellteTage(List.of(plan(HEUTE)))).containsExactly(HEUTE);
    }

    @Test
    void derGemerkteRekordBleibtUndZukunftZaehltNicht() {
        var e = LernSerie.berechnen(List.of(plan(HEUTE.plusDays(1)), plan(HEUTE)), HEUTE, 9);
        assertThat(e.aktuell()).isEqualTo(1);
        assertThat(e.rekord()).isEqualTo(9);
    }

    // ---------- Runde 15: Lern-Serie gegengeprüft

    @Test
    void nurTimerUeberMitternachtZaehltJeTagGetrennt() {
        // 23:40 bis 00:20 legt der Timer als zwei Blöcke an (je 20 Minuten): keiner der Tage erreicht 25 Minuten
        assertThat(LernSerie.berechnen(List.of(timer(HEUTE.minusDays(1), 20), timer(HEUTE, 20)), HEUTE, 0).aktuell()).isZero();
        var lang = LernSerie.berechnen(List.of(timer(HEUTE.minusDays(1), 30), timer(HEUTE, 30)), HEUTE, 0);
        assertThat(lang.aktuell()).isEqualTo(2);
        assertThat(lang.heuteErfuellt()).isTrue();
    }

    @Test
    void nurEineLerneinheitAusDemPlanReichtAuchKurz() {
        var e = LernSerie.berechnen(List.of(new LernSerie.Einheit(HEUTE, 5, true)), HEUTE, 0);
        assertThat(e.aktuell()).isEqualTo(1);
        assertThat(LernSerie.berechnen(List.of(timer(HEUTE, 20)), HEUTE, 0).aktuell()).as("eigene kurze Einheit").isZero();
    }

    @Test
    void eineLueckeBeginntDieSerieNeuDerRekordBleibt() {
        var e = LernSerie.berechnen(List.of(plan(HEUTE), plan(HEUTE.minusDays(1)), plan(HEUTE.minusDays(3)), plan(HEUTE.minusDays(4)),
                plan(HEUTE.minusDays(5))), HEUTE, 0);
        assertThat(e.aktuell()).isEqualTo(2);
        assertThat(e.rekord()).isEqualTo(3);
        assertThat(LernSerie.berechnen(List.of(plan(HEUTE)), HEUTE, 4).rekord()).as("gemerkter Rekord").isEqualTo(4);
    }

    @Test
    void derTageswechselHaeltDieSerieBisMitternacht() {
        List<LernSerie.Einheit> bisGestern = List.of(plan(HEUTE.minusDays(1)), plan(HEUTE.minusDays(2)));
        assertThat(LernSerie.berechnen(bisGestern, HEUTE, 0).aktuell()).as("heute noch offen").isEqualTo(2);
        assertThat(LernSerie.berechnen(bisGestern, HEUTE.plusDays(1), 0).aktuell()).as("ein Tag ohne Lernen").isZero();
        assertThat(LernSerie.berechnen(bisGestern, HEUTE.plusDays(1), 0).rekord()).isEqualTo(2);
    }

    // ---------- Erfolge

    private static Erfolge.Kennzahlen kennzahlen(int bestanden, int lp, int lernMinuten, int serie, int rekord, boolean budget) {
        return new Erfolge.Kennzahlen(true, bestanden, lp, 180, true, lernMinuten, serie, rekord, true, budget);
    }

    private static Erfolge.Abzeichen abzeichen(List<Erfolge.Abzeichen> liste, Erfolge.Erfolg e) {
        return liste.stream().filter(a -> a.erfolg() == e).findFirst().orElseThrow();
    }

    @Test
    void erfolgeFolgenAusDenKennzahlen() {
        var liste = Erfolge.auswerten(kennzahlen(1, 90, 600, 3, 7, true), Map.of(), HEUTE);
        assertThat(liste).hasSize(Erfolge.Erfolg.values().length);
        assertThat(abzeichen(liste, Erfolge.Erfolg.ERSTE_KLAUSUR).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_50).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_75).rest()).isEqualTo("noch 45 " + Leistungseinheit.name());
        assertThat(abzeichen(liste, Erfolge.Erfolg.LERNEN_10).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.LERNEN_50).rest()).isEqualTo("noch 40,00 h");
        assertThat(abzeichen(liste, Erfolge.Erfolg.SERIE_7).erreicht()).as("Rekord zählt").isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.SERIE_30).rest()).isEqualTo("noch 27 Tage");
        assertThat(abzeichen(liste, Erfolge.Erfolg.BUDGET_MONAT).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_25).neu()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_25).datum()).isEqualTo(HEUTE);
    }

    @Test
    void einGemerkterErfolgBleibtMitSeinemDatumUndIstNichtNeu() {
        LocalDate damals = LocalDate.of(2026, 3, 1);
        var liste = Erfolge.auswerten(kennzahlen(0, 0, 0, 0, 0, false), Map.of(Erfolge.Erfolg.ERSTE_KLAUSUR, damals), HEUTE);
        var klausur = abzeichen(liste, Erfolge.Erfolg.ERSTE_KLAUSUR);
        assertThat(klausur.erreicht()).isTrue();
        assertThat(klausur.neu()).isFalse();
        assertThat(klausur.datum()).isEqualTo(damals);
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_25).erreicht()).isFalse();
    }

    @Test
    void erfolgeUnsichtbarerBereicheFehlen() {
        var k = new Erfolge.Kennzahlen(false, 1, 0, 0, false, 0, 0, 0, true, false);
        assertThat(Erfolge.auswerten(k, Map.of(), HEUTE)).extracting(Erfolge.Abzeichen::erfolg).containsExactly(Erfolge.Erfolg.BUDGET_MONAT);
    }

    // ---------- Wochenrückblick

    @Test
    void derRueckblickKommtEinmalJeKalenderwoche() {
        assertThat(WochenRueckblick.schluessel(HEUTE)).isEqualTo("2026-W48");
        assertThat(WochenRueckblick.zeigen(HEUTE, null)).isTrue();
        assertThat(WochenRueckblick.zeigen(HEUTE, "2026-W48")).isFalse();
        assertThat(WochenRueckblick.zeigen(HEUTE.plusDays(5), "2026-W48")).as("nächster Montag").isTrue();
        assertThat(WochenRueckblick.letzterMontag(HEUTE)).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(WochenRueckblick.letzterMontag(LocalDate.of(2026, 11, 23))).isEqualTo(LocalDate.of(2026, 11, 16));
    }

    @Test
    void dieZeilenVergleichenMitDerVorwoche() {
        LocalDate m = LocalDate.of(2026, 11, 16);
        var letzte = new WochenRueckblick.Woche(m, 300, 5, 480, new BigDecimal("80"), new BigDecimal("100"));
        var davor = new WochenRueckblick.Woche(m.minusWeeks(1), 150, 5, 600, new BigDecimal("120"), new BigDecimal("100"));
        var inhalt = WochenRueckblick.inhalt(letzte, davor, new WochenRueckblick.Sichtbar(true, true, true, true));
        assertThat(inhalt.zeilen()).hasSize(4);
        assertThat(inhalt.zeilen().get(0).vergleich()).isEqualTo("▲ 2,50 h mehr als in der Vorwoche");
        assertThat(inhalt.zeilen().get(0).besser()).isTrue();
        assertThat(inhalt.zeilen().get(1).vergleich()).isEqualTo("= wie in der Vorwoche");
        assertThat(inhalt.zeilen().get(2).vergleich()).startsWith("▼ 2,00 h weniger");
        assertThat(inhalt.zeilen().get(2).besser()).isNull();
        assertThat(inhalt.zeilen().get(3).wert()).isEqualTo("80,00 € von 100,00 € Budget");
        assertThat(inhalt.zeilen().get(3).besser()).isTrue();
    }

    @Test
    void ohneZahlenUndOhneSichtbareBereicheKommtKeinRueckblick() {
        LocalDate m = LocalDate.of(2026, 11, 16);
        var leer = new WochenRueckblick.Woche(m, 0, 0, 0, BigDecimal.ZERO, null);
        assertThat(WochenRueckblick.inhalt(leer, leer, new WochenRueckblick.Sichtbar(true, true, true, true))).isNull();
        var voll = new WochenRueckblick.Woche(m, 60, 1, 0, BigDecimal.ZERO, null);
        var nurArbeit = WochenRueckblick.inhalt(voll, leer, new WochenRueckblick.Sichtbar(false, false, true, false));
        assertThat(nurArbeit).as("nur unsichtbare Zahlen").isNull();
    }

    @Test
    void ausgabenZaehlenOhneEinnahmenUndUmbuchungenNurImZeitraum() {
        var alle = List.of(
                new LebenRechnung.Buchung(1L, LocalDate.of(2026, 11, 17), new BigDecimal("20"), false, "Essen", null, false, false, null, null),
                new LebenRechnung.Buchung(2L, LocalDate.of(2026, 11, 18), new BigDecimal("500"), true, "Job", null, false, false, null, null),
                new LebenRechnung.Buchung(3L, LocalDate.of(2026, 11, 18), new BigDecimal("50"), false, FinanzKategorien.UMBUCHUNG, null, false, false, null, null),
                new LebenRechnung.Buchung(4L, LocalDate.of(2026, 11, 24), new BigDecimal("7"), false, "Essen", null, false, false, null, null));
        assertThat(WochenRueckblick.ausgaben(alle, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22))).isEqualByComparingTo("20");
    }

    // ---------- Nächster Schritt

    @Test
    void derNaechsteSchrittFolgtDerFestenReihenfolge() {
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(2, "Analysis", 3, 1, 1)).ziel()).isEqualTo(Navigationsziel.LERNPLANER);
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(2, "Analysis", 3, 1, 1)).text()).contains("überfällig");
        var klausur = NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, "Analysis", 3, 1, 1));
        assertThat(klausur.text()).isEqualTo("▶ Analysis in 3 Tagen: Lernplan anlegen");
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, "Analysis", 8, 1, 1)).text()).as("Klausur zu weit weg")
                .contains("Einsatz von gestern");
        var lohn = NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 0, 2));
        assertThat(lohn.ziel()).isEqualTo(Navigationsziel.ARBEIT_EINSAETZE);
        var nichts = NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 0, 0));
        assertThat(nichts.text()).isEqualTo(MotivationText.ALLES_ERLEDIGT);
        assertThat(nichts.ziel()).isNull();
    }
}
