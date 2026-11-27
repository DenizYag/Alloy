package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den StudiengangService zusammen mit einer echten Datenbank im Arbeitsspeicher.
 * <p>
 * {@code @DataJpaTest} lädt nur Repositories, keine Services. Mit {@code @Import}
 * nehmen wir die benötigten Services zusätzlich dazu. Die Datei unter data/ bleibt unberührt.
 */
@DataJpaTest
@Import({StudiengangService.class, ModulbereichService.class, FehlversuchService.class, ModulService.class,
        WinterUhr.class}) // P2: Lage folgt dem Datum
class StudiengangServiceTest {

    @Autowired
    private StudiengangService service;

    @Autowired
    private ModulbereichService modulbereichService;

    @Autowired
    private FehlversuchService fehlversuchService;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangRepository studiengangRepository;

    @Autowired
    private ModulRepository modulRepository;

    @Autowired
    private ModulbereichRepository modulbereichRepository;

    // Damit leeren wir den JPA-Zwischenspeicher und laden danach wirklich aus der DB.
    @Autowired
    private TestEntityManager entityManager;

    @Test
    void gueltigesProfilWirdGespeichertUndGefunden() {
        Studiengang gespeichert = service.profilAnlegen(
                "Informatik", Abschluss.BACHELOR, 3, 180, 6, 60, 4, Semesterlage.WINTER);

        // Nach dem Speichern hat der Studiengang eine id aus der Datenbank.
        assertThat(gespeichert.getId()).isNotNull();

        List<Studiengang> profile = service.alleProfile();
        assertThat(profile).hasSize(1);
        Studiengang geladen = profile.get(0);
        assertThat(geladen.getName()).isEqualTo("Informatik");
        assertThat(geladen.getAbschluss()).isEqualTo(Abschluss.BACHELOR);
        assertThat(geladen.getErreichteCp()).isEqualTo(60);
        assertThat(geladen.getErlaubteVersuche()).isEqualTo(4);
    }

    @Test
    void erreichteCpGroesserAlsGesamtCpWirdAbgelehnt() {
        assertThatThrownBy(() -> service.profilAnlegen(
                "Informatik", Abschluss.BACHELOR, 3, 180, 6, 200, 4, Semesterlage.WINTER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Gesamt-LP");

        // Nichts darf gespeichert worden sein.
        assertThat(service.alleProfile()).isEmpty();
    }

    @Test
    void leererNameWirdAbgelehnt() {
        // Nur Leerzeichen zählen auch als leer (isBlank).
        assertThatThrownBy(() -> service.profilAnlegen(
                "   ", Abschluss.MASTER, 1, 120, 4, 0, 3, Semesterlage.WINTER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Namen");
    }

    // ---------- Ändern ----------

    /** Hilfsmethode: legt ein Standardprofil an (180 CP, 6 Semester) und gibt die Id zurück. */
    private Long profilAnlegen() {
        return service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    /** Lädt das Profil frisch aus der Datenbank (nicht aus dem Zwischenspeicher). */
    private Studiengang neuLaden(Long id) {
        entityManager.flush();
        entityManager.clear();
        return studiengangRepository.findById(id).orElseThrow();
    }

    @Test
    void aendernVonNameSemesterUndGesamtCpKlappt() {
        Long id = profilAnlegen();

        service.profilAendern(id, "Wirtschaftsinformatik", Abschluss.MASTER, 2, 120, 4, 30, 4, Semesterlage.WINTER, null);

        Studiengang geladen = neuLaden(id);
        assertThat(geladen.getName()).isEqualTo("Wirtschaftsinformatik");
        assertThat(geladen.getAbschluss()).isEqualTo(Abschluss.MASTER);
        assertThat(geladen.getAktuellesSemester()).isEqualTo(2);
        assertThat(geladen.getGesamtCp()).isEqualTo(120);
        assertThat(geladen.getErreichteCp()).isEqualTo(30);
        // Es ist weiterhin nur ein Profil, kein zusätzliches.
        assertThat(service.alleProfile()).hasSize(1);
    }

    @Test
    void gleicherNameBleibtErlaubtWennNurSemesterGeaendertWird() {
        Long id = profilAnlegen();

        service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, null);

        assertThat(neuLaden(id).getAktuellesSemester()).isEqualTo(3);
    }

    @Test
    void gesamtCpUnterSummeDerMindestCpWirdAbgelehnt() {
        Long id = profilAnlegen();
        modulbereichService.modulbereichAnlegen(id, "Pflicht", 100, null, null, 0);
        modulbereichService.modulbereichAnlegen(id, "Wahl", 50, null, null, 0);

        // 120 < 100 + 50 = 150
        assertThatThrownBy(() -> service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 120, 6, 0, 4, Semesterlage.WINTER, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Gesamt-LP (120)")
                .hasMessageContaining("nötigen LP (150)");
    }

    @Test
    void gesamtCpGenauAufSummeDerMindestCpIstErlaubt() {
        Long id = profilAnlegen();
        modulbereichService.modulbereichAnlegen(id, "Pflicht", 100, null, null, 0);
        modulbereichService.modulbereichAnlegen(id, "Wahl", 50, null, null, 0);

        service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 150, 6, 0, 4, Semesterlage.WINTER, null);

        assertThat(neuLaden(id).getGesamtCp()).isEqualTo(150);
    }

    @Test
    void erreichteCpGroesserAlsNeueGesamtCpWirdAbgelehnt() {
        Long id = profilAnlegen();

        assertThatThrownBy(() -> service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 90, 6, 100, 4, Semesterlage.WINTER, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Gesamt-LP");
    }

    @Test
    void erlaubteVersucheAendernLaesstBestehendesModulUnveraendert() {
        Long id = profilAnlegen();
        // Modul über den FehlversuchService anlegen: übernimmt maxVersuche = 4 vom Profil.
        Studiengang studiengang = studiengangRepository.findById(id).orElseThrow();
        fehlversuchService.erstelleModul(studiengang, "Mathe 1", 8, 1, null);
        studiengangRepository.save(studiengang);

        service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 3, Semesterlage.WINTER, null);

        neuLaden(id);
        List<Modul> module = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(id);
        assertThat(module).hasSize(1);
        // Das bestehende Modul behält seine 4 Versuche, nur der Standard für neue Module ist jetzt 3.
        assertThat(module.get(0).getMaxVersuche()).isEqualTo(4);
        assertThat(studiengangRepository.findById(id).orElseThrow().getErlaubteVersuche()).isEqualTo(3);
    }

    @Test
    void unbekannteIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.profilAendern(999_999L, "Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
    }

    // ---------- Lage des 1. Fachsemesters (P1) ----------

    @Test
    void ersteSemesterLageWirdBeimAnlegenUndAendernGespeichert() {
        Long id = service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.SOMMER).getId();
        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);

        service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);

        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void ersteSemesterLageNullOderBeideWirdAbgelehnt() {
        String meldung = "Bitte angeben, ob das 1. Fachsemester ein Winter- oder Sommersemester ist.";
        assertThatThrownBy(() -> service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(meldung);
        assertThatThrownBy(() -> service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.BEIDE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(meldung);

        Long id = profilAnlegen();
        assertThatThrownBy(() -> service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.BEIDE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(meldung);
    }

    // ---------- Lage ändern bei vorhandenen Versuchen (P2) ----------

    /** Hilfsmethode: Lage des Standardprofils ändern, alle anderen Werte bleiben gleich. */
    private void lageAendern(Long id, Semesterlage neueLage) {
        service.profilAendern(id, "Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, neueLage, null);
    }

    /** Hilfsmethode: Modul mit Semesterlage anlegen und im angegebenen Semester einplanen. */
    private Long eingeplantesModul(Long profilId, String name, Semesterlage lage, int semester) {
        Long modulId = modulService.modulAnlegen(profilId, name, 6, null, null, lage, false, null).id();
        modulService.einplanen(modulId, semester);
        return modulId;
    }

    @Test
    void lageAendernMitUngeplantemSoSeModulKlappt() {
        Long id = profilAnlegen();
        modulService.modulAnlegen(id, "Statistik", 6, null, null, Semesterlage.SOMMER, false, null);
        neuLaden(id);

        lageAendern(id, Semesterlage.SOMMER);

        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void lageAendernMitGeplantemSoSeModulWirdAbgelehnt() {
        Long id = profilAnlegen(); // Start im WINTER: Semester 2 ist ein Sommersemester
        eingeplantesModul(id, "Statistik", Semesterlage.SOMMER, 2);
        neuLaden(id);

        assertThatThrownBy(() -> lageAendern(id, Semesterlage.SOMMER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Die Lage des 1. Fachsemesters kann nicht geändert werden: 'Statistik' (nur SoSe) "
                        + "hat einen Versuch in Semester 2, das dann ein Wintersemester wäre. "
                        + "Verschiebe zuerst den Versuch in ein passendes Semester.");

        // Der Wert im Profil bleibt unverändert.
        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void lageAendernMitModulFuerBeideSemesterKlappt() {
        Long id = profilAnlegen();
        eingeplantesModul(id, "Programmieren", Semesterlage.BEIDE, 2);
        neuLaden(id);

        lageAendern(id, Semesterlage.SOMMER);

        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void lageUnveraendertAndereFelderAendernKlapptAuchMitVersuchen() {
        Long id = profilAnlegen();
        eingeplantesModul(id, "Statistik", Semesterlage.SOMMER, 2);
        neuLaden(id);

        // Lage bleibt WINTER, nur der Name ändert sich: keine Prüfung der Versuche.
        service.profilAendern(id, "Informatik neu", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);

        assertThat(neuLaden(id).getName()).isEqualTo("Informatik neu");
    }

    @Test
    void nachgetrageneVersucheOhneSemesterZaehlenNicht() {
        Long id = profilAnlegen();
        Long modulId = modulService.modulAnlegen(id, "Statistik", 6, null, null, Semesterlage.SOMMER, false, null).id();
        modulService.fehlversuchNachtragen(modulId, null, null); // Versuch ohne Semester
        neuLaden(id);

        lageAendern(id, Semesterlage.SOMMER);

        assertThat(neuLaden(id).getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    // ---------- Löschen ----------

    @Test
    void profilLoeschenEntferntBereicheUndModuleAnderesProfilBleibt() {
        Long id = profilAnlegen();
        Long anderesId = service.profilAnlegen("Mathematik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();

        // Zu löschendes Profil: ein Bereich, ein Modul darin und ein Modul ohne Bereich.
        Modulbereich pflicht = modulbereichService.modulbereichAnlegen(id, "Pflicht", 60, null, null, 0);
        Studiengang studiengang = studiengangRepository.findById(id).orElseThrow();
        fehlversuchService.erstelleModul(studiengang, "Mathe 1", 8, 1, pflicht);
        fehlversuchService.erstelleModul(studiengang, "Programmieren", 6, 1, null);
        // Anderes Profil mit eigenem Bereich: muss unberührt bleiben.
        modulbereichService.modulbereichAnlegen(anderesId, "Pflicht", 60, null, null, 0);
        neuLaden(id);

        service.profilLoeschen(id);

        entityManager.flush();
        entityManager.clear();
        assertThat(studiengangRepository.findById(id)).isEmpty();
        assertThat(modulbereichRepository.findByStudiengangId(id)).isEmpty();
        assertThat(modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(id)).isEmpty();
        // Das andere Profil ist noch komplett da.
        assertThat(studiengangRepository.findById(anderesId)).isPresent();
        assertThat(modulbereichRepository.findByStudiengangId(anderesId)).hasSize(1);
    }

    @Test
    void profilLoeschenMitUnbekannterIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.profilLoeschen(999_999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
    }

    // ---------- Aktuelles Semester setzen (Planer) ----------

    @Test
    void aktuellesSemesterSetzenAendertNurDasSemester() {
        Long id = service.profilAnlegen("Informatik", Abschluss.MASTER, 1, 120, 4, 30, 3,
                Semesterlage.SOMMER, "Testnutzer").getId();
        entityManager.flush();
        entityManager.clear();

        service.aktuellesSemesterSetzen(id, 3);
        entityManager.flush();
        entityManager.clear();

        Studiengang geladen = studiengangRepository.findById(id).orElseThrow();
        assertThat(geladen.getAktuellesSemester()).isEqualTo(3);
        // Alle anderen Felder bleiben, wie sie waren.
        assertThat(geladen.getName()).isEqualTo("Informatik");
        assertThat(geladen.getAbschluss()).isEqualTo(Abschluss.MASTER);
        assertThat(geladen.getGesamtCp()).isEqualTo(120);
        assertThat(geladen.getRegelstudienzeit()).isEqualTo(4);
        assertThat(geladen.getErreichteCp()).isEqualTo(30);
        assertThat(geladen.getErlaubteVersuche()).isEqualTo(3);
        // Runde 13 (P2): ohne Studienbeginn folgt die Lage des 1. Semesters dem Datum (WinterUhr: S3 im WiSe → S1 WiSe),
        // sonst meldet semesterHinweis fälschlich ein neues Semester (P2StudiumTest.keinHinweisNachKorrekturImSelbenHalbjahr)
        assertThat(geladen.getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
        assertThat(geladen.getNutzerName()).isEqualTo("Testnutzer");
    }

    @Test
    void ungueltigesAktuellesSemesterWirdAbgelehnt() {
        Long id = service.profilAnlegen("Informatik", Abschluss.BACHELOR, 2, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();

        // Gleiche Grenze und gleiche Meldung wie beim Anlegen und Ändern.
        assertThatThrownBy(() -> service.aktuellesSemesterSetzen(id, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das aktuelle Semester muss mindestens 1 sein.");
        assertThat(studiengangRepository.findById(id).orElseThrow().getAktuellesSemester()).isEqualTo(2);
    }

    // ---------- Nutzername für die Begrüßung ----------

    @Test
    void nutzerNameWirdBereinigtGespeichert() {
        Studiengang profil = service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER, "  Testnutzer  ");

        assertThat(profil.getNutzerName()).isEqualTo("Testnutzer"); // strip()

        Studiengang geaendert = service.profilAendern(profil.getId(), "Informatik", Abschluss.BACHELOR, 1,
                180, 6, 0, 4, Semesterlage.WINTER, "Anderer Name");
        assertThat(geaendert.getNutzerName()).isEqualTo("Anderer Name");
    }

    @Test
    void leererNutzerNameWirdZuNull() {
        Studiengang profil = service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER, "   ");

        assertThat(profil.getNutzerName()).isNull();
    }

    @Test
    void zuLangerNutzerNameWirdAbgelehnt() {
        String zuLang = "x".repeat(Studiengang.MAX_NUTZERNAME_LAENGE + 1);

        assertThatThrownBy(() -> service.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER, zuLang))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Der Name darf höchstens 50 Zeichen lang sein, hat aber 51.");
        assertThat(studiengangRepository.count()).isZero();
    }
}
