package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Körper, Ernährung, Schritte und Übersicht mit erfundenen Werten (nie echte Daten). */
class KoerperErnaehrungSchritteTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Test
    void koerperfettNavyKatchMcArdleUndBausteineDesGesamtumsatzes() {
        // 180 cm, Bauch 85, Hals 38 → 86,010·log10(18,50) − 70,041·log10(70,87) + 36,76 ≈ 16,2 %
        assertThat(KoerperRechner.navy(LebenRechnung.Geschlecht.MAENNLICH, 180, 85.0, 38.0, null)).contains(16.2);
        assertThat(KoerperRechner.navy(LebenRechnung.Geschlecht.WEIBLICH, 170, 75.0, 33.0, null)).as("Frauen brauchen die Hüfte").isEmpty();
        KoerperRechner.Ergebnis e = KoerperRechner.rechnen(
                new KoerperRechner.Angaben(80, 180, 30, LebenRechnung.Geschlecht.MAENNLICH, null, 85.0, 38.0, null),
                new KoerperRechner.Bewegung(KoerperRechner.Alltag.SITZEND, 8000, 180, 90));
        assertThat(e.koerperfett()).isEqualTo(16.2);
        assertThat(e.fettfrei()).isEqualTo(67.0);
        assertThat(e.ffmi()).isEqualTo(20.7);
        assertThat(e.grundumsatz()).isEqualTo(1817); // 370 + 21,6 × 67,0
        assertThat(e.alltag()).isEqualTo(363);       // 1817 × 1,2 − 1817
        assertThat(e.schritte()).isEqualTo(200);     // (8000 − 3000) × 0,0005 × 80
        assertThat(e.training()).isEqualTo(324);     // (180 × 7 + 90 × 11,2) ÷ 7
        assertThat(e.gesamt()).isEqualTo(2704);
        assertThat(e.einstufung()).isEqualTo("Fit");
    }

    @Test
    void hoherBmiMitVielMuskelnWirdNichtAlsAdipositasEingestuft() {
        // erfundener muskulöser Mensch: 110 kg, 185 cm (BMI 32,1), 15 % Körperfett
        KoerperRechner.Ergebnis e = KoerperRechner.rechnen(
                new KoerperRechner.Angaben(110, 185, 28, LebenRechnung.Geschlecht.MAENNLICH, 15.0, null, null, null),
                new KoerperRechner.Bewegung(KoerperRechner.Alltag.GEMISCHT, 0, 0, 0));
        assertThat(e.bmi()).isGreaterThan(30);
        assertThat(e.einstufung()).isEqualTo("Fit").doesNotContain("Adipositas");
        assertThat(e.bmiHinweis()).contains("Muskelmasse");
        assertThat(e.grundumsatzFormel()).startsWith("Katch-McArdle");
        // ohne Körperfett bleibt es beim BMI, mit Hinweis aufs Maßband
        KoerperRechner.Ergebnis ohne = KoerperRechner.rechnen(
                new KoerperRechner.Angaben(110, 185, 28, LebenRechnung.Geschlecht.MAENNLICH, null, null, null, null),
                new KoerperRechner.Bewegung(KoerperRechner.Alltag.GEMISCHT, 0, 0, 0));
        assertThat(ohne.einstufung()).endsWith("(nur BMI)");
        assertThat(ohne.bmiHinweis()).contains("Bauch und Hals");
    }

    @Test
    void vorschlagDerBewegungAusDenDaten() {
        List<LebenRechnung.Satz> saetze = List.of(new LebenRechnung.Satz(T.minusDays(1), "Kniebeuge", 80, 5, 3),
                new LebenRechnung.Satz(T.minusDays(1), "Rudern", 50, 8, 3), new LebenRechnung.Satz(T.minusDays(8), "Kniebeuge", 80, 5, 3));
        List<LaufRechnung.Lauf> laeufe = List.of(new LaufRechnung.Lauf(T.minusDays(2), 5, 1800), new LaufRechnung.Lauf(T.minusDays(40), 5, 1800));
        List<Schritte.Tag> schritte = List.of(new Schritte.Tag(T, 6000), new Schritte.Tag(T.minusDays(1), 10000));
        KoerperRechner.Bewegung b = KoerperRechner.vorschlag(KoerperRechner.Alltag.SITZEND, saetze, laeufe, schritte, T);
        assertThat(b.kraftMinutenJeWoche()).isEqualTo(30);  // 2 Tage × 60 ÷ 4 Wochen
        assertThat(b.cardioMinutenJeWoche()).isEqualTo(8);  // 30 Minuten ÷ 4 (der alte Lauf zählt nicht)
        assertThat(b.schritteJeTag()).isEqualTo(8000);
    }

    @Test
    void ernaehrungTageZielVorlagenUndFehler() {
        List<Ernaehrung.Eintrag> e = List.of(new Ernaehrung.Eintrag(1L, T, "Haferflocken", 380, 13.0, 60.0, 7.0),
                new Ernaehrung.Eintrag(2L, T, "Beispielsalat", 450, null, null, null),
                new Ernaehrung.Eintrag(3L, T.minusDays(1), "haferflocken ", 400, 14.0, 62.0, 7.0));
        assertThat(Ernaehrung.tage(e)).extracting(Ernaehrung.Tag::kcal).containsExactly(400, 830);
        assertThat(Ernaehrung.tage(e).get(1).eiweiss()).isEqualTo(13.0);
        assertThat(Ernaehrung.tagesziel(2500, Ernaehrung.Ziel.ABNEHMEN, 0.5)).isEqualTo(1950); // 0,5 × 7700 ÷ 7 = 550
        assertThat(Ernaehrung.tagesziel(2500, Ernaehrung.Ziel.HALTEN, 0.5)).isEqualTo(2500);
        assertThat(Ernaehrung.tagesziel(2500, Ernaehrung.Ziel.ZUNEHMEN, 0.25)).isEqualTo(2775);
        assertThat(Ernaehrung.vorlagen(e, 5).get(0)).extracting(Ernaehrung.Vorlage::anzahl, Ernaehrung.Vorlage::kcal).containsExactly(2, 380);
        assertThat(Ernaehrung.fehler("Apfel", 20000)).isPresent();
        assertThat(Ernaehrung.fehler(" ", 100)).isPresent();
        assertThat(Ernaehrung.zielHinweis(Ernaehrung.Ziel.ABNEHMEN, 1.5, 80, 1700)).isPresent();
        assertThat(Ernaehrung.ausText(Ernaehrung.alsText(Ernaehrung.Ziel.ZUNEHMEN, 0.25))).hasValueSatisfying(z -> {
            assertThat(z.getKey()).isEqualTo(Ernaehrung.Ziel.ZUNEHMEN);
            assertThat(z.getValue()).isEqualTo(0.25);
        });
    }

    @Test
    void appleHealthNimmtJeTagDieQuelleMitDenMeistenSchritten() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE HealthData [<!ELEMENT HealthData ANY>]>
                <HealthData locale="de_DE">
                 <Record type="HKQuantityTypeIdentifierStepCount" sourceName="Beispiel-Telefon" unit="count" startDate="2026-11-12 08:00:00 +0100" value="3000"/>
                 <Record type="HKQuantityTypeIdentifierStepCount" sourceName="Beispiel-Telefon" unit="count" startDate="2026-11-12 18:00:00 +0100" value="2000"/>
                 <Record type="HKQuantityTypeIdentifierStepCount" sourceName="Beispiel-Uhr" unit="count" startDate="2026-11-12 08:00:00 +0100" value="5500"/>
                 <Record type="HKQuantityTypeIdentifierBodyMass" sourceName="Beispiel-Waage" unit="kg" startDate="2026-11-12 07:00:00 +0100" value="80"/>
                 <Record type="HKQuantityTypeIdentifierStepCount" sourceName="Beispiel-Telefon" unit="count" startDate="2026-11-13 09:00:00 +0100" value="4200"/>
                </HealthData>
                """;
        List<Schritte.Tag> tage = Schritte.appleHealth(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        assertThat(tage).containsExactly(new Schritte.Tag(T.minusDays(1), 5500), new Schritte.Tag(T, 4200));
        assertThatThrownBy(() -> Schritte.appleHealth(new ByteArrayInputStream("kein xml <".getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Schritte.fehler(200_000)).isPresent();
        assertThat(Schritte.schnitt(tage, T, 7)).isEqualTo(4850);
    }

    @Test
    void uebersichtKartenUndPrognoseZumZielgewicht() {
        // erfundener Verlauf: −0,5 kg je Woche über 4 Wochen, Ziel 70 kg
        List<LebenRechnung.Gewicht> gewichte = List.of(new LebenRechnung.Gewicht(T.minusDays(28), 77), new LebenRechnung.Gewicht(T.minusDays(21), 76.5),
                new LebenRechnung.Gewicht(T.minusDays(14), 76), new LebenRechnung.Gewicht(T.minusDays(7), 75.5), new LebenRechnung.Gewicht(T, 75));
        assertThat(LifestyleKennzahlen.trendJeWoche(gewichte, T)).hasValueSatisfying(w -> assertThat(w).isCloseTo(-0.5, org.assertj.core.data.Offset.offset(0.001)));
        List<LebenRechnung.Schlaf> schlaf = List.of(new LebenRechnung.Schlaf(T.minusDays(1), LocalTime.of(0, 30), LocalTime.of(6, 30), 2),
                new LebenRechnung.Schlaf(T.minusDays(2), LocalTime.of(1, 0), LocalTime.of(7, 0), 4));
        LifestyleKennzahlen.Eingabe e = new LifestyleKennzahlen.Eingabe(T, gewichte, 70.0, schlaf, List.of(), List.of(), List.of(),
                List.of(new Ernaehrung.Tag(T, 2600, 0, 0, 0), new Ernaehrung.Tag(T.minusDays(1), 2500, 0, 0, 0), new Ernaehrung.Tag(T.minusDays(2), 2700, 0, 0, 0)),
                2000, List.of());
        List<LifestyleKennzahlen.Karte> karten = LifestyleKennzahlen.karten(e);
        // seit Runde 2 (18.11.2026): acht Karten in vier Spalten
        assertThat(karten).extracting(LifestyleKennzahlen.Karte::titel).containsExactly("Sport", "Gewicht", "Ernährung", "Körper", "Schlaf", "Finanzen",
                "Kredite", "Vermögen");
        assertThat(karten.get(1).wert()).isEqualTo("75,0 kg");
        assertThat(karten.get(1).erklaerung()).contains("Noch 5,0 kg bis zum Ziel"); // Runde 6: Erklärung nur im Tooltip
        assertThat(karten.get(1).aenderung()).isEqualTo("▼ 0,5 kg");
        assertThat(karten.get(1).tendenz()).isEqualTo(LifestyleKennzahlen.Tendenz.GUT);
        assertThat(karten.get(4).erklaerung()).contains("Qualität 3,0 ★");
        assertThat(karten.get(2).wert()).isEqualTo("2600 kcal");
        List<String> h = LifestyleKennzahlen.hinweise(e);
        assertThat(h).anyMatch(t -> t.contains("Ziel 70,0 kg etwa im Januar 2027")); // 5 kg ÷ 0,5 = 10 Wochen
        assertThat(h).anyMatch(t -> t.contains("2600 kcal") && t.contains("Ziel 2000 kcal"));
        assertThat(h).anyMatch(t -> t.contains("6 h 00 min"));
    }

    @Test
    void prognoseSchonMitDreiWertenUndAuchMitWertenNachHeute() {
        // wie im Prüftest: Gewicht für die nächsten Tage eingetragen (nach heute), nur wenige Werte
        List<LebenRechnung.Gewicht> g = List.of(new LebenRechnung.Gewicht(T.plusDays(1), 80), new LebenRechnung.Gewicht(T.plusDays(4), 79.6),
                new LebenRechnung.Gewicht(T.plusDays(7), 79.2));
        assertThat(LifestyleKennzahlen.trendJeWoche(g, T)).hasValueSatisfying(w -> assertThat(w).isCloseTo(-0.93, org.assertj.core.data.Offset.offset(0.01)));
        LifestyleKennzahlen.Eingabe e = new LifestyleKennzahlen.Eingabe(T, g, 75.0, List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of(),
                null, List.of(new FinanzPrognose.Kredit("Beispielkredit", 1200, 0, 100)),
                List.of(new FinanzPrognose.Sparplan("Beispieldepot", null, 1000, 0, 50)));
        assertThat(LifestyleKennzahlen.hinweise(e)).anyMatch(t -> t.contains("Ziel 75,0 kg etwa im"))
                .anyMatch(t -> t.contains("Schuldenfrei in 1 Jahr"));
        assertThat(LifestyleKennzahlen.karten(e).get(7).erklaerung()).contains("eingezahlt 7.000,00 €"); // 1.000 + 50 × 120
    }

    @Test
    void ernaehrungAusAppleHealthUndAusEinerCsvEinerKalorienApp() {
        String xml = "<HealthData>"
                + "<Record type=\"HKQuantityTypeIdentifierDietaryEnergyConsumed\" sourceName=\"Beispiel-App\" unit=\"kcal\" startDate=\"2026-11-12 08:00:00 +0100\" value=\"500\"/>"
                + "<Record type=\"HKQuantityTypeIdentifierDietaryEnergyConsumed\" sourceName=\"Beispiel-App\" unit=\"kcal\" startDate=\"2026-11-12 13:00:00 +0100\" value=\"900\"/>"
                + "<Record type=\"HKQuantityTypeIdentifierDietaryProtein\" sourceName=\"Beispiel-App\" unit=\"g\" startDate=\"2026-11-12 13:00:00 +0100\" value=\"40\"/>"
                + "<Record type=\"HKQuantityTypeIdentifierDietaryEnergyConsumed\" sourceName=\"Andere-App\" unit=\"kJ\" startDate=\"2026-11-12 13:00:00 +0100\" value=\"418.4\"/>"
                + "<Record type=\"HKQuantityTypeIdentifierStepCount\" sourceName=\"Beispiel-App\" startDate=\"2026-11-12 13:00:00 +0100\" value=\"9999\"/>"
                + "</HealthData>";
        java.util.List<Ernaehrung.Eintrag> apple = ErnaehrungImport.appleHealth(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        assertThat(apple).singleElement().satisfies(e -> {
            assertThat(e.kcal()).isEqualTo(1400);
            assertThat(e.eiweiss()).isEqualTo(40.0);
            assertThat(e.name()).isEqualTo(ErnaehrungImport.APPLE_NAME);
        });
        String csv = String.join("\n", "Date,Meal,Calories,Fat,Carbohydrates,Protein", "2026-11-12,Breakfast,420,10,60,20",
                "2026-11-12,Lunch,\"1,050\",30,100,45", "kaputt,x,y,,,");
        java.util.List<Ernaehrung.Eintrag> mfp = ErnaehrungImport.csv(csv);
        assertThat(mfp).extracting(Ernaehrung.Eintrag::kcal).containsExactly(420, 1050);
        assertThat(mfp.get(0).name()).isEqualTo("Breakfast");
        assertThat(mfp.get(1).eiweiss()).isEqualTo(45.0);
        assertThat(ErnaehrungImport.csv("Datum;Mahlzeit;Kalorien (kcal);Eiweiß (g)\n12.11.2026;Abendessen;650;30\n")).singleElement()
                .satisfies(e -> assertThat(e.datum()).isEqualTo(T.minusDays(1)));
        assertThatThrownBy(() -> ErnaehrungImport.csv("nur\ntext")).isInstanceOf(IllegalArgumentException.class);
    }
}
