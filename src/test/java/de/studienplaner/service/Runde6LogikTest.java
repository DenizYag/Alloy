package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 6 im Lifestyle: reine Logik mit erfundenen Werten (heute 19.11.2026). */
class Runde6LogikTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 19);

    private static LifestyleKennzahlen.Eingabe mitGewicht(Double ziel, double... kg) {
        List<LebenRechnung.Gewicht> g = new ArrayList<>();
        for (int i = 0; i < kg.length; i++) {
            g.add(new LebenRechnung.Gewicht(T.minusDays(kg.length - 1 - i), kg[i]));
        }
        return new LifestyleKennzahlen.Eingabe(T, g, ziel, List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of());
    }

    @Test
    void kachelZeigtWertPfeilUndVeraenderungZumLetztenEintrag() {
        LifestyleKennzahlen.Karte abnehmen = LifestyleKennzahlen.karten(mitGewicht(100.0, 124, 123)).get(1);
        assertThat(abnehmen.wert()).isEqualTo("123,0 kg");
        assertThat(abnehmen.aenderung()).isEqualTo("▼ 1,0 kg");
        assertThat(abnehmen.tendenz()).as("näher am Ziel: gut").isEqualTo(LifestyleKennzahlen.Tendenz.GUT);
        assertThat(LifestyleKennzahlen.karten(mitGewicht(130.0, 124, 123)).get(1).tendenz()).as("weg vom Ziel: schlecht")
                .isEqualTo(LifestyleKennzahlen.Tendenz.SCHLECHT);
        assertThat(LifestyleKennzahlen.karten(mitGewicht(null, 124, 123)).get(1).tendenz()).as("ohne Ziel: neutral")
                .isEqualTo(LifestyleKennzahlen.Tendenz.NEUTRAL);
        assertThat(LifestyleKennzahlen.karten(mitGewicht(null, 80)).get(1).aenderung()).as("ein Eintrag: keine Veränderung").isNull();
        // jede Kachel hat einen Wert und eine Erklärung (für den Tooltip)
        assertThat(LifestyleKennzahlen.karten(mitGewicht(100.0, 124, 123))).allSatisfy(k -> {
            assertThat(k.wert()).isNotBlank();
            assertThat(k.erklaerung()).isNotBlank();
        });
    }

    @Test
    void schlafKachelGutWennNaeherAnSiebenBisNeunStunden() {
        List<LebenRechnung.Schlaf> schlaf = List.of(new LebenRechnung.Schlaf(T.minusDays(1), LocalTime.of(1, 0), LocalTime.of(6, 0), null),
                new LebenRechnung.Schlaf(T, LocalTime.of(23, 30), LocalTime.of(6, 30), null));
        LifestyleKennzahlen.Karte k = LifestyleKennzahlen.karten(new LifestyleKennzahlen.Eingabe(T, List.of(), null, schlaf, List.of(), List.of(),
                List.of(), List.of(), null, List.of())).get(4);
        assertThat(k.wert()).isEqualTo("7 h 00 min");
        assertThat(k.aenderung()).isEqualTo("▲ 2 h 00 min");
        assertThat(k.tendenz()).isEqualTo(LifestyleKennzahlen.Tendenz.GUT);
    }

    @Test
    void streckeAnEinemOrtIstKeineStrecke() {
        // erfundene Punkte: alle am selben Fleck (Laufband oder GPS ohne Empfang)
        List<double[]> fleck = List.of(new double[] {50.0, 8.0}, new double[] {50.00005, 8.00005}, new double[] {50.0, 8.0});
        assertThat(KartenRechnung.istStrecke(fleck)).isFalse();
        assertThat(KartenRechnung.istStrecke(LaufImport.ausText("0.00000,0.00000;0.00000,0.00000"))).isFalse();
        // eine Runde auf einer Laufbahn (etwa 170 × 80 m) ist eine Strecke; gezeigt höchstens mit Zoom 16
        List<double[]> bahn = List.of(new double[] {50.0, 8.0}, new double[] {50.0, 8.0024}, new double[] {50.0007, 8.0024},
                new double[] {50.0007, 8.0}, new double[] {50.0, 8.0});
        assertThat(KartenRechnung.istStrecke(bahn)).isTrue();
        assertThat(KartenRechnung.ausschnitt(bahn, 300, 170, 16).zoom()).isLessThanOrEqualTo(16);
    }

    @Test
    void gymVerbesserungIstMittelDerBestenSaetzeJeUebungUndDauerJeEinheit() {
        TrainingZeitraum.Abschnitt vorher = new TrainingZeitraum.Abschnitt(T.minusDays(13), T.minusDays(7), "", 0, 0, 0);
        TrainingZeitraum.Abschnitt jetzt = new TrainingZeitraum.Abschnitt(T.minusDays(6), T, "", 0, 0, 0);
        List<LebenRechnung.Satz> saetze = List.of(
                new LebenRechnung.Satz(T.minusDays(10), "Beispielbeuge", 100, 1, 1, 50),
                new LebenRechnung.Satz(T.minusDays(10), "Beispieldruecken", 50, 1, 1, null),
                new LebenRechnung.Satz(T.minusDays(2), "Beispielbeuge", 110, 1, 3, 60), // +10 %
                new LebenRechnung.Satz(T.minusDays(2), "Beispieldruecken", 50, 1, 2, null), // ±0 %
                new LebenRechnung.Satz(T.minusDays(1), "Beispielneu", 20, 1, 1, 70)); // nur jetzt: zählt nicht
        TrainingZeitraum.Verbesserung v = TrainingZeitraum.verbesserung(saetze, jetzt, vorher);
        assertThat(v.prozent()).isEqualTo(5.0);
        assertThat(v.jeUebung()).containsEntry("Beispielbeuge", 10).containsEntry("Beispieldruecken", 0).doesNotContainKey("Beispielneu");
        assertThat(TrainingZeitraum.verbesserung(saetze, jetzt, new TrainingZeitraum.Abschnitt(T.minusDays(40), T.minusDays(30), "", 0, 0, 0))
                .prozent()).as("keine gemeinsame Übung").isNull();
        assertThat(TrainingZeitraum.dauerJeEinheit(saetze, jetzt)).contains(65); // (60 + 70) ÷ 2
        assertThat(TrainingZeitraum.dauerJeEinheit(List.of(new LebenRechnung.Satz(T, "Beispielbeuge", 100, 1, 1)), jetzt)).isEmpty();
    }

    @Test
    void genauereKategorieRegelSchlaegtAllgemeinere() {
        String text = "Kartenzahlung BEISPIELMARKT NORD 4711 Filiale Wochenmarkt";
        String l2 = FinanzKategorien.regelSchluessel(text, FinanzKategorien.EMPFAENGER).orElseThrow();
        String l3 = FinanzKategorien.regelSchluessel(text, FinanzKategorien.MIT_ZWECK).orElseThrow();
        String l4 = FinanzKategorien.regelSchluessel(text, FinanzKategorien.GENAU).orElseThrow();
        assertThat(l2).isEqualTo("beispielmarkt nord");
        assertThat(l3).startsWith("#beispielmarkt nord|");
        assertThat(l4).startsWith("=").doesNotContain("4711");
        java.util.Map<String, String> regeln = new java.util.HashMap<>(java.util.Map.of("beispielmarkt", "Allgemein", l2, "Lebensmittel"));
        assertThat(FinanzKategorien.treffer(text, regeln)).get().extracting(FinanzKategorien.Treffer::stufe).isEqualTo(FinanzKategorien.EMPFAENGER);
        regeln.put(l3, "Markt");
        assertThat(FinanzKategorien.vorschlag(text, regeln)).contains("Markt");
        regeln.put(l4, "Genau");
        assertThat(FinanzKategorien.vorschlag(text, regeln)).contains("Genau");
        assertThat(FinanzKategorien.vorschlag("Kartenzahlung BEISPIELMARKT NORD 4712 Filiale Wochenmarkt", regeln)).as("nur Nummern anders").contains("Genau");
        assertThat(FinanzKategorien.vorschlag("Kartenzahlung BEISPIELMARKT NORD Getraenke", regeln)).as("anderer Zweck: Empfänger-Regel")
                .contains("Lebensmittel");
        assertThat(FinanzKategorien.vorschlag("Kartenzahlung BEISPIELMARKT SUED", regeln)).as("nur ähnlich: Stufe 1").contains("Lebensmittel");
    }

    @Test
    void jedeKorrekturWirdEineStufeGenauer() {
        String text = "Lastschrift Beispielmarkt Nord Wocheneinkauf 0815";
        java.util.Map<String, String> regeln = new java.util.HashMap<>();
        assertThat(FinanzKategorien.neueStufe(text, regeln, "Lebensmittel")).as("erstes Lernen: Empfänger").isEqualTo(FinanzKategorien.EMPFAENGER);
        regeln.put(FinanzKategorien.regelSchluessel(text, FinanzKategorien.EMPFAENGER).orElseThrow(), "Lebensmittel");
        assertThat(FinanzKategorien.neueStufe(text, regeln, "Lebensmittel")).as("bestätigt: gleiche Stufe").isEqualTo(FinanzKategorien.EMPFAENGER);
        assertThat(FinanzKategorien.neueStufe(text, regeln, "Haushalt")).as("Korrektur: genauer").isEqualTo(FinanzKategorien.MIT_ZWECK);
        regeln.put(FinanzKategorien.regelSchluessel(text, FinanzKategorien.MIT_ZWECK).orElseThrow(), "Haushalt");
        assertThat(FinanzKategorien.neueStufe(text, regeln, "Geschenke")).isEqualTo(FinanzKategorien.GENAU);
        // ohne Zweck gibt es Stufe 3 nicht: gleich genau dieser Text
        java.util.Map<String, String> ohne = java.util.Map.of("beispielmarkt nord", "Lebensmittel");
        assertThat(FinanzKategorien.neueStufe("Lastschrift Beispielmarkt Nord", ohne, "Haushalt")).isEqualTo(FinanzKategorien.GENAU);
        // Runde 7: Farben jetzt aus der Reihenfolge der Kategorien (30 Farben, keine doppelt); der Name zählt ohne Leerzeichen und Groß/klein
        java.util.Map<String, Integer> farben = FinanzKategorien.farben(List.of("Lebensmittel"), List.of());
        assertThat(FinanzKategorien.farbe(farben, "Lebensmittel")).isEqualTo(FinanzKategorien.farbe(farben, " lebensmittel ")).isZero();
    }

    @Test
    void werOhneRechtsformResteUndPayPal() {
        assertThat(FinanzMuster.wer("PayPal (Europe) S.a r.l. et Cie, S.C.A. 1234567890 PP.1234.PP")).isEqualTo("PayPal");
        assertThat(FinanzMuster.wer("PayPal (Europe) S.a r.l. et Cie, S.C.A. Ihr Einkauf bei Beispielshop")).isEqualTo("Beispielshop");
        assertThat(FinanzMuster.zweck("Kartenzahlung Beispielbaeckerei Hamburg Kartennr 1234 Referenz ABC123 Brötchen")).isEqualTo("Brötchen");
    }

    private static LebenRechnung.Buchung b(LocalDate d, String betrag, boolean ein, String text) {
        return new LebenRechnung.Buchung(null, d, new BigDecimal(betrag), ein, "Sonstiges", text, false);
    }

    @Test
    void wiederkehrendMitSchwankendemBetragVerschobenemDatumUndSeltenenRhythmen() {
        LocalDate heute = LocalDate.of(2026, 11, 19);
        List<LebenRechnung.Buchung> alle = List.of(
                // Strom: Betrag schwankt um bis zu 10 %, Datum um ein paar Tage
                b(LocalDate.of(2026, 8, 1), "50.00", false, "Lastschrift Beispielstrom Abschlag"),
                b(LocalDate.of(2026, 9, 4), "55.00", false, "Lastschrift Beispielstrom Abschlag"),
                b(LocalDate.of(2026, 9, 30), "47.00", false, "Lastschrift Beispielstrom Abschlag"),
                b(LocalDate.of(2026, 11, 2), "52.00", false, "Lastschrift Beispielstrom Abschlag"),
                // Autoversicherung alle drei Monate, zwei Zahlungen reichen
                b(LocalDate.of(2026, 5, 15), "120.00", false, "Lastschrift Beispielversicherung Kfz"),
                b(LocalDate.of(2026, 8, 18), "126.00", false, "Lastschrift Beispielversicherung Kfz"),
                // Rundfunk halbjährlich, Verein jährlich
                b(LocalDate.of(2026, 1, 15), "110.00", false, "Lastschrift Beispielrundfunk Beitrag"),
                b(LocalDate.of(2026, 7, 15), "110.00", false, "Lastschrift Beispielrundfunk Beitrag"),
                b(LocalDate.of(2025, 12, 1), "60.00", false, "Lastschrift Beispielverein Jahresbeitrag"),
                b(LocalDate.of(2026, 11, 28), "60.00", false, "Lastschrift Beispielverein Jahresbeitrag"));
        List<FinanzMuster.Wiederkehrend> w = FinanzMuster.wiederkehrend(alle, heute);
        assertThat(w).extracting(FinanzMuster.Wiederkehrend::name, FinanzMuster.Wiederkehrend::rhythmus).contains(
                org.assertj.core.groups.Tuple.tuple("Beispielstrom Abschlag", FinanzMuster.Rhythmus.MONATLICH),
                org.assertj.core.groups.Tuple.tuple("Beispielversicherung Kfz", FinanzMuster.Rhythmus.VIERTELJAEHRLICH),
                org.assertj.core.groups.Tuple.tuple("Beispielrundfunk Beitrag", FinanzMuster.Rhythmus.HALBJAEHRLICH),
                org.assertj.core.groups.Tuple.tuple("Beispielverein Jahresbeitrag", FinanzMuster.Rhythmus.JAEHRLICH));
        assertThat(w).filteredOn(x -> x.name().equals("Beispielversicherung Kfz")).singleElement().satisfies(x -> {
            assertThat(x.betrag()).as("Betrag ist der Durchschnitt").isEqualByComparingTo("123.00");
            assertThat(x.naechste()).as("18.11. ist vorbei: die nächste im Februar").isEqualTo(LocalDate.of(2027, 2, 18));
        });
        // zu viel Schwankung: kein Abo
        assertThat(FinanzMuster.wiederkehrend(List.of(b(LocalDate.of(2026, 8, 1), "20", false, "Kartenzahlung Beispielmarkt"),
                b(LocalDate.of(2026, 9, 1), "60", false, "Kartenzahlung Beispielmarkt"), b(LocalDate.of(2026, 10, 1), "35", false,
                        "Kartenzahlung Beispielmarkt")), heute)).isEmpty();
    }

    @Test
    void prognoseRechnetFesteZahlungenInIhremMonatUndDenRestAlsSchnitt() {
        List<LebenRechnung.Buchung> alle = new ArrayList<>();
        for (int m = 8; m <= 11; m++) {
            alle.add(b(LocalDate.of(2026, m, 1), "1000.00", true, "Gutschrift Beispielfirma Lohn"));
            alle.add(b(LocalDate.of(2026, m, 3), "400.00", false, "Dauerauftrag Beispielvermieter Miete"));
        }
        alle.add(b(LocalDate.of(2026, 9, 10), "100.00", false, "Kartenzahlung Beispielladen"));
        alle.add(b(LocalDate.of(2026, 10, 10), "200.00", false, "Kartenzahlung Beispielladen Nord"));
        alle.add(b(LocalDate.of(2026, 8, 20), "90.00", false, "Lastschrift Beispielversicherung Kfz"));
        alle.add(b(LocalDate.of(2026, 11, 18), "90.00", false, "Lastschrift Beispielversicherung Kfz"));
        FinanzMuster.Bilanz bilanz = FinanzMuster.bilanz(alle, java.time.YearMonth.of(2026, 11), 12, 6);
        assertThat(bilanz.rechenweg()).hasSize(6);
        FinanzMuster.Prognosemonat dez = bilanz.rechenweg().get(0);
        assertThat(dez.festEin()).isEqualByComparingTo("1000");
        assertThat(dez.festAus()).isEqualByComparingTo("400");
        // veränderlich: Schnitt der übrigen Buchungen aus Aug, Sep, Okt = (0 − 100 − 200) ÷ 3
        assertThat(dez.variabel()).isEqualByComparingTo("-100");
        assertThat(dez.saldo()).isEqualByComparingTo("500");
        // die Versicherung kommt im Februar (alle drei Monate) dazu, sonst nicht
        assertThat(bilanz.rechenweg()).filteredOn(p -> p.monat().equals(java.time.YearMonth.of(2027, 2))).singleElement()
                .satisfies(p -> assertThat(p.festAus()).isEqualByComparingTo("490"));
        assertThat(bilanz.rechenweg()).filteredOn(p -> p.monat().equals(java.time.YearMonth.of(2027, 1))).singleElement()
                .satisfies(p -> assertThat(p.festAus()).isEqualByComparingTo("400"));
        FinanzMuster.Prognosemonat letzter = bilanz.rechenweg().get(5);
        assertThat(letzter.summe()).isEqualByComparingTo(bilanz.verlauf().get(bilanz.verlauf().size() - 1).summe().add(new BigDecimal("2820"))); // 500 + 500 + 410 + 500 + 500 + 410
    }

    @Test
    void kreditEmpfehlungAusDemSchnittMinusPuffer() {
        List<FinanzPrognose.Kredit> kredite = List.of(new FinanzPrognose.Kredit("Beispielkredit", 6000, 5, 200));
        FinanzMuster.Schnitt schnitt = new FinanzMuster.Schnitt(new BigDecimal("1500"), new BigDecimal("1200"), new BigDecimal("300"), 3);
        KreditEmpfehlung.Ergebnis e = KreditEmpfehlung.rechnen(schnitt, kredite).orElseThrow();
        assertThat(e.puffer()).isEqualTo(150.0); // 10 % von 1.500
        assertThat(e.betrag()).isEqualTo(150.0); // 300 − 150, auf 10 € abgerundet
        assertThat(e.monateFrueher()).isPositive();
        assertThat(e.zinsenGespart()).isPositive();
        assertThat(KreditEmpfehlung.satz(e, T, null)).startsWith("Du könntest etwa 150,00 € im Monat zusätzlich tilgen.");
        // kleiner Überschuss: der Puffer (mindestens 50 €) bleibt, nichts frei
        KreditEmpfehlung.Ergebnis knapp = KreditEmpfehlung.rechnen(new FinanzMuster.Schnitt(new BigDecimal("300"), new BigDecimal("260"),
                new BigDecimal("40"), 2), kredite).orElseThrow();
        assertThat(knapp.betrag()).isZero();
        assertThat(knapp.mit()).isNull();
        assertThat(KreditEmpfehlung.satz(knapp, T, null)).startsWith("Nach deinen Kontodaten bleibt im Monat nichts übrig");
        assertThat(KreditEmpfehlung.rechnen(new FinanzMuster.Schnitt(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0), kredite)).isEmpty();
    }

    @Test
    void aehnlichMeintDieStreckeNichtDieZeit() {
        assertThat(LaufRechnung.aehnlichText()).contains("20 %").contains("4 bis 6 km").contains("Zeit spielt dafür keine Rolle");
    }

    @Test
    void aufEinenBlickJederSatzKurzGenugFuerZweiZeilen() {
        List<LebenRechnung.Gewicht> g = List.of(new LebenRechnung.Gewicht(T.minusDays(20), 123.4), new LebenRechnung.Gewicht(T.minusDays(10), 123.3),
                new LebenRechnung.Gewicht(T, 123.2));
        List<LebenRechnung.Schlaf> schlaf = List.of(new LebenRechnung.Schlaf(T.minusDays(1), LocalTime.of(2, 0), LocalTime.of(6, 10), 2));
        List<Schritte.Tag> schritte = List.of(new Schritte.Tag(T, 2477), new Schritte.Tag(T.minusDays(1), 2477));
        List<LaufRechnung.Lauf> laeufe = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            laeufe.add(new LaufRechnung.Lauf(T.minusDays(3 + i * 7L), 5.0, 1500 + i * 30));
        }
        List<LebenRechnung.Buchung> buchungen = List.of(
                new LebenRechnung.Buchung(1L, T.withDayOfMonth(2), new BigDecimal("1200"), true, "Job", null, false),
                new LebenRechnung.Buchung(2L, T.withDayOfMonth(3), new BigDecimal("1500"), false, "Miete", null, false),
                new LebenRechnung.Buchung(3L, T.minusMonths(1).withDayOfMonth(3), new BigDecimal("1234.56"), false, "Miete", null, false),
                new LebenRechnung.Buchung(4L, T.minusMonths(2).withDayOfMonth(3), new BigDecimal("1234.56"), false, "Miete", null, false));
        List<Ernaehrung.Tag> essen = List.of(new Ernaehrung.Tag(T, 2600, 0, 0, 0), new Ernaehrung.Tag(T.minusDays(1), 2500, 0, 0, 0),
                new Ernaehrung.Tag(T.minusDays(2), 2700, 0, 0, 0));
        LifestyleKennzahlen.Eingabe e = new LifestyleKennzahlen.Eingabe(T, g, 80.0, schlaf, List.of(), laeufe, buchungen, essen, 1830, schritte,
                null, List.of(new FinanzPrognose.Kredit("Beispielkredit", 12_345.67, 6.5, 234.56)), List.of());
        List<String> saetze = LifestyleKennzahlen.hinweise(e);
        assertThat(saetze).hasSizeGreaterThanOrEqualTo(6);
        assertThat(saetze).allSatisfy(s -> assertThat(s.length()).as(s).isLessThanOrEqualTo(LifestyleKennzahlen.BLICK_MAX));
        assertThat(saetze).contains("Ø 2.477 Schritte am Tag, Ziel 7.000 Schritte."); // Runde 8: ein Muster für alle Sätze
    }
}
