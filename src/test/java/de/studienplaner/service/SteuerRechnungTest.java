package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Runde 8: Steuerwerte und die Rechnung der Seite Steuern, nur erfundene Zahlen (keine echten Daten). */
class SteuerRechnungTest {

    private static Stammdaten person(Stammdaten.Studienart art, Stammdaten.Beschaeftigung job, Double brutto, Double kmArbeit, Integer homeoffice) {
        return new Stammdaten(LocalDate.of(2000, 1, 1), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG, true, 1,
                Stammdaten.Krankenversicherung.STUDENTISCH, "Beispielkasse", 1.0, null, true, Stammdaten.Studium.VOLLZEIT, art, job, brutto,
                "Beispielstadt", 10.0, kmArbeit, Stammdaten.Verkehrsmittel.OEPNV, 3, 2, homeoffice, 300.0, false);
    }

    private static SteuerRechnung.Zuordnung ausgabe(String text, String betrag, SteuerRechnung.Posten p) {
        return new SteuerRechnung.Zuordnung(new LebenRechnung.Buchung(1L, LocalDate.of(2026, 5, 1), new BigDecimal(betrag), false, "Sonstiges", text,
                false), p, false);
    }

    @Test
    void tarifNachParagraf32aFuer2025Und2026() {
        SteuerWerte.Werte w25 = SteuerWerte.fuer(2025);
        SteuerWerte.Werte w26 = SteuerWerte.fuer(2026);
        assertThat(SteuerWerte.einkommensteuer(12_096, w25, false)).isZero();
        assertThat(SteuerWerte.einkommensteuer(20_000, w25, false)).isEqualTo(1_639);
        assertThat(SteuerWerte.einkommensteuer(20_000, w26, false)).isEqualTo(1_570);
        assertThat(SteuerWerte.einkommensteuer(12_348, w26, false)).isZero();
        assertThat(SteuerWerte.einkommensteuer(100_000, w26, false)).isEqualTo(Math.floor(0.42 * 100_000 - 11_135.63));
        assertThat(SteuerWerte.einkommensteuer(40_000, w26, true)).isEqualTo(2 * SteuerWerte.einkommensteuer(20_000, w26, false));
        // stetig an den Zonengrenzen (weniger als 1 € Sprung)
        assertThat(SteuerWerte.einkommensteuer(17_799, w26, false)).isCloseTo(SteuerWerte.einkommensteuer(17_800, w26, false), within(1.0));
        assertThat(SteuerWerte.einkommensteuer(69_878, w26, false)).isCloseTo(SteuerWerte.einkommensteuer(69_879, w26, false), within(1.0));
        assertThat(SteuerWerte.fuer(2027).geschaetzt()).isTrue();
        assertThat(SteuerWerte.fuer(2026).geschaetzt()).isFalse();
    }

    @Test
    void entfernungspauschale2025GestaffeltUnd2026AbDemErstenKilometer() {
        assertThat(SteuerRechnung.entfernung(30.7, SteuerWerte.fuer(2025))).isCloseTo(20 * 0.30 + 10 * 0.38, within(1e-9));
        assertThat(SteuerRechnung.entfernung(30.7, SteuerWerte.fuer(2026))).isCloseTo(30 * 0.38, within(1e-9));
        assertThat(SteuerWerte.kirchensteuerSatz(Stammdaten.Bundesland.BAYERN, SteuerWerte.fuer(2026))).isEqualTo(0.08);
        assertThat(SteuerWerte.kirchensteuerSatz(Stammdaten.Bundesland.HAMBURG, SteuerWerte.fuer(2026))).isEqualTo(0.09);
    }

    @Test
    void stichwoerterUndGelerntesGehenVor() {
        assertThat(SteuerRechnung.vorschlag("Kartenzahlung Beispiel Buchhandlung Lehrbuch")).hasValue(SteuerRechnung.Posten.FACHLITERATUR);
        assertThat(SteuerRechnung.vorschlag("Spende an Beispielverein")).hasValue(SteuerRechnung.Posten.SPENDEN);
        assertThat(SteuerRechnung.vorschlag("Supermarkt Beispiel")).isEmpty();
        LebenRechnung.Buchung b = new LebenRechnung.Buchung(1L, LocalDate.of(2026, 1, 2), new BigDecimal("50"), false, "Sonstiges",
                "Lastschrift Beispielladen GmbH", false);
        assertThat(SteuerRechnung.zuordnen(b, Map.of())).isEmpty();
        assertThat(SteuerRechnung.zuordnen(b, Map.of(FinanzMuster.schluessel("Lastschrift Beispielladen GmbH"), SteuerRechnung.Posten.ARBEITSMITTEL)))
                .hasValueSatisfying(z -> {
                    assertThat(z.posten()).isEqualTo(SteuerRechnung.Posten.ARBEITSMITTEL);
                    assertThat(z.gelernt()).isTrue();
                });
    }

    @Test
    void werkstudentImZweitstudiumMitFahrtenHomeofficeUndBelegen() {
        Stammdaten s = person(Stammdaten.Studienart.ZWEIT, Stammdaten.Beschaeftigung.WERKSTUDENT, 18_000.0, 15.0, 1);
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, s, List.of(ausgabe("Laptop Beispiel", "700", SteuerRechnung.Posten.ARBEITSMITTEL),
                ausgabe("Lehrbuch Beispiel", "100", SteuerRechnung.Posten.FACHLITERATUR)));
        // Arbeit: 15 km × 0,38 × (2 − 1) × 46; Uni: 10 km × 0,38 × 3 × 28; Homeoffice 46 × 6; Kontoführung 16; Studium 2 × 300 (Zweitstudium: alles WK)
        double erwartet = 15 * 0.38 * 46 + 10 * 0.38 * 84 + 46 * 6 + 16 + 600 + 700 + 100;
        assertThat(e.werbungskosten()).isCloseTo(erwartet, within(0.02));
        assertThat(e.mehrAbzug()).isCloseTo(erwartet - 1_230, within(0.02));
        assertThat(e.erstattung()).hasValueSatisfying(x -> assertThat(x).isPositive());
        assertThat(e.liste()).anySatisfy(u -> assertThat(u.wo()).contains("Wege zwischen Wohnung"));
        assertThat(e.hinweise()).noneMatch(h -> h.contains("Minijob"));
    }

    @Test
    void erststudiumOhneJobGehtInDieSonderausgabenMitHoechstbetrag() {
        Stammdaten s = person(Stammdaten.Studienart.ERST, Stammdaten.Beschaeftigung.KEINE, null, null, null);
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, s, List.of(ausgabe("Laptop Beispiel", "7000", SteuerRechnung.Posten.ARBEITSMITTEL)));
        assertThat(e.werbungskosten()).isZero();
        assertThat(e.sonderausgaben()).isEqualTo(6_000);
        assertThat(e.erstattung()).as("ohne Bruttoeinkommen keine Erstattung").isEmpty();
        assertThat(e.fehlt().get(0)).contains("Bruttoeinkommen");
        assertThat(e.hinweise()).anyMatch(h -> h.contains("höchstens 6.000,00 €")).anyMatch(h -> h.contains("kein Verlustvortrag"));
    }

    @Test
    void minijobUndHaushaltsnaheDienste() {
        Stammdaten s = person(Stammdaten.Studienart.ERST, Stammdaten.Beschaeftigung.MINIJOB, 6_000.0, 5.0, 0);
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, s, List.of(ausgabe("Putzhilfe Beispiel", "500", SteuerRechnung.Posten.HAUSHALTSNAH)));
        assertThat(e.ermaessigung()).isEqualTo(100);
        assertThat(e.hinweise()).anyMatch(h -> h.contains("Minijob"));
        assertThat(e.erstattung()).as("ohne Steuer keine Ermäßigung").hasValue(0.0);
    }

    @Test
    void stammdatenAlsTexteUndZurueckUndPruefung() {
        Stammdaten s = person(Stammdaten.Studienart.ZWEIT, Stammdaten.Beschaeftigung.WERKSTUDENT, 18_000.0, 15.0, 1);
        assertThat(Stammdaten.ausTexten(s.alsTexte())).isEqualTo(s);
        assertThat(Stammdaten.ausTexten(Map.of())).isEqualTo(Stammdaten.LEER);
        assertThat(Stammdaten.ausTexten(Map.of("KINDER", "viele", "BUNDESLAND", "MARS")).kinder()).isNull();
        assertThat(s.alter(LocalDate.of(2026, 11, 20))).hasValue(26);
        assertThat(s.fehler(LocalDate.of(2026, 11, 20))).isEmpty();
        Stammdaten falsch = new Stammdaten(null, null, null, null, null, 7, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, 1, 2, null, null);
        assertThat(falsch.fehler(LocalDate.of(2026, 11, 20))).hasValueSatisfying(f -> assertThat(f).contains("Steuerklasse"));
    }
}
