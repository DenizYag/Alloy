package de.studienplaner.service;

import de.studienplaner.service.LebenRechnung.Buchung;
import de.studienplaner.service.LebenRechnung.Gewicht;
import de.studienplaner.service.LebenRechnung.Satz;
import de.studienplaner.service.LebenRechnung.Schlaf;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Feste, erfundene Testwerte; keine echten Gesundheits- oder Finanzdaten. */
class LebenRechnungTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Test
    void bestwerteJeUebungJuengsterRekordZuerstUndSchlafschuld() {
        List<Satz> s = List.of(new Satz(T.minusDays(20), "Kniebeuge", 80, 5, 3), new Satz(T.minusDays(10), "Kniebeuge", 85, 3, 2),
                new Satz(T.minusDays(5), "Kniebeuge", 80, 10, 1), new Satz(T.minusDays(15), "Rudern", 50, 10, 3));
        List<LebenRechnung.Bestwert> b = LebenRechnung.bestwerte(s);
        assertThat(b).extracting(LebenRechnung.Bestwert::uebung).containsExactly("Kniebeuge", "Rudern");
        assertThat(b.get(0).kg()).isEqualTo(85);
        assertThat(b.get(0).datum()).isEqualTo(T.minusDays(10));
        assertThat(b.get(0).e1rm()).isEqualTo(106.7); // 80 × (1 + 10/30)
        assertThat(b.get(0).e1rmDatum()).isEqualTo(T.minusDays(5));
        List<Schlaf> n = List.of(new Schlaf(T.minusDays(1), LocalTime.of(23, 0), LocalTime.of(6, 0), null),
                new Schlaf(T.minusDays(2), LocalTime.of(0, 0), LocalTime.of(9, 0), null));
        assertThat(LebenRechnung.schlafschuld(n, T, 7, 8 * 60)).contains(0); // 1 h zu wenig, 1 h mehr
        assertThat(LebenRechnung.schlafschuld(List.of(), T, 7, 8 * 60)).isEmpty();
    }

    @Test
    void wochenlastSaetzeWochenTextUndTrend() {
        List<Satz> s = List.of(new Satz(T, "Kniebeuge", 80, 5, 3), new Satz(T.minusDays(7), "Rudern", 50, 10, 2), new Satz(T, "Klimmzug", 0, 8, 3));
        java.util.Map<LocalDate, Double> v = LebenRechnung.volumenJeWoche(s, T, 3);
        assertThat(v.values()).containsExactly(0.0, 1000.0, 1200.0);
        assertThat(LebenRechnung.saetzeJeWoche(s, T, 2).values()).containsExactly(2, 6);
        assertThat(LebenRechnung.wochenText(LocalDate.of(2026, 12, 28))).isEqualTo("KW 53\n28.12.–03.01.");
        java.util.Map<LocalDate, Double> p = new java.util.LinkedHashMap<>();
        p.put(T, 10.0);
        p.put(T.plusDays(1), 12.0);
        p.put(T.plusDays(2), 14.0);
        assertThat(LebenRechnung.trendLinie(p)).containsEntry(T, 10.0).containsEntry(T.plusDays(2), 14.0);
    }

    @Test
    void bmiUndWhoUndMifflinMitFestenWerten() {
        assertThat(LebenRechnung.bmi(70, 175)).isEqualTo(22.9);
        assertThat(LebenRechnung.whoEinstufung(22.9)).isEqualTo("Normalgewicht");
        assertThat(LebenRechnung.whoEinstufung(18.4)).isEqualTo("Untergewicht");
        assertThat(LebenRechnung.whoEinstufung(25)).isEqualTo("Präadipositas");
        assertThat(LebenRechnung.whoEinstufung(41)).isEqualTo("Adipositas Grad III");
        // 10*70 + 6,25*175 - 5*25 + 5 = 700 + 1093,75 - 125 + 5 = 1673,75
        assertThat(LebenRechnung.grundumsatz(70, 175, 25, LebenRechnung.Geschlecht.MAENNLICH)).isEqualTo(1674);
        // 10*60 + 6,25*165 - 5*30 - 161 = 600 + 1031,25 - 150 - 161 = 1320,25
        assertThat(LebenRechnung.grundumsatz(60, 165, 30, LebenRechnung.Geschlecht.WEIBLICH)).isEqualTo(1320);
        assertThat(LebenRechnung.gesamtumsatz(1674, LebenRechnung.Aktivitaet.MAESSIG)).isEqualTo(2595);
    }

    @Test
    void gewichtPlausibilitaetMittelUndVeraenderung() {
        assertThat(LebenRechnung.gewichtFehler(29.9)).isPresent();
        assertThat(LebenRechnung.gewichtFehler(300.1)).isPresent();
        assertThat(LebenRechnung.gewichtFehler(80)).isEmpty();
        List<Gewicht> l = List.of(new Gewicht(T.minusDays(40), 80), new Gewicht(T.minusDays(8), 78), new Gewicht(T.minusDays(3), 77.5),
                new Gewicht(T, 77));
        assertThat(LebenRechnung.gewichtHinweis(l, T.plusDays(1), 81.5)).isPresent();
        assertThat(LebenRechnung.gewichtHinweis(l, T.plusDays(1), 77.8)).isEmpty();
        assertThat(LebenRechnung.mittel7(l, T)).contains(77.3);
        LebenRechnung.GewichtStatistik s = LebenRechnung.gewichtStatistik(l);
        assertThat(s.start()).isEqualTo(80);
        assertThat(s.aktuell()).isEqualTo(77);
        assertThat(s.veraenderung7()).isEqualTo(-1.0);
        assertThat(s.veraenderung30()).isEqualTo(-3.0);
    }

    @Test
    void schlafUeberMitternachtSchnittUndStreuung() {
        assertThat(LebenRechnung.dauer(LocalTime.of(23, 30), LocalTime.of(7, 0))).isEqualTo(450);
        assertThat(LebenRechnung.dauer(LocalTime.of(1, 0), LocalTime.of(9, 0))).isEqualTo(480);
        List<Schlaf> l = List.of(new Schlaf(T.minusDays(1), LocalTime.of(23, 30), LocalTime.of(7, 0), 4),
                new Schlaf(T, LocalTime.of(0, 30), LocalTime.of(8, 0), null));
        assertThat(LebenRechnung.schlafSchnitt(l, T, 7)).contains(450);
        assertThat(LebenRechnung.streuung(l)).as("23:30 und 00:30 liegen eine Stunde auseinander").contains(30);
        assertThat(LebenRechnung.regelmaessigkeit(30)).isEqualTo("Regelmäßig");
        assertThat(LebenRechnung.streuung(List.of(l.get(0)))).isEmpty();
    }

    @Test
    void epleyVerlaufUndTrainingstage() {
        // Satz über dem Diagramm: 80 kg × 5 → etwa 93 kg für eine Wiederholung; vorher 70 kg × 5 → 81,7 kg; also +11,6 kg
        String satz = LebenRechnung.kraftSatz("Kniebeuge", List.of(new LebenRechnung.Punkt(T.minusDays(14), 70, 81.7),
                new LebenRechnung.Punkt(T, 80, 93.3)));
        assertThat(satz).startsWith("Kniebeuge: zuletzt bis 80,0 kg.").contains("etwa 93 kg").endsWith("+11,6 kg ▲");
        assertThat(LebenRechnung.kraftSatz("Kniebeuge", List.of())).isEmpty();
        assertThat(LebenRechnung.epley(100, 5)).isEqualTo(116.7);
        assertThat(LebenRechnung.epley(100, 1)).isEqualTo(100);
        List<Satz> s = List.of(new Satz(T.minusDays(7), "Kniebeuge", 80, 5, 3), new Satz(T.minusDays(7), "Kniebeuge", 85, 3, 1),
                new Satz(T, "Kniebeuge", 90, 2, 1), new Satz(T, "Bankdrücken", 60, 8, 3));
        assertThat(LebenRechnung.verlauf(s, "kniebeuge")).hasSize(2);
        assertThat(LebenRechnung.verlauf(s, "Kniebeuge").get(0).bestesKg()).isEqualTo(85);
        assertThat(LebenRechnung.uebungen(s)).startsWith("Kniebeuge");
        assertThat(LebenRechnung.tageJeWoche(s, T, 2).values()).containsExactly(1, 1);
    }

    @Test
    void finanzmonatMitWiederkehrendenUndSaldo() {
        List<Buchung> b = List.of(
                new Buchung(1L, LocalDate.of(2026, 10, 31), new BigDecimal("450.00"), false, "Miete", null, true),
                new Buchung(2L, LocalDate.of(2026, 11, 2), new BigDecimal("900.00"), true, "Job", null, false),
                new Buchung(3L, LocalDate.of(2026, 11, 5), new BigDecimal("23.45"), false, "Essen", "Mensa", false));
        LebenRechnung.Monat m = LebenRechnung.monat(b, YearMonth.of(2026, 11));
        assertThat(m.einnahmen()).isEqualByComparingTo("900.00");
        assertThat(m.ausgaben()).isEqualByComparingTo("473.45");
        assertThat(m.saldo()).isEqualByComparingTo("426.55");
        assertThat(m.buchungen().get(m.buchungen().size() - 1).datum()).as("31. Oktober wird im November zum 30.").isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(m.ausgabenJeRubrik()).containsKeys("Miete", "Essen");
        assertThat(LebenRechnung.monat(b, YearMonth.of(2026, 9)).buchungen()).isEmpty();
        assertThat(LebenRechnung.euro(new BigDecimal("-1234.5"), true)).isEqualTo("−1.234,50 €");
    }
}
