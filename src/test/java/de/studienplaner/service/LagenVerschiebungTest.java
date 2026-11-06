package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.LagenVerschiebung.Art;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

/**
 * Lage des 1. Fachsemesters ändern: Plan (reine Rechnung auf erfundenen Modulen) und Anwenden in einer Transaktion (Speicher-Datenbank;
 * der Test selbst läuft ohne Transaktion, damit der Rollback des Service sichtbar wird). Geplante Versuche rücken (Kette), bestandene
 * rücken oder werden Anerkannt, nicht bestandene bekommen Semester fehlt. Fester Tag: 15.10.2026 (Wintersemester 2026/27).
 * Bei neuer Lage SoSe sind ungerade Semester Sommer (passen zu Nur-SoSe-Modulen), gerade Winter.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, ModulbereichService.class, FehlversuchService.class, ModulService.class, StatistikService.class,
        KlausurService.class, LagenVerschiebungTest.FesteUhr.class})
class LagenVerschiebungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final Versuchsergebnis GEPLANT = Versuchsergebnis.GEPLANT;
    private static final Versuchsergebnis BESTANDEN = Versuchsergebnis.BESTANDEN;
    private static final Versuchsergebnis NICHT = Versuchsergebnis.NICHT_BESTANDEN;

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private ModulService modulService;

    @AfterEach
    void aufraeumen() {
        service.alleProfile().forEach(p -> service.profilLoeschen(p.getId()));
    }

    // ---------- reine Planung (ohne Datenbank) ----------

    private static Modul modul(String name, Semesterlage lage, Versuch... versuche) {
        Modul m = new Modul(name, 6, null);
        m.setSemesterTyp(lage);
        for (Versuch v : versuche) {
            m.addVersuch(v);
        }
        return m;
    }

    private static Versuch versuch(int semester, int termin, Versuchsergebnis ergebnis) {
        Versuch v = new Versuch(semester);
        v.setTerminNr(termin == 2 ? 2 : null);
        v.setErgebnis(ergebnis);
        return v;
    }

    private static LagenVerschiebung.Plan plan(Semesterlage neu, Modul... module) {
        return LagenVerschiebung.planen(List.of(module), neu, 1, 1, HEUTE);
    }

    /** Je Eintrag: Art, altes Semester, neues Semester (null = keins), neuer Termin. */
    private static List<org.assertj.core.groups.Tuple> kurz(LagenVerschiebung.Plan p) {
        return p.eintraege().stream().map(e -> tuple(e.art(), e.von(), e.nach(), e.art() == Art.RUECKT ? e.termin() : null)).toList();
    }

    @Test
    void einGeplanterVersuchRuecktInsNaechstePassendeSemester() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER, versuch(2, 1, GEPLANT)));
        assertThat(p.fehler()).isNull();
        assertThat(p.eintraege()).hasSize(1);
        LagenVerschiebung.Eintrag e = p.eintraege().get(0);
        assertThat(e.art()).isEqualTo(Art.RUECKT);
        assertThat(e.von()).isEqualTo(2);
        assertThat(e.nach()).isEqualTo(3);
        assertThat(e.termin()).isEqualTo(1);
        assertThat(e.vonName()).startsWith("S2 ");
        assertThat(e.nachName()).startsWith("S3 ");
        assertThat(e.anzeige()).isEqualTo("Statistik");
        assertThat(List.of(e.aktionText(), e.terminText(), e.vonName(), e.nachherText(), e.datumText()))
                .containsExactly("Rückt", "1.", e.vonName(), e.nachName(), "bleibt");
    }

    @Test
    void dasKuerzelStehtVorDemNamen() {
        Modul m = modul("Statistik", Semesterlage.SOMMER, versuch(2, 1, GEPLANT));
        m.setKuerzel("STA-1");
        assertThat(plan(Semesterlage.SOMMER, m).eintraege().get(0).anzeige()).isEqualTo("STA-1");
        Modul leer = modul("Beispielfach Alpha", Semesterlage.SOMMER, versuch(2, 1, GEPLANT));
        leer.setKuerzel("  ");
        assertThat(plan(Semesterlage.SOMMER, leer).eintraege().get(0).anzeige()).isEqualTo("Beispielfach Alpha");
    }

    @Test
    void mehrereGeplanteVersucheEinesModulsRueckenZusammenUndBehaltenDenTermin() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(2, 1, GEPLANT), versuch(2, 2, GEPLANT), versuch(4, 1, GEPLANT)));
        assertThat(p.fehler()).isNull();
        assertThat(kurz(p)).containsExactly(tuple(Art.RUECKT, 2, 3, 1), tuple(Art.RUECKT, 2, 3, 2), tuple(Art.RUECKT, 4, 5, 1));
    }

    @Test
    void istDasZielBelegtRuecktDerVersuchDortMitNachVornEineKette() {
        // Termin 1 aus Semester 2 kommt nach 3; dort liegt schon Termin 1: Der rückt auf Termin 2 desselben Semesters.
        LagenVerschiebung.Plan einfach = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(2, 1, GEPLANT), versuch(3, 1, GEPLANT)));
        assertThat(einfach.fehler()).isNull();
        assertThat(kurz(einfach)).containsExactly(tuple(Art.RUECKT, 2, 3, 1), tuple(Art.RUECKT, 3, 3, 2));
        assertThat(einfach.eintraege().get(1).terminText()).isEqualTo("1. → 2.");
        assertThat(einfach.eintraege().get(0).terminText()).isEqualTo("1.");

        // Semester 3 hat schon beide Termine: Der 2. Termin rückt weiter nach Semester 5.
        LagenVerschiebung.Plan lang = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(2, 1, GEPLANT), versuch(3, 1, GEPLANT), versuch(3, 2, GEPLANT)));
        assertThat(lang.fehler()).isNull();
        assertThat(kurz(lang)).containsExactly(tuple(Art.RUECKT, 2, 3, 1), tuple(Art.RUECKT, 3, 3, 2), tuple(Art.RUECKT, 3, 5, 1));
    }

    @Test
    void liegtImWegEinVersuchMitErgebnisGibtEsEinenFehlerMitKurzerZeileUndDetailImTooltip() {
        // Semester 3: Termin 1 nicht bestanden (passt, rückt nie). Der geplante Versuch aus Semester 2 käme dorthin: Die Kette hat ein Ergebnis.
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(2, 1, GEPLANT), versuch(3, 1, NICHT)));
        assertThat(p.leer()).as("bei einem Fehler gibt es keinen Plan").isTrue();
        assertThat(p.fehler()).isEqualTo("1 Modul passt nicht zur neuen Lage.");
        assertThat(p.detail()).contains("'Statistik'").contains("Semester 2").contains("Versuch mit Ergebnis");
    }

    @Test
    void liegtDasZielHinterDerObergrenzeGibtEsFuerGeplanteEinenFehler() {
        // Start im Sommer: ungerade Semester sind Sommer, gerade Winter. Ein Nur-SoSe-Versuch in Semester 20 müsste nach 21.
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Spaet", Semesterlage.SOMMER, versuch(20, 1, GEPLANT)));
        assertThat(p.leer()).isTrue();
        assertThat(p.fehler()).isEqualTo("1 Modul passt nicht zur neuen Lage.");
        assertThat(p.detail()).contains("'Spaet'").contains("Semester 20").contains("über Semester 20 hinaus");
        // Semester 20 selbst ist erlaubt: Nur-WiSe-Versuch in Semester 19 (bei Start im Sommer ein Sommer) rückt nach 20 (ein Winter).
        LagenVerschiebung.Plan ok = plan(Semesterlage.SOMMER, modul("Spaet", Semesterlage.WINTER, versuch(19, 1, GEPLANT)));
        assertThat(ok.fehler()).isNull();
        assertThat(ok.eintraege()).extracting(LagenVerschiebung.Eintrag::nach).containsExactly(20);
    }

    @Test
    void eineKetteDieUeberDieObergrenzeLaeuftGibtEinenFehler() {
        // Semester 19 und 20 (Winter/Sommer-Lage: Nur-WiSe, Start Sommer: gerade Semester passen). Geplant in 18 (passt), 19 (passt nicht) und 20 (passt).
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Kette", Semesterlage.WINTER,
                versuch(19, 1, GEPLANT), versuch(20, 1, GEPLANT), versuch(20, 2, GEPLANT)));
        assertThat(p.leer()).isTrue();
        assertThat(p.detail()).contains("'Kette'").contains("über Semester 20 hinaus");
    }

    @Test
    void einBestandenerVersuchRuecktInsNaechstePassendeSemesterWennDafuerNichtsAnderesRueckenMuss() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER, versuch(2, 1, BESTANDEN)));
        assertThat(p.fehler()).isNull();
        assertThat(kurz(p)).containsExactly(tuple(Art.RUECKT, 2, 3, 1));
        assertThat(p.eintraege().get(0).datumFaelltWeg()).isFalse();
    }

    @Test
    void einBestandenerVersuchWirdAnerkanntWennDasZielZuSpaetLiegtOderBelegtIst() {
        // Ziel über der Obergrenze.
        LagenVerschiebung.Plan spaet = plan(Semesterlage.SOMMER, modul("Spaet", Semesterlage.SOMMER, versuch(20, 1, BESTANDEN)));
        assertThat(spaet.fehler()).isNull();
        assertThat(kurz(spaet)).containsExactly(tuple(Art.ANERKANNT, 20, null, null));
        LagenVerschiebung.Eintrag anerkannt = spaet.eintraege().get(0);
        assertThat(List.of(anerkannt.anzeige(), anerkannt.aktionText(), anerkannt.nachherText(), anerkannt.datumText()))
                .containsExactly("Spaet", "Anerkannt", "–", "bleibt");

        // Das Ziel (3,1) ist belegt: Der bestandene Versuch schiebt nichts, er verliert sein Semester; der geplante Versuch bleibt.
        LagenVerschiebung.Plan belegt = plan(Semesterlage.SOMMER, modul("Belegt", Semesterlage.SOMMER,
                versuch(2, 1, BESTANDEN), versuch(3, 1, GEPLANT)));
        assertThat(belegt.fehler()).isNull();
        assertThat(kurz(belegt)).containsExactly(tuple(Art.ANERKANNT, 2, null, null));
    }

    @Test
    void einNichtBestandenerVersuchRuecktNieErBekommtSemesterFehlt() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER, versuch(2, 1, NICHT)));
        assertThat(p.fehler()).isNull();
        assertThat(kurz(p)).containsExactly(tuple(Art.FEHLT, 2, null, null));
        assertThat(p.gruppe(Art.FEHLT)).hasSize(1);
        assertThat(p.gruppe(Art.RUECKT)).isEmpty();
    }

    @Test
    void einGemischtesModulBehandeltJedenVersuchNachSeinemErgebnis() {
        // Nicht bestanden in 2, geplant in 4: Der erste verliert sein Semester, der zweite rückt nach 5 (ohne den ersten in der Kette).
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(2, 1, NICHT), versuch(4, 1, GEPLANT)));
        assertThat(p.fehler()).isNull();
        assertThat(kurz(p)).containsExactly(tuple(Art.FEHLT, 2, null, null), tuple(Art.RUECKT, 4, 5, 1));

        // Nicht bestanden in 1 (passt, bleibt), bestanden in 2 (rückt nach 3).
        LagenVerschiebung.Plan q = plan(Semesterlage.SOMMER, modul("Statistik", Semesterlage.SOMMER,
                versuch(1, 1, NICHT), versuch(2, 1, BESTANDEN)));
        assertThat(kurz(q)).containsExactly(tuple(Art.RUECKT, 2, 3, 1));
    }

    @Test
    void keinKonfliktModuleOhneFesteLageVersucheOhneSemesterUndPassendeVersucheBleibenUnberuehrt() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("Frei", Semesterlage.BEIDE, versuch(2, 1, GEPLANT)),
                modul("Unbekannt", Semesterlage.UNBEKANNT, versuch(2, 1, GEPLANT)),
                modul("Beispielfach Eta", Semesterlage.SOMMER, new Versuch((Integer) null)),
                modul("Passt", Semesterlage.SOMMER, versuch(3, 1, BESTANDEN)));
        assertThat(p).isEqualTo(LagenVerschiebung.Plan.LEER);
        assertThat(plan(Semesterlage.WINTER, modul("Statistik", Semesterlage.SOMMER, versuch(2, 1, GEPLANT))).leer())
                .as("gleiche Lage").isTrue();
        assertThat(LagenVerschiebung.planen(List.of(), Semesterlage.SOMMER, 1, 1, HEUTE)).isEqualTo(LagenVerschiebung.Plan.LEER);
    }

    @Test
    void beiMehrerenFehlernGibtEsKeinenPlanUndDieZeileNenntNurDieZahl() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER,
                modul("A", Semesterlage.SOMMER, versuch(20, 1, GEPLANT)),
                modul("B", Semesterlage.SOMMER, versuch(20, 1, GEPLANT)),
                modul("C", Semesterlage.SOMMER, versuch(20, 1, GEPLANT)),
                modul("Frei", Semesterlage.SOMMER, versuch(2, 1, GEPLANT)));
        assertThat(p.leer()).as("bei einem Fehler gibt es keinen Plan, auch nicht für das freie Modul").isTrue();
        assertThat(p.fehler()).isEqualTo("3 Module passen nicht zur neuen Lage.");
        assertThat(p.fehler().length()).isLessThanOrEqualTo(60);
        assertThat(p.detail()).contains("'A'").contains("'B'").doesNotContain("'C'").endsWith(" Und 1 weitere.");
        assertThat(LagenText.fehlerZeile(1)).isEqualTo("1 Modul passt nicht zur neuen Lage.");
    }

    @Test
    void nurEinGeplanterVersuchMitDatumOderUhrzeitImAndereSemesterVerliertSeinDatum() {
        Versuch mitDatum = versuch(2, 1, GEPLANT);
        mitDatum.setPruefungsdatum(LocalDate.of(2027, 7, 20));
        mitDatum.setPruefungsuhrzeit(LocalTime.of(9, 0));
        Versuch bestandenMitDatum = versuch(2, 1, BESTANDEN);
        bestandenMitDatum.setPruefungsdatum(LocalDate.of(2027, 7, 20));
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("A", Semesterlage.SOMMER, mitDatum),
                modul("C", Semesterlage.SOMMER, versuch(2, 1, GEPLANT)), modul("B", Semesterlage.SOMMER, bestandenMitDatum));
        assertThat(p.eintraege()).extracting(LagenVerschiebung.Eintrag::modul, LagenVerschiebung.Eintrag::datumFaelltWeg)
                .containsExactly(tuple("A", true), tuple("C", false), tuple("B", false));
        assertThat(LagenText.terminNeuEintragen(List.of("A", "B"))).startsWith("Termin neu eintragen: A, B").doesNotContain("…");
    }

    @Test
    void dasDatumBleibtInDerPhaseDesNeuenSemestersSonstFaelltEsMitDerUhrzeitWeg() {
        // Das heutige Semester heißt nach dem Wechsel 2 (vorher 1): S2 (alt) und S3 (neu) sind dasselbe Kalenderhalbjahr.
        LocalDate inPhase = SemesterDatum.pruefungsphase(3, 2, HEUTE).von();
        Versuch bleibt = versuch(2, 1, GEPLANT);
        bleibt.setPruefungsdatum(inPhase);
        bleibt.setPruefungsuhrzeit(LocalTime.of(9, 0));
        bleibt.setPruefungsort("H1");
        Versuch weg = versuch(2, 1, GEPLANT);
        weg.setPruefungsdatum(inPhase.minusYears(1)); // liegt in keiner Phase von S3
        weg.setPruefungsuhrzeit(LocalTime.of(9, 0));
        Versuch nurUhrzeit = versuch(2, 1, GEPLANT);
        nurUhrzeit.setPruefungsuhrzeit(LocalTime.of(9, 0));
        LagenVerschiebung.Plan p = LagenVerschiebung.planen(List.of(modul("Bleibt", Semesterlage.SOMMER, bleibt),
                modul("Weg", Semesterlage.SOMMER, weg), modul("NurUhrzeit", Semesterlage.SOMMER, nurUhrzeit),
                modul("OhneDatum", Semesterlage.SOMMER, versuch(2, 1, GEPLANT))), Semesterlage.SOMMER, 1, 2, HEUTE);
        assertThat(p.eintraege()).extracting(LagenVerschiebung.Eintrag::modul, LagenVerschiebung.Eintrag::datumFaelltWeg,
                LagenVerschiebung.Eintrag::datumText)
                .containsExactly(tuple("Bleibt", false, "bleibt"), tuple("Weg", true, "entfällt"), tuple("NurUhrzeit", true, "entfällt"),
                        tuple("OhneDatum", false, "bleibt"));
    }

    @Test
    void imServiceBleibenDatumUhrzeitUndOrtInDerNeuenPhaseUndFallenSonstWeg() {
        Long id = profil();
        Long bleibt = modulService.modulAnlegen(id, "Bleibt", 6, null, null, Semesterlage.SOMMER, false, null).id();
        LocalDate datum = SemesterDatum.pruefungsphase(2, 1, HEUTE).von();
        modulService.einplanen(bleibt, 2, 1, datum, LocalTime.of(9, 30), "H1");

        // aktuelles Semester 2: S3 ist das Kalenderhalbjahr des alten S2 -> Datum bleibt
        service.profilAendernMitVerschieben(id, new ProfilEingabe("Lagen Test", Abschluss.BACHELOR, 2, 180, 6, 0, 4, Semesterlage.SOMMER,
                null));
        VersuchZeile v = modulService.versuche(bleibt).get(0);
        assertThat(v.semester()).isEqualTo(3);
        assertThat(v.datum()).isEqualTo(datum);
        assertThat(v.uhrzeit()).isEqualTo(LocalTime.of(9, 30));
        assertThat(v.ort()).isEqualTo("H1");

        // zurück auf Winter-Start mit aktuell 1 und wieder Sommer mit aktuell 1: S3 ist ein anderes Jahr -> Datum und Uhrzeit weg, Ort bleibt
        Long id2 = service.profilAnlegen("Lagen Zwei", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long weg = modulService.modulAnlegen(id2, "Weg", 6, null, null, Semesterlage.SOMMER, false, null).id();
        modulService.einplanen(weg, 2, 1, datum, LocalTime.of(9, 30), "H1");
        service.profilAendernMitVerschieben(id2, new ProfilEingabe("Lagen Zwei", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.SOMMER,
                null));
        VersuchZeile w = modulService.versuche(weg).get(0);
        assertThat(w.semester()).isEqualTo(3);
        assertThat(w.datum()).isNull();
        assertThat(w.uhrzeit()).isNull();
        assertThat(w.ort()).isEqualTo("H1");
    }

    @Test
    void dieTabelleIstNachModulSortiertUndDieZahlenZeileZaehlt() {
        LagenVerschiebung.Plan p = plan(Semesterlage.SOMMER, modul("b-modul", Semesterlage.SOMMER, versuch(2, 1, GEPLANT)),
                modul("C-modul", Semesterlage.SOMMER, versuch(2, 1, NICHT)),
                modul("A-modul", Semesterlage.SOMMER, versuch(4, 1, GEPLANT), versuch(2, 1, GEPLANT)));
        assertThat(p.sortiert()).extracting(LagenVerschiebung.Eintrag::anzeige, LagenVerschiebung.Eintrag::von)
                .containsExactly(tuple("A-modul", 2), tuple("A-modul", 4), tuple("b-modul", 2), tuple("C-modul", 2));
        assertThat(LagenText.zahlen(3, 1, 1)).isEqualTo("5 Versuche: 3 rücken, 1 Anerkannt, 1 Semester fehlt.");
        assertThat(LagenText.zahlen(1, 0, 0)).isEqualTo("1 Versuch: 1 rückt.");
        assertThat(LagenText.zahlen(0, 2, 0)).isEqualTo("2 Versuche: 2 Anerkannt.");
    }

    @Test
    void alleTexteHabenKeineAuslassungspunkte() {
        for (String text : List.of(LagenText.TITEL, LagenText.EINLEITUNG, LagenText.SPALTE_MODUL, LagenText.SPALTE_TERMIN,
                LagenText.SPALTE_AKTION, LagenText.SPALTE_VORHER, LagenText.SPALTE_NACHHER, LagenText.SPALTE_DATUM, LagenText.AKTION_RUECKT,
                LagenText.AKTION_ANERKANNT, LagenText.AKTION_FEHLT, LagenText.DATUM_BLEIBT, LagenText.DATUM_ENTFAELLT,
                LagenText.zahlen(3, 1, 1), LagenText.termin(1, 2), LagenText.WEITER, LagenText.ABBRECHEN, LagenText.fehlerZeile(3), LagenText.zuSpaet("M", 20, 20),
                LagenText.imWeg("M", 2), LagenText.vermerkOhneSemester(3), LagenText.vermerkTermin(1, 2), LagenText.vermerk(2, 3))) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
    }

    // ---------- Anwenden in einer Transaktion ----------

    private Long profil() {
        return service.profilAnlegen("Lagen Test", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    /** Nur-SoSe-Modul, eingeplant in {@code semester} (bei Start im Winter ist jedes gerade Semester ein Sommer). */
    private Long eingeplantesSoSeModul(Long profilId, String name, int semester) {
        Long modulId = modulService.modulAnlegen(profilId, name, 6, null, null, Semesterlage.SOMMER, false, null).id();
        modulService.einplanen(modulId, semester);
        return modulId;
    }

    private static ProfilEingabe eingabe(Semesterlage lage, int regelstudienzeit) {
        return new ProfilEingabe("Lagen Test", Abschluss.BACHELOR, 1, 180, regelstudienzeit, 0, 4, lage, null);
    }

    private Studiengang laden(Long id) {
        return service.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void anwendenSchiebtDieVersucheUndSpeichertDieNeueLageInEinerTransaktion() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Statistik", 2);

        LagenVerschiebung.Plan plan = service.lagenwechselPlan(id, Semesterlage.SOMMER, 1);
        assertThat(plan.eintraege()).hasSize(1);
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        assertThat(laden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        VersuchZeile versuch = modulService.versuche(modulId).get(0);
        assertThat(versuch.semester()).isEqualTo(3);
        assertThat(versuch.ergebnis()).isEqualTo(GEPLANT);
        assertThat(versuch.aenderungsvermerk()).isEqualTo("Semester von 2 auf 3 geändert.");
        assertThat(service.lagenwechselPlan(id, Semesterlage.SOMMER, 1).leer()).as("danach passt alles").isTrue();
    }

    @Test
    void mehrereGeplanteVersucheRueckenInEinemSchrittUndBehaltenIhreTermine() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Statistik", 2);
        modulService.einplanen(modulId, 4, 1); // bei Start im Winter: Semester 4 ist ein Sommer
        modulService.einplanen(modulId, 4, 2);

        assertThat(kurz(service.lagenwechselPlan(id, Semesterlage.SOMMER, 1)))
                .containsExactly(tuple(Art.RUECKT, 2, 3, 1), tuple(Art.RUECKT, 4, 5, 1), tuple(Art.RUECKT, 4, 5, 2));
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        assertThat(modulService.versuche(modulId)).extracting(VersuchZeile::semester, VersuchZeile::terminNr)
                .containsExactly(tuple(3, 1), tuple(5, 1), tuple(5, 2));
    }

    @Test
    void einGeplanterVersuchVerliertSeinDatumBleibtGeplantUndDerNeueTerminLiegtImNaechstenSemester() {
        Long id = profil();
        Long modulId = modulService.modulAnlegen(id, "Statistik", 6, null, null, Semesterlage.SOMMER, false, null).id();
        LocalDate datum = SemesterDatum.pruefungsphase(2, 1, HEUTE).von();
        modulService.einplanen(modulId, 2, 1, datum, LocalTime.of(10, 0), null);
        assertThat(modulService.versuche(modulId).get(0).datum()).isEqualTo(datum);
        assertThat(service.lagenwechselPlan(id, Semesterlage.SOMMER, 1).eintraege().get(0).datumFaelltWeg()).isTrue();

        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        VersuchZeile v = modulService.versuche(modulId).get(0);
        assertThat(v.semester()).isEqualTo(3);
        assertThat(v.ergebnis()).isEqualTo(GEPLANT);
        assertThat(v.datum()).isNull();
        assertThat(v.uhrzeit()).isNull();
    }

    @Test
    void einBestandenerVersuchRuecktUndBleibtBestandenMitNote() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Statistik", 2);
        modulService.ergebnisAendern(modulService.versuche(modulId).get(0).id(), BESTANDEN, 2.0);

        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        VersuchZeile v = modulService.versuche(modulId).get(0);
        assertThat(v.semester()).isEqualTo(3);
        assertThat(v.ergebnis()).isEqualTo(BESTANDEN);
        assertThat(v.note()).isEqualTo(2.0);
    }

    @Test
    void einBestandenerVersuchWirdAnerkanntBleibtBestandenUndDieNoteBleibt() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Spaetes Modul", 20); // Semester 20 ist bei Start im Winter ein Sommer
        modulService.ergebnisAendern(modulService.versuche(modulId).get(0).id(), BESTANDEN, 1.7);

        LagenVerschiebung.Plan plan = service.lagenwechselPlan(id, Semesterlage.SOMMER, 1);
        assertThat(kurz(plan)).containsExactly(tuple(Art.ANERKANNT, 20, null, null));
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        assertThat(laden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        VersuchZeile v = modulService.versuche(modulId).get(0);
        assertThat(v.semester()).isNull();
        assertThat(v.ergebnis()).isEqualTo(BESTANDEN);
        assertThat(v.note()).isEqualTo(1.7);
        assertThat(v.aenderungsvermerk()).isEqualTo("Semester von 20 auf unbekannt geändert.");
        ModulZeile modul = modulService.alleModule(id).get(0);
        assertThat(modul.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(modul.note()).isEqualTo(1.7);
        assertThat(service.lagenwechselPlan(id, Semesterlage.SOMMER, 1).leer()).as("danach passt alles").isTrue();
    }

    @Test
    void einNichtBestandenerVersuchBekommtSemesterFehltBleibtNichtBestandenUndZaehltWeiterAlsVersuch() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Statistik", 2);
        modulService.ergebnisAendern(modulService.versuche(modulId).get(0).id(), NICHT, null);
        Long geplant = eingeplantesSoSeModul(id, "Beispielfach Alpha", 4);

        LagenVerschiebung.Plan plan = service.lagenwechselPlan(id, Semesterlage.SOMMER, 1);
        assertThat(kurz(plan)).containsExactlyInAnyOrder(tuple(Art.FEHLT, 2, null, null), tuple(Art.RUECKT, 4, 5, 1));
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));

        VersuchZeile v = modulService.versuche(modulId).get(0);
        assertThat(v.semester()).isNull();
        assertThat(v.ergebnis()).isEqualTo(NICHT);
        assertThat(modulService.alleModule(id).stream().filter(m -> m.id().equals(modulId)).findFirst().orElseThrow().fehlversuche())
                .as("der Versuch ist weiter verbraucht").isEqualTo(1);
        assertThat(modulService.versuche(geplant).get(0).semester()).isEqualTo(5);
    }

    @Test
    void einFehlerAnIrgendeinerStelleLaesstAllesWieEsWar() {
        Long id = profil();
        Long a = eingeplantesSoSeModul(id, "Statistik", 2);
        Long b = eingeplantesSoSeModul(id, "Beispielfach Alpha", 4);
        Long c = eingeplantesSoSeModul(id, "Beispielmodul Eins", 6);
        modulService.ergebnisAendern(modulService.versuche(b).get(0).id(), NICHT, null);
        modulService.ergebnisAendern(modulService.versuche(c).get(0).id(), BESTANDEN, 2.3);

        // Alle drei Versuche würden sich ändern, aber die Regelstudienzeit 0 lehnt der Service ab: Rollback von allem.
        assertThatThrownBy(() -> service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 0)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(laden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(modulService.versuche(a).get(0).semester()).isEqualTo(2);
        assertThat(modulService.versuche(b).get(0).semester()).isEqualTo(4);
        assertThat(modulService.versuche(c).get(0).semester()).isEqualTo(6);
        assertThat(modulService.versuche(a).get(0).aenderungsvermerk()).isNullOrEmpty();
        assertThat(modulService.versuche(c).get(0).ergebnis()).isEqualTo(BESTANDEN);
    }

    @Test
    void eineVerletzteRegelFuerEinenGeplantenVersuchGibtDieKurzeZeileUndAendertNichts() {
        Long id = profil();
        Long spaet = eingeplantesSoSeModul(id, "Spaetes Modul", 20); // Semester 20 ist bei Start im Winter ein Sommer
        Long frei = eingeplantesSoSeModul(id, "Statistik", 2);
        LagenVerschiebung.Plan plan = service.lagenwechselPlan(id, Semesterlage.SOMMER, 1);
        assertThat(plan.leer()).isTrue();
        assertThat(plan.fehler()).isEqualTo("1 Modul passt nicht zur neuen Lage.");
        assertThat(plan.detail()).contains("'Spaetes Modul'").contains("Semester 20");
        assertThatThrownBy(() -> service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("1 Modul passt nicht zur neuen Lage.");
        assertThat(laden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(modulService.versuche(spaet).get(0).semester()).isEqualTo(20);
        assertThat(modulService.versuche(frei).get(0).semester()).as("auch das freie Modul bleibt stehen").isEqualTo(2);
    }

    @Test
    void mehrereModuleRueckenInEinemSchrittEinProfilOhneVersucheKlapptOhnePlan() {
        Long id = profil();
        Long a = eingeplantesSoSeModul(id, "Statistik", 2);
        Long b = eingeplantesSoSeModul(id, "Beispielfach Alpha", 4);
        assertThat(service.lagenwechselPlan(id, Semesterlage.SOMMER, 1).eintraege()).hasSize(2);
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.SOMMER, 6));
        assertThat(modulService.versuche(a).get(0).semester()).isEqualTo(3);
        assertThat(modulService.versuche(b).get(0).semester()).isEqualTo(5);

        Long leer = service.profilAnlegen("Beispielfach Theta", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        assertThat(service.lagenwechselPlan(leer, Semesterlage.SOMMER, 1).leer()).isTrue();
        service.profilAendernMitVerschieben(leer, new ProfilEingabe("Beispielfach Theta", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.SOMMER, null));
        assertThat(laden(leer).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void ohneLagenwechselBleibenDieVersucheStehen() {
        Long id = profil();
        Long modulId = eingeplantesSoSeModul(id, "Statistik", 2);
        assertThat(service.lagenwechselPlan(id, Semesterlage.WINTER, 1).leer()).isTrue();
        service.profilAendernMitVerschieben(id, eingabe(Semesterlage.WINTER, 6));
        assertThat(modulService.versuche(modulId).get(0).semester()).isEqualTo(2);
    }
}
