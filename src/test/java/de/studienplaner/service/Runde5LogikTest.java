package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

/** Runde 5: Kraft nach Wochen und Monaten, Karte, Vermögensverlauf, Laufen (Bewegungszeit, kurzer Vergleich), Auf einen Blick. Erfundene Werte. */
class Runde5LogikTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 19); // Donnerstag

    @Test
    void kraftJeWocheUndMonatMitVergleichZumAbschnittDavor() {
        List<LebenRechnung.Satz> s = List.of(new LebenRechnung.Satz(T, "Beispielübung", 50, 10, 3),       // diese Woche: 1500 kg
                new LebenRechnung.Satz(T.minusDays(1), "Beispielübung", 50, 10, 1),                       // diese Woche: 500 kg
                new LebenRechnung.Satz(T.minusWeeks(1), "Beispielübung", 40, 10, 2),                      // letzte Woche: 800 kg
                new LebenRechnung.Satz(T.minusMonths(1), "Beispielübung", 100, 5, 2));                    // Oktober
        List<TrainingZeitraum.Abschnitt> w = TrainingZeitraum.abschnitte(s, T, TrainingZeitraum.Einheit.WOCHE, 4);
        assertThat(w).hasSize(4);
        assertThat(w.get(3).von()).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(w.get(3).kg()).isEqualTo(2000);
        assertThat(w.get(3).tage()).isEqualTo(2);
        assertThat(w.get(3).saetze()).isEqualTo(4);
        TrainingZeitraum.Veraenderung[] v = TrainingZeitraum.vergleich(w).orElseThrow();
        assertThat(v[0].prozent()).isEqualTo(150);  // 2000 gegen 800
        assertThat(v[0].text()).isEqualTo("▲ +150 %");
        assertThat(v[2].text()).isEqualTo("▲ +100 %"); // 2 Tage gegen 1
        List<TrainingZeitraum.Abschnitt> m = TrainingZeitraum.abschnitte(s, T, TrainingZeitraum.Einheit.MONAT, 3);
        assertThat(m.get(2).kg()).isEqualTo(2800);
        assertThat(m.get(1).kg()).isEqualTo(1000);
        assertThat(m.get(1).text()).isEqualTo("Okt\n2026");
        assertThat(TrainingZeitraum.veraenderung(5, 0).text()).isEqualTo("neu");
        assertThat(TrainingZeitraum.veraenderung(0, 0).text()).isEqualTo("–");
    }

    @Test
    void karteNimmtDenGroesstenZoomBeiDemDieStreckePasst() {
        assertThat(KartenRechnung.pixel(0, 0, 0)).containsExactly(128.0, 128.0);
        // eine erfundene Runde von etwa 1 km Kantenlänge
        List<double[]> runde = List.of(new double[] {50.0, 8.0}, new double[] {50.009, 8.0}, new double[] {50.009, 8.014}, new double[] {50.0, 8.014});
        KartenRechnung.Ausschnitt a = KartenRechnung.ausschnitt(runde, 340, 170, 16);
        assertThat(a.zoom()).isBetween(13, 16);
        for (double[] p : runde) {
            double[] xy = KartenRechnung.pixel(p[0], p[1], a.zoom());
            assertThat(xy[0] - a.links()).isBetween(0.0, 340.0);
            assertThat(xy[1] - a.oben()).isBetween(0.0, 170.0);
        }
        KartenRechnung.Ausschnitt groesser = KartenRechnung.ausschnitt(runde, 340, 170, 16);
        assertThat(groesser.kacheln()).isNotEmpty().allSatisfy(k -> assertThat(k[1]).isBetween(0, (1 << a.zoom()) - 1));
    }

    @Test
    void vermoegenUndEingezahltJeHorizont() {
        FinanzPrognose.Sparplan p = new FinanzPrognose.Sparplan("Beispieldepot", null, 1000, 0, 100);
        List<FinanzPrognose.Stand> jahr = FinanzPrognose.verlauf(List.of(p), FinanzPrognose.Horizont.EIN_JAHR);
        assertThat(jahr).hasSize(13);
        assertThat(jahr.get(12).vermoegen()).isEqualTo(2200);
        assertThat(jahr.get(12).ertrag()).isZero();
        List<FinanzPrognose.Stand> vierzig = FinanzPrognose.verlauf(List.of(p), FinanzPrognose.Horizont.VIERZIG_JAHRE);
        assertThat(vierzig).hasSize(9).extracting(FinanzPrognose.Stand::monat).startsWith(0, 60, 120);
        FinanzPrognose.Sparplan mitZins = new FinanzPrognose.Sparplan("Beispiel-ETF", null, 0, 6, 100);
        List<FinanzPrognose.Stand> zehn = FinanzPrognose.verlauf(List.of(mitZins), FinanzPrognose.Horizont.ZEHN_JAHRE);
        assertThat(zehn.get(10).vermoegen()).isCloseTo(FinanzPrognose.kapitalNach(mitZins, 10), offset(0.01)); // dieselbe Rechnung wie sparen()
        assertThat(zehn.get(10).eingezahlt()).isEqualTo(12000);
        assertThat(zehn.get(10).ertrag()).isPositive();
    }

    @Test
    void stravaMitBewegungszeitUndKurzerVergleich() {
        String csv = "Aktivitäts-ID,Aktivitätsdatum,Name der Aktivität,Aktivitätsart,Verstrichene Zeit,Distanz,Dateiname,Bewegungszeit\n"
                + "1,\"13.11.2026, 18:30:00\",Abendlauf,Lauf,1800,\"5,00\",,1650.0\n"
                + "2,\"14.11.2026, 18:30:00\",Abendlauf,Lauf,1800,\"5,00\",,\n";
        List<LaufImport.Gelesen> l = LaufImport.stravaCsv(csv, name -> Optional.empty());
        assertThat(l).extracting(LaufImport.Gelesen::sekunden).containsExactly(1650, 1800); // ohne Bewegungszeit: die Gesamtzeit
        assertThat(LaufRechnung.kurzVergleich(new LaufRechnung.Vergleich(T, -9, false))).isEqualTo("▲ 9 s/km");
        assertThat(LaufRechnung.kurzVergleich(new LaufRechnung.Vergleich(T, 12, false))).isEqualTo("▼ 12 s/km");
        assertThat(LaufRechnung.kurzVergleich(new LaufRechnung.Vergleich(T, 12, true))).isEqualTo("★ Bestzeit");
        assertThat(LaufRechnung.kurzVergleich(new LaufRechnung.Vergleich(null, 0, false))).isEmpty();
    }

    @Test
    void aufEinenBlickAchtungZuerstUndAuchGutes() {
        List<LebenRechnung.Schlaf> schlaf = List.of(new LebenRechnung.Schlaf(T.minusDays(1), java.time.LocalTime.of(23, 0), java.time.LocalTime.of(7, 0), 4));
        List<Schritte.Tag> schritte = List.of(new Schritte.Tag(T, 3000), new Schritte.Tag(T.minusDays(1), 3500));
        LifestyleKennzahlen.Eingabe e = new LifestyleKennzahlen.Eingabe(T, List.of(), null, schlaf, List.of(), List.of(), List.of(), List.of(), null,
                schritte);
        List<LifestyleKennzahlen.Hinweis> h = LifestyleKennzahlen.blick(e);
        assertThat(h).extracting(LifestyleKennzahlen.Hinweis::art).containsExactly(LifestyleKennzahlen.Art.ACHTUNG, LifestyleKennzahlen.Art.GUT);
        assertThat(h.get(0).titel()).isEqualTo("Schritte");
        assertThat(h.get(1).text()).contains("8 h 00 min").contains("im Ziel"); // Runde 8: ein Muster für alle Sätze
        assertThat(LifestyleKennzahlen.hinweise(e)).hasSize(2);
    }
}
