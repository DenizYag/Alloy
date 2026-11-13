package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lauf Regeln-Anzeigen: die gemeldeten Fehler 1 bis 7 mit dem Beispielprofil (erfundene Daten), Heute Fr 13.11.2026, über die Dienst-Methoden, die die
 * Oberfläche aufruft (Neu mischen, Neu berechnen, Wochenplan, Ziehen, Nachholen, Materialplan, Lern-Plan speichern, Klausur-Panel).
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, RegelnAnzeigenTest.Uhr.class})
class RegelnAnzeigenTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);
    private static final LocalTime ZEHN = LocalTime.of(10, 0);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private NachholenService nachholen;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausur;
    @Autowired
    private EinstellungService einstellung;

    private Long profil;
    private Long duplikat;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
        duplikat = modulService.alleModule(profil).stream().filter(m -> "Beispielduplikat".equals(m.name())).findFirst().orElseThrow().id();
    }

    private Long aktiverPlan() {
        return lernplan.plaene(profil).stream().filter(LernplanPlan::aktiv).findFirst().orElseThrow().id();
    }

    private LernplanEntwurf entwurf() {
        return lernplan.entwurfVon(aktiverPlan());
    }

    /** Alles, was Schritt 2 zeigt: die Einheiten des Vorschlags und die Lerneinheiten im Kalender, die neben ihm stehen bleiben. */
    private List<String> verstoesseInSchritt2(LernplanEntwurf e) {
        List<LernplanAnalyse.Einheit> vorschlag = lernplan.analyse(profil, e).einheiten();
        LocalDate von = vorschlag.stream().map(LernplanAnalyse.Einheit::datum).min(LocalDate::compareTo).orElse(HEUTE);
        LocalDate bis = vorschlag.stream().map(LernplanAnalyse.Einheit::datum).max(LocalDate::compareTo).orElse(HEUTE);
        Map<String, Long> ids = modulService.alleModule(profil).stream().collect(Collectors.toMap(m -> m.name(), m -> m.id(), (a, b) -> a));
        List<LernplanAnalyse.Einheit> daneben = lernplan.belegteTermine(profil, e, von, bis).stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT)
                .map(t -> new LernplanAnalyse.Einheit(ids.get(t.modulName()), t.start().toLocalDate(), t.start().getHour() * 60 + t.start().getMinute(),
                        (int) Duration.between(t.start(), t.ende()).toMinutes())).toList();
        List<LernplanAnalyse.Belegt> belegt = new ArrayList<>(lernplan.platzkontext(profil, von, bis).belegt());
        for (LernfreieZeit.Zeitraum z : e.lernfrei()) {
            for (LocalDate t = z.von(); !t.isAfter(z.bis()); t = t.plusDays(1)) {
                belegt.add(LernplanAnalyse.Belegt.ganzerTag(t));
            }
        }
        List<String> fehler = new ArrayList<>();
        for (LernplanAnalyse.Einheit x : vorschlag) {
            List<LernplanAnalyse.Einheit> andere = new ArrayList<>(vorschlag);
            andere.remove(x);
            andere.addAll(daneben);
            Verteilerregeln.abstandsverstoss(belegt, andere, x).ifPresent(g -> fehler.add(x.datum() + " " + x.beginn() + " " + g));
        }
        return fehler;
    }

    // ---------------------------------------------------------------- 1: eine Prüffunktion für alle Wege

    @Test
    void f1_schritt2ZeigtNieUeberlappendeEinheitenAuchNichtDieErsetzten() {
        LernplanEntwurf e = entwurf();
        assertThat(verstoesseInSchritt2(e)).as("Neu berechnen").isEmpty();
        for (long seed = 1; seed <= 25; seed++) {
            LernplanEntwurf x = entwurf();
            lernplan.mischen(profil, x, seed);
            assertThat(verstoesseInSchritt2(x)).as("Neu mischen, Seed " + seed).isEmpty();
        }
        // die alten offenen Einheiten dieses Plans ersetzt das Speichern: Schritt 2 zeigt sie nicht
        List<KalenderTermin> alle = lernplan.belegteTermine(profil, HEUTE, HEUTE.plusDays(60));
        List<KalenderTermin> schritt2 = lernplan.belegteTermine(profil, e, HEUTE, HEUTE.plusDays(60));
        assertThat(alle).containsAll(schritt2);
        assertThat(alle.size() - schritt2.size()).as("die ersetzten Einheiten des Plans fehlen in Schritt 2").isPositive();
    }

    @Test
    void f1_nachMischenGilteineVerschiebungVonHandNichtMehr() {
        LernplanEntwurf e = entwurf();
        LernplanAnalyse.Einheit eine = lernplan.analyse(profil, e).einheiten().get(0);
        e.verschiebungSetzen(eine, new LernplanAnalyse.Einheit(eine.modulId(), eine.datum(), eine.startMinute() + 15, eine.dauerMinuten()));
        boolean gemischt = false;
        for (long seed = 7; !gemischt && seed < 40; seed++) {
            gemischt = lernplan.mischen(profil, e, seed);
        }
        assertThat(gemischt).isTrue();
        assertThat(e.verschiebungen()).as("wie Neu berechnen").isEmpty();
        assertThat(verstoesseInSchritt2(e)).isEmpty();
    }

    @Test
    void f1_nachholenHaeltUeberlappungUndAbstand() {
        for (NachholenService.Ab ab : NachholenService.Ab.values()) {
            for (boolean limit : new boolean[] {false, true}) {
                List<NachholenService.Vorschlag> v = nachholen.vorschau(profil, ab, limit).vorschlaege().stream().filter(x -> x.neu() != null).toList();
                LernplanService.Platzkontext k = lernplan.platzkontext(profil, HEUTE, HEUTE.plusDays(90));
                List<LernplanAnalyse.Einheit> zukunft = new ArrayList<>(k.einheiten().stream().filter(x -> !x.datum().isBefore(HEUTE)).toList());
                for (NachholenService.Vorschlag x : v) {
                    List<LernplanAnalyse.Einheit> andere = new ArrayList<>(zukunft);
                    v.stream().filter(y -> y != x).forEach(y -> andere.add(y.neu()));
                    assertThat(Verteilerregeln.abstandsverstoss(k.belegt(), andere, x.neu())).as(ab + " " + limit + " " + x.neu()).isEmpty();
                }
            }
        }
    }

    @Test
    void f1_ziehenImWochenplanSperrtUeberlappungUndPause() {
        LernplanEntwurf e = entwurf();
        List<LernplanAnalyse.Einheit> einheiten = lernplan.analyse(profil, e).einheiten();
        LernplanAnalyse.Einheit a = einheiten.get(0);
        LernplanAnalyse.Einheit b = einheiten.stream().filter(x -> !x.equals(a)).findFirst().orElseThrow();
        LernplanAnalyse.Einheit aufA = new LernplanAnalyse.Einheit(b.modulId(), a.datum(), a.startMinute(), b.dauerMinuten());
        assertThat(lernplan.verschiebenSperre(profil, e, b, aufA)).as("Überlappung sperrt").contains(VerteilerText.EINHEIT);
    }

    // ---------------------------------------------------------------- 2: Anzahl je Runde

    private Materialtermine.Eingabe blaetter(int anzahl, boolean jeRunde) {
        return new Materialtermine.Eingabe(LocalDate.of(2026, 11, 12), LocalDate.of(2027, 2, 18), 1, 1,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, ZEHN),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, anzahl, DayOfWeek.MONDAY, ZEHN)), List.of(), jeRunde);
    }

    private long blattEintraege() {
        return kalender.termineImZeitraum(profil, HEUTE.minusDays(30), HEUTE.plusDays(400)).stream()
                .filter(t -> t.art() == KalenderArt.UEBUNGSBLATT && "Beispielduplikat".equals(t.modulName())).count();
    }

    @Test
    void f2_anzahlEinsJeWocheGibtVierzehnBlaetterUndDenHinweis() {
        Materialtermine.Eingabe e = blaetter(1, true);
        Materialtermine.Zeile zeile = e.zeile(Materialtermine.Art.BLAETTER).orElseThrow();

        material.speichern(profil, duplikat, e);

        assertThat(blattEintraege()).isEqualTo(14);
        assertThat(MaterialplanText.insgesamtBlaetter(Materialtermine.gesamt(e, zeile))).isEqualTo("Insgesamt 14 Übungsblätter.");
        assertThat(material.fortschritt(duplikat).orElseThrow().text()).as("Label unten im Dialog").isEqualTo("Blätter 0 von 14");
        assertThat(material.laden(duplikat).orElseThrow().jeRunde()).isTrue();
        assertThat(material.laden(duplikat).orElseThrow().zeile(Materialtermine.Art.BLAETTER).orElseThrow().anzahl()).isEqualTo(1);
    }

    @Test
    void f2_zweiJeRundeGibtAchtundzwanzigUndAlteGesamtzahlBleibtGueltig() {
        material.speichern(profil, duplikat, blaetter(2, true));
        assertThat(blattEintraege()).isEqualTo(28);

        material.speichern(profil, duplikat, blaetter(11, false)); // ein älterer Plan (Gesamtzahl), wie er in der Datenbank steht
        assertThat(blattEintraege()).as("alte Gesamtzahl gilt unverändert").isEqualTo(11);
        assertThat(material.fortschritt(duplikat).orElseThrow().text()).isEqualTo("Blätter 0 von 11");
        Materialtermine.Eingabe imFormular = material.laden(duplikat).orElseThrow().alsJeRunde();
        assertThat(imFormular.zeile(Materialtermine.Art.BLAETTER).orElseThrow().anzahl()).as("11 von 14 Runden: je Runde 1").isEqualTo(1);
        assertThat(material.laden(duplikat).orElseThrow().jeRunde()).as("erst Speichern im Formular stellt um").isFalse();
    }

    // ---------------------------------------------------------------- 3: Material-Liste chronologisch

    @Test
    void f3_materialListeChronologischKeinPlatzAnSeinerStelle() {
        material.speichern(profil, duplikat, blaetter(1, true));
        LernplanEntwurf e = entwurf();
        e.setMaterialModul(duplikat, true);
        List<LernplanWochenplan.MaterialZeile> zeilen = LernplanWochenplan.materialZeilen(lernplan.materialStuecke(profil, e), lernplan.materialOhnePlatz(profil, e));

        assertThat(zeilen).extracting(z -> z.stueck().freigabe()).isSorted();
        List<String> blaetterDesModuls = zeilen.stream().filter(z -> z.stueck().modulId() == duplikat).map(z -> z.stueck().titel()).toList();
        assertThat(blaetterDesModuls.subList(0, 3)).containsExactly("Blatt 1", "Blatt 2", "Blatt 3");
        assertThat(zeilen.stream().filter(z -> "Blatt 2".equals(z.stueck().titel()) && z.stueck().modulId() == duplikat).findFirst().orElseThrow().einheit())
                .as("Blatt 2 hat keinen Platz (lernfreie Zeit) und steht trotzdem an seiner Stelle").isNull();
    }

    // ---------------------------------------------------------------- 4: Plan komplett ändern

    @Test
    void f4_planKomplettAendernErsetztAlleOffenenEinheitenAbgehaktesBleibt() {
        List<KalenderTermin> vorher = kalender.termineImZeitraum(profil, HEUTE.minusDays(120), HEUTE.plusDays(200)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt()).toList();
        LernplanEntwurf e = entwurf();
        e.setZielStufe(Lernstufe.NERD);
        e.setPlanStart(HEUTE.plusDays(3));
        e.setLernfrei(List.of());

        lernplan.speichern(profil, e, null);

        List<KalenderTermin> nachher = kalender.termineImZeitraum(profil, HEUTE.minusDays(120), HEUTE.plusDays(200)).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT).toList();
        assertThat(nachher.stream().filter(KalenderTermin::aufgabeErledigt).count()).as("Abgehaktes bleibt").isEqualTo(vorher.size());
        for (int i = 0; i < nachher.size(); i++) {
            for (int j = i + 1; j < nachher.size(); j++) {
                KalenderTermin a = nachher.get(i);
                KalenderTermin b = nachher.get(j);
                assertThat(a.start().isBefore(b.ende()) && b.start().isBefore(a.ende())).as(a.start() + " / " + b.start()).isFalse();
            }
        }
        assertThat(nachher.stream().filter(t -> !t.aufgabeErledigt() && !t.start().toLocalDate().isBefore(HEUTE) && t.start().toLocalDate().isBefore(HEUTE.plusDays(3))))
                .as("vor dem neuen Planstart steht nichts Altes des Plans mehr").noneMatch(t -> t.titel() != null && t.titel().startsWith("Lerneinheit"));
    }

    // ---------------------------------------------------------------- 5: bestandene Module

    @Test
    void f5_bestandenesModulImPlanWarntUndErstDerKnopfNimmtEsHeraus() {
        String name = lernplan.plaene(profil).stream().filter(LernplanPlan::aktiv).findFirst().orElseThrow().module().get(0).modul();
        long modulId = modulService.alleModule(profil).stream().filter(m -> name.equals(m.name())).findFirst().orElseThrow().id();
        KlausurZeile zeile = klausur.klausurUebersicht(profil, true).stream().filter(z -> z.modulId() == modulId).findFirst().orElseThrow();
        modulService.ergebnisAendern(zeile.versuchId(), de.studienplaner.model.Versuchsergebnis.BESTANDEN, 2.0);

        List<LernplanService.BestandenImPlan> bestanden = lernplan.bestandeneImPlan(profil);
        assertThat(bestanden).anyMatch(b -> b.modulId() == modulId && b.offene() > 0);
        LernbilanzPanel panel = lernplan.lernbilanzPanel(zeile.versuchId());
        assertThat(panel.zustand()).isEqualTo(LernbilanzPanel.Zustand.BESTANDEN);
        assertThat(panel.imPlan()).as("Knopf im Klausur-Planer").isNotNull();
        assertThat(LernbilanzText.PANEL_BESTANDEN).isEqualTo("Modul ist schon bestanden.");
        assertThat(LernbilanzText.AUS_PLAN_NEHMEN).isEqualTo("Aus Lern-Plan nehmen");
        int offen = bestanden.stream().filter(b -> b.modulId() == modulId).findFirst().orElseThrow().offene();
        assertThat(lernplan.bestandeneImPlan(profil).stream().filter(b -> b.modulId() == modulId).findFirst().orElseThrow().offene())
                .as("nichts wird automatisch gelöscht").isEqualTo(offen);

        assertThat(lernplan.ausPlanNehmen(panel.imPlan().planId(), modulId)).isEqualTo(offen);
        assertThat(lernplan.bestandeneImPlan(profil)).noneMatch(b -> b.modulId() == modulId);
    }

    // ---------------------------------------------------------------- 6 und 7: Texte und Nachholen

    @Test
    void f6_versuchAufgebrauchtHeisstEndgueltig() {
        assertThat(ModulFeldText.ENDGUELTIG).isEqualTo("Endgültig");
        assertThat(ModulFeldText.ENDGUELTIG_VOLL).isEqualTo("Endgültig nicht bestanden.");
    }

    @Test
    void f7_schalterGiltFuerJedeWahlUndNutztDenErstenTagUeberDasTageslimit() {
        einstellung.setzen(profil, Option.LERN_TAGESLIMIT, 1); // 1 Stunde: eine Einheit von 90 Minuten passt nirgends
        LocalDate morgen = HEUTE.plusDays(1);

        long ohne = nachholen.vorschau(profil, NachholenService.Ab.MORGEN, false).vorschlaege().stream().filter(v -> v.neu() != null).count();
        List<NachholenService.Vorschlag> mit = nachholen.vorschau(profil, NachholenService.Ab.MORGEN, true).vorschlaege();

        assertThat(ohne).isZero();
        assertThat(mit).anyMatch(v -> v.neu() != null && !v.neu().datum().isBefore(morgen) && v.limitUeberschritten());
        assertThat(mit).allMatch(v -> v.neu() == null || !v.neu().datum().isBefore(morgen));
        assertThat(LernHeuteText.LIMIT_SCHALTER).isEqualTo("Tageslimit überschreiten");
        assertThat(LernHeuteText.LIMIT_HINWEIS).isEqualTo("Das Tageslimit darf überschritten werden.").doesNotContain("(").doesNotContain("Heute");
        assertThat(LernHeuteText.limitWarnung(2)).doesNotContain("heute");
    }
}
