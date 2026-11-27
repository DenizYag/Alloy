package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 13 (P4): die Box „Dieses Semester“ im Menü ({@link StudiengangService#diesesSemester}) und der Filter „Dieses Semester“ der
 * Modulseite ({@link ModulService#modulListe(Long, boolean)}). „Heute“ ist der 26.11.2026 (WiSe 26/27), nur erfundene Daten.
 */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class, KlausurService.class, WinterUhr.class})
class DiesesSemesterTest {

    @Autowired
    ModulService modulService;
    @Autowired
    StudiengangService studiengangService;
    @Autowired
    ModulbereichService modulbereichService;
    @Autowired
    KlausurService klausurService;
    @Autowired
    TestEntityManager entityManager;

    private void leeren() {
        entityManager.flush();
        entityManager.clear();
    }

    /** Aktuelles Semester 3, passend zum WiSe (kein Hinweis). */
    private Long profil() {
        return studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private Long modul(Long profil, String name, Long bereich) {
        return modulService.modulAnlegen(profil, name, 6, 3, bereich, Semesterlage.BEIDE, false, null).id();
    }

    @Test
    void zeigtEingeplanteModuleDesAktuellenSemestersMitBereichUndNaechstemTermin() {
        Long profil = profil();
        Long bereich = modulbereichService.modulbereichAnlegen(profil, "Grundlagen", 12, false, null, null, 0, Wertung.NORMAL, null).getId();
        Long spaet = modul(profil, "Beispielfach Spät", bereich);
        Long frueh = modul(profil, "Beispielfach Früh", null);
        Long ohne = modul(profil, "Beispielfach Ohne Termin", null);
        Long fertig = modul(profil, "Beispielfach Bestanden", null);
        Long spaeter = modul(profil, "Beispielfach Nächstes Semester", null);
        modulService.einplanen(spaet, 3, 1, LocalDate.of(2027, 2, 20), LocalTime.of(9, 0), null);
        modulService.einplanen(frueh, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), null);
        modulService.einplanen(ohne, 3);
        modulService.einplanen(fertig, 3, 1, LocalDate.of(2027, 2, 12), LocalTime.of(9, 0), null);
        modulService.einplanen(spaeter, 4);
        leeren();
        Long versuch = klausurService.klausurUebersicht(profil, false).stream().filter(z -> z.modulId().equals(fertig)).findFirst().orElseThrow().versuchId();
        modulService.bestandenEintragen(versuch, 2.0, null);
        leeren();

        DiesesSemester d = studiengangService.diesesSemester(profil);

        assertThat(d.semester()).isEqualTo(3);
        assertThat(d.name()).isEqualTo(SemesterName.name(3, 3, WinterUhr.HEUTE));
        assertThat(d.hinweis()).isEmpty();
        assertThat(d.module()).extracting(DiesesSemester.ModulTermin::name)
                .as("nach Termin, ohne Termin zuletzt; ohne bestandene und ohne andere Semester")
                .containsExactly("Beispielfach Früh", "Beispielfach Spät", "Beispielfach Ohne Termin");
        // Runde 13c: Badge aus Tag und Rest; ohne Termin beides leer (die Box zeigt dann „Termin eintragen“)
        assertThat(d.module().get(0).tag()).isEqualTo("10.02.");
        assertThat(d.module().get(0).rest()).isEqualTo("in 76 Tagen");
        assertThat(d.module().get(0).bald()).isFalse();
        assertThat(d.module().get(1).bereichName()).isEqualTo("Grundlagen");
        assertThat(d.module().get(1).bereichFarbe()).isNotBlank();
        assertThat(d.module().get(2).tag()).isNull();
        assertThat(d.module().get(2).rest()).isNull();
        // Runde 13c: das Kürzel wie überall (ModulService.anzeigeNamen), der Name bleibt für den Tooltip
        assertThat(d.module()).allSatisfy(m -> assertThat(m.kuerzel()).isEqualTo(modulService.anzeigeNamen(profil).get(m.modulId())));
        assertThat(d.module().get(0).kuerzel()).isNotEqualTo(d.module().get(0).name());
        assertThat(d.module().get(2).bereichName()).isNull();
        assertThat(d.weitere()).isZero();
    }

    /** Runde 13c: bis sieben Tage vor der Prüfung ist der Termin „bald“. */
    @Test
    void baldSindHoechstensSiebenTage() {
        assertThat(DiesesSemester.bald(0)).isTrue();
        assertThat(DiesesSemester.bald(7)).isTrue();
        assertThat(DiesesSemester.bald(8)).isFalse();
    }

    @Test
    void zeigtHoechstensSechsModuleUndZaehltDenRest() {
        Long profil = profil();
        for (int i = 1; i <= 8; i++) {
            modulService.einplanen(modul(profil, "Beispielfach " + i, null), 3);
        }
        leeren();

        DiesesSemester d = studiengangService.diesesSemester(profil);

        assertThat(d.module()).hasSize(8);
        assertThat(d.ersteModule()).hasSize(DiesesSemester.HOECHSTENS);
        assertThat(d.weitere()).isEqualTo(8 - DiesesSemester.HOECHSTENS);
    }

    @Test
    void liefertDenHinweisZumNeuenSemesterUndErhoehenNimmtIhnWeg() {
        Long veraltet = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.SOMMER).getId();
        leeren();

        assertThat(studiengangService.diesesSemester(veraltet).hinweis()).isPresent();
        studiengangService.aktuellesSemesterSetzen(veraltet, studiengangService.diesesSemester(veraltet).semester() + 1);
        leeren();
        assertThat(studiengangService.diesesSemester(veraltet).hinweis()).isEmpty();
        assertThat(studiengangService.diesesSemester(veraltet).semester()).isEqualTo(4);
    }

    @Test
    void derFilterDerModulseiteZeigtModuleMitVersuchImAktuellenSemester() {
        Long profil = profil();
        Long jetzt = modul(profil, "Beispielfach Jetzt", null);
        Long fertig = modul(profil, "Beispielfach Fertig", null);
        modul(profil, "Beispielfach Nie", null);
        Long spaeter = modul(profil, "Beispielfach Später", null);
        modulService.einplanen(jetzt, 3);
        modulService.einplanen(fertig, 3, 1, LocalDate.of(2027, 2, 12), LocalTime.of(9, 0), null);
        modulService.einplanen(spaeter, 4);
        leeren();
        Long versuch = klausurService.klausurUebersicht(profil, false).stream().filter(z -> z.modulId().equals(fertig)).findFirst().orElseThrow().versuchId();
        modulService.bestandenEintragen(versuch, 2.0, null);
        leeren();

        assertThat(modulService.modulListe(profil, true)).extracting(ModulZeile::name)
                .as("auch bestandene mit Versuch in diesem Semester").containsExactlyInAnyOrder("Beispielfach Jetzt", "Beispielfach Fertig");
        assertThat(modulService.modulListe(profil, false)).hasSize(4);
        assertThat(klausurService.klausurUebersicht(profil, true)).anyMatch(z -> z.ergebnis() == Versuchsergebnis.BESTANDEN);
    }
}
