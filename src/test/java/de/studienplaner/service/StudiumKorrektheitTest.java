package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** (Studium, Korrektheit) über die Einstiege der Oberfläche; „heute“ ist der 26.11.2026 (WiSe 26/27), nur erfundene Daten. */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class, StatistikService.class,
        PlanerService.class, KlausurService.class, KalenderService.class, KlausurTerminImportService.class, WinterUhr.class})
class StudiumKorrektheitTest {

    private static final LocalDate HEUTE = WinterUhr.HEUTE;

    @Autowired
    ModulService modulService;
    @Autowired
    StudiengangService studiengangService;
    @Autowired
    PlanerService planerService;
    @Autowired
    StatistikService statistikService;
    @Autowired
    KlausurService klausurService;
    @Autowired
    KalenderService kalenderService;
    @Autowired
    KlausurTerminImportService terminImport;
    @Autowired
    TestEntityManager entityManager;

    private void leeren() {
        entityManager.flush();
        entityManager.clear();
    }

    /** Profil ohne Studienbeginn: aktuelles Semester 3, gespeichert „1. Fachsemester im Sommer“ (damit wäre S3 ein SoSe). */
    private Long veraltetesProfil() {
        return studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.SOMMER).getId();
    }

    // ---------- 1: eine Quelle für die Lage ----------

    /** 1: Heute ist WiSe, S3 ist das aktuelle Semester und heißt „S3 WiSe 26/27“: ein Nur-WiSe-Modul gehört in die Auswahl. */
    @Test
    void lageFolgtDemNamenDesSemestersImSemesterplaner() {
        Long profil = veraltetesProfil();
        modulService.modulAnlegen(profil, "Nur Winter", 6, 3, null, Semesterlage.WINTER, false, null);
        leeren();

        assertThat(SemesterName.name(3, 3, HEUTE)).contains("WiSe");
        assertThat(modulService.semesterplanKandidaten(profil, 3)).extracting(SemesterplanKandidat::name).containsExactly("Nur Winter");
    }

    /** 1: Einplanen prüft dieselbe Lage wie der Name; die Klausurübersicht zeigt sie. */
    @Test
    void einplanenUndKlausurUebersichtNutzenDieselbeLage() {
        Long profil = veraltetesProfil();
        Long modul = modulService.modulAnlegen(profil, "Nur Winter", 6, 3, null, Semesterlage.WINTER, false, null).id();

        modulService.einplanen(modul, 3);
        leeren();

        assertThat(klausurService.klausurUebersicht(profil, false)).singleElement()
                .extracting(KlausurZeile::semesterLage).isEqualTo(Semesterlage.WINTER);
    }

    /** 1: Ohne Studienbeginn: Passt die gespeicherte Lage nicht mehr zum heutigen Halbjahr, schlägt der Dienst das nächste Semester vor. */
    @Test
    void hinweisNeuesSemesterOhneStudienbeginn() {
        Long veraltet = veraltetesProfil();
        Long passend = studiengangService.profilAnlegen("Passend", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        leeren();

        assertThat(studiengangService.semesterHinweis(veraltet)).hasValue("Ein neues Semester hat begonnen. Aktuelles Semester auf 4 erhöhen?");
        assertThat(studiengangService.semesterHinweis(passend)).isEmpty();

        // Nach dem Erhöhen passt alles: kein Hinweis mehr.
        studiengangService.aktuellesSemesterSetzen(veraltet, 4);
        leeren();
        assertThat(studiengangService.semesterHinweis(veraltet)).isEmpty();
    }

    /** 1: Wer das aktuelle Semester von Hand korrigiert, ist JETZT in diesem Semester: kein falscher Hinweis danach. */
    @Test
    void keinHinweisNachKorrekturImSelbenHalbjahr() {
        Long passend = studiengangService.profilAnlegen("Passend", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        studiengangService.aktuellesSemesterSetzen(passend, 4);
        leeren();

        assertThat(studiengangService.semesterHinweis(passend)).isEmpty();
    }

    /** 1: Mit Studienbeginn führt der Dienst das Semester selbst nach: kein Hinweis. */
    @Test
    void keinHinweisMitStudienbeginn() {
        Long profil = veraltetesProfil();
        studiengangService.profilDetailsSetzen(profil, null, "2025W", null, null, null);
        leeren();

        assertThat(studiengangService.semesterHinweis(profil)).isEmpty();
    }

    // ---------- 2: geplante LP je Semester und in der Wurzel nur einmal ----------

    /** 2: 1. und 2. Termin im selben Semester zählen einmal; ein Modul in S3 und S4 zählt in der Wurzel einmal. */
    @Test
    void geplanteLpZaehlenJeModulEinmal() {
        Long profil = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long zweiTermine = modulService.modulAnlegen(profil, "Zwei Termine", 6, 2, null, Semesterlage.BEIDE, false, null).id();
        Long zweiSemester = modulService.modulAnlegen(profil, "Zwei Semester", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(zweiTermine, 2, 1);
        modulService.einplanen(zweiTermine, 2, 2);
        modulService.einplanen(zweiSemester, 3);
        modulService.einplanen(zweiSemester, 4);
        leeren();

        List<PlanerKnoten> knoten = planerService.knoten(profil);
        assertThat(semester(knoten, 2).eingeplanteCp()).isEqualTo(6);
        assertThat(semester(knoten, 3).eingeplanteCp()).isEqualTo(6);
        assertThat(semester(knoten, 4).eingeplanteCp()).isEqualTo(6);
        assertThat(knoten.get(0).eingeplanteCp()).as("Wurzel: jedes eingeplante Modul einmal").isEqualTo(12);
        assertThat(statistikService.statistikVon(profil).eingeplanteCpJeSemester()).containsEntry(2, 6);
    }

    private static PlanerKnoten semester(List<PlanerKnoten> knoten, int n) {
        return knoten.stream().filter(k -> k.art() == PlanerKnoten.Art.SEMESTER && k.semester() == n).findFirst().orElseThrow();
    }

    // ---------- 4: eine Versuchsnummer, eine Semester-Rechnung ----------

    /** 4: Der 2. Termin wurde zuerst angelegt: Klausurübersicht und Termin-Import nennen trotzdem dieselbe Nummer (1. Termin = Versuch 1). */
    @Test
    void versuchsnummerUeberallGleich() {
        Long profil = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long modul = modulService.modulAnlegen(profil, "Zwei Termine", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 1, 2);
        modulService.einplanen(modul, 1, 1);
        leeren();

        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(profil, false);
        List<KlausurTerminPlan.VersuchStand> stand = terminImport.stand(profil, 1).get(modul).imSemester();
        for (KlausurZeile z : zeilen) {
            int nr = stand.stream().filter(s -> s.id().equals(z.versuchId())).findFirst().orElseThrow().nr();
            assertThat(nr).as("Termin " + z.terminNr()).isEqualTo(z.versuchNr()).isEqualTo(z.terminNr());
        }
    }

    /** 4: Die Semester im Kalender reichen wie überall bis Studienverlauf.MAX_SEMESTER, nicht nur bis 12. */
    @Test
    void semesterOptionenOhneFesteObergrenzeZwoelf() {
        Long profil = studiengangService.profilAnlegen("Lang", Abschluss.BACHELOR, 1, 180, 12, 0, 4, Semesterlage.WINTER).getId();
        leeren();

        List<SemesterDatum> optionen = kalenderService.semesterOptionen(profil);
        assertThat(optionen).hasSize(14);
        assertThat(optionen.get(13).name()).isEqualTo(SemesterName.name(14, 1, HEUTE));
    }
}
