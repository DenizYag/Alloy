package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lern-Plan mit Material (Option "Lernmaterial als Einheiten verwenden"): Der Verteiler zählt die Stücke auf das Ziel und setzt sie im Fenster (nicht vor der
 * Freigabe, Blätter vor der Abgabe, nie nach der Prüfung); Aus verhält sich wie bisher; keine doppelten Einheiten; Warnung statt Zwang; Ziehen und Nachholen
 * halten das Fenster. Erfundene Daten, feste Uhr mitten im Semester.
 */
@DataJpaTest
@Import({NachholenService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, LernplanMaterialTest.Uhr.class})
class LernplanMaterialTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return new FortschrittAbhakenTest.FesteUhr();
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private KalendereintragRepository kalenderRepository;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Long profil;
    private Long mathe;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modulService.modulAnlegen(profil, "Mathe", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
    }

    private LernplanEntwurf entwurf(Boolean material) {
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        e.setMaterialAlsEinheiten(material);
        return e;
    }

    private void blattAnlegen(String titel, int frei, int abgabe) {
        stueckAnlegen(KalenderArt.UEBUNGSBLATT, titel, frei, abgabe);
    }

    private void stueckAnlegen(KalenderArt art, String titel, int frei, int faellig) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(art, titel, mathe, null, null, null, null, null, null, null, null, LocalTime.of(10, 0), null, null,
                HEUTE.plusDays(faellig), LocalTime.of(10, 0), HEUTE.plusDays(frei)));
    }

    private List<KalenderTermin> termine(KalenderArt art) {
        return kalender.termineImZeitraum(profil, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31)).stream().filter(t -> t.art() == art).toList();
    }

    private void vierBlaetter() {
        blattAnlegen("Blatt 1", 1, 8);
        blattAnlegen("Blatt 2", 8, 15);
        blattAnlegen("Blatt 3", 15, 22);
        blattAnlegen("Blatt 4", 22, 29);
    }

    @Test
    void anZaehltDieStueckeAufDasZielUndSetztNurDenRestAlsFreieEinheiten() {
        int ohne = lernplan.analyse(profil, entwurf(null)).einheiten().size();
        vierBlaetter();

        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, entwurf(true));

        assertThat(an.ergebnis().einheiten()).as("gleiches Ziel: vier Stücke und der Rest").hasSize(ohne);
        assertThat(an.stueck()).as("vier Material-Einheiten").hasSize(4);
        assertThat(an.stueck().keySet()).allSatisfy(e -> {
            MaterialPlatzierung.Stueck s = an.stueck().get(e);
            assertThat(e.datum()).as(s.titel() + " nicht vor der Freigabe").isAfterOrEqualTo(s.freigabe());
            assertThat(e.datum()).as(s.titel() + " vor der Abgabe").isBefore(s.faellig());
            assertThat(e.datum()).as(s.titel() + " vor der Prüfung").isBefore(LocalDate.of(2027, 2, 10));
        });
        assertThat(lernplan.materialVerwenden(profil, entwurf(null))).as("Standard: An, weil das Modul Material hat").isTrue();
        assertThat(lernplan.materialVerwenden(profil, entwurf(false))).as("Wahl des Nutzers gilt").isFalse();
    }

    @Test
    void ausVerhaeltSichWieBisherUndIgnoriertDasMaterial() {
        LernplanAnalyse.Ergebnis vorher = lernplan.analyse(profil, entwurf(false));
        vierBlaetter();

        LernplanService.AnalyseDetail aus = lernplan.analyseDetail(profil, entwurf(false));

        assertThat(aus.ergebnis().einheiten()).as("unverändert").isEqualTo(vorher.einheiten());
        assertThat(aus.stueck()).isEmpty();
        assertThat(aus.autoLoeschen()).isEmpty();
    }

    @Test
    void speichernLegtDieEinheitenMitTitelAnUndErsetztAutomatischeStattSieDoppeltZuLassen() {
        vierBlaetter();
        // eine "bisher automatisch angelegte" Lerneinheit zu Blatt 2 (Materialplan-Verknüpfung, offen, in der Zukunft)
        var alt = kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, "Blatt 2 bearbeiten", mathe, null, null,
                Set.of(HEUTE.plusDays(9).getDayOfWeek()), LocalTime.of(14, 0), LocalTime.of(16, 0), HEUTE.plusDays(9), HEUTE.plusDays(9), null, null, null,
                null, null, null), true);
        kalenderRepository.findById(alt.id()).orElseThrow().setMaterialplanId(99L);
        kalenderRepository.flush();
        int ohne = lernplan.analyse(profil, entwurf(false)).einheiten().size();

        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, entwurf(true));
        assertThat(detail.autoLoeschen()).as("der Plan übernimmt die automatische Einheit").containsExactly(alt.id());

        lernplan.speichern(profil, entwurf(true), null);

        List<KalenderTermin> einheiten = termine(KalenderArt.LERNEINHEIT);
        assertThat(einheiten.stream().filter(t -> "Blatt 2 bearbeiten".equals(t.titel()))).as("Blatt 2 nur einmal, nicht doppelt").hasSize(1);
        assertThat(einheiten.stream().map(KalenderTermin::titel).filter(t -> t != null && t.endsWith(" bearbeiten")))
                .containsExactlyInAnyOrder("Blatt 1 bearbeiten", "Blatt 2 bearbeiten", "Blatt 3 bearbeiten", "Blatt 4 bearbeiten");
        assertThat(einheiten).as("gleiches Ziel, keine zusätzlichen Einheiten").hasSizeLessThanOrEqualTo(ohne + 1);
        assertThat(kalenderRepository.findById(alt.id())).as("die automatische Einheit ist gelöscht").isEmpty();
        // Fortschritt: Plan und Material zählen jedes Stück einmal
        assertThat(lernplan.plaene(profil).get(0).module().get(0).geplantMin()).isEqualTo(einheiten.size() * 120);
    }

    @Test
    void wasNichtHineinPasstGibtEineWarnungKeinenZwang() {
        blattAnlegen("Blatt 1", 1, 8);
        blattAnlegen("Blatt 9", 1, 1); // Freigabe und Abgabe morgen: bis zur Abgabe bleibt kein Tag

        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, entwurf(true));

        assertThat(an.stueck().values()).extracting(MaterialPlatzierung.Stueck::titel).containsExactly("Blatt 1");
        assertThat(an.ergebnis().module().get(0).warnungen()).anySatisfy(w -> assertThat(w).startsWith(MaterialplanText.WARN_PREFIX).contains("Blatt 9"));
    }

    @Test
    void dieOptionGehoertZumPlanUndBleibtImEntwurfUndImGespeichertenPlan() {
        vierBlaetter();
        LernplanEntwurf e = entwurf(false);
        LernplanEntwurf geladen = LernplanEntwurf.aus(EntwurfJson.lesen(EntwurfJson.schreiben(e.alsDaten()), LernplanEntwurf.Daten.class));
        assertThat(geladen.materialAlsEinheiten()).isFalse();
        assertThat(LernplanEntwurf.aus(EntwurfJson.lesen(EntwurfJson.schreiben(entwurf(null).alsDaten()), LernplanEntwurf.Daten.class)).materialAlsEinheiten())
                .as("keine Wahl bleibt keine Wahl").isNull();

        LernplanPlan plan = lernplan.speichern(profil, e, null);

        assertThat(lernplan.entwurfVon(plan.id()).materialAlsEinheiten()).isFalse();
        assertThat(termine(KalenderArt.LERNEINHEIT).stream().map(KalenderTermin::titel)).as("Aus: keine Einheit mit Stück-Titel").noneSatisfy(t -> assertThat(MaterialplanText.stueckTitel(t)).isPresent());
    }

    /** Ein zweites Modul mit Prüfung am 17.02.2027 und zwei Blättern (Freigabe in 1 und 8 Tagen). */
    private Long infoMitBlaettern() {
        Long info = modulService.modulAnlegen(profil, "Info", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(info, 3, 1, LocalDate.of(2027, 2, 17), LocalTime.of(9, 0), "H2");
        for (int i = 0; i < 2; i++) {
            kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt " + (i + 1), info, null, null, null, null, null, null, null, null,
                    LocalTime.of(10, 0), null, null, HEUTE.plusDays(8 + 7 * i), LocalTime.of(10, 0), HEUTE.plusDays(1 + 7 * i)));
        }
        return info;
    }

    @Test
    void derSchalterGiltJeModulNurModuleMitMaterialHabenEineWahl() {
        vierBlaetter();
        Long info = infoMitBlaettern();
        Long ohne = modulService.modulAnlegen(profil, "Recht", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(ohne, 3, 1, LocalDate.of(2027, 2, 18), LocalTime.of(9, 0), "H3");
        LernplanEntwurf e = entwurf(null);

        assertThat(lernplan.materialModule(profil, e)).as("Standard: An bei jedem Modul mit Material, das Modul ohne Material hat keine Wahl")
                .containsOnly(java.util.Map.entry(mathe, true), java.util.Map.entry(info, true));

        e.setMaterialModul(mathe, false);

        assertThat(lernplan.materialModule(profil, e)).containsOnly(java.util.Map.entry(mathe, false), java.util.Map.entry(info, true));
        LernplanService.AnalyseDetail detail = lernplan.analyseDetail(profil, e);
        assertThat(detail.stueck().values()).as("nur Info zählt und wird eingeplant").extracting(MaterialPlatzierung.Stueck::modulId).containsOnly(info).hasSize(2);
        assertThat(lernplan.materialVerwenden(profil, e)).isTrue();
        e.setMaterialModul(info, false);
        assertThat(lernplan.materialVerwenden(profil, e)).as("beide Aus").isFalse();
        assertThat(lernplan.analyseDetail(profil, e).stueck()).isEmpty();
    }

    @Test
    void jedesModulBehaeltSeineWahlBeimSpeichernUndLadenUndAlteGlobaleWahlGiltOhneEigeneWahl() {
        vierBlaetter();
        Long info = infoMitBlaettern();

        // alter Plan (vor dem Schalter je Modul): nur die Wahl des Plans, an den Modulen steht nichts
        LernplanEntwurf alt = entwurf(false);
        assertThat(alt.materialModule()).isEmpty();
        assertThat(lernplan.materialModule(profil, alt)).as("Plan hatte Aus: alle Module Aus").containsOnly(java.util.Map.entry(mathe, false), java.util.Map.entry(info, false));
        assertThat(lernplan.materialModule(profil, entwurf(true))).as("Plan hatte An: alle Module An").containsOnly(java.util.Map.entry(mathe, true), java.util.Map.entry(info, true));
        alt.setMaterialModul(info, true);
        assertThat(lernplan.materialModule(profil, alt)).as("die eigene Wahl geht der Wahl des Plans vor").containsOnly(java.util.Map.entry(mathe, false), java.util.Map.entry(info, true));

        // neuer Plan mit eigener Wahl je Modul
        LernplanEntwurf e = entwurf(null);
        e.setMaterialModul(mathe, false);
        LernplanPlan plan = lernplan.speichern(profil, e, null);
        LernplanEntwurf geladen = lernplan.entwurfVon(plan.id());
        assertThat(geladen.materialModul(mathe)).as("Mathe: gespeicherte Wahl Aus").isFalse();
        assertThat(geladen.materialModul(info)).as("Info: keine eigene Wahl, Standard An").isNull();
        assertThat(lernplan.materialModule(profil, geladen)).containsOnly(java.util.Map.entry(mathe, false), java.util.Map.entry(info, true));
    }

    @Test
    void dieWahlJeModulBleibtImZwischengespeichertenEntwurfUndAlteEntwuerfeBleibenLesbar() {
        LernplanEntwurf e = entwurf(null);
        e.setMaterialModul(mathe, false);
        e.setMaterialModul(7L, true);

        LernplanEntwurf zurueck = LernplanEntwurf.aus(EntwurfJson.lesen(EntwurfJson.schreiben(e.alsDaten()), LernplanEntwurf.Daten.class));

        assertThat(zurueck.materialModule()).containsOnly(java.util.Map.entry(mathe, false), java.util.Map.entry(7L, true));
        assertThat(zurueck.veraendert(entwurf(null))).as("geändert gegenüber dem Ausgang").isTrue();
        assertThat(zurueck.kopie().veraendert(zurueck)).isFalse();
        LernplanEntwurf alt = LernplanEntwurf.aus(EntwurfJson.lesen(
                "{\"name\":\"Alt\",\"semesterNummer\":3,\"semesterText\":\"WiSe\",\"planStart\":\"2026-11-09\",\"zielStufe\":\"BOSS\",\"materialAlsEinheiten\":false}",
                LernplanEntwurf.Daten.class));
        assertThat(alt.materialModule()).as("ein Entwurf aus der Zeit vor dem Schalter je Modul").isEmpty();
        assertThat(alt.materialFuer(mathe)).as("die alte Wahl des Plans gilt").isFalse();
    }

    @Test
    void ziehenVorDieFreigabeSperrtUeberDieEineFensterregel() {
        // Lauf Wiederkehr: Das Fenster prüft nur noch die Sperre (Nachbesserung 4: harte Sperre); die zweite Regel als Warnung nach Datum ist entfallen.
        vierBlaetter();
        LernplanEntwurf e = entwurf(true);
        LernplanService.AnalyseDetail an = lernplan.analyseDetail(profil, e);
        LernplanAnalyse.Einheit blatt3 = an.stueck().entrySet().stream().filter(x -> "Blatt 3".equals(x.getValue().titel())).findFirst().orElseThrow().getKey();
        LernplanAnalyse.Einheit zuFrueh = new LernplanAnalyse.Einheit(blatt3.modulId(), HEUTE.plusDays(3), 9 * 60, 120);

        assertThat(lernplan.verschiebenSperre(profil, e, blatt3, zuFrueh)).get().asString().contains("Blatt 3").contains("verfügbar");
        LernplanAnalyse.Einheit frei = new LernplanAnalyse.Einheit(blatt3.modulId(), blatt3.datum(), blatt3.startMinute(), 120);
        assertThat(lernplan.verschiebenSperre(profil, e, blatt3, frei)).as("am eigenen Platz: kein Material-Verstoß").isEmpty();
    }

    @Test
    void nachholenSuchtNurImFensterDesStuecks() {
        // Blatt 5 erscheint in 3 Tagen und ist in 10 Tagen abzugeben; seine Einheit liegt (zu früh) vor heute und ist offen
        blattAnlegen("Blatt 5", 3, 10);
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, "Blatt 5 bearbeiten", mathe, null, null,
                Set.of(HEUTE.minusDays(2).getDayOfWeek()), LocalTime.of(14, 0), LocalTime.of(16, 0), HEUTE.minusDays(2), HEUTE.minusDays(2), null, null, null,
                null, null, null), true);

        List<NachholenService.Vorschlag> vorschau = nachholen.vorschau(profil);

        assertThat(vorschau).hasSize(1);
        LernplanAnalyse.Einheit neu = vorschau.get(0).neu();
        assertThat(neu).as("es gibt einen Platz im Fenster").isNotNull();
        assertThat(neu.datum()).as("nicht vor der Freigabe").isAfterOrEqualTo(HEUTE.plusDays(3));
        assertThat(neu.datum()).as("vor der Abgabe").isBefore(HEUTE.plusDays(10));
    }
}
