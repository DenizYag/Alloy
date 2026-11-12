package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 2: 11 Übungsblätter (Montag, Freigabe 10:00, erstes Datum Dienstag 10.11.2026, bis 16.02.2027, jede Woche), Plan mit "Stoff einplanen" An,
 * Lerndauer 90 Minuten. Jedes Blatt bekommt genau eine Einheit zwischen Freigabe und Abgabe, mit allen Regeln; fehlt der Platz, gibt es eine Warnung und keinen
 * Zwang; Plan und Fortschritt rechnen mit derselben Dauer; "Neu mischen" hält die Regeln. Erfundene Daten, feste Uhr (09.11.2026, 12:00).
 */
@DataJpaTest
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, EinstellungService.class, ModulbereichService.class, MaterialBlaetterTest.Uhr.class})
class MaterialBlaetterTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FortschrittAbhakenTest.FesteUhr();
        }
    }

    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 24);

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
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Mathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, PRUEFUNG, LocalTime.of(9, 0), "H1");
        einstellung.setzen(profil, Option.EINHEITSDAUER, 90);
    }

    private void blaetter(int frist, LocalTime freigabe) {
        material.speichern(profil, mathe, new Materialtermine.Eingabe(LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 16), 1, frist,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, freigabe),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, freigabe),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 11, DayOfWeek.MONDAY, freigabe)), List.of()));
    }

    private LernplanEntwurf entwurf() {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        return e;
    }

    private void freieTage(DayOfWeek... tage) {
        int maske = 0;
        for (DayOfWeek tag : tage) {
            maske |= 1 << (tag.getValue() - 1);
        }
        einstellung.setzen(profil, Option.LERN_FREIE_TAGE, maske);
    }

    @Test
    void elfBlaetterGebenElfEinheitenJedeZwischenFreigabeUndAbgabeMitDerLerndauer() {
        blaetter(2, LocalTime.of(10, 0));
        int ohneMaterial = lernplan.analyse(profil, entwurf()).einheiten().size();

        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, entwurf());

        assertThat(detail.stueck()).as("11 Blätter, 11 Einheiten (nicht eine)").hasSize(11);
        assertThat(detail.stueck().values()).extracting(MaterialPlatzierung.Stueck::titel).doesNotHaveDuplicates();
        detail.stueck().forEach((einheit, stueck) -> {
            assertThat(einheit.dauerMinuten()).as(stueck.titel() + " dauert so lang wie eine Lerneinheit").isEqualTo(90);
            assertThat(einheit.datum()).as(stueck.titel() + " nicht vor der Freigabe").isAfterOrEqualTo(stueck.freigabe());
            assertThat(einheit.datum()).as(stueck.titel() + " vor der Abgabe (Mittwoch 10:00)").isBefore(stueck.faellig());
            assertThat(einheit.datum().getDayOfWeek()).isIn(DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
        });
        assertThat(detail.ergebnis().einheiten()).as("die Stücke zählen auf das Ziel: gleich viele Einheiten wie ohne Material").hasSize(ohneMaterial);
        assertThat(detail.ergebnis().module().get(0).warnungen()).isEmpty();
    }

    @Test
    void amFreigabetagLiegtDieEinheitNieVorDerUhrzeitDerFreigabe() {
        blaetter(2, LocalTime.of(15, 0));

        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, entwurf());

        assertThat(detail.stueck()).hasSize(11);
        detail.stueck().forEach((einheit, stueck) -> {
            if (einheit.datum().equals(stueck.freigabe())) {
                assertThat(einheit.startMinute()).as(stueck.titel() + " am Freigabetag erst ab 15:00").isGreaterThanOrEqualTo(15 * 60);
            }
        });
    }

    @Test
    void einLernfreierTagBleibtFreiUndDieEinheitWeichtAufDenAnderenTagAus() {
        blaetter(2, LocalTime.of(10, 0));
        freieTage(DayOfWeek.MONDAY);

        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, entwurf());

        assertThat(detail.stueck()).hasSize(11);
        assertThat(detail.stueck().keySet()).allSatisfy(e -> assertThat(e.datum().getDayOfWeek()).as("nie am freien Montag").isEqualTo(DayOfWeek.TUESDAY));
    }

    @Test
    void fehltDerPlatzGibtEsEineWarnungMitZahlUndRatUndKeinenZwang() {
        blaetter(1, LocalTime.of(10, 0)); // Frist 1 Tag: Abgabe Dienstag 10:00, das Fenster ist nur der Montag
        freieTage(DayOfWeek.MONDAY);

        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, entwurf());

        assertThat(detail.stueck()).as("nichts wird erzwungen").isEmpty();
        assertThat(MaterialplanText.keinPlatzAnzahl(detail.ergebnis().module())).isEqualTo(11);
        assertThat(MaterialplanText.keinPlatzHinweis(11)).isEqualTo("Für 11 Stücke Lernmaterial ist vor der Frist kein Platz frei. Verlängere die Frist oder ändere die lernfreie Zeit.");
        assertThat(MaterialplanText.keinPlatzHinweis(1)).startsWith("Für 1 Stück Lernmaterial");
        assertThat(MaterialplanText.keinPlatzHinweis(0)).isNull();
    }

    @Test
    void planUndFortschrittRechnenMitDerselbenDauerWieEineNormaleEinheit() {
        blaetter(2, LocalTime.of(10, 0));
        LernplanPlan plan = lernplan.speichern(profil, entwurf(), null);
        List<KalenderTermin> termine = kalender.termineImZeitraum(profil, LocalDate.of(2026, 11, 1), LocalDate.of(2027, 3, 31));
        List<KalenderTermin> einheiten = termine.stream().filter(t -> t.art() == de.studienplaner.model.KalenderArt.LERNEINHEIT).toList();
        assertThat(einheiten).allSatisfy(t -> assertThat(java.time.Duration.between(t.start(), t.ende()).toMinutes()).as(t.titel()).isEqualTo(90));
        int geplant = einheiten.size() * 90;
        assertThat(lernplan.plaene(profil).get(0).module().get(0).geplantMin()).as("Plan: jede Einheit 90 Minuten, die Stücke eingeschlossen").isEqualTo(geplant);

        KalenderTermin blatt1 = einheiten.stream().filter(t -> "Blatt 1 bearbeiten".equals(t.titel())).findFirst().orElseThrow();
        kalender.erledigtSetzen(blatt1.eintragId(), blatt1.ursprungStart(), true);

        assertThat(lernplan.plaene(profil).get(0).module().get(0).erledigtMin()).as("Fortschritt: das Stück zählt einmal mit 90 Minuten").isEqualTo(90);
        assertThat(plan.module()).isNotEmpty();
    }

    @Test
    void neuMischenLegtDieEinheitenAufAndereTageUndHaeltAlleRegeln() {
        blaetter(2, LocalTime.of(10, 0));
        LernplanEntwurf e = entwurf();
        LernplanService.AnalyseDetail standard = lernplan.analyseDetail(profil, e);

        assertThat(lernplan.mischen(profil, e, 4711L)).isTrue();

        LernplanService.AnalyseDetail gemischt = lernplan.analyseDetail(profil, e);
        assertThat(e.mischStart()).isEqualTo(4711L);
        assertThat(gemischt.ergebnis().einheiten()).as("gleich viele Einheiten").hasSameSizeAs(standard.ergebnis().einheiten());
        assertThat(gemischt.stueck().keySet()).as("die Blätter bleiben in ihrem Fenster liegen").isEqualTo(standard.stueck().keySet());
        List<LernplanAnalyse.Einheit> frei = gemischt.ergebnis().einheiten().stream().filter(x -> !gemischt.stueck().containsKey(x)).toList();
        List<LernplanAnalyse.Einheit> freiVorher = standard.ergebnis().einheiten().stream().filter(x -> !standard.stueck().containsKey(x)).toList();
        assertThat(frei).as("mindestens ein Teil wechselt den Tag").isNotEqualTo(freiVorher);
        assertThat(LernplanMischer.andereTage(freiVorher, frei)).isTrue();
        LernplanService.Platzkontext kontext = lernplan.platzkontext(profil, LocalDate.of(2026, 11, 1), PRUEFUNG);
        for (LernplanAnalyse.Einheit x : gemischt.ergebnis().einheiten()) {
            List<LernplanAnalyse.Einheit> andere = gemischt.ergebnis().einheiten().stream().filter(y -> y != x).toList();
            assertThat(Verteilerregeln.verstoesse(kontext.optionen(), kontext.belegt(), andere, x)).as(x.toString()).isEmpty();
            assertThat(x.datum()).as("vor der Prüfung").isBefore(PRUEFUNG);
        }
        // gleicher Startwert, gleiche Verteilung
        LernplanEntwurf zweiter = entwurf();
        zweiter.setMischStart(4711L);
        assertThat(lernplan.analyse(profil, zweiter).einheiten()).containsExactlyInAnyOrderElementsOf(gemischt.ergebnis().einheiten());
        // Neu berechnen: Standard-Verteilung
        e.setMischStart(null);
        assertThat(lernplan.analyse(profil, e).einheiten()).containsExactlyInAnyOrderElementsOf(standard.ergebnis().einheiten());
    }

    @Test
    void derStartwertBleibtImZwischengespeichertenEntwurf() {
        LernplanEntwurf e = entwurf();
        e.setMischStart(99L);

        LernplanEntwurf zurueck = LernplanEntwurf.aus(EntwurfJson.lesen(EntwurfJson.schreiben(e.alsDaten()), LernplanEntwurf.Daten.class));

        assertThat(zurueck.mischStart()).isEqualTo(99L);
        assertThat(zurueck.veraendert(entwurf())).isTrue();
        assertThat(zurueck.kopie().mischStart()).isEqualTo(99L);
        assertThat(LernplanEntwurf.aus(EntwurfJson.lesen(EntwurfJson.schreiben(entwurf().alsDaten()), LernplanEntwurf.Daten.class)).mischStart()).isNull();
    }
}
