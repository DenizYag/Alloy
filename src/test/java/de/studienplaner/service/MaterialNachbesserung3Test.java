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
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 3 (P3 bis P6, P8): Material-Stücke liegen nie außerhalb ihres Fensters (Freigabe bis Abgabe), ein Stück ohne Platz zählt nicht aufs Lernziel und
 * der Status zeigt dann nie "Reicht", der Schalter je Modul gilt im Verteiler, Ziehen vor die Freigabe warnt, eine Änderung des Materialplans ändert den Stempel
 * des Entwurfs, "Neu mischen" bleibt in der Woche. Erfundene Daten, feste Uhr (09.11.2026), Planstart Donnerstag 12.11.2026.
 */
@DataJpaTest
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, EinstellungService.class, ModulbereichService.class, MaterialNachbesserung3Test.Uhr.class})
class MaterialNachbesserung3Test {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FortschrittAbhakenTest.FesteUhr();
        }
    }

    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 24);
    private static final LocalDate DONNERSTAG = LocalDate.of(2026, 11, 12);

    @Autowired
    private MaterialplanService material;
    @Autowired
    private LernplanService lernplan;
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

    private void blaetter(int frist) {
        material.speichern(profil, mathe, new Materialtermine.Eingabe(LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 16), 1, frist,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 11, DayOfWeek.MONDAY, LocalTime.of(10, 0))), List.of()));
    }

    private LernplanEntwurf entwurf(Boolean stoff) {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        e.setPlanStart(DONNERSTAG);
        if (stoff != null) {
            e.setMaterialModul(mathe, stoff);
        }
        return e;
    }

    private void freieTage(DayOfWeek... tage) {
        int maske = 0;
        for (DayOfWeek tag : tage) {
            maske |= 1 << (tag.getValue() - 1);
        }
        einstellung.setzen(profil, Option.LERN_FREIE_TAGE, maske);
    }

    private static Map<LocalDate, Long> proWoche(List<LernplanAnalyse.Einheit> einheiten) {
        Map<LocalDate, Long> karte = new TreeMap<>();
        einheiten.forEach(e -> karte.merge(e.datum().minusDays(e.datum().getDayOfWeek().getValue() - 1L), 1L, Long::sum));
        return karte;
    }

    @Test
    void keinPlatzImFensterDasStueckLiegtNieDanebenZaehltNichtAufsZielUndDerStatusIstNieReicht() {
        // Lauf Wiederkehr: erst die freien Tage, dann der Materialplan. Seit das Speichern denselben Verteiler nutzt, legt es sonst am Montag eine Einheit an
        // (vorher fand es bei Frist 1 Tag nie Platz), und die zählt bei Stoff Aus als geplant.
        freieTage(DayOfWeek.MONDAY, DayOfWeek.TUESDAY); // Montag und Dienstag sind belegt
        blaetter(1); // Frist 1 Tag: Das Fenster eines Blattes ist nur sein Montag
        int ohneStoff = lernplan.analyse(profil, entwurf(false)).einheiten().size();

        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, entwurf(true));

        assertThat(an.stueck()).as("außerhalb des Fensters wird nichts gesetzt (nie am Donnerstag)").isEmpty();
        assertThat(an.ergebnis().einheiten()).as("ohne Platz zählt das Stück nicht aufs Ziel: dieselben Einheiten wie ohne Stoff").hasSize(ohneStoff);
        assertThat(MaterialplanText.keinPlatzAnzahl(an.ergebnis().module())).as("Zahl für die orange Zeile in Schritt 2").isEqualTo(11);
        assertThat(LernplanStatus.von(an.ergebnis().module().get(0))).as("fehlende Stücke: nie Reicht").isNotEqualTo(LernplanStatus.REICHT);
        assertThat(LernplanStatus.materialFehlt(an.ergebnis().module().get(0))).isTrue();
    }

    @Test
    void jedesStueckLiegtZwischenFreigabeUndAbgabeAuchMitPlanstartDonnerstag() {
        blaetter(2);

        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, entwurf(true));

        assertThat(an.stueck()).hasSize(11);
        an.stueck().forEach((einheit, stueck) -> assertThat(MaterialPlatzierung.fensterSperre(stueck, einheit.datum(), einheit.beginn(), einheit.dauerMinuten())).as(stueck.titel()).isEmpty());
        assertThat(LernplanStatus.materialFehlt(an.ergebnis().module().get(0))).isFalse();
    }

    @Test
    void derSchalterJeModulGiltImVerteiler() {
        blaetter(2);

        LernplanService.AnalyseDetail aus = lernplan.analyseDetail(profil, entwurf(false));
        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, entwurf(true));

        assertThat(aus.stueck()).as("Aus: keine Stücke eingeplant").isEmpty();
        assertThat(an.stueck()).as("An: alle elf Stücke").hasSize(11);
        assertThat(lernplan.materialModule(profil, entwurf(true))).containsEntry(mathe, true);
        assertThat(lernplan.materialModule(profil, entwurf(false))).containsEntry(mathe, false);
    }

    @Test
    void einMaterialStueckVorDieFreigabeOderHinterDieFristZiehenSperrtImmer() {
        // Lauf Wiederkehr: das Fenster prüft nur noch die Sperre (eine Regel, ein Ort); die Warnung nach Datum ist entfallen.
        blaetter(2);
        LernplanEntwurf e = entwurf(true);
        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, e);
        LernplanAnalyse.Einheit alt = an.stueck().keySet().stream().min(java.util.Comparator.comparing(LernplanAnalyse.Einheit::datum)).orElseThrow();
        MaterialPlatzierung.Stueck stueck = an.stueck().get(alt);

        LernplanAnalyse.Einheit davor = new LernplanAnalyse.Einheit(alt.modulId(), stueck.freigabe().minusDays(3), alt.startMinute(), alt.dauerMinuten());
        assertThat(lernplan.verschiebenSperre(profil, e, alt, davor)).as("vor der Freigabe").get().asString().contains("verfügbar");
        LernplanAnalyse.Einheit dahinter = new LernplanAnalyse.Einheit(alt.modulId(), stueck.faellig().plusDays(2), alt.startMinute(), alt.dauerMinuten());
        assertThat(lernplan.verschiebenSperre(profil, e, alt, dahinter)).as("hinter der Frist").get().asString().contains("abgegeben");
    }

    @Test
    void eineAenderungDesMaterialplansAendertDasErgebnisDerAnalyseSoRechnetWeiterNeu() {
        blaetter(2);
        LernplanEntwurf e = entwurf(true);
        LernplanAnalyse.Ergebnis vorher = lernplan.analyse(profil, e);
        assertThat(lernplan.analyse(profil, e)).as("ohne Änderung gleich: Weiter rechnet nicht unnötig neu").isEqualTo(vorher);

        material.speichern(profil, mathe, new Materialtermine.Eingabe(LocalDate.of(2026, 11, 10), LocalDate.of(2027, 2, 16), 1, 2,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, LocalTime.of(10, 0)),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 5, DayOfWeek.MONDAY, LocalTime.of(10, 0))), List.of())); // nur noch 5 Blätter

        assertThat(lernplan.analyse(profil, e)).as("Materialplan geändert: anderes Ergebnis").isNotEqualTo(vorher);
    }

    @Test
    void neuMischenBleibtInDerWocheDieEinheitenJeWocheBleibenUndDieStueckeLiegenFest() {
        blaetter(2);
        LernplanEntwurf e = entwurf(true);
        LernplanService.AnalyseDetail standard = lernplan.analyseDetail(profil, e);

        boolean gemischt = false;
        for (long startwert = 1; startwert <= 8 && !gemischt; startwert++) {
            gemischt = lernplan.mischen(profil, e, startwert);
        }

        if (gemischt) {
            LernplanService.AnalyseDetail neu = lernplan.analyseDetail(profil, e);
            assertThat(proWoche(neu.ergebnis().einheiten())).as("Einheiten je Woche unverändert").isEqualTo(proWoche(standard.ergebnis().einheiten()));
            assertThat(neu.stueck().keySet()).as("Stücke bleiben in ihrem Fenster liegen").isEqualTo(standard.stueck().keySet());
        }
        assertThat(gemischt).as("mindestens ein Startwert gibt eine andere Verteilung").isTrue();
    }
}
