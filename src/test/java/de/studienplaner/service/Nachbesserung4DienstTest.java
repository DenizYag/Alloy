package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 4 mit Datenbank: Q4 die harte Sperre des Dienstes, Q5 überfällige Blätter nachholen, Q6 "Neu mischen" ergibt immer eine andere Verteilung.
 * Erfundene Daten, feste Uhr (09.11.2026, 12:00).
 */
@DataJpaTest
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, EinstellungService.class, ModulbereichService.class, Nachbesserung4DienstTest.Uhr.class})
class Nachbesserung4DienstTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FortschrittAbhakenTest.FesteUhr();
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 10);

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungService einstellung;

    private Long profil;
    private Long mathe;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Beispielfach Mu", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Beispielmathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, PRUEFUNG, LocalTime.of(9, 0), "H1");
    }

    private void blatt(String titel, int fristVorTagen) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, mathe, null, null, null, null, null, null, null, null,
                LocalTime.of(10, 0), null, null, HEUTE.minusDays(fristVorTagen), LocalTime.of(10, 0), HEUTE.minusDays(fristVorTagen + 7)));
    }

    private void einheit(String titel, LocalDate tag) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, mathe, null, null, Set.of(tag.getDayOfWeek()), LocalTime.of(9, 0),
                LocalTime.of(10, 30), tag, tag, null, null, null, null, null, null), true);
    }

    private List<KalenderTermin> termine() {
        return kalender.termineImZeitraum(profil, HEUTE.minusDays(60), PRUEFUNG);
    }

    // ---------------------------------------------------------------- Q5

    @Test
    void q5_einUeberfaelligesBlattBekommtEineNachholEinheitHeuteAbJetztVorDerPruefung() {
        blatt("Blatt 1", 3);
        blatt("Blatt 2", 5);

        List<NachholenService.Vorschlag> vorschau = nachholen.vorschau(profil);

        assertThat(vorschau).extracting(v -> v.einheit().titel()).as("zwei überfällige Blätter, zwei Einheiten, älteste zuerst").containsExactly("Blatt 2 nachholen", "Blatt 1 nachholen");
        int einheitMin = einstellung.lernOptionen(profil).einheitMinuten();
        for (NachholenService.Vorschlag v : vorschau) {
            assertThat(v.neu()).as(v.einheit().titel() + " hat einen Platz, obwohl die Frist vorbei ist").isNotNull();
            assertThat(v.neu().dauerMinuten()).as("Dauer wie eine Lerneinheit").isEqualTo(einheitMin);
            assertThat(v.neuBeginn()).as("nicht in der Vergangenheit").isAfterOrEqualTo(HEUTE.atTime(12, 0));
            assertThat(v.neu().datum()).as("vor dem Prüfungstermin").isBefore(PRUEFUNG);
        }
        assertThat(vorschau.get(0).neuBeginn()).as("heute ab jetzt zuerst").isEqualTo(HEUTE.atTime(vorschau.get(0).neu().beginn()));
        assertThat(vorschau.get(0).neu().datum()).isEqualTo(HEUTE);
        assertThat(vorschau.get(0).einheit().beginn().toLocalDate()).as("alt = die Abgabe des Blatts").isEqualTo(HEUTE.minusDays(5));
        assertThat(nachholen.ueberfaelligeBlaetter(profil)).as("Hinweis Frist vorbei: beide Blätter").isEqualTo(2);
    }

    @Test
    void q5_nachBestaetigungBleibtDasBlattLiegenUndDieEinheitZaehltNieDoppelt() {
        blatt("Blatt 1", 3);
        int angelegt = nachholen.verschieben(profil, nachholen.vorschau(profil));

        assertThat(angelegt).isEqualTo(1);
        List<KalenderTermin> termine = termine();
        KalenderTermin einheit = termine.stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT).findFirst().orElseThrow();
        assertThat(einheit.titel()).isEqualTo("Blatt 1 nachholen");
        assertThat(einheit.modulName()).isEqualTo("Beispielmathe");
        assertThat(termine.stream().filter(t -> t.art() == KalenderArt.UEBUNGSBLATT)).as("das Blatt bleibt am Datum").hasSize(1);
        // Lauf Wiederkehr: Das Blatt wird nachgeholt (Einheit ab heute) und steht darum weder in Karte noch Box noch Fenster (vorher: Karte 1, Fenster leer).
        assertThat(nachholen.ueberfaelligeBlaetter(profil)).as("das Blatt wird nachgeholt").isZero();
        assertThat(nachholen.vorschau(profil)).as("keine zweite Einheit für dasselbe Blatt").isEmpty();
        assertThat(nachholen.fortschritt(profil).ueberfaellig()).as("die Box zählt wie das Fenster").isZero();

        MaterialZaehlung.Minuten vorher = MaterialZaehlung.zaehle(termine, "Beispielmathe", HEUTE, d -> true, 120);
        assertThat(vorher.faellig()).as("Blatt und Einheit zusammen: eine Einheit fällig").isEqualTo(120);
        assertThat(vorher.erledigt()).isZero();
        kalender.erledigtSetzen(einheit.eintragId(), einheit.ursprungStart(), true);
        MaterialZaehlung.Minuten nachher = MaterialZaehlung.zaehle(termine(), "Beispielmathe", HEUTE, d -> true, 120);
        assertThat(nachher.erledigt()).as("die Nachhol-Einheit zählt nie zusätzlich").isEqualTo(120);
        assertThat(nachher.faellig()).isEqualTo(120);
    }

    @Test
    void q5_eineUeberfaelligeArbeitsEinheitEinesBlattsFindetPlatzDieFristWirdNichtMehrGeprueft() {
        blatt("Blatt 2", 3);
        einheit("Blatt 2 bearbeiten", HEUTE.minusDays(2));

        List<NachholenService.Vorschlag> vorschau = nachholen.vorschau(profil);

        assertThat(vorschau).as("die Einheit, kein zusätzliches Blatt").hasSize(1);
        assertThat(vorschau.get(0).einheit().titel()).isEqualTo("Blatt 2 bearbeiten");
        assertThat(vorschau.get(0).neu()).as("vorher: kein Platz, weil das Fenster in der Vergangenheit endete").isNotNull();
        assertThat(vorschau.get(0).neu().datum()).isBefore(PRUEFUNG);
    }

    @Test
    void q5_dieVerteilerRegelnGeltenAuchFuerNachholEinheiten() {
        blatt("Blatt 1", 3);
        blatt("Blatt 2", 4);
        blatt("Blatt 3", 5);

        List<NachholenService.Vorschlag> vorschau = nachholen.vorschau(profil);
        LernplanService.Platzkontext kontext = lernplan.platzkontext(profil, HEUTE.minusDays(5), PRUEFUNG);
        List<LernplanAnalyse.Einheit> neu = vorschau.stream().map(NachholenService.Vorschlag::neu).toList();

        assertThat(neu).hasSize(3).doesNotContainNull();
        for (LernplanAnalyse.Einheit e : neu) {
            List<LernplanAnalyse.Einheit> andere = new java.util.ArrayList<>(neu);
            andere.remove(e);
            assertThat(Verteilerregeln.verstoesse(kontext.optionen(), kontext.belegt(), andere, e)).as(e.toString()).isEmpty();
        }
    }

    // ---------------------------------------------------------------- Q4 (Dienst)

    private void blaetter() {
        material.speichern(profil, mathe, new Materialtermine.Eingabe(LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 2), 1, 2,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.THURSDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.THURSDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 6, DayOfWeek.THURSDAY, LocalTime.of(10, 0))), List.of()));
    }

    private LernplanEntwurf entwurf() {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setMaterialAlsEinheiten(true);
        return e;
    }

    @Test
    void q4_derDienstSperrtEineMaterialEinheitVorDerFreigabeUndHinterDerFristAberNichtDieNormaleLerneinheit() {
        blaetter();
        LernplanEntwurf e = entwurf();
        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, e);
        assertThat(detail.stueck()).as("Blätter mit Einheiten").isNotEmpty();
        LernplanAnalyse.Einheit blattEinheit = detail.stueck().keySet().iterator().next();
        MaterialPlatzierung.Stueck stueck = detail.stueck().get(blattEinheit);

        LernplanAnalyse.Einheit vorFreigabe = new LernplanAnalyse.Einheit(blattEinheit.modulId(), stueck.freigabe().minusDays(1), 9 * 60, 90);
        LernplanAnalyse.Einheit nachFrist = new LernplanAnalyse.Einheit(blattEinheit.modulId(), stueck.faellig().plusDays(1), 9 * 60, 90);
        LernplanAnalyse.Einheit imFenster = new LernplanAnalyse.Einheit(blattEinheit.modulId(), stueck.faellig().minusDays(1), 18 * 60, 90);

        assertThat(lernplan.verschiebenSperre(profil, e, blattEinheit, vorFreigabe)).hasValueSatisfying(g -> assertThat(g).startsWith(stueck.titel() + " ist erst ab "));
        assertThat(lernplan.verschiebenSperre(profil, e, blattEinheit, nachFrist)).hasValueSatisfying(g -> assertThat(g).contains("abgegeben"));
        assertThat(lernplan.verschiebenSperre(profil, e, blattEinheit, imFenster)).as("im Fenster geht es (höchstens eine Warnung)").isEmpty();
        LernplanAnalyse.Einheit frei = detail.ergebnis().einheiten().stream().filter(x -> !detail.stueck().containsKey(x)).findFirst().orElseThrow();
        assertThat(lernplan.verschiebenSperre(profil, e, frei, new LernplanAnalyse.Einheit(frei.modulId(), HEUTE.plusDays(1), 9 * 60, frei.dauerMinuten())))
                .as("eine normale Lerneinheit wird nie gesperrt").isEqualTo(Optional.empty());
        assertThat(lernplan.materialStuecke(profil, e)).isEqualTo(detail.stueck());
    }

    // ---------------------------------------------------------------- Q6

    @Test
    void q6_jederKlickErgibtEineAndereVerteilungDerDienstProbiertBisZu20Startwerte() {
        blaetter();
        LernplanEntwurf e = entwurf();
        Random zufall = new Random(7);

        int gelungen = 0;
        for (int klick = 0; klick < 25; klick++) {
            List<LernplanAnalyse.Einheit> vorher = lernplan.analyseDetail(profil, e).ergebnis().einheiten();
            boolean ok = lernplan.mischen(profil, e, zufall.nextLong());
            if (!ok) {
                continue; // die Blase "Keine andere Verteilung möglich." steht nur, wenn 20 Startwerte nichts Neues ergeben
            }
            gelungen++;
            List<LernplanAnalyse.Einheit> nachher = lernplan.analyseDetail(profil, e).ergebnis().einheiten();
            assertThat(LernplanMischer.andereTage(vorher, nachher)).as("Klick " + klick + ": sichtbar eine andere Verteilung").isTrue();
        }
        assertThat(gelungen).as("fast jeder Klick ergibt eine neue Verteilung").isGreaterThanOrEqualTo(23);
        assertThat(LernplanService.MISCH_VERSUCHE).isEqualTo(20);
    }
}
