package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 8, Übersicht: eigene Grenzen (Zahnrad), einheitliche Sätze „Ø Wert Einheit Zeitraum, im Ziel / Ziel …“. Erfundene Werte. */
class Runde8UebersichtTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 20);

    private static LifestyleKennzahlen.Eingabe eingabe(LifestyleKennzahlen.Grenzen g, List<LebenRechnung.Schlaf> schlaf, List<Schritte.Tag> schritte,
                                                       List<LebenRechnung.Gewicht> gewichte, List<LebenRechnung.Buchung> buchungen) {
        return new LifestyleKennzahlen.Eingabe(T, gewichte, null, schlaf, List.of(), List.of(), buchungen, List.of(), null, schritte, null,
                List.of(), List.of(), g);
    }

    @Test
    void grenzenAlsTextUndZurueckUndPruefung() {
        LifestyleKennzahlen.Grenzen g = new LifestyleKennzahlen.Grenzen(6.5, 9, 10_000, LifestyleKennzahlen.Richtung.ABNEHMEN, 3, 15);
        assertThat(LifestyleKennzahlen.Grenzen.ausText(g.alsText())).isEqualTo(g);
        assertThat(LifestyleKennzahlen.Grenzen.ausText(null)).isEqualTo(LifestyleKennzahlen.Grenzen.STANDARD);
        assertThat(LifestyleKennzahlen.Grenzen.ausText("kaputt")).isEqualTo(LifestyleKennzahlen.Grenzen.STANDARD);
        assertThat(new LifestyleKennzahlen.Grenzen(9, 7, 7000, LifestyleKennzahlen.Richtung.HALTEN, 2, 10).fehler()).isPresent();
        assertThat(LifestyleKennzahlen.Grenzen.STANDARD.fehler()).isEmpty();
    }

    @Test
    void schlafUndSchritteNutzenDieEigenenGrenzenUndDasselbeMuster() {
        List<LebenRechnung.Schlaf> schlaf = List.of(new LebenRechnung.Schlaf(T.minusDays(1), LocalTime.of(23, 30), LocalTime.of(6, 0), null));
        List<Schritte.Tag> schritte = List.of(new Schritte.Tag(T, 8000), new Schritte.Tag(T.minusDays(1), 8000));
        // Standard: 6 h 30 min ist zu wenig, 8.000 Schritte genug
        List<LifestyleKennzahlen.Hinweis> standard = LifestyleKennzahlen.blick(eingabe(LifestyleKennzahlen.Grenzen.STANDARD, schlaf, schritte, List.of(), List.of()));
        assertThat(standard).extracting(LifestyleKennzahlen.Hinweis::text)
                .contains("Ø 6 h 30 min je Nacht, Ziel ab 7 h.", "Ø 8.000 Schritte am Tag, im Ziel.");
        assertThat(standard.get(0).art()).isEqualTo(LifestyleKennzahlen.Art.ACHTUNG);
        // eigene Grenzen: Schlaf ab 6 h gut, Schritte-Ziel 10.000
        LifestyleKennzahlen.Grenzen eigen = new LifestyleKennzahlen.Grenzen(6, 9, 10_000, LifestyleKennzahlen.Richtung.HALTEN, 2, 10);
        List<LifestyleKennzahlen.Hinweis> mitEigenen = LifestyleKennzahlen.blick(eingabe(eigen, schlaf, schritte, List.of(), List.of()));
        assertThat(mitEigenen).extracting(LifestyleKennzahlen.Hinweis::text)
                .contains("Ø 6 h 30 min je Nacht, im Ziel.", "Ø 8.000 Schritte am Tag, Ziel 10.000 Schritte.");
        // jeder Durchschnitt beginnt mit Ø
        assertThat(mitEigenen).extracting(LifestyleKennzahlen.Hinweis::text).filteredOn(t -> t.contains("am Tag") || t.contains("je Nacht"))
                .allSatisfy(t -> assertThat(t).startsWith("Ø "));
    }

    @Test
    void gewichtsrichtungOhneZielgewichtBewertetDieKachel() {
        List<LebenRechnung.Gewicht> g = List.of(new LebenRechnung.Gewicht(T.minusDays(1), 80), new LebenRechnung.Gewicht(T, 79.5));
        LifestyleKennzahlen.Grenzen ab = new LifestyleKennzahlen.Grenzen(7, 9, 7000, LifestyleKennzahlen.Richtung.ABNEHMEN, 2, 10);
        LifestyleKennzahlen.Grenzen zu = new LifestyleKennzahlen.Grenzen(7, 9, 7000, LifestyleKennzahlen.Richtung.ZUNEHMEN, 2, 10);
        assertThat(LifestyleKennzahlen.karten(eingabe(ab, List.of(), List.of(), g, List.of())).get(1).tendenz()).isEqualTo(LifestyleKennzahlen.Tendenz.GUT);
        assertThat(LifestyleKennzahlen.karten(eingabe(zu, List.of(), List.of(), g, List.of())).get(1).tendenz()).isEqualTo(LifestyleKennzahlen.Tendenz.SCHLECHT);
    }

    @Test
    void sparquoteNachEigenemZiel() {
        List<LebenRechnung.Buchung> b = List.of(new LebenRechnung.Buchung(1L, T.withDayOfMonth(2), new BigDecimal("1000"), true, "Job", null, false),
                new LebenRechnung.Buchung(2L, T.withDayOfMonth(3), new BigDecimal("950"), false, "Miete", null, false));
        LifestyleKennzahlen.Grenzen zehn = LifestyleKennzahlen.Grenzen.STANDARD;
        assertThat(LifestyleKennzahlen.blick(eingabe(zehn, List.of(), List.of(), List.of(), b)))
                .anySatisfy(h -> {
                    assertThat(h.text()).isEqualTo("5 % gespart diesen Monat, Ziel 10 %.");
                    assertThat(h.art()).isEqualTo(LifestyleKennzahlen.Art.INFO);
                });
    }
}
