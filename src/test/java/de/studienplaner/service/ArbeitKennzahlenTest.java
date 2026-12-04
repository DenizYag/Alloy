package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15d: „Auf einen Blick“ und „Deine Werte“ der Arbeit-Übersicht (synthetische Werte). */
class ArbeitKennzahlenTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 12, 3);

    private static BereichKennzahlen.ArbeitEingabe eingabe(int monat, int vor, Integer saldo, List<BewerbungZeile> b,
                                                           Optional<KarriereRegeln.Fortschritt> ziel) {
        return new BereichKennzahlen.ArbeitEingabe(HEUTE, monat, vor, saldo, 2, b, ziel, List.of());
    }

    private static BewerbungZeile zeile(BewerbungStatus status, LocalDate frist) {
        return new BewerbungZeile(null, "Muster GmbH", "Stelle", status, null, null, frist, null, null, null, null);
    }

    @Test
    void leereEingabeHatKeinenHinweisUndFuenfWerte() {
        var e = eingabe(0, 0, null, List.of(), Optional.empty());
        assertThat(BereichKennzahlen.arbeitBlick(e)).isEmpty();
        assertThat(BereichKennzahlen.arbeitKarten(e)).hasSize(4); // ohne Stundenkonto keine Saldo-Karte
    }

    @Test
    void fristInSiebenTagenUndMinusSaldoSindAchtung() {
        var e = eingabe(0, 0, -720, List.of(zeile(BewerbungStatus.MERKLISTE, HEUTE.plusDays(2)), zeile(BewerbungStatus.BEWORBEN, HEUTE.plusDays(9))),
                Optional.empty());
        var blick = BereichKennzahlen.arbeitBlick(e);
        assertThat(blick).extracting(LifestyleKennzahlen.Hinweis::art).containsOnly(LifestyleKennzahlen.Art.ACHTUNG);
        assertThat(blick).extracting(LifestyleKennzahlen.Hinweis::text)
                .containsExactly("Bewerbungsfrist in 2 Tagen.", "Du liegst 12 Std. im Minus.");
    }

    @Test
    void plusSaldoMonatsvergleichUndErreichtesZiel() {
        var ziel = Optional.of(new KarriereRegeln.Fortschritt(new KarriereRegeln.Ziel(3, KarriereRegeln.Zeitraum.WOCHE), 3));
        var blick = BereichKennzahlen.arbeitBlick(eingabe(600, 300, 900, List.of(), ziel));
        // Runde 17: der Monatsvergleich steht nur noch als Kachel „Einsätze“ (nichts doppelt)
        assertThat(blick).extracting(LifestyleKennzahlen.Hinweis::art)
                .containsExactly(LifestyleKennzahlen.Art.INFO, LifestyleKennzahlen.Art.GUT);
    }

    @Test
    void einsaetzeKarteZeigtTrendZumVormonat() {
        var karten = BereichKennzahlen.arbeitKarten(eingabe(600, 300, 0, List.of(), Optional.empty()));
        assertThat(karten.get(0).wert()).isEqualTo("10 Std.");
        assertThat(karten.get(0).aenderung()).isEqualTo("▲ 5 Std. zum Vormonat");
        assertThat(BereichKennzahlen.arbeitKarten(eingabe(0, 120, 0, List.of(), Optional.empty())).get(0).aenderung()).startsWith("▼");
    }

    private static BereichKennzahlen.ArbeitEingabe mitZusatz(BereichKennzahlen.Zusatz z, List<BewerbungZeile> b) {
        return new BereichKennzahlen.ArbeitEingabe(HEUTE, 600, 300, 0, 2, b, Optional.empty(), List.of(), z);
    }

    private static BereichKennzahlen.Zusatz zusatz(Stammdaten.Beschaeftigung art, double monat, double vor, Double jahr, int wochenMin, double offen,
                                                   ArbeitsstundenEinsatz naechster) {
        var verlauf = List.of(new BereichKennzahlen.Monat(java.time.YearMonth.of(2026, 11), 300, vor), new BereichKennzahlen.Monat(java.time.YearMonth.of(2026, 12), 600, monat));
        return new BereichKennzahlen.Zusatz(art, monat, vor, jahr, 603, wochenMin, 14.0, offen, naechster, verlauf);
    }

    @Test
    void verdienstKartenMitTrendJahrLohnUndAuszahlung() {
        var z = zusatz(null, 500, 300, 4000.0, 600, 120, null);
        var karten = BereichKennzahlen.arbeitKarten(mitZusatz(z, List.of()));
        assertThat(karten).hasSize(8); // höchstens zwei Zeilen
        assertThat(karten).extracting(LifestyleKennzahlen.Karte::titel).contains("Verdienst im Dezember", "Verdienst 2026", "Ø Stunden pro Woche",
                "Ø Stundenlohn", "Offene Auszahlung");
        var verdienst = karten.get(1);
        assertThat(verdienst.aenderung()).startsWith("▲ ");
        assertThat(verdienst.tendenz()).isEqualTo(LifestyleKennzahlen.Tendenz.GUT);
        assertThat(karten.get(3).wert()).isEqualTo("10 Std."); // 600 Minuten pro Woche
        var minus = BereichKennzahlen.arbeitKarten(mitZusatz(zusatz(null, 100, 300, null, 0, 0, null), List.of()));
        assertThat(minus.get(1).aenderung()).startsWith("▼ ");
        assertThat(minus).extracting(LifestyleKennzahlen.Karte::titel).doesNotContain("Verdienst 2026", "Offene Auszahlung");
    }

    @Test
    void antwortQuoteZaehltNurAbgeschickte() {
        assertThat(BereichKennzahlen.antwortQuote(List.of(zeile(BewerbungStatus.MERKLISTE, null)))).isNull();
        assertThat(BereichKennzahlen.antwortQuote(List.of(zeile(BewerbungStatus.BEWORBEN, null), zeile(BewerbungStatus.ABSAGE, null),
                zeile(BewerbungStatus.GESPRAECH, null), zeile(BewerbungStatus.ZUSAGE, null), zeile(BewerbungStatus.MERKLISTE, null)))).isEqualTo(75);
        var karten = BereichKennzahlen.arbeitKarten(mitZusatz(zusatz(null, 0, 0, null, 0, 0, null),
                List.of(zeile(BewerbungStatus.BEWORBEN, null), zeile(BewerbungStatus.ABSAGE, null))));
        assertThat(karten).filteredOn(k -> k.titel().equals("Antwortquote")).extracting(LifestyleKennzahlen.Karte::wert).containsExactly("50 %");
    }

    @Test
    void minijobUeberDerMonatsgrenzeIstAchtungUndSonstBleibtRestZurJahresgrenze() {
        var ueber = BereichKennzahlen.arbeitBlick(mitZusatz(zusatz(Stammdaten.Beschaeftigung.MINIJOB, 700, 0, 3000.0, 0, 0, null), List.of()));
        assertThat(ueber.get(0).art()).isEqualTo(LifestyleKennzahlen.Art.ACHTUNG);
        assertThat(ueber.get(0).titel()).isEqualTo("Minijob");
        var drunter = BereichKennzahlen.arbeitBlick(mitZusatz(zusatz(Stammdaten.Beschaeftigung.MINIJOB, 500, 0, 3000.0, 0, 0, null), List.of()));
        assertThat(drunter).filteredOn(h -> h.titel().equals("Minijob")).extracting(LifestyleKennzahlen.Hinweis::art).containsExactly(LifestyleKennzahlen.Art.INFO);
        var jahr = BereichKennzahlen.arbeitBlick(mitZusatz(zusatz(Stammdaten.Beschaeftigung.MINIJOB, 500, 0, 8000.0, 0, 0, null), List.of()));
        assertThat(jahr.get(0).art()).isEqualTo(LifestyleKennzahlen.Art.ACHTUNG);
    }

    @Test
    void werkstudentUeberZwanzigStundenIstAchtungUndNaechsterEinsatzStehtDa() {
        var einsatz = new ArbeitsstundenEinsatz(HEUTE.plusDays(1), java.time.LocalTime.of(9, 0), java.time.LocalTime.of(13, 0), 240, "Muster-Job", 0);
        var zuViel = BereichKennzahlen.arbeitBlick(mitZusatz(zusatz(Stammdaten.Beschaeftigung.WERKSTUDENT, 0, 0, null, 21 * 60, 0, einsatz), List.of()));
        assertThat(zuViel.get(0).art()).isEqualTo(LifestyleKennzahlen.Art.ACHTUNG);
        assertThat(zuViel.get(0).text()).isEqualTo("Ø 21 Std., erlaubt sind 20.");
        assertThat(zuViel).extracting(LifestyleKennzahlen.Hinweis::text).contains("Fr. 04.12. Muster-Job.");
        var ok = BereichKennzahlen.arbeitBlick(mitZusatz(zusatz(Stammdaten.Beschaeftigung.WERKSTUDENT, 0, 0, null, 15 * 60, 0, null), List.of()));
        assertThat(ok.get(0).art()).isEqualTo(LifestyleKennzahlen.Art.INFO);
    }

    @Test
    void offeneAuszahlungUndBlickGrenze() {
        var e = mitZusatz(zusatz(null, 0, 0, null, 0, 80, null), List.of());
        var blick = BereichKennzahlen.arbeitBlick(e);
        // Runde 17: die offene Auszahlung ist ein Wert, kein Hinweis (vorher stand sie in beiden Abschnitten)
        assertThat(blick).extracting(LifestyleKennzahlen.Hinweis::titel).doesNotContain("Offene Auszahlung");
        assertThat(BereichKennzahlen.arbeitKarten(e)).extracting(LifestyleKennzahlen.Karte::titel).contains("Offene Auszahlung");
        assertThat(blick.size()).isLessThanOrEqualTo(6);
    }

    @Test
    void keineInfoStehtInBlickUndWertenZugleich() {
        var einsatz = new ArbeitsstundenEinsatz(HEUTE.plusDays(1), java.time.LocalTime.of(9, 0), java.time.LocalTime.of(13, 0), 240, "Muster-Job", 0);
        var z = zusatz(Stammdaten.Beschaeftigung.WERKSTUDENT, 500, 300, 4000.0, 21 * 60, 80, einsatz);
        var e = new BereichKennzahlen.ArbeitEingabe(HEUTE, 600, 300, -720, 2, List.of(zeile(BewerbungStatus.BEWORBEN, null)), Optional.empty(), List.of(), z);
        var oben = BereichKennzahlen.arbeitBlick(e).stream().map(LifestyleKennzahlen.Hinweis::titel).toList();
        var karten = BereichKennzahlen.arbeitKarten(e).stream().map(LifestyleKennzahlen.Karte::titel).toList();
        assertThat(oben).contains("Stundenkonto", "Ø Stunden pro Woche").doesNotContain("Einsätze", "Offene Auszahlung");
        assertThat(karten).doesNotContainAnyElementsOf(oben).hasSize(8);
    }

    @Test
    void verlaufBalkenSindRelativZumGroesstenMonat() {
        var balken = BereichKennzahlen.arbeitVerlauf(mitZusatz(zusatz(null, 500, 0, null, 0, 0, null), List.of()));
        assertThat(balken).extracting(BereichKennzahlen.VerlaufBalken::anteil).containsExactly(0.5, 1.0);
        assertThat(balken).extracting(BereichKennzahlen.VerlaufBalken::aktuell).containsExactly(false, true);
        assertThat(balken.get(0).brutto()).isEmpty(); // 0 Euro im Vormonat: nichts anzeigen
        assertThat(balken.get(1).monat()).isEqualTo("Dez");
        assertThat(BereichKennzahlen.arbeitVerlauf(eingabe(0, 0, null, List.of(), Optional.empty()))).isEmpty();
    }

    @Test
    void zusagenUndOffeneWerden() {
        var karten = BereichKennzahlen.arbeitKarten(eingabe(0, 0, null, List.of(zeile(BewerbungStatus.BEWORBEN, null),
                zeile(BewerbungStatus.ZUSAGE, null), zeile(BewerbungStatus.ZUSAGE, null)), Optional.empty()));
        assertThat(karten).filteredOn(k -> k.titel().equals("Bewerbungen offen")).extracting(LifestyleKennzahlen.Karte::wert).containsExactly("1");
        assertThat(karten).filteredOn(k -> k.titel().equals("Zusagen")).extracting(LifestyleKennzahlen.Karte::wert).containsExactly("2");
    }
}
