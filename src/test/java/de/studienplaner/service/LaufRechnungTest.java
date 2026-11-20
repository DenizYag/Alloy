package de.studienplaner.service;

import de.studienplaner.service.LaufRechnung.Lauf;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Läufe (keine echten Daten). Heute ist der 13.11.2026. */
class LaufRechnungTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Test
    void tempoUndUmrechnungAufFuenfKilometer() {
        Lauf fuenf = new Lauf(T, 5, 1500); // 25:00
        assertThat(LaufRechnung.tempo(fuenf)).isEqualTo(300);
        assertThat(LaufRechnung.aufFuenfKm(fuenf)).isEqualTo(1500);
        // 10 km in 52:00: 3120 × 0,5^1,06 = 1496 s: der längere Lauf ist auf 5 km gerechnet gleich gut, obwohl sein Tempo langsamer ist
        Lauf zehn = new Lauf(T, 10, 3120);
        assertThat(LaufRechnung.tempo(zehn)).isEqualTo(312);
        assertThat(LaufRechnung.aufFuenfKm(zehn)).isEqualTo(1496);
        assertThat(LaufRechnung.tempoText(330)).isEqualTo("5:30 min/km");
        assertThat(LaufRechnung.zeitText(3725)).isEqualTo("1:02:05");
        assertThat(LaufRechnung.zeitLesen("27:30")).contains(1650);
        assertThat(LaufRechnung.zeitLesen("1:02:05")).contains(3725);
        assertThat(LaufRechnung.zeitLesen("45")).contains(2700);
        assertThat(LaufRechnung.zeitLesen("27:75")).isEmpty();
        assertThat(LaufRechnung.zeitLesen("abc")).isEmpty();
    }

    @Test
    void unmoeglichesIstEinFehlerUngewoehnlichesEinHinweis() {
        assertThat(LaufRechnung.fehler(5, 500)).as("1:40 min/km").isPresent();
        assertThat(LaufRechnung.fehler(0.1, 600)).isPresent();
        assertThat(LaufRechnung.fehler(5, 0)).isPresent();
        assertThat(LaufRechnung.fehler(5, 1500)).isEmpty();
        List<Lauf> l = List.of(new Lauf(T.minusDays(6), 5, 1500), new Lauf(T.minusDays(3), 5, 1520));
        assertThat(LaufRechnung.hinweis(l, new Lauf(T, 5, 1000))).isPresent();
        assertThat(LaufRechnung.hinweis(l, new Lauf(T, 5, 1480))).isEmpty();
        assertThat(LaufRechnung.hinweis(List.of(), new Lauf(T, 5, 1000))).as("ohne frühere Läufe kein Hinweis").isEmpty();
    }

    @Test
    void vergleichMitDemLetztenAehnlichenLaufUndBestleistung() {
        List<Lauf> l = List.of(new Lauf(T.minusDays(20), 5, 1560), new Lauf(T.minusDays(10), 10, 3300), new Lauf(T.minusDays(5), 5.5, 1700));
        LaufRechnung.Vergleich v = LaufRechnung.vergleich(l, new Lauf(T, 5, 1500));
        assertThat(v.mit()).as("5,5 km ist ähnlich (10 %), 10 km nicht").isEqualTo(T.minusDays(5));
        assertThat(v.tempoUnterschied()).isEqualTo(300 - 309);
        assertThat(v.bestleistung()).isTrue();
        assertThat(LaufRechnung.vergleichText(v)).isEqualTo("▲ 9 s/km schneller als am 08.11. · Bestleistung");
        LaufRechnung.Vergleich langsamer = LaufRechnung.vergleich(l, new Lauf(T, 5, 1700));
        assertThat(LaufRechnung.vergleichText(langsamer)).startsWith("▼ 31 s/km langsamer");
        assertThat(LaufRechnung.vergleich(List.of(), new Lauf(T, 5, 1500))).isEqualTo(new LaufRechnung.Vergleich(null, 0, false));
        assertThat(LaufRechnung.vergleichText(LaufRechnung.vergleich(l, new Lauf(T, 21, 7600)))).as("kein ähnlich langer Lauf").isEqualTo("–");
    }

    @Test
    void entwicklungVergleichtVierWochenMitDenVierDavor() {
        List<Lauf> l = List.of(new Lauf(T.minusDays(50), 5, 1620), new Lauf(T.minusDays(40), 5, 1600), new Lauf(T.minusDays(20), 5, 1540),
                new Lauf(T.minusDays(6), 5, 1500), new Lauf(T, 10, 3120));
        LaufRechnung.Entwicklung e = LaufRechnung.entwicklung(l, T);
        assertThat(e.mittelVorher()).isEqualTo(1610);
        assertThat(e.mittelJetzt()).isEqualTo(1512); // (1540 + 1500 + 1496) ÷ 3
        assertThat(e.richtung()).isEqualTo(LaufRechnung.Richtung.SCHNELLER);
        assertThat(e.sekJeWoche()).as("die Ausgleichsgerade fällt").isNegative();
        assertThat(e.kmJetzt()).isEqualTo(20.0);
        assertThat(e.laeufeVorher()).isEqualTo(2);
        assertThat(LaufRechnung.entwicklungText(e)).isEqualTo("Du wirst schneller: 1:38 min weniger auf 5 km als in den 4 Wochen davor.");
        assertThat(LaufRechnung.entwicklung(List.of(l.get(4)), T).richtung()).isEqualTo(LaufRechnung.Richtung.UNKLAR);
        // weniger als 1 % Unterschied zählt als gleich
        List<Lauf> gleich = List.of(new Lauf(T.minusDays(40), 5, 1500), new Lauf(T.minusDays(5), 5, 1505));
        assertThat(LaufRechnung.entwicklung(gleich, T).richtung()).isEqualTo(LaufRechnung.Richtung.GLEICH);
        assertThat(LaufRechnung.entwicklung(gleich, T).sekJeWoche()).as("unter drei Läufen keine Gerade").isNull();
    }

    @Test
    void bestesTempoJeKlasseUndKilometerJeWoche() {
        List<Lauf> l = List.of(new Lauf(T.minusDays(8), 3, 870), new Lauf(T.minusDays(7), 5, 1500), new Lauf(T, 5, 1450), new Lauf(T, 12, 4000));
        assertThat(LaufRechnung.bestesTempo(l).get(LaufRechnung.Klasse.MITTEL).sekunden()).isEqualTo(1450);
        assertThat(LaufRechnung.bestesTempo(l)).containsKeys(LaufRechnung.Klasse.KURZ, LaufRechnung.Klasse.LANG).doesNotContainKey(LaufRechnung.Klasse.SEHR_LANG);
        assertThat(LaufRechnung.kmJeWoche(l, T, 2).values()).containsExactly(8.0, 17.0);
    }

    @Test
    void keinTrendJeWocheAusLaeufenWenigerTageAuseinander() {
        // wie im Prüftest: drei Läufe an drei Tagen hintereinander ergaben „567 s schneller je Woche“
        java.time.LocalDate t = java.time.LocalDate.of(2026, 11, 18);
        List<LaufRechnung.Lauf> l = List.of(new LaufRechnung.Lauf(t.minusDays(2), 4, 27 * 60), new LaufRechnung.Lauf(t.minusDays(1), 5, 33 * 60),
                new LaufRechnung.Lauf(t, 7, 45 * 60));
        assertThat(LaufRechnung.entwicklung(l, t).sekJeWoche()).isNull();
    }
}
