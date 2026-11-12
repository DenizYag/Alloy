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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 5 mit Datenbank, Uhr Montag 09.11.2026 16:00: N2 "Nachholen ab" (Heute, Morgen, In 3 Tagen, In 1 Woche), der Grund, wenn heute nicht alles passt, der
 * Schalter "Tageslimit heute überschreiten" und "Blatt n nachholen" ab einem späteren Tag; N1 das Fenster eines Blatts mit Uhrzeit. Erfundene Daten.
 */
@DataJpaTest
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, EinstellungService.class, ModulbereichService.class, Nachbesserung5NachholenTest.Uhr.class})
class Nachbesserung5NachholenTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-09T16:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 10);

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Long profil;
    private Long alpha;
    private Long beta;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Beispielfach Ny", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        alpha = modulService.modulAnlegen(profil, "Beispielmodul Alpha", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        beta = modulService.modulAnlegen(profil, "Beispielmodul Beta", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(alpha, 3, 1, PRUEFUNG, LocalTime.of(9, 0), "H1");
        modulService.einplanen(beta, 3, 1, PRUEFUNG, LocalTime.of(14, 0), "H2");
    }

    private void einheit(Long modul, String titel, LocalDate tag, LocalTime von, LocalTime bis) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), von, bis, tag, tag, null, null,
                null, null, null, null), true);
    }

    /** Heute sind schon 300 Minuten für Alpha geplant (Limit 6 Stunden): Eine überfällige Einheit von Beta (90 Minuten) passt nicht mehr hinein. */
    private void vollerHeutigerTagUndEineUeberfaelligeEinheit() {
        einheit(alpha, "Beispielwiederholung Eins", HEUTE, LocalTime.of(9, 0), LocalTime.of(11, 30));
        einheit(alpha, "Beispielwiederholung Zwei", HEUTE, LocalTime.of(12, 30), LocalTime.of(15, 0));
        einheit(beta, "Beispielwiederholung Beta", HEUTE.minusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 30));
    }

    @Test
    void n2_beiHeuteKommtDieEinheitAufDieErstenFreienTageUndDieZeileNenntDenGrund() {
        vollerHeutigerTagUndEineUeberfaelligeEinheit();

        NachholenService.Vorschau v = nachholen.vorschau(profil, NachholenService.Ab.HEUTE, false);

        assertThat(v.vorschlaege()).hasSize(1);
        assertThat(v.vorschlaege().get(0).neu()).isNotNull();
        assertThat(v.vorschlaege().get(0).neu().datum()).as("heute passt wegen des Tageslimits nichts mehr").isAfter(HEUTE);
        assertThat(v.heuteGrund()).isEqualTo(VerteilerText.GRUND_TAGESLIMIT);
        assertThat(LernHeuteText.heuteKeinPlatz(v.heuteGrund())).isEqualTo("Heute ist kein Platz mehr: Tageslimit erreicht.");
        assertThat(v.vorschlaege().get(0).limitUeberschritten()).isFalse();
    }

    @Test
    void n2_mitDemSchalterLiegtDieEinheitHeuteUeberDemLimitMitWarnungUndAbstandUndPausenGeltenWeiter() {
        vollerHeutigerTagUndEineUeberfaelligeEinheit();

        NachholenService.Vorschau v = nachholen.vorschau(profil, NachholenService.Ab.HEUTE, true);

        NachholenService.Vorschlag vorschlag = v.vorschlaege().get(0);
        assertThat(vorschlag.neu().datum()).isEqualTo(HEUTE);
        assertThat(vorschlag.neu().startMinute()).as("nicht vor jetzt (16:00)").isGreaterThanOrEqualTo(16 * 60);
        assertThat(vorschlag.neu().startMinute() + vorschlag.neu().dauerMinuten()).as("im Lernfenster").isLessThanOrEqualTo(20 * 60);
        assertThat(vorschlag.limitUeberschritten()).as("orange Warnung").isTrue();
        assertThat(v.heuteGrund()).as("alles liegt heute: keine Grundzeile").isNull();
        assertThat(nachholen.verschieben(profil, v.vorschlaege())).isEqualTo(1);
        assertThat(kalender.termineImZeitraum(profil, HEUTE, HEUTE).stream().filter(t -> "Beispielwiederholung Beta".equals(t.titel()))).as("bestätigt: die Einheit liegt heute").hasSize(1);
    }

    @Test
    void n2_ohneSchalterBleibtDasStandardverhaltenUndDasAltevorschauWirktWieHeute() {
        vollerHeutigerTagUndEineUeberfaelligeEinheit();

        assertThat(nachholen.vorschau(profil)).isEqualTo(nachholen.vorschau(profil, NachholenService.Ab.HEUTE, false).vorschlaege());
    }

    @Test
    void n2_nachholenAbMorgenInDreiTagenInEinerWocheKommtNieVorDemGewaehltenTag() {
        vollerHeutigerTagUndEineUeberfaelligeEinheit();

        for (NachholenService.Ab ab : NachholenService.Ab.values()) {
            NachholenService.Vorschau v = nachholen.vorschau(profil, ab, false);
            assertThat(v.vorschlaege()).hasSize(1);
            assertThat(v.vorschlaege().get(0).neu()).as(ab.name()).isNotNull();
            assertThat(v.vorschlaege().get(0).neu().datum()).as(ab.name()).isAfterOrEqualTo(HEUTE.plusDays(Math.max(ab.tage(), ab == NachholenService.Ab.HEUTE ? 1 : 0)));
            if (ab != NachholenService.Ab.HEUTE) {
                assertThat(v.heuteGrund()).as("die Grundzeile gibt es nur bei Heute").isNull();
            }
        }
        // der Schalter wirkt nur bei Heute
        assertThat(nachholen.vorschau(profil, NachholenService.Ab.MORGEN, true).vorschlaege().get(0).limitUeberschritten()).isFalse();
    }

    @Test
    void n2_blattNachholenGiltAuchAbMorgen() {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt 1", alpha, null, null, null, null, null, null, null, null,
                LocalTime.of(10, 0), null, null, HEUTE.minusDays(3), LocalTime.of(10, 0), HEUTE.minusDays(10)));

        NachholenService.Vorschau v = nachholen.vorschau(profil, NachholenService.Ab.MORGEN, false);

        assertThat(v.vorschlaege()).hasSize(1);
        assertThat(v.vorschlaege().get(0).einheit().titel()).isEqualTo("Blatt 1 nachholen");
        assertThat(v.vorschlaege().get(0).neu().datum()).isAfterOrEqualTo(HEUTE.plusDays(1)).isBefore(PRUEFUNG);
        assertThat(nachholen.ueberfaelligeBlaetter(profil)).as("Frist vorbei bleibt sichtbar").isEqualTo(1);
    }

    // ---------------------------------------------------------------- N1 mit Datenbank

    @Test
    void n1_einBlattMitFristEinTagLiegtImFensterMontag10UhrBisDienstag10Uhr() {
        material.speichern(profil, alpha, new Materialtermine.Eingabe(LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 2), 1, 1,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 3, DayOfWeek.MONDAY, LocalTime.of(10, 0))), List.of()));
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setMaterialAlsEinheiten(true);

        LernplanService.AnalyseDetail d = lernplan.analyseDetail(profil, e);

        assertThat(d.stueck()).hasSize(3);
        d.stueck().forEach((einheit, stueck) -> {
            assertThat(stueck.faelligZeit()).as("die Abgabe hat dieselbe Uhrzeit wie die Freigabe").isEqualTo(LocalTime.of(10, 0));
            assertThat(MaterialPlatzierung.fensterSperre(stueck, einheit.datum(), einheit.beginn(), einheit.dauerMinuten())).as(stueck.titel() + " liegt im Fenster").isEmpty();
            assertThat(einheit.datum()).isAfterOrEqualTo(stueck.freigabe()).isBeforeOrEqualTo(stueck.faellig());
        });
        assertThat(d.ergebnis().einheiten().stream().filter(x -> !d.stueck().containsKey(x))).as("die normalen Lerneinheiten haben keinen Stück-Titel").isNotEmpty();
    }
}
