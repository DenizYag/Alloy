package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den ModulService mit einer Datenbank im Arbeitsspeicher.
 * Die anderen Services importieren wir mit, um Profile und Bereiche bequem anzulegen.
 */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class})
class ModulServiceTest {

    @Autowired
    private ModulService service;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private ModulbereichService modulbereichService;

    @Autowired
    private FehlversuchService fehlversuchService;

    @Autowired
    private ModulRepository modulRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        // Jeder Test bekommt ein frisches Profil mit 4 erlaubten Versuchen.
        profilId = neuesProfil("Informatik");
    }

    private Long neuesProfil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4).getId();
    }

    /** Hilfsmethode: Modul ohne Bereich, Semesterlage BEIDE, nicht nachgetragen. */
    private ModulZeile anlegen(Long profil, String name, int semester) {
        return service.modulAnlegen(profil, name, 6, semester, null, Semesterlage.BEIDE, false);
    }

    /** Hilfsmethode: plant einen Versuch im angegebenen Semester ein (Ergebnis GEPLANT). */
    private static void einplanen(Modul modul, int semester) {
        modul.addVersuch(new Versuch(semester));
    }

    /** Schreibt alles in die DB und leert den Zwischenspeicher: danach kommt alles frisch aus der DB. */
    private void leeren() {
        entityManager.flush();
        entityManager.clear();
    }

    // ---------- Anlegen ----------

    @Test
    void anlegenKlapptUndUebernimmtVersucheVomProfil() {
        service.modulAnlegen(profilId, " Mathe 1 ", 8, 1, null, Semesterlage.WINTER, false);

        leeren();
        List<ModulZeile> module = service.alleModule(profilId);
        assertThat(module).hasSize(1);
        ModulZeile zeile = module.get(0);
        assertThat(zeile.name()).isEqualTo("Mathe 1"); // Leerzeichen entfernt
        assertThat(zeile.creditPoints()).isEqualTo(8);
        assertThat(zeile.semester()).isEqualTo(1);
        assertThat(zeile.semesterTyp()).isEqualTo(Semesterlage.WINTER);
        assertThat(zeile.maxVersuche()).isEqualTo(4);
        assertThat(zeile.bereichId()).isNull();
        assertThat(zeile.status()).isEqualTo(ModulStatus.OFFEN);
    }

    @Test
    void anlegenMitBereichLiefertBereichName() {
        Long bereichId = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, true, null, null, 0).getId();

        service.modulAnlegen(profilId, "Mathe 1", 8, 1, bereichId, Semesterlage.BEIDE, false);

        leeren();
        ModulZeile zeile = service.alleModule(profilId).get(0);
        assertThat(zeile.bereichId()).isEqualTo(bereichId);
        assertThat(zeile.bereichName()).isEqualTo("Pflicht");
    }

    @Test
    void doppelterNameImSelbenProfilWirdAbgelehntInAnderemProfilErlaubt() {
        anlegen(profilId, "Mathe 1", 1);

        assertThatThrownBy(() -> anlegen(profilId, "mathe 1", 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Profil schon");

        // Anderes Profil: derselbe Name ist erlaubt.
        Long anderesProfil = neuesProfil("Mathematik");
        anlegen(anderesProfil, "Mathe 1", 1);
        assertThat(service.alleModule(anderesProfil)).hasSize(1);
    }

    @Test
    void ungueltigeCpUndSemesterWerdenAbgelehnt() {
        assertThatThrownBy(() -> service.modulAnlegen(profilId, "A", 0, 1, null, Semesterlage.BEIDE, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mindestens 1 CP");
        assertThatThrownBy(() -> anlegen(profilId, "B", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1 und 20");
        assertThatThrownBy(() -> anlegen(profilId, "C", 21))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1 und 20");
    }

    @Test
    void bereichEinesAnderenProfilsWirdAbgelehnt() {
        Long anderesProfil = neuesProfil("Mathematik");
        Long fremderBereich = modulbereichService.modulbereichAnlegen(anderesProfil, "Pflicht", 60, true, null, null, 0).getId();

        assertThatThrownBy(() -> service.modulAnlegen(profilId, "Mathe 1", 8, 1, fremderBereich, Semesterlage.BEIDE, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("anderen Profil");
    }

    // ---------- Ändern ----------

    @Test
    void aendernKlapptUndLaesstErgebnisseUnveraendert() {
        Long id = anlegen(profilId, "Mathe 1", 1).id();
        // Ergebnisse eintragen: 1 Fehlversuch, danach bestanden mit 2,0.
        Modul modul = modulRepository.findById(id).orElseThrow();
        einplanen(modul, 1);
        fehlversuchService.registriereFehlversuch(modul);
        einplanen(modul, 2);
        fehlversuchService.markiereBestanden(modul, 2.0);
        leeren();

        // Gleicher Name bleibt erlaubt; CP, Semester, Lage und "nachgetragen" ändern sich.
        service.modulAendern(id, "Mathe 1", 10, 2, null, Semesterlage.SOMMER, true);

        leeren();
        ModulZeile zeile = service.alleModule(profilId).get(0);
        assertThat(zeile.creditPoints()).isEqualTo(10);
        assertThat(zeile.semester()).isEqualTo(2);
        assertThat(zeile.semesterTyp()).isEqualTo(Semesterlage.SOMMER);
        assertThat(zeile.nachgetragen()).isTrue();
        // Unverändert:
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isEqualTo(2.0);
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        assertThat(zeile.maxVersuche()).isEqualTo(4);
    }

    @Test
    void aendernAufNamenEinesAnderenModulsWirdAbgelehnt() {
        anlegen(profilId, "Mathe 1", 1);
        Long id = anlegen(profilId, "Programmieren", 1).id();

        assertThatThrownBy(() -> service.modulAendern(id, "MATHE 1", 6, 1, null, Semesterlage.BEIDE, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gibt es in diesem Profil schon");
    }

    @Test
    void aendernWechseltUndEntferntBereich() {
        Long pflicht = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, true, null, null, 0).getId();
        Long wahl = modulbereichService.modulbereichAnlegen(profilId, "Wahl", 30, false, null, null, 0).getId();
        Long id = service.modulAnlegen(profilId, "Mathe 1", 8, 1, pflicht, Semesterlage.BEIDE, false).id();
        leeren();

        service.modulAendern(id, "Mathe 1", 8, 1, wahl, Semesterlage.BEIDE, false);
        leeren();
        assertThat(service.alleModule(profilId).get(0).bereichName()).isEqualTo("Wahl");

        service.modulAendern(id, "Mathe 1", 8, 1, null, Semesterlage.BEIDE, false);
        leeren();
        assertThat(service.alleModule(profilId).get(0).bereichId()).isNull();
    }

    // ---------- Löschen ----------

    @Test
    void loeschenKlapptAndereModuleBleiben() {
        Long id = anlegen(profilId, "Mathe 1", 1).id();
        anlegen(profilId, "Programmieren", 1);
        leeren();

        service.modulLoeschen(id);

        leeren();
        assertThat(service.alleModule(profilId))
                .extracting(ModulZeile::name)
                .containsExactly("Programmieren");
    }

    @Test
    void unbekannteIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulLoeschen(999_999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
        assertThatThrownBy(() -> service.modulAendern(999_999L, "X", 6, 1, null, Semesterlage.BEIDE, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
    }

    // ---------- Versuche (Text und Warnstufe) ----------

    /** Hilfsmethode: legt ein Modul an, trägt Fehlversuche ein und gibt die frische Zeile zurück. */
    private ModulZeile modulMitFehlversuchen(int anzahl) {
        Long id = anlegen(profilId, "Mathe 1", 1).id();
        Modul modul = modulRepository.findById(id).orElseThrow();
        for (int i = 0; i < anzahl; i++) {
            einplanen(modul, i + 1);
            fehlversuchService.registriereFehlversuch(modul);
        }
        leeren();
        return service.alleModule(profilId).get(0);
    }

    @Test
    void ohneFehlversucheIstEsVersuchEins() {
        ModulZeile zeile = modulMitFehlversuchen(0);

        assertThat(zeile.versuchNummer()).isEqualTo(1);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.KEINE);
        assertThat(zeile.versuchText()).isEqualTo("Versuch 1 von 4");
    }

    @Test
    void nachZweiFehlversuchenIstEsVersuchDrei() {
        ModulZeile zeile = modulMitFehlversuchen(2);

        assertThat(zeile.versuchNummer()).isEqualTo(3);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.KEINE);
        assertThat(zeile.versuchText()).isEqualTo("Versuch 3 von 4");
    }

    @Test
    void nachDreiFehlversuchenIstEsDerLetzteVersuch() {
        ModulZeile zeile = modulMitFehlversuchen(3);

        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.LETZTER_VERSUCH);
        assertThat(zeile.versuchText()).isEqualTo("Versuch 4 von 4 (letzter Versuch)");
    }

    @Test
    void nachVierFehlversuchenEndgueltigNichtBestanden() {
        ModulZeile zeile = modulMitFehlversuchen(4);

        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.versuchText()).isEqualTo("endgültig nicht bestanden");
    }

    @Test
    void bestandenesModulZeigtBestanden() {
        Long id = anlegen(profilId, "Mathe 1", 1).id();
        Modul modul = modulRepository.findById(id).orElseThrow();
        einplanen(modul, 1);
        fehlversuchService.registriereFehlversuch(modul);
        einplanen(modul, 2);
        fehlversuchService.markiereBestanden(modul, 2.7);
        leeren();

        assertThat(service.alleModule(profilId).get(0).versuchText()).isEqualTo("bestanden");
    }

    // ---------- Abrufen ----------

    @Test
    void alleModuleSortiertNachSemesterUndNameNurDiesesProfil() {
        anlegen(profilId, "B-Modul", 2);
        anlegen(profilId, "Z-Modul", 1);
        anlegen(profilId, "A-Modul", 1);
        anlegen(neuesProfil("Mathematik"), "Fremdes Modul", 1);
        leeren();

        assertThat(service.alleModule(profilId))
                .extracting(ModulZeile::name)
                .containsExactly("A-Modul", "Z-Modul", "B-Modul");
    }
}
