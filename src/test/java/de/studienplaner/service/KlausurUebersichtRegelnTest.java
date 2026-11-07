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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prüfungsphasen-Warnung in der zentralen Warnliste, Klausurübersicht mit allen Versuchen (auch ohne Datum),
 * "nie von selbst Daten löschen" und die Modulauswahl für "Versuch eintragen". Heute: 10.02.2027, Semester 1.
 */
@DataJpaTest
@Import({KlausurService.class, KalenderService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, PlanerService.class, StatistikService.class, ModulbereichService.class,
        KlausurUebersichtRegelnTest.FesteUhr.class})
class KlausurUebersichtRegelnTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 2, 10);

    private static final String PHASE_S2 =
            "Das Datum liegt nicht in der Prüfungsphase (15.07.–30.09.2027). Wähle ein anderes Datum.";

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KlausurService klausurService;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private KalenderService kalender;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private Long modul(String name) {
        return modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    private Long versuch(Long modulId, int semester) {
        modulService.einplanen(modulId, semester);
        entityManager.flush();
        return modulService.versuche(modulId).stream().filter(v -> v.semester() == semester).findFirst()
                .orElseThrow().id();
    }

    /** Ein Versuch in Semester 2 mit einem Datum aus Semester 1 (alte Daten außerhalb der Phase). */
    private Long versuchMitAltemDatum(String name) {
        Long modulId = modul(name);
        Long v = versuch(modulId, 1);
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), LocalTime.of(9, 0), null);
        modulService.planungVerschieben(modulId, 1, 2);
        entityManager.flush();
        return v;
    }

    // ---------- A) zentrale Warnliste ----------

    @Test
    void phasenWarnungStehtInDerVersuchstabelle() {
        Long v = versuchMitAltemDatum("Mathe");
        VersuchZeile zeile = modulService.versuchDetail(v).versuch();
        assertThat(zeile.warnungen()).contains(PHASE_S2);
    }

    @Test
    void phasenWarnungStehtImPlanerUndInDerKlausurUebersicht() {
        versuchMitAltemDatum("Mathe");
        assertThat(modulService.versucheImSemester(profilId, 2).get(0).warnungen()).contains(PHASE_S2);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen()).contains(PHASE_S2);
        // Nur einmal, nicht doppelt.
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .filteredOn(w -> w.startsWith("Das Datum liegt nicht")).hasSize(1);
    }

    @Test
    void phasenWarnungAuchBeiVersuchMitErgebnis() {
        Long v = versuchMitAltemDatum("Mathe");
        modulService.fehlversuchEintragen(v, null);
        assertThat(modulService.versuchDetail(v).versuch().warnungen()).contains(PHASE_S2);
        assertThat(klausurService.klausurUebersicht(profilId, true).get(0).warnungen()).contains(PHASE_S2);
    }

    @Test
    void keineWarnungImRichtigenSemesterOderOhneDatum() {
        Long modulId = modul("Mathe");
        Long v = versuch(modulId, 1);
        assertThat(modulService.versuchDetail(v).versuch().warnungen())
                .noneMatch(w -> w.startsWith("Das Datum liegt nicht"));
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), LocalTime.of(9, 0), null);
        assertThat(modulService.versuchDetail(v).versuch().warnungen())
                .noneMatch(w -> w.startsWith("Das Datum liegt nicht"));
    }

    @Test
    void ohneUhrzeitGibtEsKeineWarnungInDerKlausurUebersicht() {
        Long v = versuch(modul("Mathe"), 1);
        klausurService.terminSetzen(v, LocalDate.of(2027, 3, 1), null, null);
        assertThat(klausurService.klausurUebersicht(profilId, false).get(0).warnungen())
                .noneMatch(w -> w.contains("Uhrzeit"));
    }

    // ---------- B1) jeder Versuch erscheint ----------

    @Test
    void versucheOhneDatumErscheinenUndNurErgebnisseWerdenAusgeblendet() {
        Long geplantM = modul("Geplant");
        versuch(geplantM, 1);
        Long nichtM = modul("Durchgefallen");
        modulService.fehlversuchEintragen(versuch(nichtM, 1), null);
        Long bestM = modul("Bestanden");
        modulService.bestandenEintragen(versuch(bestM, 1), 2.0, null);

        List<KlausurZeile> alle = klausurService.klausurUebersicht(profilId, true);
        assertThat(alle).extracting(KlausurZeile::modulName)
                .containsExactlyInAnyOrder("Geplant", "Durchgefallen", "Bestanden");
        assertThat(alle).allMatch(z -> z.datum() == null);

        List<KlausurZeile> ohneErgebnis = klausurService.klausurUebersicht(profilId, false);
        assertThat(ohneErgebnis).extracting(KlausurZeile::modulName).containsExactly("Geplant");
        assertThat(ohneErgebnis.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
    }

    @Test
    void versuchOhneSemesterStehtUnterOhneSemester() {
        Long modulId = modul("Altlast");
        modulService.fehlversuchNachtragen(modulId, null, null);
        List<KlausurGruppen.Eintrag> gruppen = klausurService.klausurGruppen(profilId, true);
        assertThat(gruppen).hasSize(2);
        assertThat(gruppen.get(0).kopf()).isEqualTo(KlausurGruppen.OHNE_SEMESTER);
        assertThat(gruppen.get(1).zeile().semester()).isNull();
        assertThat(klausurService.klausurGruppen(profilId, false)).isEmpty();
    }

    // ---------- B2) nie von selbst Daten löschen ----------

    @Test
    void diensteLoeschenKeinDatumVonSelbst() {
        Long modulId = modul("Mathe");
        Long v = versuch(modulId, 1);
        LocalDate datum = LocalDate.of(2027, 3, 1);
        klausurService.terminSetzen(v, datum, LocalTime.of(9, 0), "A1");

        modulService.versuchTerminAendern(v, 2);
        assertThat(modulService.versuchDetail(v).versuch().datum()).isEqualTo(datum);

        modulService.versuchSemesterAendern(v, 3, 2);
        assertThat(modulService.versuchDetail(v).versuch().datum()).isEqualTo(datum);
        assertThat(modulService.versuchDetail(v).versuch().ort()).isEqualTo("A1");

        modulService.fehlversuchEintragen(v, null);
        modulService.ergebnisZuruecksetzen(v, null);
        VersuchZeile z = modulService.versuchDetail(v).versuch();
        assertThat(z.datum()).isEqualTo(datum);
        assertThat(z.uhrzeit()).isEqualTo(LocalTime.of(9, 0));
        assertThat(z.ort()).isEqualTo("A1");
    }

    // ---------- B3) Modulauswahl für "Versuch eintragen" ----------

    @Test
    void einplanbareModuleOhneSemesterAngabe() {
        Long frei = modul("Frei");
        Long bestanden = modul("Fertig");
        modulService.bestandenEintragen(versuch(bestanden, 1), 1.0, null);
        List<ModulZeile> module = modulService.einplanbareModule(profilId);
        assertThat(module).extracting(ModulZeile::name).contains("Frei").doesNotContain("Fertig");
        assertThat(module).extracting(ModulZeile::id).contains(frei);
    }

    @Test
    void einplanenMitErgebnisFolgtDenRegelnDesPlaners() {
        Long modulId = modul("Mathe");
        Long v1 = versuch(modulId, 1);
        // Ein Termin ist im Semester schon belegt: derselbe Termin wird wie im Planer abgelehnt.
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> modulService.einplanen(modulId, 1, 1, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(modulService.versuche(modulId)).hasSize(1);
        assertThat(modulService.versuche(modulId).get(0).id()).isEqualTo(v1);
    }

    // ---------- E) Statistik ----------

    @Test
    void statistikMitDurchschnittenUndSatz() {
        Long v = versuch(modul("Mathe"), 1);
        modulService.ergebnisAendern(v, Versuchsergebnis.BESTANDEN, 2.0);
        klausurService.notenspiegelSetzen(v, Map.of("1,0", 10, "2,0", 70, "5,0", 20));
        KlausurStatistik s = klausurService.klausurStatistik(v);
        assertThat(s.teilnehmer()).isEqualTo(100);
        assertThat(s.bestanden()).isEqualTo(80);
        assertThat(s.bestandenProzent()).isEqualTo(80);
        assertThat(s.durchgefallen()).isEqualTo(20);
        assertThat(s.durchgefallenProzent()).isEqualTo(20);
        // (10 * 1,0 + 70 * 2,0 + 20 * 5,0) / 100 = 2,5
        assertThat(s.durchschnittAlle()).isEqualByComparingTo("2.50");
        // (10 + 140) / 80 = 1,875 -> abgeschnitten 1,87
        assertThat(s.durchschnittBestandene()).isEqualByComparingTo("1.87");
        // Top: 80 von 80 Bestandenen sind 2,0 oder besser -> 100 %; schlechter: nur die 20 mit 5,0 -> 20 %
        assertThat(s.topProzent()).isEqualTo(100);
        assertThat(s.besserAlsProzent()).isEqualTo(20);
        assertThat(s.eigeneStufe()).isEqualTo("2,0");
        assertThat(s.verteilung()).containsEntry("2,0", 70);
    }

    // ---------- Aktuelle Klausuren (rechtes Feld, Zustand 1) ----------

    @Test
    void aktuelleKlausurenNurGeplanteDesAktuellenSemestersNachDatum() {
        studiengangService.aktuellesSemesterSetzen(profilId, 1);
        Long spaet = versuch(modul("Spät"), 1);
        Long frueh = versuch(modul("Früh"), 1);
        versuch(modul("OhneDatum"), 1);
        Long fertig = versuch(modul("Fertig"), 1);
        versuch(modul("NaechstesSemester"), 2);
        klausurService.terminSetzen(spaet, LocalDate.of(2027, 3, 20), LocalTime.of(9, 0), null);
        klausurService.terminSetzen(frueh, LocalDate.of(2027, 3, 1), LocalTime.of(14, 0), "A1");
        modulService.fehlversuchEintragen(fertig, null);

        List<KlausurZeile> aktuelle = klausurService.aktuelleKlausuren(profilId);
        // Datum aufsteigend, ohne Datum zuletzt; nur GEPLANT; nur das aktuelle Semester.
        assertThat(aktuelle).extracting(KlausurZeile::modulName).containsExactly("Früh", "Spät", "OhneDatum");
        assertThat(aktuelle).allMatch(z -> z.ergebnis() == Versuchsergebnis.GEPLANT && z.semester() == 1);
        assertThat(klausurService.aktuellesSemester(profilId)).isEqualTo(1);
    }

    @Test
    void ohneGeplanteKlausurenIstDieListeLeer() {
        assertThat(klausurService.aktuelleKlausuren(profilId)).isEmpty();
        Long fertig = versuch(modul("Fertig"), 1);
        modulService.bestandenEintragen(fertig, 2.0, null);
        assertThat(klausurService.aktuelleKlausuren(profilId)).isEmpty();
    }

    @Test
    void aktuelleKlausurenZweiTermineSindZweiEintraege() {
        Long modulId = modul("Mathe");
        modulService.einplanen(modulId, 1, 1);
        modulService.einplanen(modulId, 1, 2);
        entityManager.flush();
        assertThat(klausurService.aktuelleKlausuren(profilId)).hasSize(2);
    }

    // ---------- Anstehend und Mein Tag mit Klausuren ----------

    @Test
    void anstehendMitKlausurOhneUhrzeitUndHeutigerGanztaegigerKlausur() {
        Long ohneZeit = versuch(modul("Alpha"), 1);
        klausurService.terminSetzen(ohneZeit, LocalDate.of(2027, 3, 1), null, null);
        Long heuteGanztags = versuch(modul("Heute"), 1);
        klausurService.terminSetzen(heuteGanztags, HEUTE, null, null);
        Long heuteFrueh = versuch(modul("Vorbei"), 1);
        klausurService.terminSetzen(heuteFrueh, HEUTE, LocalTime.of(9, 0), null); // 09:00 liegt vor 12:00

        List<TagesZeilen.TagesZeile> liste = kalender.anstehend(profilId, HEUTE.atTime(12, 0), 30, 20);
        // Ganztägiges von heute zählt mit, die Klausur von 09:00 fällt heraus.
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("⚠ Heute", "⚠ Alpha");
        assertThat(liste.get(0).anstehendText(HEUTE)).isEqualTo("Heute · ganztägig");
        assertThat(liste.get(1).anstehendText(HEUTE)).isEqualTo("Mo 01.03. · ganztägig");
    }

    @Test
    void tagesZeilenGanztaegigeZuerstDannNachUhrzeit() {
        LocalDate tag = LocalDate.of(2027, 3, 1);
        Long spaet = versuch(modul("Spät"), 1);
        klausurService.terminSetzen(spaet, tag, LocalTime.of(14, 0), "B2");
        Long ganztags = versuch(modul("Ganz"), 1);
        klausurService.terminSetzen(ganztags, tag, null, null);
        Long frueh = versuch(modul("Früh"), 1);
        klausurService.terminSetzen(frueh, tag, LocalTime.of(9, 0), "A1");

        List<TagesZeilen.TagesZeile> zeilen = kalender.tagesZeilen(profilId, tag);
        assertThat(zeilen).extracting(TagesZeilen.TagesZeile::titel).containsExactly("⚠ Ganz", "Früh", "Spät");
        assertThat(zeilen.get(0).ganztaegig()).isTrue();
        assertThat(zeilen.get(1).detailText()).isEqualTo("09:00–11:00 · Früh · A1");
    }

    // ---------- Zuordnung Warnung → Feld ----------

    @Test
    void jedeWarnungHatEinFeld() {
        // Fall 7: Termin vorbei, kein Ergebnis -> ERGEBNIS
        Long vorbei = versuch(modul("Vorbei"), 1);
        klausurService.terminSetzen(vorbei, LocalDate.of(2027, 2, 1), LocalTime.of(9, 0), null);
        assertThat(feldVon(vorbei, "Der Termin ist vorbei")).isEqualTo(WarnFeld.ERGEBNIS);
        // Fall 8: Datum nicht in der Prüfungsphase -> DATUM
        Long alt = versuchMitAltemDatum("Alt");
        assertThat(feldVon(alt, "Das Datum liegt nicht")).isEqualTo(WarnFeld.DATUM);
        // Keine Uhrzeit: keine Warnung mehr (A2-B3)
        Long ohneZeit = versuch(modul("OhneZeit"), 1);
        klausurService.terminSetzen(ohneZeit, LocalDate.of(2027, 3, 1), null, null);
        assertThat(klausurService.klausurUebersicht(profilId, false).stream()
                .filter(z -> z.versuchId().equals(ohneZeit)).findFirst().orElseThrow().markierungen())
                .noneMatch(w -> w.feld() == WarnFeld.UHRZEIT);
        // Fall 1: Semester vorbei, kein Ergebnis -> ERGEBNIS (das Ergebnis fehlt; früher SEMESTER, in der Klausurübersicht stand es beim Termin)
        Long semesterVorbei = versuch(modul("Vorbei2"), 1);
        studiengangService.aktuellesSemesterSetzen(profilId, 2);
        assertThat(feldVon(semesterVorbei, SemesterName.name(1, 2, klausurService.heute()) + " ist vorbei")).isEqualTo(WarnFeld.ERGEBNIS);
    }

    @Test
    void fall5GeplantAberSpaeteresErgebnisGehoertZumErgebnis() {
        Long modulId = modul("Mathe");
        Long v1 = versuch(modulId, 1);
        Long v2 = versuch(modulId, 2);
        modulService.bestandenEintragen(v2, 2.0, null);
        modulService.ergebnisZuruecksetzen(v1, null); // gibt es nicht für Geplantes; v1 bleibt geplant
        assertThat(feldVon(v1, "Dieser Versuch ist noch geplant")).isEqualTo(WarnFeld.ERGEBNIS);
    }

    private WarnFeld feldVon(Long versuchId, String textanfang) {
        return modulService.versuchDetail(versuchId).versuch().markierungen().stream()
                .filter(w -> w.text().contains(textanfang)).findFirst().orElseThrow().feld();
    }
}
