package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 7: reine Logik (nur erfundene Werte). */
class Runde7LogikTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 20);

    private static LebenRechnung.Buchung b(LocalDate d, String betrag) {
        return new LebenRechnung.Buchung(null, d, new BigDecimal(betrag), false, "Sonstiges", "Beispielladen", false);
    }

    @Test
    void zeitraeumeNurMitEintraegen() {
        List<Zeitraeume.Zeitraum> wahl = Zeitraeume.mitDaten(List.of(LocalDate.of(2025, 3, 28), LocalDate.of(2026, 11, 14), LocalDate.of(2026, 5, 1)), T);
        assertThat(wahl).extracting(Zeitraeume.Zeitraum::text).containsExactly("Letzte 3 Monate", "Letzte 12 Monate", "2026", "2025", "Alles");
        assertThat(Zeitraeume.vorauswahl(wahl).text()).isEqualTo("Letzte 12 Monate");
        // alles in den letzten 3 Monaten: „Letzte 12 Monate“ zeigte dasselbe und fällt weg
        assertThat(Zeitraeume.mitDaten(List.of(LocalDate.of(2026, 11, 1)), T)).extracting(Zeitraeume.Zeitraum::text)
                .containsExactly("Letzte 3 Monate", "2026", "Alles");
        // nur Altes: keine „Letzte …“
        assertThat(Zeitraeume.mitDaten(List.of(LocalDate.of(2024, 5, 1)), T)).extracting(Zeitraeume.Zeitraum::text).containsExactly("2024", "Alles");
        assertThat(Zeitraeume.mitDaten(List.of(), T)).isEmpty();
    }

    @Test
    void pfeileSpringenNurInMonateMitBuchungen() {
        List<LebenRechnung.Buchung> alle = List.of(b(LocalDate.of(2026, 5, 3), "-5"), b(LocalDate.of(2026, 10, 3), "-5"));
        YearMonth okt = YearMonth.of(2026, 10);
        assertThat(FinanzMuster.naechsterMitBuchungen(FinanzMuster.Spanne.MONAT, okt, -1, alle)).contains(YearMonth.of(2026, 5));
        assertThat(FinanzMuster.naechsterMitBuchungen(FinanzMuster.Spanne.MONAT, okt, 1, alle)).isEmpty();
        assertThat(FinanzMuster.naechsterMitBuchungen(FinanzMuster.Spanne.MONAT, YearMonth.of(2026, 5), -1, alle)).isEmpty();
        assertThat(FinanzMuster.naechsterMitBuchungen(FinanzMuster.Spanne.QUARTAL, okt, -1, alle)).contains(YearMonth.of(2026, 4));
        assertThat(FinanzMuster.naechsterMitBuchungen(FinanzMuster.Spanne.JAHR, okt, -1, alle)).isEmpty();
    }

    private static LebenRechnung.Buchung fix(long id, LocalDate d, String betrag, String text, String buendel) {
        return new LebenRechnung.Buchung(id, d, new BigDecimal(betrag), false, "Sonstiges", text, false, true, buendel,
                buendel == null ? null : "MONATLICH");
    }

    @Test
    void fixPostenBuendelUndVorschlaege() {
        // drei Beispielladen-Zahlungen: zwei um 25 € (ein Posten), eine um 60 €; dazu ein Beispielstrom am ähnlichen Tag
        List<LebenRechnung.Buchung> alle = List.of(
                fix(1, LocalDate.of(2026, 9, 3), "25.00", "Lastschrift Beispielladen", null),
                fix(2, LocalDate.of(2026, 10, 4), "27.00", "Lastschrift Beispielladen", null),
                fix(3, LocalDate.of(2026, 10, 20), "60.00", "Lastschrift Beispielladen", null),
                fix(4, LocalDate.of(2026, 10, 5), "15.00", "Lastschrift Beispielstrom", null));
        List<FinanzFix.Posten> posten = FinanzFix.posten(alle);
        assertThat(posten).extracting(FinanzFix.Posten::anzahl).containsExactly(1, 2, 1); // 60, Ø 26, 15
        assertThat(posten.get(1).betrag()).isEqualByComparingTo("26.00");
        assertThat(posten.get(1).tag()).isEqualTo(4);
        List<FinanzFix.Vorschlag> v = FinanzFix.vorschlaege(posten, 5);
        assertThat(v).first().satisfies(x -> {
            assertThat(x.grund()).isEqualTo("ähnlicher Tag");
            assertThat(x.posten()).extracting(FinanzFix.Posten::betrag).containsExactlyInAnyOrder(new BigDecimal("26.00"), new BigDecimal("15.00"));
        });
        // Bündel: Betrag ist die Summe der Posten, „(2)“ zählt die Posten
        List<LebenRechnung.Buchung> gebuendelt = List.of(
                fix(1, LocalDate.of(2026, 9, 3), "25.00", "Lastschrift Beispielladen", "Katzenfutter"),
                fix(2, LocalDate.of(2026, 10, 4), "27.00", "Lastschrift Beispielladen", "Katzenfutter"),
                fix(4, LocalDate.of(2026, 10, 5), "15.00", "Lastschrift Beispielstrom", "Katzenfutter"));
        FinanzFix.Buendel b = FinanzFix.buendel(gebuendelt).getFirst();
        assertThat(b.anzeige()).isEqualTo("Katzenfutter"); // Runde 9: die Zahl steht in der Marke
        assertThat(b.marke()).isEqualTo("Bündel · 2 Posten");
        assertThat(b.betrag()).isEqualByComparingTo("41.00");
        assertThat(b.rhythmus()).isEqualTo(FinanzMuster.Rhythmus.MONATLICH);
        assertThat(FinanzFix.nameFehler(" ")).contains("Gib dem Bündel einen Namen.");
        assertThat(FinanzFix.nameFehler("Katzenfutter")).isEmpty();
        // ein neuer Import mit gleichem Empfänger und ähnlichem Betrag übernimmt Haken und Bündel
        assertThat(FinanzFix.vorbild("Lastschrift Beispielladen", new BigDecimal("26.50"), false, gebuendelt)).hasValueSatisfying(x ->
                assertThat(x.buendel()).isEqualTo("Katzenfutter"));
        assertThat(FinanzFix.vorbild("Lastschrift Beispielladen", new BigDecimal("90.00"), false, gebuendelt)).isEmpty();
    }

    @Test
    void prognoseGenauigkeitNachgerechnet() {
        // jeden Monat 1.000 € Lohn und 900 € Miete, dazu einzelne Ausgaben, die schwanken: die Prognose trifft nie ganz
        List<LebenRechnung.Buchung> alle = new java.util.ArrayList<>();
        int[] extra = {50, 150, 100, 200, 100, 50, 150};
        for (int i = 0; i < extra.length; i++) {
            YearMonth m = YearMonth.of(2026, 4 + i);
            alle.add(new LebenRechnung.Buchung(null, m.atDay(1), new BigDecimal("1000"), true, "Job", "Beispielfirma Lohn", false));
            alle.add(new LebenRechnung.Buchung(null, m.atDay(2), new BigDecimal("900"), false, "Miete", "Beispielvermieter", false));
            alle.add(b(m.atDay(15), String.valueOf(extra[i])));
        }
        FinanzMuster.Genauigkeit g = FinanzMuster.genauigkeit(alle, YearMonth.of(2026, 11), 6).orElseThrow();
        assertThat(g.monate()).isBetween(2, 6);
        assertThat(g.abweichung()).isPositive().isLessThan(new BigDecimal("150"));
        // ohne Geschichte: nichts zu sagen
        assertThat(FinanzMuster.genauigkeit(alle.subList(0, 3), YearMonth.of(2026, 5), 6)).isEmpty();
    }

    @Test
    void groessteAusgabenOhneFixUndOhneWiederkehrende() {
        List<LebenRechnung.Buchung> alle = new java.util.ArrayList<>();
        for (int m = 7; m <= 11; m++) {
            alle.add(new LebenRechnung.Buchung(null, LocalDate.of(2026, m, 1), new BigDecimal("500"), false, "Miete", "Lastschrift Beispielvermieter", false));
        }
        alle.add(fix(9, LocalDate.of(2026, 11, 2), "300.00", "Lastschrift Beispielversicherung", null));
        alle.add(b(LocalDate.of(2026, 11, 10), "80"));
        assertThat(FinanzMuster.groessteAusgaben(alle, T, 30, 5)).extracting(FinanzMuster.Empfaenger::name).containsExactly("Beispielladen");
    }

    @Test
    void jedeKategorieEigeneFarbeUndNeueVerschiebenNichts() {
        List<String> eigene = new java.util.ArrayList<>();
        for (int i = 0; i < 23; i++) {
            eigene.add("Beispielkategorie " + i);
        }
        java.util.Map<String, Integer> farben = FinanzKategorien.farben(LebenService.STANDARD_KATEGORIEN, eigene);
        assertThat(farben).hasSize(30);
        assertThat(new java.util.HashSet<>(farben.values())).as("30 Kategorien, 30 verschiedene Farben").hasSize(30);
        // eine neue Kategorie ändert keine vorhandene Farbe; doppelte Nennung zählt einmal
        java.util.Map<String, Integer> klein = FinanzKategorien.farben(List.of("Miete", "Essen"), List.of("Essen", "Katzenfutter"));
        assertThat(klein).containsExactly(java.util.Map.entry("miete", 0), java.util.Map.entry("essen", 1), java.util.Map.entry("katzenfutter", 2));
        assertThat(FinanzKategorien.farbe(klein, "Neu getippt")).isEqualTo(3);
    }

    @Test
    void kreditSaetzeNennenMonatUndGewaehltenKredit() {
        List<FinanzPrognose.Kredit> kredite = List.of(new FinanzPrognose.Kredit("Beispielkredit", 6000, 5, 200));
        KreditEmpfehlung.Ergebnis e = KreditEmpfehlung.rechnen(new FinanzMuster.Schnitt(new BigDecimal("1500"), new BigDecimal("1200"),
                new BigDecimal("300"), 3), kredite).orElseThrow();
        String monat = FinanzPrognose.monatText(T, e.mit().monate());
        assertThat(KreditEmpfehlung.satz(e, T, "Beispielkredit")).startsWith("„Beispielkredit“: Du könntest etwa 150,00 € im Monat zusätzlich tilgen.")
                .contains("Schuldenfrei im " + monat);
        assertThat(KreditEmpfehlung.rechenweg(e)).hasLineCount(3);
        FinanzPrognose.Gesamt ohne = FinanzPrognose.tilgen(kredite, 0);
        FinanzPrognose.Gesamt mit = FinanzPrognose.tilgen(kredite, 200);
        assertThat(FinanzPrognose.extraSatz(ohne, mit, 200, T)).contains("schuldenfrei (" + FinanzPrognose.monatText(T, mit.monate()) + ")");
    }
}
