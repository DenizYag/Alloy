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

    // Runde 15: Kennzahlen als Größen je Bereich (vorher feste Felder); Gemerktes mit Anzahl. Inhalt der Prüfungen unverändert.
    private static Erfolge.Kennzahlen kennzahlen(int bestanden, int lp, int lernMinuten, int serie, int rekord, boolean budget) {
        Map<Erfolge.Groesse, Integer> w = new java.util.EnumMap<>(Erfolge.Groesse.class);
        w.put(Erfolge.Groesse.KLAUSUREN, bestanden);
        w.put(Erfolge.Groesse.LP, lp);
        w.put(Erfolge.Groesse.LERN_MINUTEN, lernMinuten);
        w.put(Erfolge.Groesse.SERIE, serie);
        w.put(Erfolge.Groesse.SERIE_REKORD, rekord);
        w.put(Erfolge.Groesse.BUDGET_MONATE, budget ? 1 : 0);
        return new Erfolge.Kennzahlen(java.util.EnumSet.allOf(Erfolge.Bereich.class), w, 180);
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
        var liste = Erfolge.auswerten(kennzahlen(0, 0, 0, 0, 0, false), Map.of(Erfolge.Erfolg.ERSTE_KLAUSUR, new Erfolge.Gemerkt(damals, 1)), HEUTE);
        var klausur = abzeichen(liste, Erfolge.Erfolg.ERSTE_KLAUSUR);
        assertThat(klausur.erreicht()).isTrue();
        assertThat(klausur.neu()).isFalse();
        assertThat(klausur.datum()).isEqualTo(damals);
        assertThat(abzeichen(liste, Erfolge.Erfolg.LP_25).erreicht()).isFalse();
    }

    @Test
    void erfolgeUnsichtbarerBereicheFehlen() {
        var k = new Erfolge.Kennzahlen(java.util.EnumSet.of(Erfolge.Bereich.FINANZEN), Map.of(Erfolge.Groesse.KLAUSUREN, 1), 0);
        assertThat(Erfolge.auswerten(k, Map.of(), HEUTE)).extracting(Erfolge.Abzeichen::erfolg).contains(Erfolge.Erfolg.BUDGET_MONAT)
                .allMatch(e -> e.groesse.bereich == Erfolge.Bereich.FINANZEN);
    }

    // ---------- Runde 15: Sammelalbum

    @Test
    void mindestensDreissigErfolgeInVierStufenAusFuenfBereichen() {
        assertThat(Erfolge.Erfolg.values()).hasSizeGreaterThanOrEqualTo(30);
        Map<Erfolge.Stufe, Long> jeStufe = java.util.Arrays.stream(Erfolge.Erfolg.values())
                .collect(java.util.stream.Collectors.groupingBy(e -> e.stufe, java.util.stream.Collectors.counting()));
        assertThat(jeStufe).containsKeys(Erfolge.Stufe.values());
        assertThat(java.util.Arrays.stream(Erfolge.Erfolg.values()).map(e -> e.groesse.bereich).distinct()).hasSize(Erfolge.Bereich.values().length);
        assertThat(java.util.Arrays.stream(Erfolge.Erfolg.values()).filter(e -> e.wiederholbar)).isNotEmpty();
        for (Erfolge.Erfolg e : Erfolge.Erfolg.values()) {
            assertThat(MotivationText.erfolgTitel(e)).as(e.name()).isNotBlank().doesNotContain("…");
            int fehlend = e.groesse.name().endsWith("MINUTEN") ? 120 : 2; // Zeiten in Minuten, Text in Stunden
            assertThat(MotivationText.noch(e.groesse, fehlend)).as(e.name()).startsWith("noch 2");
        }
    }

    @Test
    void persoenlicheErfolgeUndXpFuerGewohnheitenZieleUndErsteSchritte() {
        var k = new Erfolge.Kennzahlen(java.util.EnumSet.of(Erfolge.Bereich.PERSOENLICH), Map.of(Erfolge.Groesse.HAKEN_TAGE, 12,
                Erfolge.Groesse.GEWOHNHEIT_SERIE, 7, Erfolge.Groesse.ZIELE_ERREICHT, 1, Erfolge.Groesse.ERSTE_SCHRITTE, 1), 0);
        var liste = Erfolge.auswerten(k, Map.of(), HEUTE);
        assertThat(liste).hasSize(10).allMatch(a -> a.erfolg().groesse.bereich == Erfolge.Bereich.PERSOENLICH);
        assertThat(abzeichen(liste, Erfolge.Erfolg.HAKEN_10).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.HAKEN_50).rest()).isEqualTo("noch 38 Tage mit Haken");
        assertThat(abzeichen(liste, Erfolge.Erfolg.GEWOHNHEIT_7).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.ERSTES_ZIEL).erreicht()).isTrue();
        assertThat(abzeichen(liste, Erfolge.Erfolg.REFLEXION_7).erreicht()).isFalse();
        assertThat(abzeichen(liste, Erfolge.Erfolg.ERSTE_SCHRITTE).erreicht()).isTrue();
        // Bronze 50 + Silber 120 + Bronze 50 + Silber 120
        assertThat(AccountLevel.xp(liste, 0)).isEqualTo(340);
    }

    @Test
    void bewerbungsfristIstNaechsterSchrittNachKlausurVorVertrag() {
        var frist = NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 1, 1, null, "Acme", 2));
        assertThat(frist.text()).isEqualTo(KarriereText.fristBald("Acme", 2));
        assertThat(frist.ziel()).isEqualTo(Navigationsziel.BEWERBUNGEN);
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(1, null, -1, 0, 0, null, "Acme", 2)).ziel()).isEqualTo(Navigationsziel.LERNPLANER);
    }

    @Test
    void bewerbungszielIstNaechsterSchrittNachFristVorEinsaetzen() {
        String ziel = KarriereText.zielRest(2, KarriereRegeln.Zeitraum.WOCHE);
        assertThat(ziel).isEqualTo("Noch 2 Bewerbungen diese Woche");
        assertThat(KarriereText.zielRest(1, KarriereRegeln.Zeitraum.TAG)).isEqualTo("Noch 1 Bewerbung heute");
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 1, 1, null, null, -1, ziel)).text()).isEqualTo(ziel);
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 0, 0, null, "Acme", 2, ziel)).text())
                .isEqualTo(KarriereText.fristBald("Acme", 2));
        assertThat(NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(0, null, -1, 0, 0, null, null, -1, null)).ziel()).isNull();
    }

    @Test
    void wiederholbareZaehlenMitUndMeldenJedesMehr() {
        LocalDate damals = LocalDate.of(2026, 3, 1);
        var k = new Erfolge.Kennzahlen(java.util.EnumSet.of(Erfolge.Bereich.FINANZEN), Map.of(Erfolge.Groesse.BUDGET_MONATE, 3), 0);
        var mehr = abzeichen(Erfolge.auswerten(k, Map.of(Erfolge.Erfolg.BUDGET_MONAT, new Erfolge.Gemerkt(damals, 2)), HEUTE), Erfolge.Erfolg.BUDGET_MONAT);
        assertThat(mehr.anzahl()).isEqualTo(3);
        assertThat(mehr.neu()).isTrue();
        assertThat(mehr.datum()).as("erstes Mal bleibt").isEqualTo(damals);
        var gleich = abzeichen(Erfolge.auswerten(k, Map.of(Erfolge.Erfolg.BUDGET_MONAT, new Erfolge.Gemerkt(damals, 3)), HEUTE), Erfolge.Erfolg.BUDGET_MONAT);
        assertThat(gleich.neu()).isFalse();
        var weniger = abzeichen(Erfolge.auswerten(new Erfolge.Kennzahlen(k.sichtbar(), Map.of(), 0),
                Map.of(Erfolge.Erfolg.BUDGET_MONAT, new Erfolge.Gemerkt(damals, 3)), HEUTE), Erfolge.Erfolg.BUDGET_MONAT);
        assertThat(weniger.anzahl()).as("gemerkte Anzahl sinkt nie").isEqualTo(3);
        assertThat(Erfolge.neueTitel(List.of(mehr))).containsExactly("Monat im Budget (3-mal)");
        assertThat(abzeichen(Erfolge.auswerten(k, Map.of(), HEUTE), Erfolge.Erfolg.BUDGET_6).rest()).isEqualTo("noch 3 Monate im Budget");
    }

    @Test
    void gemerktesLiestAltesUndNeuesFormat() {
        assertThat(Erfolge.Gemerkt.lesen("2026-03-01")).isEqualTo(new Erfolge.Gemerkt(LocalDate.of(2026, 3, 1), 1));
        assertThat(Erfolge.Gemerkt.lesen("2026-03-01;4")).isEqualTo(new Erfolge.Gemerkt(LocalDate.of(2026, 3, 1), 4));
        assertThat(Erfolge.Gemerkt.lesen("kaputt")).isNull();
        assertThat(new Erfolge.Gemerkt(LocalDate.of(2026, 3, 1), 4).text()).isEqualTo("2026-03-01;4");
    }

    private static KlausurZeile zeile(int semester, de.studienplaner.model.Versuchsergebnis ergebnis, Double note) {
        return new KlausurZeile(1L, 1L, "Beispielmodul", semester, null, null, 1, 3, ergebnis, null, null, null, null, null, List.of(), note, List.of());
    }

    @Test
    void semesterOhneFehlversuchUndEinserZaehlenNurFertiges() {
        var b = de.studienplaner.model.Versuchsergebnis.BESTANDEN;
        var nb = de.studienplaner.model.Versuchsergebnis.NICHT_BESTANDEN;
        var zeilen = List.of(zeile(1, b, 1.0), zeile(1, b, 2.3), zeile(2, b, 1.3), zeile(2, nb, null), zeile(3, b, 1.7), zeile(4, b, 1.0));
        assertThat(Erfolge.semesterOhneFehlversuch(zeilen, 4)).as("S1 und S3; S2 hat einen Fehlversuch, S4 läuft noch").isEqualTo(2);
        assertThat(Erfolge.einser(zeilen)).isEqualTo(3);
    }

    @Test
    void wochenMonateUndNaechteWerdenGezaehlt() {
        LocalDate montag = LocalDate.of(2026, 11, 16);
        var einheiten = List.of(timer(montag, 300), timer(montag.plusDays(6), 300), timer(montag.plusDays(7), 599));
        assertThat(Erfolge.wochenAb(einheiten, Erfolge.LERN_WOCHE_MINUTEN)).isEqualTo(1);
        assertThat(Erfolge.monateAb(einheiten, 1199)).isEqualTo(1);
        var naechte = List.of(new LebenRechnung.Schlaf(montag, java.time.LocalTime.of(23, 0), java.time.LocalTime.of(6, 0), null),
                new LebenRechnung.Schlaf(montag, java.time.LocalTime.of(0, 30), java.time.LocalTime.of(7, 0), null));
        assertThat(Erfolge.guteNaechte(naechte)).as("über Mitternacht 7 h zählt").isEqualTo(1);
    }

    @Test
    void budgetUndPlusMonate() {
        var buchungen = List.of(
                new LebenRechnung.Buchung(1L, LocalDate.of(2026, 9, 3), new BigDecimal("40"), false, "Essen", null, false, false, null, null),
                new LebenRechnung.Buchung(2L, LocalDate.of(2026, 9, 1), new BigDecimal("500"), true, "Job", null, false, false, null, null),
                new LebenRechnung.Buchung(3L, LocalDate.of(2026, 10, 3), new BigDecimal("120"), false, "Essen", null, false, false, null, null));
        Map<String, BigDecimal> budgets = Map.of("Essen", new BigDecimal("100"));
        java.time.YearMonth sep = java.time.YearMonth.of(2026, 9);
        assertThat(Erfolge.budgetMonate(buchungen, budgets, sep, sep.plusMonths(1))).as("Oktober über dem Budget").isEqualTo(1);
        assertThat(Erfolge.plusMonate(buchungen, sep, sep.plusMonths(1))).isEqualTo(1);
    }

    // ---------- Runde 15: Account-Level

    @Test
    void dieLevelKurveSteigtUndDasAussehenWechseltAlleFuenfLevel() {
        assertThat(AccountLevel.stand(0)).isEqualTo(new AccountLevel.Stand(1, 0, 0, 100));
        assertThat(AccountLevel.stand(99).level()).isEqualTo(1);
        assertThat(AccountLevel.stand(100)).isEqualTo(new AccountLevel.Stand(2, 100, 0, 200));
        assertThat(AccountLevel.stand(1000).level()).isEqualTo(5);
        assertThat(AccountLevel.stand(4499).level()).isEqualTo(9);
        assertThat(AccountLevel.stand(4500).level()).isEqualTo(10);
        assertThat(AccountLevel.stand(250).anteil()).isEqualTo(0.75);
        assertThat(AccountLevel.stand(999).aussehen()).isZero();
        assertThat(AccountLevel.stand(1000).aussehen()).isEqualTo(1);
        assertThat(AccountLevel.stand(AccountLevel.beginn(20)).aussehen()).isEqualTo(AccountLevel.AUSSEHEN_MAX);
        assertThat(AccountLevel.stand(AccountLevel.beginn(40)).aussehen()).isEqualTo(AccountLevel.AUSSEHEN_MAX);
    }

    @Test
    void xpKommenVielAusErfolgenUndWenigAusLerntagen() {
        var k = new Erfolge.Kennzahlen(java.util.EnumSet.allOf(Erfolge.Bereich.class),
                Map.of(Erfolge.Groesse.KLAUSUREN, 1, Erfolge.Groesse.BUDGET_MONATE, 2), 0);
        var liste = Erfolge.auswerten(k, Map.of(), HEUTE); // Bronze 50 + Silber 120 · 2
        assertThat(AccountLevel.xp(liste, 0)).isEqualTo(290);
        assertThat(AccountLevel.xp(liste, 10)).isEqualTo(340);
        assertThat(MotivationText.meldung(List.of(), 3)).isEqualTo("Level-Aufstieg: Du bist jetzt Level 3!");
        assertThat(MotivationText.meldung(List.of(), null)).isNull();
        // Runde 15d (Anforderung geändert): „x / y XP · noch z XP bis Level n“ statt „x von y XP bis Level n“ (unverständlich)
        assertThat(MotivationText.levelFortschritt(AccountLevel.stand(1250))).isEqualTo("250 / 500 XP · noch 250 XP bis Level 6");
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
