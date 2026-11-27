package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Block H über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil und erfundenen Werten: Gewicht, Schlaf über Mitternacht,
 * Finanzen, Fitness-Import aus erfundener CSV (Doppelte erkannt), Körperdaten, Bereich Leben aus und wieder an (Daten bleiben), Profil löschen.
 */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, LebenServiceTest.Uhr.class})
class LebenServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService dienst;
    @Autowired
    private EinstellungService einstellungen;
    @Autowired
    private StudiengangService profile;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    @Test
    void karteIstOhneEinstellungAnUndBleibtAusWennAusgeschaltet() {
        assertThat(dienst.karteAn(profil)).as("Runde 6: ohne gespeicherten Wert an").isTrue();
        dienst.karteSetzen(profil, false);
        assertThat(dienst.karteAn(profil)).isFalse();
        dienst.karteSetzen(profil, true);
        assertThat(dienst.karteAn(profil)).isTrue();
    }

    @Test
    void gewichtMitFehlerUndHinweis() {
        assertThatThrownBy(() -> dienst.gewichtSpeichern(profil, null, T, 25)).hasMessageContaining("nicht möglich");
        dienst.gewichtSpeichern(profil, null, T.minusDays(1), 72.46);
        assertThat(dienst.gewichte(profil)).singleElement().satisfies(g -> assertThat(g.kg()).isEqualTo(72.5));
        assertThat(dienst.gewichtHinweis(profil, null, T, 76.0)).isPresent();
        assertThat(dienst.gewichtHinweis(profil, null, T, 73.0)).isEmpty();
    }

    @Test
    void schlafUeberMitternachtUndFinanzen() {
        dienst.schlafSpeichern(profil, null, T, LocalTime.of(23, 15), LocalTime.of(6, 45), 4);
        assertThat(dienst.naechte(profil)).singleElement().satisfies(s -> assertThat(s.dauer()).isEqualTo(450));
        assertThatThrownBy(() -> dienst.schlafSpeichern(profil, null, T, LocalTime.of(23, 0), LocalTime.of(7, 0), 6)).isInstanceOf(IllegalArgumentException.class);

        dienst.buchungSpeichern(profil, null, T, new BigDecimal("12.50"), false, "Essen", "Mensa", false);
        dienst.buchungSpeichern(profil, null, T.minusMonths(1), new BigDecimal("400"), false, "Miete", null, true);
        assertThatThrownBy(() -> dienst.buchungSpeichern(profil, null, T, new BigDecimal("1.234"), false, "Essen", null, false))
                .hasMessageContaining("zwei Nachkommastellen");
        LebenRechnung.Monat m = LebenRechnung.monat(dienst.buchungen(profil), YearMonth.from(T));
        assertThat(m.ausgaben()).isEqualByComparingTo("412.50");
        assertThat(dienst.kategorieUmbenennen(profil, "Essen", "Lebensmittel")).isEqualTo(1);
        assertThat(dienst.kategorien(profil)).contains("Lebensmittel");
    }

    @Test
    void aboEndeWirdGespeichertUndGeprueft() {
        // P7: „Läuft bis“ nur bei monatlich; vor dem ersten Monat ist es ungültig; ohne „monatlich“ wird es nicht gespeichert
        Long id = dienst.buchungSpeichern(profil, null, T.minusMonths(3), new BigDecimal("9.99"), false, "Abo", "Streaming", true, null,
                T.minusMonths(1));
        assertThat(LebenRechnung.monat(dienst.buchungen(profil), YearMonth.from(T)).buchungen()).isEmpty();
        assertThat(LebenRechnung.monat(dienst.buchungen(profil), YearMonth.from(T.minusMonths(1))).buchungen()).hasSize(1);
        assertThatThrownBy(() -> dienst.buchungSpeichern(profil, id, T, new BigDecimal("9.99"), false, "Abo", null, true, null, T.minusMonths(2)))
                .hasMessage(LebenRechnung.ABO_ENDE_ZU_FRUEH);
        dienst.buchungSpeichern(profil, id, T.minusMonths(3), new BigDecimal("9.99"), false, "Abo", null, false, null, T.minusMonths(1));
        assertThat(dienst.buchungen(profil)).singleElement().satisfies(b -> assertThat(b.monatlichBis()).isNull());
    }

    @Test
    void fitnessImportErkenntDoppelte() {
        String csv = "Datum;Übung;Gewicht;Wdh\n02.11.2026;Kniebeuge;80;5\n02.11.2026;Kniebeuge;80;5\n03.11.2026;Rudern;50;10\n";
        TrainingImport.Tabelle t = TrainingImport.lesen(csv);
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(t, TrainingImport.vorschlag(t.kopf()));
        assertThat(dienst.importieren(profil, e.eintraege())).isEqualTo(new LebenService.ImportZahlen(2, 0));
        assertThat(dienst.doppelte(profil, e.eintraege())).isEqualTo(2);
        assertThat(dienst.importieren(profil, e.eintraege())).isEqualTo(new LebenService.ImportZahlen(0, 2));
        assertThat(dienst.saetze(profil)).hasSize(2);
        dienst.zuordnungMerken(profil, TrainingImport.alsText(t.kopf(), TrainingImport.vorschlag(t.kopf())));
        assertThat(dienst.zuordnung(profil)).contains("Datum|Übung|Gewicht|Wdh|");
        assertThat(dienst.trainingLoeschen(profil, LocalDate.of(2026, 11, 2))).isEqualTo(1);
    }

    @Test
    void liftosaurJedeWocheNeuExportiertLegtNichtsDoppeltAnUndErgaenztDenTag() {
        String kopf = "Workout DateTime,Program,Day Name,Exercise,Is Warmup Set?,Required Reps,Completed Reps,Completed Weight Value,Completed Weight Unit\n";
        String woche1 = kopf + "2026-11-02T10:00:00.000Z,P,A,Kniebeuge,1,5,5,40,kg\n"
                + "2026-11-02T10:00:00.000Z,P,A,Kniebeuge,0,5,5,80,kg\n";
        // eine Woche später: ganzer Verlauf noch einmal, der 02.11. hatte inzwischen einen Satz mehr, dazu ein neuer Tag
        String woche2 = woche1 + "2026-11-02T10:00:00.000Z,P,A,Kniebeuge,0,5,5,80,kg\n"
                + "2026-11-09T10:00:00.000Z,P,A,Kniebeuge,0,5,5,82.5,kg\n";
        TrainingImport.Tabelle t1 = TrainingImport.lesen(woche1);
        assertThat(dienst.importieren(profil, TrainingImport.umsetzen(t1, TrainingImport.vorschlag(t1.kopf())).eintraege()))
                .isEqualTo(new LebenService.ImportZahlen(1, 0));
        TrainingImport.Tabelle t2 = TrainingImport.lesen(woche2);
        TrainingImport.Ergebnis e2 = TrainingImport.umsetzen(t2, TrainingImport.vorschlag(t2.kopf()));
        assertThat(e2.aufwaermen()).isEqualTo(1);
        assertThat(dienst.doppelte(profil, e2.eintraege())).isZero();
        assertThat(dienst.importieren(profil, e2.eintraege())).isEqualTo(new LebenService.ImportZahlen(2, 0));
        assertThat(dienst.importieren(profil, e2.eintraege())).isEqualTo(new LebenService.ImportZahlen(0, 2));
        assertThat(dienst.saetze(profil)).hasSize(2).first().satisfies(s -> assertThat(s.saetze()).isEqualTo(2));
    }

    @Test
    void denselbenAuszugOftImportierenScheitertNieAmVerlaufUndKontoLaesstSichLoeschen() {
        java.util.List<KontoauszugLeser.Buchung> auszug = KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.11.2026;Beispiel Mensa;-4,50", "01.11.2026;Beispiel Gehalt;800,00")).buchungen();
        for (int i = 0; i < 25; i++) {
            dienst.kontoauszugImportieren(profil, "Beispielkonto", auszug); // früher: „Der Wert ist zu lang.“ nach wenigen Importen
        }
        assertThat(dienst.importVerlauf(profil)).hasSize(25).first().satisfies(e -> assertThat(e.text()).isEqualTo("nichts Neues (2 schon vorhanden)"));
        dienst.kontoauszugImportieren(profil, "Zweitkonto", auszug.subList(0, 1));
        assertThat(dienst.kontoLoeschen(profil, "Beispielkonto")).isEqualTo(2);
        assertThat(dienst.konten(profil)).containsExactly("Zweitkonto");
    }

    @Test
    void kontoauszugImportOhneDoppelteJeKontoUndUmbenennen() {
        java.util.List<KontoauszugLeser.Buchung> auszug = KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.11.2026;Beispiel Mensa;-4,50", "01.11.2026;Beispiel Gehalt;800,00")).buchungen();
        assertThat(dienst.kontoauszugImportieren(profil, "Mein Konto", auszug)).isEqualTo(new LebenService.ImportZahlen(2, 0));
        assertThat(dienst.kontoauszugImportieren(profil, "Mein Konto", auszug)).isEqualTo(new LebenService.ImportZahlen(0, 2));
        assertThat(dienst.kontoauszugImportieren(profil, "Gemeinsam", auszug.subList(0, 1))).as("anderes Konto: kein Doppel").isEqualTo(
                new LebenService.ImportZahlen(1, 0));
        assertThat(dienst.konten(profil)).containsExactly("Gemeinsam", "Mein Konto");
        assertThat(dienst.buchungen(profil, "Mein Konto")).hasSize(2).anySatisfy(b -> {
            assertThat(b.einnahme()).isTrue();
            assertThat(b.rubrik()).isEqualTo("Job");
        });
        dienst.buchungSpeichern(profil, null, T, new BigDecimal("10"), false, "Essen", null, false, "Gemeinsam");
        assertThat(dienst.buchungen(profil, "Gemeinsam")).hasSize(2);
        assertThat(dienst.kontoUmbenennen(profil, "Gemeinsam", "Gemeinsames Konto")).isEqualTo(2);
        assertThat(dienst.konten(profil)).containsExactly("Gemeinsames Konto", "Mein Konto");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.kontoauszugImportieren(profil, " ", auszug))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void satzVonHandZaehltGleicheSaetzeZusammenUndLehntUnmoeglichesAb() {
        dienst.satzSpeichern(profil, T, "Bankdrücken", 60, 8, 3);
        dienst.satzSpeichern(profil, T, "bankdrücken", 60, 8, 2);
        dienst.satzSpeichern(profil, T, "Bankdrücken", 62.5, 6, 1);
        assertThat(dienst.saetze(profil)).hasSize(2);
        assertThat(dienst.saetze(profil)).filteredOn(s -> s.kg() == 60).singleElement().extracting(LebenRechnung.Satz::saetze).isEqualTo(5);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.satzSpeichern(profil, T, " ", 60, 8, 1))
                .isInstanceOf(IllegalArgumentException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.satzSpeichern(profil, T, "Kniebeuge", 600, 8, 1))
                .isInstanceOf(IllegalArgumentException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.satzSpeichern(profil, T, "Kniebeuge", 60, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void koerperdatenUndBereichAusUndWiederAnBehaeltDaten() {
        dienst.koerperSetzen(profil, new LebenService.Koerper(175, 25, LebenRechnung.Geschlecht.MAENNLICH, LebenRechnung.Aktivitaet.MAESSIG));
        assertThat(dienst.koerper(profil).vollstaendig()).isTrue();
        assertThatThrownBy(() -> dienst.koerperSetzen(profil, new LebenService.Koerper(90, 25, null, null))).isInstanceOf(IllegalArgumentException.class);
        dienst.gewichtSpeichern(profil, null, T, 70);
        assertThat(einstellungen.bereichSetzen(profil, "LEBEN", false)).contains("LEBEN");
        einstellungen.zuruecksetzen(profil);
        assertThat(einstellungen.bereichSetzen(profil, "LEBEN", true)).doesNotContain("LEBEN");
        assertThat(dienst.gewichte(profil)).hasSize(1);
        assertThat(dienst.koerper(profil).groesseCm()).as("Körperdaten überleben „Auf Standard zurücksetzen“").isEqualTo(175);
    }

    @Test
    void laeufeSpeichernVergleichenUndUnmoeglichesAblehnen() {
        assertThatThrownBy(() -> dienst.laufSpeichern(profil, null, T, 5, 500)).hasMessageContaining("nicht möglich");
        Long alt = dienst.laufSpeichern(profil, null, T.minusDays(7), 5, 1560);
        Long neu = dienst.laufSpeichern(profil, null, T, 5.2, 1560);
        assertThat(dienst.laeufe(profil)).extracting(LebenService.LaufZeile::id).containsExactly(neu, alt);
        LaufRechnung.Vergleich v = LaufRechnung.vergleich(dienst.laufListe(profil, neu), dienst.laeufe(profil).get(0).lauf());
        assertThat(v.mit()).isEqualTo(T.minusDays(7));
        assertThat(v.tempoUnterschied()).isNegative();
        assertThat(v.bestleistung()).isTrue();
        dienst.laufLoeschen(alt);
        assertThat(dienst.laeufe(profil)).hasSize(1);
    }

    @Test
    void krediteUndSparplaeneSpeichernUndUnmoeglichesAblehnen() {
        assertThatThrownBy(() -> dienst.planSpeichern(profil, null, LebenService.KREDIT, "Beispielkredit", 10_000.0, 0, 6, 40))
                .hasMessageContaining("deckt die Zinsen nicht");
        assertThatThrownBy(() -> dienst.planSpeichern(profil, null, LebenService.KREDIT, " ", 10_000.0, 0, 6, 500)).hasMessageContaining("Namen");
        Long kredit = dienst.planSpeichern(profil, null, LebenService.KREDIT, "Beispielkredit", 10_000.0, 0, 6, 500);
        dienst.planSpeichern(profil, null, LebenService.SPARPLAN, "Beispielrad", 1200.0, 0, 0, 100);
        dienst.planSpeichern(profil, null, LebenService.SPARPLAN, "Beispieldepot", null, 1000, 5, 50);
        assertThat(dienst.plaene(profil, LebenService.KREDIT)).singleElement().satisfies(k -> {
            assertThat(k.kredit().tilgungImMonat()).isEqualTo(450.0);
            assertThat(FinanzPrognose.tilgen(k.kredit()).monate()).isEqualTo(22);
        });
        assertThat(dienst.plaene(profil, LebenService.SPARPLAN)).extracting(LebenService.PlanZeile::betrag).containsExactly(1200.0, null);
        dienst.planSpeichern(profil, kredit, LebenService.KREDIT, "Beispielkredit", 9_000.0, 0, 6, 500);
        assertThat(dienst.plaene(profil, LebenService.KREDIT).get(0).betrag()).isEqualTo(9_000.0);
        dienst.kreditExtraSetzen(profil, 150);
        assertThat(dienst.kreditExtra(profil)).isEqualTo(150.0);
        einstellungen.zuruecksetzen(profil);
        assertThat(dienst.kreditExtra(profil)).as("überlebt „Auf Standard zurücksetzen“").isEqualTo(150.0);
        dienst.planLoeschen(kredit);
        assertThat(dienst.plaene(profil, LebenService.KREDIT)).isEmpty();
        profile.profilLoeschen(profil);
        assertThat(dienst.plaene(profil, LebenService.SPARPLAN)).isEmpty();
    }

    @Test
    void profilLoeschenNimmtAllesMit() {
        dienst.gewichtSpeichern(profil, null, T, 70);
        dienst.schlafSpeichern(profil, null, T, LocalTime.of(23, 0), LocalTime.of(7, 0), null);
        dienst.buchungSpeichern(profil, null, T, BigDecimal.TEN, true, "Job", null, false);
        dienst.importieren(profil, java.util.List.of(new TrainingImport.Eintrag(T, "Kniebeuge", 80, 5, 1)));
        dienst.laufSpeichern(profil, null, T, 5, 1500);
        profile.profilLoeschen(profil);
        assertThat(dienst.gewichte(profil)).isEmpty();
        assertThat(dienst.naechte(profil)).isEmpty();
        assertThat(dienst.buchungen(profil)).isEmpty();
        assertThat(dienst.saetze(profil)).isEmpty();
        assertThat(dienst.laeufe(profil)).isEmpty();
        assertThat(Set.of()).isEmpty();
    }

    @Autowired
    private org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager speicher;

    @Test
    void zugeordneteBuchungenEinzelnAendernOhneDieAnderenUmzuwerfen() {
        // Runde 6, Punkt 13: erfundene Buchungen desselben Empfängers, nur die Nummer ist anders
        java.util.List<String> zeilen = new java.util.ArrayList<>(java.util.List.of("Buchungstag;Verwendungszweck;Betrag"));
        for (int i = 1; i <= 5; i++) {
            zeilen.add("0" + i + ".11.2026;Lastschrift Beispielladen Mitte " + i + " Einkauf;-" + i + ",00");
        }
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", zeilen)).buchungen());
        java.util.function.Function<String, LebenRechnung.Buchung> mit = nr -> dienst.buchungen(profil).stream()
                .filter(b -> b.notiz().contains("Mitte " + nr + " ")).findFirst().orElseThrow();
        assertThat(dienst.kategorieSetzen(profil, mit.apply("1").id(), "Lebensmittel")).isEqualTo(4);
        assertThat(dienst.kategorieSetzen(profil, mit.apply("2").id(), "Haushalt")).isZero();
        assertThat(dienst.kategorieSetzen(profil, mit.apply("3").id(), "Geschenke")).isZero();
        assertThat(java.util.stream.Stream.of("1", "2", "3", "4", "5").map(nr -> mit.apply(nr).rubrik()).toList())
                .containsExactly("Lebensmittel", "Haushalt", "Geschenke", "Lebensmittel", "Lebensmittel");
    }

    @Test
    void fixkostenBuendelnUndNeueImporteKommenDazu() {
        // Runde 7: erfundene Zahlungen; zwei Posten beim selben Empfänger werden ein Bündel „Katzenfutter (2)“
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.10.2026;Lastschrift Beispielladen Futter;-25,00", "04.10.2026;Lastschrift Beispielladen Streu;-15,00",
                "20.10.2026;Lastschrift Beispielladen Kabel;-60,00")).buchungen());
        java.util.function.Function<String, LebenRechnung.Buchung> mit = t -> dienst.buchungen(profil).stream()
                .filter(b -> b.notiz().endsWith(t)).findFirst().orElseThrow();
        dienst.fixSetzen(profil, mit.apply("Futter").id(), true);
        dienst.fixSetzen(profil, mit.apply("Streu").id(), true);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.buendeln(profil, java.util.List.of(mit.apply("Futter").id()), " ",
                FinanzMuster.Rhythmus.MONATLICH)).hasMessage("Gib dem Bündel einen Namen.");
        dienst.buendeln(profil, java.util.List.of(mit.apply("Futter").id(), mit.apply("Streu").id()), "Katzenfutter", FinanzMuster.Rhythmus.MONATLICH);
        assertThat(FinanzFix.buendel(dienst.buchungen(profil))).singleElement().satisfies(b -> {
            assertThat(b.anzeige()).isEqualTo("Katzenfutter"); // Runde 9: die Zahl steht in der Marke
            assertThat(b.marke()).isEqualTo("Bündel · 2 Posten");
            assertThat(b.betrag()).isEqualByComparingTo("40.00");
        });
        assertThat(mit.apply("Kabel").fix()).isFalse();
        // der nächste Monat: gleiche Zahlung landet von selbst im Bündel, die andere nicht
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.11.2026;Lastschrift Beispielladen Futter;-26,00")).buchungen());
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.datum().equals(LocalDate.of(2026, 11, 3))).singleElement().satisfies(b -> {
            assertThat(b.fix()).isTrue();
            assertThat(b.buendel()).isEqualTo("Katzenfutter");
        });
        dienst.buendelAendern(profil, "Katzenfutter", "Katze", FinanzMuster.Rhythmus.VIERTELJAEHRLICH);
        assertThat(FinanzFix.buendel(dienst.buchungen(profil))).singleElement().satisfies(b -> {
            assertThat(b.name()).isEqualTo("Katze");
            assertThat(b.rhythmus()).isEqualTo(FinanzMuster.Rhythmus.VIERTELJAEHRLICH);
        });
        dienst.buendelAufloesen(profil, "Katze");
        assertThat(FinanzFix.buendel(dienst.buchungen(profil))).isEmpty();
        assertThat(mit.apply("Futter").fix()).as("bleibt Fix").isTrue();
        dienst.fixSetzen(profil, mit.apply("Futter").id(), false);
        assertThat(mit.apply("Futter").fix()).isFalse();
    }

    @Test
    void auszugMitDoppeltemWortImEmpfaengerLaesstSichImportieren() {
        // Runde 7: „duplicate element“ beim Import, sobald es gelernte Kategorien gibt und ein Wort im Text doppelt steht (erfundene Texte)
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "01.09.2026;Beispielladen Einkauf;-3,00")).buchungen());
        dienst.kategorieSetzen(profil, dienst.buchungen(profil).getFirst().id(), "Lebensmittel");
        assertThat(dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n",
                "Buchungstag;Verwendungszweck;Betrag", "02.09.2026;Beispielladen Beispielladen Futter Einkauf;-9,00")).buchungen()))
                .isEqualTo(new LebenService.ImportZahlen(1, 0));
    }

    @Test
    void gelernteKategorieGiltFuerAehnlicheBuchungenUndKuenftigeImporte() {
        java.util.List<KontoauszugLeser.Buchung> auszug = KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.11.2026;Kartenzahlung Beispielmarkt Nord 1;-12,50", "05.11.2026;Kartenzahlung Beispielmarkt Süd 2;-7,30",
                "06.11.2026;Beispiel Gehalt;800,00")).buchungen();
        dienst.kontoauszugImportieren(profil, "Beispielkonto", auszug);
        LebenRechnung.Buchung nord = dienst.buchungen(profil).stream().filter(b -> b.notiz().contains("Nord")).findFirst().orElseThrow();
        assertThat(dienst.kategorieSetzen(profil, nord.id(), "Lebensmittel")).as("Süd ist ähnlich (gleiches erstes Wort)").isEqualTo(1);
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.notiz().contains("Beispielmarkt")).allSatisfy(b ->
                assertThat(b.rubrik()).isEqualTo("Lebensmittel"));
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.notiz().contains("Gehalt")).singleElement().satisfies(b ->
                assertThat(b.rubrik()).isEqualTo("Job"));
        // ein neuer Auszug bekommt die gelernte Kategorie von selbst; das Formular schlägt sie auch vor
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "10.11.2026;Kartenzahlung Beispielmarkt Nord 3;-4,10")).buchungen());
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.datum().equals(LocalDate.of(2026, 11, 10))).singleElement()
                .satisfies(b -> assertThat(b.rubrik()).isEqualTo("Lebensmittel"));
        assertThat(dienst.kategorieVorschlag(profil, "Beispielmarkt Nord")).isEqualTo("Lebensmittel");
        assertThat(dienst.kategorien(profil)).contains("Lebensmittel");
        // von Hand anders gesetzt bleibt beim nächsten Lernen stehen
        LebenRechnung.Buchung sued = dienst.buchungen(profil).stream().filter(b -> b.notiz().contains("Süd")).findFirst().orElseThrow();
        dienst.kategorieSetzen(profil, sued.id(), "Haushalt");
        // Runde 6 (Anforderung geändert): eine Korrektur ändert nur diese Buchung und wird eine genauere Regel; Nord 3 und Süd bleiben
        assertThat(dienst.kategorieSetzen(profil, nord.id(), "Einkauf")).isZero();
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.notiz().contains("Süd")).singleElement().satisfies(b ->
                assertThat(b.rubrik()).isEqualTo("Haushalt"));
        assertThat(dienst.buchungen(profil)).filteredOn(b -> b.notiz().contains("Nord 3")).singleElement().satisfies(b ->
                assertThat(b.rubrik()).isEqualTo("Lebensmittel"));
        assertThat(dienst.kategorieVorschlag(profil, "Kartenzahlung Beispielmarkt Nord 9")).as("gleicher Text: die genauere Regel").isEqualTo("Einkauf");
        assertThat(dienst.kategorieVorschlag(profil, "Lastschrift Beispielmarkt Nord Getraenke")).as("anderer Zweck: die Empfänger-Regel")
                .isEqualTo("Lebensmittel");
        assertThatThrownBy(() -> dienst.kategorieSetzen(profil, nord.id(), " ")).hasMessageContaining("Namen");
    }

    @Test
    void auszuegeMitKontoUndMonatUndDerVerlaufKommtAusDerDatenbank() {
        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.10.2026;Beispiel Mensa;-4,50", "28.10.2026;Beispiel Gehalt;800,00")).buchungen());
        speicher.flush();
        speicher.clear(); // wie nach einem Neustart: gelesen wird aus der Tabelle, nicht aus dem Speicher
        assertThat(dienst.auszuege(profil, 5)).singleElement().satisfies(a -> {
            assertThat(a.konto()).isEqualTo("Beispielkonto");
            assertThat(de.studienplaner.service.FinanzMuster.zeitraumText(a.von(), a.bis())).isEqualTo("Oktober 2026");
        });
        assertThat(dienst.importVerlauf(profil)).singleElement().satisfies(e -> {
            assertThat(e.text()).isEqualTo("2 neu");
            assertThat(e.titel()).isEqualTo("Beispielkonto"); // Runde 6: Titel und Zeitraum getrennt
            assertThat(e.zeitraum()).isEqualTo("Oktober 2026");
        });
    }

    @Test
    void stravaNochmalImportierenErgaenztZeitUndStreckeOhneDoppel() {
        dienst.laufSpeichern(profil, null, T.minusDays(1), 5.0, 1800); // von Hand, ohne Strecke
        java.util.List<double[]> spur = java.util.List.of(new double[] {50.0, 8.0}, new double[] {50.01, 8.01});
        LebenService.ImportZahlen z = dienst.laufImportieren(profil, java.util.List.of(new LaufImport.Gelesen(T.minusDays(1), 5.01, 1650, spur),
                new LaufImport.Gelesen(T, 3.0, 1000, spur)));
        assertThat(z).isEqualTo(new LebenService.ImportZahlen(1, 1));
        assertThat(dienst.laeufe(profil)).hasSize(2);
        LebenService.LaufZeile gestern = dienst.laeufe(profil).stream().filter(l -> l.datum().equals(T.minusDays(1))).findFirst().orElseThrow();
        assertThat(gestern.sekunden()).as("Zeit aus der Datei (Bewegungszeit)").isEqualTo(1650);
        assertThat(dienst.strecke(gestern.id())).as("Strecke nachgetragen").hasSize(2);
        assertThat(dienst.laufImportieren(profil, java.util.List.of(new LaufImport.Gelesen(T, 3.0, 1000, spur)))).isEqualTo(
                new LebenService.ImportZahlen(0, 1));
        assertThat(dienst.karteAn(profil)).isTrue(); // Runde 6, Punkt 6: ohne Einstellung an (vorher aus)
        dienst.karteSetzen(profil, true);
        assertThat(dienst.karteAn(profil)).isTrue();
    }
}
