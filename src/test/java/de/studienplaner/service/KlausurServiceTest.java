package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet Klausurtermine und Klausurübersicht mit festem "Heute" (10.02.2027).
 */
@DataJpaTest
@Import({KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class,
        KlausurServiceTest.FesteUhr.class})
class KlausurServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 2, 10);

    /** Ersetzt die Systemuhr durch eine feste (Primary gewinnt gegen die Bean der Anwendung). */
    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KlausurService service;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    /** Legt ein Modul an, plant es in Semester 1 ein und liefert die Id des Versuchs. */
    private Long geplanterVersuch(String name) {
        Long modulId = modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        modulService.einplanen(modulId, 1);
        entityManager.flush(); // erst dann hat der neue Versuch eine Id
        return modulService.versuche(modulId).get(0).id();
    }

    private VersuchZeile zeile(Long modulId) {
        return modulService.versuche(modulId).get(0);
    }

    private Long modulIdVon(String name) {
        return modulService.alleModule(profilId).stream().filter(m -> m.name().equals(name)).findFirst()
                .orElseThrow().id();
    }

    // ---------- terminSetzen / terminEntfernen ----------

    @Test
    void terminNurMitDatum() {
        Long versuch = geplanterVersuch("Mathe");
        service.terminSetzen(versuch, LocalDate.of(2027, 3, 1), null, null);
        VersuchZeile z = zeile(modulIdVon("Mathe"));
        assertThat(z.datum()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(z.uhrzeit()).isNull();
        assertThat(z.ort()).isNull();
    }

    @Test
    void terminMitDatumUhrzeitUndOrt() {
        Long versuch = geplanterVersuch("Mathe");
        service.terminSetzen(versuch, LocalDate.of(2027, 3, 1), LocalTime.of(10, 0), "Hörsaal 1");
        VersuchZeile z = zeile(modulIdVon("Mathe"));
        assertThat(z.datum()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(z.uhrzeit()).isEqualTo(LocalTime.of(10, 0));
        assertThat(z.ort()).isEqualTo("Hörsaal 1");
    }

    @Test
    void uhrzeitOhneDatumIstFehler() {
        Long versuch = geplanterVersuch("Mathe");
        assertThatThrownBy(() -> service.terminSetzen(versuch, null, LocalTime.of(10, 0), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trage zuerst ein Datum ein.");
    }

    @Test
    void ortOhneDatumIstFehler() {
        Long versuch = geplanterVersuch("Mathe");
        assertThatThrownBy(() -> service.terminSetzen(versuch, null, null, "Raum 5"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trage zuerst ein Datum ein.");
    }

    @Test
    void ortMit101ZeichenIstFehler() {
        Long versuch = geplanterVersuch("Mathe");
        assertThatThrownBy(() -> service.terminSetzen(versuch, HEUTE, null, "x".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Der Ort darf höchstens 100 Zeichen haben.");
        service.terminSetzen(versuch, HEUTE, null, "x".repeat(100)); // genau 100 geht
    }

    @Test
    void datumVor2000IstFehler() {
        Long versuch = geplanterVersuch("Mathe");
        assertThatThrownBy(() -> service.terminSetzen(versuch, LocalDate.of(1990, 5, 1), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Datum ist ungültig.");
        assertThatThrownBy(() -> service.terminSetzen(versuch, LocalDate.of(2101, 1, 1), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Datum ist ungültig.");
    }

    @Test
    void leererOrtWirdNull() {
        Long versuch = geplanterVersuch("Mathe");
        service.terminSetzen(versuch, HEUTE, null, "   ");
        assertThat(zeile(modulIdVon("Mathe")).ort()).isNull();
    }

    @Test
    void alleFelderNullEntferntDenTermin() {
        Long versuch = geplanterVersuch("Mathe");
        service.terminSetzen(versuch, HEUTE, LocalTime.of(9, 0), "Raum 5");
        service.terminSetzen(versuch, null, null, null);
        VersuchZeile z = zeile(modulIdVon("Mathe"));
        assertThat(z.datum()).isNull();
        assertThat(z.uhrzeit()).isNull();
        assertThat(z.ort()).isNull();
    }

    @Test
    void terminEntfernenSetztAlleFelderAufNull() {
        Long versuch = geplanterVersuch("Mathe");
        service.terminSetzen(versuch, HEUTE, LocalTime.of(9, 0), "Raum 5");
        service.terminEntfernen(versuch);
        VersuchZeile z = zeile(modulIdVon("Mathe"));
        assertThat(z.datum()).isNull();
        assertThat(z.uhrzeit()).isNull();
        assertThat(z.ort()).isNull();
    }

    @Test
    void unbekannterVersuchIstFehler() {
        assertThatThrownBy(() -> service.terminSetzen(9999L, HEUTE, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- klausurUebersicht ----------

    @Test
    void sortiertNachDatumUndUhrzeitOhneDatumAmEnde() {
        Long a = geplanterVersuch("Analysis");
        Long b = geplanterVersuch("Biologie");
        Long c = geplanterVersuch("Chemie");
        geplanterVersuch("Datenbanken"); // ohne Termin
        service.terminSetzen(a, LocalDate.of(2027, 3, 5), LocalTime.of(14, 0), null);
        service.terminSetzen(b, LocalDate.of(2027, 3, 5), LocalTime.of(9, 0), null);
        service.terminSetzen(c, LocalDate.of(2027, 3, 1), null, null);

        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);

        assertThat(zeilen).extracting(KlausurZeile::modulName)
                .containsExactly("Chemie", "Biologie", "Analysis", "Datenbanken");
    }

    @Test
    void versucheMitErgebnisNurAufWunschAberAuchOhneDatum() {
        Long geplant = geplanterVersuch("Analysis");
        Long mitDatum = geplanterVersuch("Biologie");
        Long ohneDatum = geplanterVersuch("Chemie");
        service.terminSetzen(geplant, LocalDate.of(2027, 3, 1), null, null);
        service.terminSetzen(mitDatum, LocalDate.of(2027, 2, 1), null, null);
        modulService.fehlversuchEintragen(mitDatum, null);
        modulService.fehlversuchEintragen(ohneDatum, null);

        assertThat(service.klausurUebersicht(profilId, false)).extracting(KlausurZeile::modulName)
                .containsExactly("Analysis");
        assertThat(service.klausurUebersicht(profilId, true)).extracting(KlausurZeile::modulName)
                .containsExactly("Analysis", "Biologie", "Chemie"); // Ergebnisse stehen unten, auch ohne Datum
    }

    @Test
    void geplanterVersuchMitVergangenemDatumBleibtInDerListe() {
        Long versuch = geplanterVersuch("Analysis");
        service.terminSetzen(versuch, LocalDate.of(2027, 1, 20), null, null);
        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(1);
        assertThat(zeilen.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(zeilen.get(0).versuchNr()).isEqualTo(1);
        assertThat(zeilen.get(0).semester()).isEqualTo(1);
    }

    // ---------- resttageText ----------

    @Test
    void resttageTextMitFestemHeute() {
        Long versuch = geplanterVersuch("Analysis");
        assertThat(resttageText(versuch, HEUTE)).isEqualTo("heute");
        assertThat(resttageText(versuch, HEUTE.plusDays(1))).isEqualTo("morgen");
        assertThat(resttageText(versuch, HEUTE.plusDays(5))).isEqualTo("in 5 Tagen");
        assertThat(resttageText(versuch, HEUTE.minusDays(1))).isEqualTo("gestern");
        assertThat(resttageText(versuch, HEUTE.minusDays(3))).isEqualTo("vor 3 Tagen");
        service.terminEntfernen(versuch);
        assertThat(service.klausurUebersicht(profilId, false).get(0).resttageText()).isEqualTo("kein Termin");
        assertThat(service.klausurUebersicht(profilId, false).get(0).resttage()).isNull();
    }

    private String resttageText(Long versuch, LocalDate datum) {
        service.terminSetzen(versuch, datum, null, null);
        return service.klausurUebersicht(profilId, false).get(0).resttageText();
    }

    // ---------- Warnung Fall 7 ----------

    private static final String FALL_7 = "Der Termin ist vorbei. "
            + "Trage das Ergebnis ein oder verschiebe den Termin.";

    @Test
    void warnungFuerGeplantenVersuchMitVergangenemDatum() {
        Long versuch = geplanterVersuch("Analysis");
        service.terminSetzen(versuch, LocalDate.of(2027, 1, 20), null, null);

        assertThat(zeile(modulIdVon("Analysis")).warnungen()).contains(FALL_7);
        assertThat(service.klausurUebersicht(profilId, false).get(0).warnungen()).contains(FALL_7);
        // Auch im Planer (Semesterliste und Baum-Zähler).
        assertThat(modulService.versucheImSemester(profilId, 1).get(0).warnungen()).contains(FALL_7);
    }

    @Test
    void keineWarnungBeiHeuteZukunftOderMitErgebnis() {
        Long heute = geplanterVersuch("Analysis");
        Long zukunft = geplanterVersuch("Biologie");
        Long mitErgebnis = geplanterVersuch("Chemie");
        service.terminSetzen(heute, HEUTE, null, null);
        service.terminSetzen(zukunft, HEUTE.plusDays(3), null, null);
        service.terminSetzen(mitErgebnis, LocalDate.of(2027, 1, 20), null, null);
        modulService.fehlversuchEintragen(mitErgebnis, null);

        for (String name : List.of("Analysis", "Biologie", "Chemie")) {
            assertThat(zeile(modulIdVon(name)).warnungen()).noneMatch(w -> w.startsWith("Der Prüfungstermin"));
        }
        assertThat(service.klausurUebersicht(profilId, true))
                .allMatch(z -> z.warnungen().stream().noneMatch(w -> w.startsWith("Der Prüfungstermin")));
    }

    @Test
    void versuchZeileEnthaeltTermindaten() {
        Long versuch = geplanterVersuch("Analysis");
        service.terminSetzen(versuch, LocalDate.of(2027, 3, 1), LocalTime.of(8, 30), "Raum 7");
        VersuchZeile z = zeile(modulIdVon("Analysis"));
        assertThat(z.datum()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(z.uhrzeit()).isEqualTo(LocalTime.of(8, 30));
        assertThat(z.ort()).isEqualTo("Raum 7");
    }

    // ---------- ein Eintrag pro Modul (Runde 2) ----------

    private Long modulMitSemestern(String name, int... semester) {
        Long modulId = modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.BEIDE, false, null).id();
        for (int n : semester) {
            modulService.einplanen(modulId, n);
        }
        entityManager.flush();
        return modulId;
    }

    private Long versuchIn(Long modulId, int semester) {
        return modulService.versuche(modulId).stream().filter(v -> v.semester() == semester).findFirst()
                .orElseThrow().id();
    }

    @Test
    void zweiVersucheDesselbenModulsSindZweiZeilenOhneHinweis() {
        Long modul = modulMitSemestern("Analysis", 2, 3);
        studiengangService.aktuellesSemesterSetzen(profilId, 2);
        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(2);
        assertThat(zeilen).extracting(KlausurZeile::versuchId)
                .containsExactlyInAnyOrder(versuchIn(modul, 2), versuchIn(modul, 3));
        // Weil beide sichtbar sind, gibt es keine Hinweise auf "weitere geplante Versuche" mehr.
        assertThat(zeilen).allMatch(z -> z.warnungen().stream().noneMatch(w -> w.startsWith("Das Modul ist auch")));
    }

    @Test
    void auchBeiAktuellemSemester3ErscheinenBeideVersuche() {
        Long modul = modulMitSemestern("Analysis", 2, 3);
        studiengangService.aktuellesSemesterSetzen(profilId, 3);
        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);
        assertThat(zeilen).extracting(KlausurZeile::versuchId)
                .containsExactlyInAnyOrder(versuchIn(modul, 2), versuchIn(modul, 3));
        assertThat(zeilen).allMatch(z -> z.warnungen().stream().noneMatch(w -> w.startsWith("Für Semester")));
    }

    @Test
    void ueberfaelligerVersuchWennNichtsAbAktuellemSemester() {
        Long modul = modulMitSemestern("Analysis", 1);
        studiengangService.aktuellesSemesterSetzen(profilId, 3);
        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(1);
        assertThat(zeilen.get(0).versuchId()).isEqualTo(versuchIn(modul, 1));
    }

    @Test
    void zweiModuleJeEineZeileSortiertNachDatum() {
        Long a = modulMitSemestern("Analysis", 1, 3);
        Long b = modulMitSemestern("Biologie", 1);
        service.terminSetzen(versuchIn(a, 1), LocalDate.of(2027, 3, 20), null, null);
        service.terminSetzen(versuchIn(b, 1), LocalDate.of(2027, 3, 1), null, null);
        // Analysis ist auch in Semester 3 geplant (eigene Zeile, ohne Datum, steht hinten).
        assertThat(service.klausurUebersicht(profilId, false)).extracting(KlausurZeile::modulName)
                .containsExactly("Biologie", "Analysis", "Analysis");
    }

    @Test
    void zeileOhneTerminStehtNachDenZeilenMitDatum() {
        Long a = modulMitSemestern("Analysis", 1);
        Long b = modulMitSemestern("Biologie", 1);
        service.terminSetzen(versuchIn(b, 1), LocalDate.of(2027, 3, 1), null, null);
        List<KlausurZeile> zeilen = service.klausurUebersicht(profilId, false);
        assertThat(zeilen).extracting(KlausurZeile::modulName).containsExactly("Biologie", "Analysis");
        assertThat(zeilen.get(1).datum()).isNull();
    }

    @Test
    void mitternachtIstEineEchteUhrzeitUndNullIstKeine() {
        Long versuch = versuchIn(modulMitSemestern("Analysis", 1), 1);
        service.terminSetzen(versuch, HEUTE, LocalTime.MIDNIGHT, null);
        assertThat(service.klausurUebersicht(profilId, false).get(0).uhrzeit()).isEqualTo(LocalTime.MIDNIGHT);
        service.terminSetzen(versuch, HEUTE, null, null);
        assertThat(service.klausurUebersicht(profilId, false).get(0).uhrzeit()).isNull();
        service.terminSetzen(versuch, HEUTE, LocalTime.of(9, 30), null);
        assertThat(service.klausurUebersicht(profilId, false).get(0).uhrzeit()).isEqualTo(LocalTime.of(9, 30));
    }

    @Test
    void ergebnisVersucheKommenZusaetzlichUndZaehlenNichtAlsZweiteZeile() {
        Long modul = modulMitSemestern("Analysis", 1, 2);
        Long v1 = versuchIn(modul, 1);
        service.terminSetzen(v1, LocalDate.of(2027, 1, 20), null, null);
        modulService.fehlversuchEintragen(v1, null);
        service.terminSetzen(versuchIn(modul, 2), LocalDate.of(2027, 7, 20), null, null);

        assertThat(service.klausurUebersicht(profilId, false)).hasSize(1);
        List<KlausurZeile> mit = service.klausurUebersicht(profilId, true);
        assertThat(mit).hasSize(2);
        assertThat(mit.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(mit.get(1).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(mit.get(1).versuchId()).isEqualTo(v1);
    }

    @Test
    void warnungenEnthaltenFall7BeiVergangenemDatum() {
        Long modul = modulMitSemestern("Analysis", 1);
        service.terminSetzen(versuchIn(modul, 1), LocalDate.of(2027, 1, 20), null, null);
        assertThat(service.klausurUebersicht(profilId, false).get(0).warnungen()).contains(FALL_7);
    }
}
