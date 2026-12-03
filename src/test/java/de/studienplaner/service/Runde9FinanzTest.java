package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9, Finanzen über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil und erfundenen Werten (heute 21.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, Runde9FinanzTest.Uhr.class})
class Runde9FinanzTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    static final String KONTO = "Girokonto Runde 9";

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService dienst;
    @Autowired
    private JobService jobs;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    /** Drei volle Monate: Gehalt 1.500 €, Miete 807 €, Sparplan-Rate 500 € ins eigene Depot (Lastschrift des Brokers). */
    private void dreiMonate() {
        StringBuilder csv = new StringBuilder("Buchungstag;Verwendungszweck;Betrag");
        for (int m = 8; m <= 10; m++) {
            String mm = String.format("%02d", m);
            csv.append("\n01.").append(mm).append(".2026;Gehalt Beispiel GmbH;1500,00")
                    .append("\n03.").append(mm).append(".2026;Miete Beispielhaus;-807,00")
                    .append("\n05.").append(mm).append(".2026;Sparplan Beispielbroker Depot;-500,00");
        }
        dienst.kontoauszugImportieren(profil, KONTO, KontoauszugLeser.lesen(csv.toString()).buchungen());
    }

    private static LebenService.PlanZeile sparplan(double rate) {
        return new LebenService.PlanZeile(null, LebenService.SPARPLAN, "Beispiel-ETF", null, 1000, 5, rate);
    }

    /** E5: Die Sparplan-Rate steht schon als Ausgabe im Kontoauszug; der Satz zählte sie doppelt („übrig bleiben aber nur 193 €“). */
    @Test
    void sparplanRatenZaehlenNichtDoppelt() {
        dreiMonate();
        List<String> texte = dienst.vermoegenTipps(profil, KONTO, List.of(sparplan(500))).stream().map(VermoegenTipps.Tipp::text).toList();
        assertThat(texte).contains("Pro Monat bleiben dir im Schnitt 693,00 € übrig. Deine Sparpläne nehmen davon 500,00 €, es bleiben 193,00 € frei.");
        assertThat(texte).noneMatch(t -> t.contains("übrig bleiben aber nur"));
        // gespart wird gezeigt, aber nicht als Ausgabe gezählt
        assertThat(texte).contains("Laut Kontoauszug gehen im Schnitt 500,00 € im Monat in dein Depot oder aufs Sparkonto.");
        assertThat(texte).anyMatch(t -> t.startsWith("Übrig bleiben 46 % deiner Einnahmen"));
    }

    /** E5: Reicht das Übrige nicht, sagt der Satz zuerst, was übrig ist, dann wie viel fehlt. */
    @Test
    void zuHoheSparplaeneErklaertMitZahlen() {
        dreiMonate();
        List<String> texte = dienst.vermoegenTipps(profil, KONTO, List.of(sparplan(1000))).stream().map(VermoegenTipps.Tipp::text).toList();
        assertThat(texte).contains("Pro Monat bleiben dir im Schnitt 693,00 € übrig. Deine Sparpläne brauchen 1.000,00 €, also 307,00 € mehr, als übrig ist.");
    }

    private Long fix(String text, String betrag, int tag) {
        return dienst.buchungSpeichern(profil, null, java.time.LocalDate.of(2026, 11, tag), new java.math.BigDecimal(betrag), false, "Fixkosten", text, false);
    }

    /** D2: Bündel anlegen (vorläufiger Name), erweitern, Posten herausnehmen, umbenennen, Rhythmus, auflösen; Summe je Rhythmus. */
    @Test
    void buendelAnlegenErweiternHerausnehmenAufloesen() {
        Long a = fix("Futter Beispielladen", "40.00", 3);
        Long b = fix("Streu Beispielladen", "23.92", 4);
        Long c = fix("Tierarzt Beispielpraxis", "30.00", 5);
        String name = dienst.buendelNeu(profil, List.of(a, b));
        assertThat(name).isEqualTo("Bündel (1)");
        FinanzFix.Buendel bd = FinanzFix.buendel(dienst.buchungen(profil)).getFirst();
        assertThat(bd.betrag()).isEqualByComparingTo("63.92");
        assertThat(bd.marke()).isEqualTo("Bündel · 2 Posten");
        assertThat(dienst.buendelNeu(profil, List.of(c))).as("nächste freie Nummer").isEqualTo("Bündel (2)");
        dienst.ausBuendel(profil, List.of(c));
        assertThat(FinanzFix.buendel(dienst.buchungen(profil))).as("leeres Bündel verschwindet").hasSize(1);
        dienst.buendeln(profil, List.of(c), name, FinanzMuster.Rhythmus.MONATLICH);
        assertThat(FinanzFix.buendel(dienst.buchungen(profil)).getFirst().sachen()).isEqualTo(3);
        dienst.ausBuendel(profil, List.of(c));
        assertThat(dienst.buchungen(profil).stream().filter(x -> x.id().equals(c)).findFirst().orElseThrow().fix()).as("bleibt Fix").isTrue();
        dienst.buendelAendern(profil, name, "Katze", FinanzMuster.Rhythmus.VIERTELJAEHRLICH);
        FinanzFix.Buendel katze = FinanzFix.buendel(dienst.buchungen(profil)).getFirst();
        assertThat(katze.name()).isEqualTo("Katze");
        assertThat(katze.zeile().jeMonat()).as("vierteljährlich: ein Drittel je Monat").isEqualByComparingTo("21.31");
        dienst.buendelNeu(profil, List.of(c));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.buendelAendern(profil, "Bündel (1)", "katze", null))
                .hasMessage("Ein Bündel mit diesem Namen gibt es schon.");
        dienst.buendelAufloesen(profil, "Katze");
        assertThat(FinanzFix.buendel(dienst.buchungen(profil))).extracting(FinanzFix.Buendel::name).containsExactly("Bündel (1)");
    }

    /** Teil 3: IBAN-Teil der Gegenseite = eigenes Konto → Umbuchung; Gegenbuchungen auf zwei eigenen Konten; von Hand gewinnt; IBAN nie gespeichert. */
    @Test
    void umbuchungenZwischenEigenenKonten() {
        assertThat(dienst.kontoIbanSetzen(profil, "Gemeinsames Konto", "DE00 1111 2222 3333 4444 01")).isZero();
        dienst.kontoIbanSetzen(profil, KONTO, "DE00…0002");
        assertThat(dienst.kontoIbanTeile(profil)).containsEntry("Gemeinsames Konto", "DE004401").containsEntry(KONTO, "DE000002");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> dienst.kontoIbanSetzen(profil, KONTO, "12")).isInstanceOf(IllegalArgumentException.class);
        // CSV mit IBAN-Spalte: die Überweisung ans gemeinsame Konto ist eine Umbuchung, die IBAN steht nirgends
        dienst.kontoauszugImportieren(profil, KONTO, KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Empfänger;Verwendungszweck;IBAN;Betrag",
                "02.10.2026;Max Muster;Haushalt;DE00111122223333444401;-400,00", "03.10.2026;Beispiel GmbH;Gehalt;DE99000000000000000099;1500,00",
                "04.10.2026;Beispielladen;Einkauf;;-60,00")).buchungen());
        List<LebenRechnung.Buchung> giro = dienst.buchungen(profil, KONTO);
        LebenRechnung.Buchung haushalt = giro.stream().filter(b -> b.notiz().contains("Haushalt")).findFirst().orElseThrow();
        assertThat(haushalt.rubrik()).isEqualTo(FinanzKategorien.UMBUCHUNG);
        assertThat(giro).allSatisfy(b -> assertThat(b.notiz()).doesNotContain("1111").doesNotContain("DE00"));
        assertThat(LebenRechnung.monat(giro, java.time.YearMonth.of(2026, 10)).ausgaben()).isEqualByComparingTo("60");
        // Gegenbuchung auf dem gemeinsamen Konto (2 Tage später): eindeutig, wird still Umbuchung
        dienst.kontoauszugImportieren(profil, "Gemeinsames Konto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "04.10.2026;Gutschrift Max Muster;400,00", "10.10.2026;Strom Beispielwerk;-80,00")).buchungen());
        assertThat(dienst.buchungen(profil, "Gemeinsames Konto").stream().filter(b -> b.notiz().contains("Gutschrift")).findFirst().orElseThrow().rubrik())
                .isEqualTo(FinanzKategorien.UMBUCHUNG);
        // nicht eindeutig: 100 raus, zweimal 100 rein auf dem anderen Konto → nur ein Vorschlag
        dienst.kontoauszugImportieren(profil, KONTO, KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "15.10.2026;Überweisung Beispiel;-100,00")).buchungen());
        dienst.kontoauszugImportieren(profil, "Gemeinsames Konto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "16.10.2026;Eingang Beispiel A;100,00", "17.10.2026;Eingang Beispiel B;100,00")).buchungen());
        List<Umbuchungen.Paar> vorschlaege = dienst.umbuchungVorschlaege(profil);
        assertThat(vorschlaege).hasSize(1);
        assertThat(dienst.buchungen(profil).stream().filter(b -> b.notiz().contains("Eingang Beispiel"))).as("keine stille Änderung")
                .noneMatch(b -> FinanzKategorien.UMBUCHUNG.equals(b.rubrik()));
        dienst.umbuchungBestaetigen(profil, vorschlaege.getFirst());
        assertThat(dienst.umbuchungVorschlaege(profil)).isEmpty();
        // von Hand gewinnt: wer eine Umbuchung auf „Miete“ stellt, behält sie, auch nach einem neuen Abgleich
        dienst.kategorieSetzen(profil, haushalt.id(), "Miete");
        dienst.umbuchungenAbgleichen(profil);
        assertThat(dienst.buchungen(profil, KONTO).stream().filter(b -> b.id().equals(haushalt.id())).findFirst().orElseThrow().rubrik()).isEqualTo("Miete");
    }

    /** 6e/Teil 3: das Beispielprofil der App hat zwei Konten mit IBAN-Teil, Umbuchungen und Sparen; sie zählen nicht als Ausgabe. */
    @Test
    void beispielprofilZeigtUmbuchungen() {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        assertThat(dienst.kontoIbanTeile(p)).containsKeys(BeispielProfil.GIROKONTO, BeispielProfil.GEMEINSAM);
        List<LebenRechnung.Buchung> alle = dienst.buchungen(p);
        assertThat(alle).anyMatch(b -> FinanzKategorien.UMBUCHUNG.equals(b.rubrik())).anyMatch(b -> FinanzKategorien.SPAREN.equals(b.rubrik()));
        LebenRechnung.Monat m = LebenRechnung.monat(alle, java.time.YearMonth.of(2026, 10));
        assertThat(m.einnahmen()).as("Gehalt und (Runde 13c) 108 € Lohn vom Café").isEqualByComparingTo("1308");
        // Runde 15: Miete 520, Essen 178,50, Deutschlandticket 58, zwei Abos 24,98; ohne Umbuchung (auch aufs Sparkonto) und Sparen
        // Runde 15b: drittes Abo (Beispiel-Cloud, 4,99 €, Vertrag mit Kündigungsfrist) kommt dazu
        assertThat(m.ausgaben()).as("Miete, Essen, Mobilität und Abos, ohne Umbuchung und Sparen").isEqualByComparingTo("786.47");
        assertThat(dienst.umbuchungVorschlaege(p)).isEmpty();
        // Runde 15: Sparkonto, ein Abo mit „Läuft bis“, Mobilität über dem Budget, ein Café-Lohn zugeordnet und abgeglichen, einer offen
        assertThat(dienst.kontoIbanTeile(p)).containsKey(BeispielProfil.SPARKONTO);
        assertThat(alle).anyMatch(b -> b.monatlich() && b.monatlichBis() != null);
        assertThat(dienst.budgetStand(p, java.time.YearMonth.of(2026, 10))).filteredOn(s -> s.stufe() == BudgetRechnung.Stufe.UEBER)
                .extracting(BudgetRechnung.Stand::kategorie).containsExactly("Mobilität");
        List<LebenRechnung.Buchung> cafe = alle.stream().filter(b -> BeispielProfil.CAFE_LOHN_TEXT.equals(b.notiz())).toList();
        assertThat(cafe).hasSize(2);
        assertThat(cafe).filteredOn(b -> dienst.jobVon(p, b.id()) != null).hasSize(1);
        // 6e: gezeichnetes Profilbild und passende Stammdaten
        assertThat(dienst.stammdaten(p).beschaeftigung()).isEqualTo(Stammdaten.Beschaeftigung.WERKSTUDENT);
    }

    @Autowired
    private StudiengangService studiengangService;

    /** Runde 15: „Beispielprofil zurücksetzen“ (neu anlegen mit Finanzen) löscht nur das Beispielprofil; ein zweites Profil bleibt unverändert. */
    @Test
    void beispielprofilZuruecksetzenLaesstEinZweitesProfilUnveraendert() {
        Long anderes = studiengangService.profilAnlegen("Beispielfach Eigen", de.studienplaner.model.Abschluss.BACHELOR, 2, 180, 6, 0, 4,
                de.studienplaner.model.Semesterlage.WINTER).getId();
        dienst.buchungSpeichern(anderes, null, java.time.LocalDate.of(2026, 10, 3), new java.math.BigDecimal("12.50"), false, "Essen",
                "Beispielladen", false);
        List<LebenRechnung.Buchung> vorher = dienst.buchungen(anderes);
        java.util.Map<String, java.math.BigDecimal> budgetsVorher = dienst.budgets(anderes);

        Long alt = beispiel.anlegenMitFinanzen().profilId();
        Long neu = beispiel.anlegenMitFinanzen().profilId();

        assertThat(neu).isNotEqualTo(alt);
        assertThat(beispiel.vorhandenes()).contains(neu);
        assertThat(studiengangService.alleProfile()).extracting(de.studienplaner.model.Studiengang::getId).contains(anderes, neu)
                .doesNotContain(alt);
        assertThat(dienst.buchungen(anderes)).isEqualTo(vorher);
        assertThat(dienst.budgets(anderes)).isEqualTo(budgetsVorher);
        assertThat(dienst.buchungen(alt)).isEmpty();
    }

    private Stammdaten steuerFall(Double einbehalten) {
        return new Stammdaten(java.time.LocalDate.of(1998, 3, 1), Stammdaten.Familienstand.LEDIG, 0, Stammdaten.Bundesland.HAMBURG, false, 1,
                Stammdaten.Krankenversicherung.GESETZLICH, "Beispielkasse", null, null, true, Stammdaten.Studium.VOLLZEIT, Stammdaten.Studienart.ERST,
                Stammdaten.Beschaeftigung.TEILZEIT, 15_000.0, null, null, 10.0, Stammdaten.Verkehrsmittel.AUTO, null, 3, 0, 402.0, false, einbehalten, true);
    }

    /**
     * G1: Brutto 15.000 € (2026, volle Sozialversicherung): Die App zeigte etwa 121 € Erstattung, weil der Vorsorgeaufwand fehlte. Mit Renten-,
     * Kranken-, Pflege- und Arbeitslosenversicherung liegt das Einkommen unter dem Grundfreibetrag: Erstattung etwa 0 €.
     */
    @Test
    void steuernMitVorsorgeaufwand() {
        dienst.stammdatenSetzen(profil, steuerFall(null));
        SteuerRechnung.Ergebnis e = dienst.steuer(profil, 2026, null);
        assertThat(e.erstattung()).hasValueSatisfying(x -> assertThat(x).as("Erstattung etwa").isLessThan(5.0));
        assertThat(e.hinweise()).anyMatch(h -> h.contains("Studienkosten bringen dieses Jahr nichts"));
        // mit der einbehaltenen Lohnsteuer aus der Bescheinigung: genau diese kommt zurück (berechnete Steuer 0)
        dienst.stammdatenSetzen(profil, steuerFall(500.0));
        SteuerRechnung.Ergebnis mit = dienst.steuer(profil, 2026, null);
        assertThat(mit.erstattung()).hasValue(500.0);
        assertThat(mit.hinweise()).noneMatch(h -> h.contains("schätzt"));
    }

    /** F1: „Brutto im Jahr“ kommt aus den Job-Profilen des Beispielprofils; von Hand überschrieben gilt der eigene Wert; Netto folgt sofort. */
    @Test
    void bruttoAusJobProfilenOderVonHand() {
        double ausJobs = jobs.bruttoJahr(profil, 2026).orElseThrow();
        assertThat(ausJobs).as("das Beispielprofil hat Jobs").isPositive();
        Stammdaten berechnet = steuerFall(null).mitBrutto(null);
        berechnet = new Stammdaten(berechnet.geburtsdatum(), berechnet.familienstand(), berechnet.kinder(), berechnet.bundesland(), berechnet.kirchensteuer(),
                berechnet.steuerklasse(), berechnet.kv(), berechnet.kasse(), berechnet.zusatzbeitrag(), berechnet.pkvBeitrag(), berechnet.rentenpflicht(),
                berechnet.studium(), berechnet.studienart(), Stammdaten.Beschaeftigung.WERKSTUDENT, null, null, null, berechnet.kmArbeit(),
                berechnet.verkehrsmittel(), null, 3, 0, 402.0, false, null, false);
        dienst.stammdatenSetzen(profil, berechnet);
        assertThat(LebenService.bruttoVonHand(dienst.stammdaten(profil))).isFalse();
        assertThat(dienst.stammdatenWirksam(profil, 2026).bruttoJahr()).isEqualTo(ausJobs);
        NettoRechnung.Netto n1 = dienst.netto(profil, 2026).orElseThrow();
        assertThat(n1.brutto()).isEqualTo(ausJobs);
        dienst.stammdatenSetzen(profil, steuerFall(null)); // 15.000 € von Hand, Teilzeit
        assertThat(dienst.stammdatenWirksam(profil, 2026).bruttoJahr()).isEqualTo(15_000.0);
        NettoRechnung.Netto n2 = dienst.netto(profil, 2026).orElseThrow();
        assertThat(n2.brutto()).isEqualTo(15_000.0);
        assertThat(n2.kv()).as("Teilzeit: volle Sozialversicherung, anders als Werkstudent").isPositive();
        assertThat(jobs.werkstudentHinweise(profil)).as("nicht Werkstudent: keine Hinweise").isEmpty();
    }
}
