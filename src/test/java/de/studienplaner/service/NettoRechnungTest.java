package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Runde 9: Mindestlohn und Minijob-Grenze je Jahr, Netto-Schätzung je Beschäftigung (erfundene Personen und Beträge). */
class NettoRechnungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 21);

    private static Stammdaten person(Stammdaten.Beschaeftigung art, Integer klasse) {
        return new Stammdaten(LocalDate.of(1996, 5, 1), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG, false, klasse,
                Stammdaten.Krankenversicherung.GESETZLICH, "Beispielkasse", null, null, true, Stammdaten.Studium.VOLLZEIT, Stammdaten.Studienart.ERST,
                art, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void minijobGrenzeFolgtDemMindestlohn() {
        assertThat(SteuerWerte.minijobGrenze(12.82)).isEqualTo(556);
        assertThat(SteuerWerte.minijobGrenze(13.90)).isEqualTo(603);
        assertThat(SteuerWerte.minijobGrenze(14.60)).isEqualTo(633);
        assertThat(SteuerWerte.fuer(2026).minijobGrenze()).isEqualTo(603);
        SteuerWerte.Werte w2027 = SteuerWerte.fuer(2027);
        assertThat(w2027.mindestlohn()).isEqualTo(14.60);
        assertThat(w2027.minijobGrenze()).isEqualTo(633);
        assertThat(w2027.geschaetzt()).as("der Tarif 2027 ist noch nicht geprüft").isTrue();
        assertThat(SteuerWerte.fehlendText(2027)).hasValue("Werte für 2027 fehlen, gerechnet mit 2026.");
        assertThat(SteuerWerte.fehlendText(2026)).isEmpty();
        assertThat(SteuerWerte.sozial(2027).zusatz()).isEqualTo(2.9);
        assertThat(SteuerWerte.sozial(2028).geschaetzt()).isTrue();
        assertThat(SteuerWerte.mindestlohnFehltText(2027)).isEmpty();
        assertThat(JobGrenzen.hinweise(Stammdaten.Beschaeftigung.MINIJOB, 2028, null, null, null)).containsExactly("Werte für 2028 fehlen, gerechnet mit 2027.");
    }

    @Test
    void minijobNurRentenbeitrag() {
        NettoRechnung.Netto n = NettoRechnung.jahr(6_000, person(Stammdaten.Beschaeftigung.MINIJOB, 1), 2026, HEUTE);
        assertThat(n.rv()).isCloseTo(216, within(0.01)); // 3,6 % von 500 € × 12
        assertThat(n.lohnsteuer()).isZero();
        assertThat(n.netto()).isCloseTo(5_784, within(0.01));
    }

    @Test
    void werkstudentNurRenteUndLohnsteuer() {
        NettoRechnung.Netto n = NettoRechnung.jahr(14_400, person(Stammdaten.Beschaeftigung.WERKSTUDENT, 1), 2026, HEUTE);
        // Runde 10 (Anforderung geändert, fachliche Korrektur): auch Werkstudenten haben in der Rente den Übergangsbereich bis 2.000 €
        double rv = 2000.0 / (2000 - 603) * (1200 - 603) * 0.093 * 12;
        assertThat(n.rv()).isCloseTo(rv, within(0.05));
        assertThat(n.kv() + n.pv() + n.av()).isZero();
        assertThat(n.lohnsteuer()).as("unter dem Grundfreibetrag").isZero();
        assertThat(n.netto()).isCloseTo(14_400 - rv, within(0.05));
    }

    @Test
    void uebergangsbereichKleinererArbeitnehmeranteil() {
        NettoRechnung.Netto n = NettoRechnung.jahr(18_000, person(Stammdaten.Beschaeftigung.TEILZEIT, 1), 2026, HEUTE);
        // 2.000 ÷ 1.397 × (1.500 − 603) = 1.284,18 € Basis; Rente 9,3 % davon
        assertThat(n.rv() / 12).isCloseTo(119.43, within(0.01));
        assertThat(n.hinweise()).anyMatch(h -> h.startsWith("Übergangsbereich"));
    }

    @Test
    void vollzeitVolleBeitraegeUndLohnsteuerKlasseEins() {
        NettoRechnung.Netto n = NettoRechnung.jahr(36_000, person(Stammdaten.Beschaeftigung.VOLLZEIT, 1), 2026, HEUTE);
        assertThat(n.rv()).isCloseTo(3_348, within(0.01));
        assertThat(n.kv()).isCloseTo(3_150, within(0.01)); // (14,6 + 2,9) ÷ 2 %
        assertThat(n.pv()).isCloseTo(864, within(0.01)); // 1,8 % + 0,6 % kinderlos
        assertThat(n.av()).isCloseTo(468, within(0.01));
        // zvE = 36.000 − 1.230 − 36 − Vorsorgepauschale (3.348 + 3.042 + 864 + 468) = 27.012 → Tarif 2026
        assertThat(n.lohnsteuer()).isEqualTo(SteuerWerte.einkommensteuer(27_012, SteuerWerte.fuer(2026), false));
        assertThat(n.lohnsteuer()).isBetween(3_300.0, 3_500.0);
        assertThat(n.grob()).isFalse();
        assertThat(NettoRechnung.jahr(36_000, person(Stammdaten.Beschaeftigung.VOLLZEIT, 6), 2026, HEUTE).grob()).isTrue();
        assertThat(NettoRechnung.jahr(36_000, person(Stammdaten.Beschaeftigung.VOLLZEIT, 6), 2026, HEUTE).lohnsteuer()).isGreaterThan(n.lohnsteuer());
    }

    private static SteuerRechnung.Zuordnung z(String text, String betrag) {
        LebenRechnung.Buchung b = new LebenRechnung.Buchung(1L, LocalDate.of(2026, 3, 1), new java.math.BigDecimal(betrag), false, "Sonstiges", text, false);
        return new SteuerRechnung.Zuordnung(b, SteuerRechnung.vorschlag(text).orElseThrow(), false);
    }

    /** G1: Handy und Internet 20 % (höchstens 240 € im Jahr); Bus und Bahn nur, soweit sie die Entfernungspauschale übersteigen. */
    @Test
    void neuePostenRechnenNachIhrerRegel() {
        Stammdaten s = new Stammdaten(LocalDate.of(1996, 5, 1), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG, false, 1,
                Stammdaten.Krankenversicherung.GESETZLICH, null, null, null, true, Stammdaten.Studium.KEINES, null, Stammdaten.Beschaeftigung.VOLLZEIT,
                40_000.0, null, null, 5.0, Stammdaten.Verkehrsmittel.OEPNV, null, 5, 0, null, null);
        java.util.List<SteuerRechnung.Zuordnung> a = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            a.add(z("Lastschrift Vodafone Beispiel Mobilfunk", "150"));
            a.add(z("Deutschlandticket Beispielverkehr", "58"));
        }
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, s, a);
        assertThat(e.zeilen()).anySatisfy(x -> {
            assertThat(x.posten()).isEqualTo(SteuerRechnung.Posten.TELEFON);
            assertThat(x.betrag()).isEqualTo(240.0);
        });
        // Pauschale: 5 km × 0,38 € × 5 Tage × 46 Wochen = 437 €; Tickets 696 € → 259 € darüber
        assertThat(e.zeilen()).anySatisfy(x -> {
            assertThat(x.posten()).isEqualTo(SteuerRechnung.Posten.OEPNV);
            assertThat(x.betrag()).isEqualTo(259.0);
        });
        assertThat(SteuerRechnung.Posten.TELEFON.grund()).contains("20 %");
    }
}
