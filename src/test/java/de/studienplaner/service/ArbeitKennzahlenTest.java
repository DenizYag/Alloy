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
        assertThat(blick).extracting(LifestyleKennzahlen.Hinweis::art)
                .containsExactly(LifestyleKennzahlen.Art.INFO, LifestyleKennzahlen.Art.GUT, LifestyleKennzahlen.Art.GUT);
    }

    @Test
    void einsaetzeKarteZeigtTrendZumVormonat() {
        var karten = BereichKennzahlen.arbeitKarten(eingabe(600, 300, 0, List.of(), Optional.empty()));
        assertThat(karten.get(0).wert()).isEqualTo("10 Std.");
        assertThat(karten.get(0).aenderung()).isEqualTo("▲ 5 Std. zum Vormonat");
        assertThat(BereichKennzahlen.arbeitKarten(eingabe(0, 120, 0, List.of(), Optional.empty())).get(0).aenderung()).startsWith("▼");
    }

    @Test
    void zusagenUndOffeneWerden() {
        var karten = BereichKennzahlen.arbeitKarten(eingabe(0, 0, null, List.of(zeile(BewerbungStatus.BEWORBEN, null),
                zeile(BewerbungStatus.ZUSAGE, null), zeile(BewerbungStatus.ZUSAGE, null)), Optional.empty()));
        assertThat(karten).filteredOn(k -> k.titel().equals("Bewerbungen offen")).extracting(LifestyleKennzahlen.Karte::wert).containsExactly("1");
        assertThat(karten).filteredOn(k -> k.titel().equals("Zusagen")).extracting(LifestyleKennzahlen.Karte::wert).containsExactly("2");
    }
}
