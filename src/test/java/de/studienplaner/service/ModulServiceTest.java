package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Testet den ModulService mit einer Datenbank im Arbeitsspeicher.
 * Die anderen Services importieren wir mit, um Profile und Bereiche bequem anzulegen.
 */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class, PlanerService.class, WinterUhr.class}) // P2: Lage folgt dem Datum, deshalb feste Uhr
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
    private StatistikService statistikService;

    @Autowired
    private PlanerService planerService;

    @Autowired
    private ModulRepository modulRepository;

    @Autowired
    private StudiengangRepository studiengangRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        // Jeder Test bekommt ein frisches Profil mit 4 erlaubten Versuchen.
        profilId = neuesProfil("Informatik");
    }

    private Long neuesProfil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    @Test
    void wertungSetzenAendertNurDieWertung() {
        ModulZeile modul = anlegen(profilId, "Wertung", 1);
        service.wertungSetzen(modul.id(), de.studienplaner.model.Wertung.VIERFACH);
        entityManager.flush();
        entityManager.clear();
        ModulZeile danach = service.alleModule(profilId).get(0);
        assertThat(danach.wertung()).isEqualTo(de.studienplaner.model.Wertung.VIERFACH);
        assertThat(danach.name()).isEqualTo("Wertung");
        assertThat(danach.creditPoints()).isEqualTo(6);
        service.wertungSetzen(modul.id(), null); // zurück auf "Wie der Bereich"
        entityManager.flush();
        entityManager.clear();
        assertThat(service.alleModule(profilId).get(0).wertung()).isNull();
    }

    /** Hilfsmethode: Modul ohne Bereich, Semesterlage BEIDE, nicht nachgetragen. */
    private ModulZeile anlegen(Long profil, String name, Integer regelsemester) {
        return service.modulAnlegen(profil, name, 6, regelsemester, null, Semesterlage.BEIDE, false, null);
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
        service.modulAnlegen(profilId, " Mathe 1 ", 8, 1, null, Semesterlage.WINTER, false, null);

        leeren();
        List<ModulZeile> module = service.alleModule(profilId);
        assertThat(module).hasSize(1);
        ModulZeile zeile = module.get(0);
        assertThat(zeile.name()).isEqualTo("Mathe 1"); // Leerzeichen entfernt
        assertThat(zeile.creditPoints()).isEqualTo(8);
        assertThat(zeile.regelsemester()).isEqualTo(1);
        assertThat(zeile.semesterTyp()).isEqualTo(Semesterlage.WINTER);
        assertThat(zeile.maxVersuche()).isEqualTo(4);
        assertThat(zeile.bereichId()).isNull();
        assertThat(zeile.status()).isEqualTo(ModulStatus.OFFEN);
    }

    @Test
    void anlegenMitBereichLiefertBereichName() {
        Long bereichId = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, null, null, 0).getId();

        service.modulAnlegen(profilId, "Mathe 1", 8, 1, bereichId, Semesterlage.BEIDE, false, null);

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
        assertThatThrownBy(() -> service.modulAnlegen(profilId, "A", 0, 1, null, Semesterlage.BEIDE, false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mindestens 1 LP");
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
        Long fremderBereich = modulbereichService.modulbereichAnlegen(anderesProfil, "Pflicht", 60, null, null, 0).getId();

        assertThatThrownBy(() -> service.modulAnlegen(profilId, "Mathe 1", 8, 1, fremderBereich, Semesterlage.BEIDE, false, null))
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

        // Gleicher Name bleibt erlaubt; CP, Regelsemester und Lage ändern sich.
        // "nachgetragen" bleibt gleich (false), sonst gäbe es seit B4 eine Fehlermeldung.
        service.modulAendern(id, "Mathe 1", 10, 2, null, Semesterlage.SOMMER, false);

        leeren();
        ModulZeile zeile = service.alleModule(profilId).get(0);
        assertThat(zeile.creditPoints()).isEqualTo(10);
        assertThat(zeile.regelsemester()).isEqualTo(2);
        assertThat(zeile.semesterTyp()).isEqualTo(Semesterlage.SOMMER);
        assertThat(zeile.nachgetragen()).isFalse();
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
        Long pflicht = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, null, null, 0).getId();
        Long wahl = modulbereichService.modulbereichAnlegen(profilId, "Wahl", 30, null, null, 0).getId();
        Long id = service.modulAnlegen(profilId, "Mathe 1", 8, 1, pflicht, Semesterlage.BEIDE, false, null).id();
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
        assertThat(zeile.versuchText()).isEqualTo("1 von 4");
    }

    @Test
    void nachZweiFehlversuchenIstEsVersuchDrei() {
        ModulZeile zeile = modulMitFehlversuchen(2);

        assertThat(zeile.versuchNummer()).isEqualTo(3);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.KEINE);
        assertThat(zeile.versuchText()).isEqualTo("3 von 4");
    }

    @Test
    void nachDreiFehlversuchenIstEsDerLetzteVersuch() {
        ModulZeile zeile = modulMitFehlversuchen(3);

        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.LETZTER_VERSUCH);
        assertThat(zeile.versuchText()).isEqualTo("4 von 4 (letzter)");
        assertThat(zeile.haertefallHinweis()).isNull(); // ein Versuch ist noch übrig
    }

    @Test
    void nachVierFehlversuchenEndgueltigNichtBestanden() {
        ModulZeile zeile = modulMitFehlversuchen(4);

        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.versuchText()).isEqualTo("Endgültig"); // Lauf Regeln-Anzeigen: kurz in Rot, der volle Text steht im Tooltip
        // y = erlaubte Versuche des Profils (hier 4), vom Service ins DTO geschrieben.
        assertThat(zeile.haertefallHinweis()).isEqualTo("Alle 4 Versuche sind aufgebraucht. "
                + "Möglich ist nur noch ein Härtefallantrag (siehe Prüfungsordnung).");
    }

    @Test
    void offenesUndBestandenesModulHabenKeinenHaertefallHinweis() {
        assertThat(frisch(mathe()).haertefallHinweis()).isNull();
        assertThat(frisch(nachgetragenesModul("Alt", 6, 2.0)).haertefallHinweis()).isNull();
    }

    @Test
    void bestandenesModulZeigtNummerDesBestandenenVersuchs() {
        Long id = anlegen(profilId, "Mathe 1", 1).id();
        Modul modul = modulRepository.findById(id).orElseThrow();
        einplanen(modul, 1);
        fehlversuchService.registriereFehlversuch(modul);
        einplanen(modul, 2);
        fehlversuchService.markiereBestanden(modul, 2.7);
        leeren();

        assertThat(service.alleModule(profilId).get(0).versuchText()).isEqualTo("2"); // 1 Fehlversuch, dann im 2. Versuch bestanden
    }

    // ---------- B3: einplanen, verschieben, ausplanen, Ergebnisse, nachtragen ----------

    /** Hilfsmethode: legt "Mathe 1" an und gibt die Id zurück. */
    private Long mathe() {
        return anlegen(profilId, "Mathe 1", 1).id();
    }

    /** Lädt die ModulZeile frisch aus der Datenbank. */
    private ModulZeile frisch(Long modulId) {
        leeren();
        return service.alleModule(profilId).stream()
                .filter(zeile -> zeile.id().equals(modulId))
                .findFirst()
                .orElseThrow();
    }

    private int anzahlVersuche(Long modulId) {
        return modulRepository.findById(modulId).orElseThrow().getVersuche().size();
    }

    // ---------- Mehrfach einplanen (R1 bis R6) ----------

    @Test
    void einplanenInDreiVerschiedenenSemesternDasselbeZweimalAbgelehnt() {
        // Früher: "zweites Einplanen wird abgelehnt". Seit R1 sind verschiedene Semester erlaubt.
        Long id = mathe();

        service.einplanen(id, 4);
        service.einplanen(id, 2); // Reihenfolge egal: 2 liegt vor 4, beide sind nur eingeplant
        service.einplanen(id, 3);

        assertThat(frisch(id).geplanteSemester()).containsExactly(2, 3, 4); // sortiert
        // R1: in einem Semester höchstens einmal.
        assertThatThrownBy(() -> service.einplanen(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in diesem Semester schon eingeplant.");
    }

    @Test
    void hoechstensSovieleEinplanungenWieVersucheUebrigSind() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null); // 1 Fehlversuch von 4: noch 3 Versuche

        service.einplanen(id, 2);
        service.einplanen(id, 3);
        service.einplanen(id, 4);

        // R2: Das 4. Semester wäre ein 5. Versuch.
        assertThatThrownBy(() -> service.einplanen(id, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Es sind nur noch 3 Versuche möglich, davon sind 3 schon eingeplant.");
        assertThat(frisch(id).nachtragbareFehlversuche()).isZero();
    }

    @Test
    void bestandenesModulIstNichtEinplanbar() {
        Long id = nachgetragenesModul("Alt", 6, 2.0);

        assertThatThrownBy(() -> service.einplanen(id, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
    }

    // ---------- Ergebnis gilt für den gewählten Versuch (ersetzt R3/R4) ----------

    /** Hilfsmethode: mehrere frühere Fehlversuche ohne Semester nachtragen (pro Aufruf einer). */
    private void nachtragen(Long modulId, int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            service.fehlversuchNachtragen(modulId, null, null);
        }
    }

    /**
     * Hilfsmethode: Id des FRÜHESTEN eingeplanten Versuchs (für Tests, die vor der Regel "Ergebnis
     * gilt für den gewählten Versuch" mit der Modul-Id arbeiteten). Ohne Einplanung: eine unbekannte Id.
     */
    private Long geplant(Long modulId) {
        entityManager.flush(); // neue Versuche bekommen erst beim Schreiben ihre Id
        return service.versuche(modulId).stream()
                .filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT)
                .findFirst()
                .map(VersuchZeile::id)
                .orElse(999_999L);
    }

    /** Hilfsmethode: Id des eingeplanten Versuchs in diesem Semester, frisch aus der DB. */
    private Long versuchIn(Long modulId, int semester) {
        leeren();
        return service.versuche(modulId).stream()
                .filter(v -> v.semester() != null && v.semester() == semester)
                .findFirst()
                .orElseThrow()
                .id();
    }

    /** Hilfsmethode: Versuch in diesem Semester, frisch aus der DB (oder null). */
    private VersuchZeile versuchZeileIn(Long modulId, int semester) {
        leeren();
        return service.versuche(modulId).stream()
                .filter(v -> v.semester() != null && v.semester() == semester)
                .findFirst()
                .orElse(null);
    }

    @Test
    void bestandenFuerDasMittlereSemester() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.einplanen(id, 2);
        service.einplanen(id, 3);

        ErgebnisFolgen folgen = service.bestandenEintragen(versuchIn(id, 2), 1.7, null);

        assertThat(folgen.semesterAufNichtBestanden()).containsExactly(1);
        assertThat(folgen.geloeschteSemester()).containsExactly(3);
        VersuchZeile eins = versuchZeileIn(id, 1);
        assertThat(eins.ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(eins.aenderungsvermerk()).isEqualTo(
                "Automatisch auf 'Nicht bestanden' gesetzt, weil für " + sem(2, 1) + " ein Ergebnis eingetragen wurde.");
        assertThat(versuchZeileIn(id, 2).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(versuchZeileIn(id, 3)).isNull(); // gelöscht
        assertThat(folgen.modul().status()).isEqualTo(ModulStatus.BESTANDEN);
    }

    @Test
    void fehlversuchFuerDasMittlereSemester() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.einplanen(id, 2);
        service.einplanen(id, 3);

        ErgebnisFolgen folgen = service.fehlversuchEintragen(versuchIn(id, 2), null);

        assertThat(folgen.semesterAufNichtBestanden()).containsExactly(1);
        assertThat(folgen.geloeschteSemester()).isEmpty();
        assertThat(versuchZeileIn(id, 1).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(versuchZeileIn(id, 2).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(versuchZeileIn(id, 3).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT); // bleibt
        assertThat(frisch(id).fehlversuche()).isEqualTo(2);
    }

    @Test
    void ergebnisFuerNichtEingeplantenVersuchWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(versuchIn(id, 1), null);
        Long nichtBestanden = versuchIn(id, 1);

        assertThatThrownBy(() -> service.bestandenEintragen(nichtBestanden, 2.0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur ein eingeplanter Versuch kann ein Ergebnis bekommen.");
        assertThatThrownBy(() -> service.fehlversuchEintragen(nichtBestanden, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur ein eingeplanter Versuch kann ein Ergebnis bekommen.");
    }

    @Test
    void ergebnisFolgenIstNurEineVorschau() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.einplanen(id, 2);
        service.einplanen(id, 3);
        Long mitte = versuchIn(id, 2);

        ErgebnisFolgen bestanden = service.ergebnisFolgen(mitte, true);
        ErgebnisFolgen fehlversuch = service.ergebnisFolgen(mitte, false);

        assertThat(bestanden.semesterAufNichtBestanden()).containsExactly(1);
        assertThat(bestanden.geloeschteSemester()).containsExactly(3);
        assertThat(fehlversuch.semesterAufNichtBestanden()).containsExactly(1);
        assertThat(fehlversuch.geloeschteSemester()).isEmpty();
        // Nichts verändert: alle drei Versuche noch eingeplant.
        assertThat(frisch(id).geplanteSemester()).containsExactly(1, 2, 3);
    }

    @Test
    void ergebnisFolgenMeldetDenLetztenVersuch() {
        Long id = mathe();
        nachtragen(id, 2);
        service.einplanen(id, 1);
        service.einplanen(id, 2);

        // 2 Fehlversuche + Semester 1 wird automatisch nicht bestanden + dieser = 4 von 4.
        assertThat(service.ergebnisFolgen(versuchIn(id, 2), false).letzterVersuch()).isTrue();
        assertThat(service.ergebnisFolgen(versuchIn(id, 1), false).letzterVersuch()).isFalse();
    }

    // ---------- Semester eines Versuchs ändern ----------

    @Test
    void eingeplantenVersuchVerschiebenUndVermerk() {
        Long id = mathe();
        service.einplanen(id, 2);
        service.einplanen(id, 3);

        service.versuchSemesterAendern(versuchIn(id, 2), 4);

        assertThat(frisch(id).geplanteSemester()).containsExactly(3, 4);
        assertThat(versuchZeileIn(id, 4).aenderungsvermerk()).isEqualTo("Semester von " + sem(2, 1) + " auf " + sem(4, 1) + " geändert.");
        // Belegtes Zielsemester abgelehnt.
        Long imDritten = versuchIn(id, 3);
        assertThatThrownBy(() -> service.versuchSemesterAendern(imDritten, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in diesem Semester schon eingeplant.");
        // Eingeplant braucht ein Semester.
        assertThatThrownBy(() -> service.versuchSemesterAendern(imDritten, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Ein eingeplanter Versuch braucht ein Semester.");
    }

    @Test
    void semesterAendernPrueftDieSemesterlage() {
        Long id = modulMitLage("Statistik", Semesterlage.SOMMER);
        service.einplanen(id, 2);

        assertThatThrownBy(() -> service.versuchSemesterAendern(versuchIn(id, 2), 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im Sommersemester");
    }

    @Test
    void unbekanntesSemesterSetzenUndZurueck() {
        Long id = mathe();
        nachtragen(id, 1); // ohne Semester
        leeren();
        Long versuchId = service.versuche(id).get(0).id();

        service.versuchSemesterAendern(versuchId, 1);
        assertThat(versuchZeileIn(id, 1).aenderungsvermerk()).isEqualTo("Semester von unbekannt auf " + sem(1, 1) + " geändert.");

        service.versuchSemesterAendern(versuchId, null);
        leeren();
        VersuchZeile zurueck = service.versuche(id).get(0);
        assertThat(zurueck.semester()).isNull();
        assertThat(zurueck.aenderungsvermerk()).isEqualTo("Semester von " + sem(1, 1) + " auf unbekannt geändert.");
    }

    @Test
    void einplanenVorEinemErgebnisWirdMitNeuemWortlautAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 4);
        service.fehlversuchEintragen(versuchIn(id, 4), null);

        assertThatThrownBy(() -> service.einplanen(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Semester muss nach " + sem(4, 1) + " liegen, dort ist schon ein Ergebnis eingetragen.");
    }

    // ---------- Planer: alle Versuche eines Semesters und "Nicht eingeplant" ----------

    @Test
    void modulMitFehlversuchenStehtImSemesterUndUnterNichtEingeplant() {
        Long id = mathe();
        nachtragen(id, 1); // ohne Semester
        service.einplanen(id, 4);
        service.fehlversuchEintragen(versuchIn(id, 4), null);

        List<PlanerZeile> imVierten = service.versucheImSemester(profilId, 4);
        assertThat(imVierten).hasSize(1);
        assertThat(imVierten.get(0).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(imVierten.get(0).versuchText()).isEqualTo("2 von 4"); // nach dem ohne Semester
        assertThat(service.nichtEingeplant(profilId)).extracting(ModulZeile::id).containsExactly(id);
    }

    @Test
    void aufgebrauchtesModulFehltUnterNichtEingeplant() {
        Long id = mathe();
        nachtragen(id, 4);

        assertThat(service.nichtEingeplant(profilId)).isEmpty();
    }

    // ---------- Bug A: zwei Ergebnisse hintereinander ----------

    @Test
    void zweiErgebnisseHintereinanderFuerDasselbeModul() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.einplanen(id, 2);

        service.fehlversuchEintragen(versuchIn(id, 1), null);
        // Mit FRISCH geladener Id (wie die Versuchsseite nach dem Neuladen):
        ErgebnisFolgen folgen = service.bestandenEintragen(versuchIn(id, 2), 2.0, null);

        assertThat(folgen.modul().status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(versuchZeileIn(id, 1).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(versuchZeileIn(id, 2).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(frisch(id).geplanteSemester()).isEmpty();
    }

    // ---------- Früheren Fehlversuch nachtragen (mit Semester und Kommentar) ----------

    @Test
    void fehlversuchMitSemesterUndKommentarNachtragen() {
        Long id = mathe();

        service.fehlversuchNachtragen(id, 2, "  aus dem alten Studiengang  ");

        VersuchZeile versuch = versuchZeileIn(id, 2);
        assertThat(versuch.ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(versuch.kommentar()).isEqualTo("aus dem alten Studiengang");
        // Erscheint sofort im Planer (Semester 2) und zählt als Fehlversuch.
        assertThat(service.versucheImSemester(profilId, 2)).extracting(PlanerZeile::modulId).containsExactly(id);
        assertThat(frisch(id).fehlversuche()).isEqualTo(1);
    }

    @Test
    void nachtragenPrueftSemesterBelegungLageUndKommentar() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 2, null);

        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 2, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("In diesem Semester liegt schon ein Versuch des Moduls.");
        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 3, "x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("höchstens 500 Zeichen");

        Long sommer = modulMitLage("Statistik", Semesterlage.SOMMER);
        assertThatThrownBy(() -> service.fehlversuchNachtragen(sommer, 3, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im Sommersemester");
        assertThat(frisch(id).fehlversuche()).isEqualTo(1);
    }

    // ---------- Warnungen (⚠, nur Anzeige) ----------

    /** Hilfsmethode: ALLE Warnungen des Versuchs in diesem Semester. */
    /** Der Semestername in den Warnungen: aus der Nummer, dem aktuellen Semester des Profils und heute (SemesterName). */
    private static String sem(int nummer, int aktuell) {
        return SemesterName.name(nummer, aktuell, WinterUhr.HEUTE);
    }

    private List<String> warnungenIn(Long modulId, int semester) {
        return versuchZeileIn(modulId, semester).warnungen();
    }

    /** Hilfsmethode: die Warnungen des Semesterknotens im Baum (PlanerService). */
    private PlanerKnoten knoten(int semester) {
        return planerService.knoten(profilId).stream()
                .filter(k -> k.art() == PlanerKnoten.Art.SEMESTER && k.semester() == semester)
                .findFirst().orElseThrow();
    }

    @Test
    void warnungGeplanterVersuchInVergangenemSemester() {
        Long id = mathe();
        service.einplanen(id, 3);
        studiengangService.aktuellesSemesterSetzen(profilId, 5);

        assertThat(warnungenIn(id, 3)).containsExactly(sem(3, 5) + " ist vorbei, aber es fehlt das Ergebnis. "
                + "Trage es ein oder verschiebe den Termin.");
        assertThat(service.versucheImSemester(profilId, 3).get(0).warnungen()).hasSize(1);
        // Im Baum steht der Modulname vor dem Text, die Wurzel sammelt alle Warnungen.
        assertThat(knoten(3).warnungen()).hasSize(1);
        assertThat(knoten(3).warnungen().get(0)).startsWith("Mathe 1: " + sem(3, 5) + " ist vorbei");
        assertThat(knoten(1).warnungen()).isEmpty();
    }

    @Test
    void warnungErgebnisInZukuenftigemSemester() {
        Long id = mathe();
        service.einplanen(id, 4);
        service.fehlversuchEintragen(versuchIn(id, 4), null); // aktuelles Semester ist 1

        assertThat(warnungenIn(id, 4)).containsExactly("Für " + sem(4, 1) + " gibt es schon ein Ergebnis, aber das "
                + "Semester hat noch nicht begonnen. Prüfe das Semester.");
    }

    /** Hilfsmethode: Versuch direkt an der Entity anhängen (so entstehen auch Zustände, die der Service verhindert). */
    private void versuchAnhaengen(Long modulId, int semester, Versuchsergebnis ergebnis) {
        Modul modul = modulRepository.findById(modulId).orElseThrow();
        Versuch versuch = new Versuch(semester);
        versuch.setErgebnis(ergebnis);
        modul.addVersuch(versuch);
    }

    @Test
    void warnung6SpaetererVersuchNachBestandenemVersuch() {
        // Bestanden in Semester 1; Versuche danach (geplant UND mit Ergebnis) bekommen die Warnung.
        Long id = mathe();
        versuchAnhaengen(id, 1, Versuchsergebnis.BESTANDEN);
        versuchAnhaengen(id, 2, Versuchsergebnis.NICHT_BESTANDEN);
        versuchAnhaengen(id, 3, Versuchsergebnis.GEPLANT);
        leeren();

        String text = "Das Modul ist schon in " + sem(1, 1) + " bestanden. Du brauchst diesen Versuch nicht mehr.";
        assertThat(warnungenIn(id, 1)).isEmpty();
        assertThat(warnungenIn(id, 2)).contains(text);
        assertThat(warnungenIn(id, 3)).contains(text);
    }

    @Test
    void warnung5GeplantAberSpaetereErgebnisseBeispiel1() {
        // V1, V2, V3 alle nicht bestanden, V2 auf geplant: V2 bekommt Warnung 5, V3 bleibt ohne Warnung.
        Long id = mathe();
        service.fehlversuchNachtragen(id, 1, null);
        service.fehlversuchNachtragen(id, 2, null);
        service.fehlversuchNachtragen(id, 3, null);
        leeren();
        service.ergebnisZuruecksetzen(versuchId(id, 1), null);
        leeren();

        // aktuelles Semester ist 1, also keine Warnung 1; nur Warnung 5 an V2.
        assertThat(warnungenIn(id, 2)).hasSize(1);
        assertThat(warnungenIn(id, 2).get(0)).isEqualTo("Dieser Versuch ist noch geplant, aber für " + sem(3, 1) + " "
                + "gibt es schon ein Ergebnis. Setze ihn auf 'Nicht bestanden' oder lösche ihn.");
        assertThat(warnungenIn(id, 1)).isEmpty();
        // Semester 3 liegt nach dem aktuellen Semester 1: nur die Zukunftswarnung (Fall 2), nicht 5 oder 6.
        assertThat(warnungenIn(id, 3)).containsExactly("Für " + sem(3, 1) + " gibt es schon ein Ergebnis, aber das "
                + "Semester hat noch nicht begonnen. Prüfe das Semester.");
    }

    @Test
    void warnung5BeispielGeplantVorBestandenem() {
        // V1 geplant, V2 bestanden: V1 bekommt Warnung 5, V2 keine.
        Long id = mathe();
        versuchAnhaengen(id, 1, Versuchsergebnis.GEPLANT);
        versuchAnhaengen(id, 2, Versuchsergebnis.BESTANDEN);
        studiengangService.aktuellesSemesterSetzen(profilId, 2); // damit nur die Fälle 5 und 6 greifen
        leeren();

        assertThat(warnungenIn(id, 1)).containsExactlyInAnyOrder("Dieser Versuch ist noch geplant, aber für "
                + sem(2, 2) + " gibt es schon ein Ergebnis. Setze ihn auf 'Nicht bestanden' oder lösche ihn.",
                sem(1, 2) + " ist vorbei, aber es fehlt das Ergebnis. "
                        + "Trage es ein oder verschiebe den Termin.");
        assertThat(warnungenIn(id, 2)).isEmpty();
    }

    @Test
    void mehrereWarnungenWerdenGesammelt() {
        Long id = mathe();
        versuchAnhaengen(id, 1, Versuchsergebnis.BESTANDEN);
        versuchAnhaengen(id, 2, Versuchsergebnis.GEPLANT);
        studiengangService.aktuellesSemesterSetzen(profilId, 4);
        leeren();

        // Semester 2: vorbei (Fall 1) UND schon bestanden in Semester 1 (Fall 6).
        assertThat(warnungenIn(id, 2)).hasSize(2);
        // Der Baum zählt sie: Semester 2 zeigt "⚠ 2", die Wurzel die Summe.
        assertThat(knoten(2).warnungen()).hasSize(2);
        assertThat(planerService.knoten(profilId).get(0).warnungen()).hasSize(2);
    }

    @Test
    void warnungenImBaumKnotenSummen() {
        // Semester 1: bestanden (6 CP), geplant im Semester 2 (6 CP), nicht bestanden in Semester 3.
        Long id = mathe();
        versuchAnhaengen(id, 3, Versuchsergebnis.NICHT_BESTANDEN);
        Long anderes = anlegen(profilId, "Info", 1).id();
        versuchAnhaengen(anderes, 1, Versuchsergebnis.BESTANDEN);
        versuchAnhaengen(anderes, 2, Versuchsergebnis.GEPLANT);
        Long drittes = anlegen(profilId, "Physik", 1).id();
        versuchAnhaengen(drittes, 2, Versuchsergebnis.GEPLANT);
        leeren();

        assertThat(knoten(1).bestandeneCp()).isEqualTo(6);
        assertThat(knoten(1).eingeplanteCp()).isEqualTo(0);
        assertThat(knoten(2).eingeplanteCp()).isEqualTo(12);
        assertThat(knoten(2).bestandeneCp()).isEqualTo(0);
        // Nicht bestanden zählt in keine der beiden Spalten.
        assertThat(knoten(3).eingeplanteCp()).isEqualTo(0);
        assertThat(knoten(3).bestandeneCp()).isEqualTo(0);

        List<PlanerKnoten> alle = planerService.knoten(profilId);
        assertThat(alle.get(0).art()).isEqualTo(PlanerKnoten.Art.WURZEL);
        assertThat(alle.get(0).name()).isEqualTo("Studienverlauf");
        assertThat(alle.get(0).eingeplanteCp()).isEqualTo(12);
        // Wurzel: erreichte CP wie in der Statistik.
        assertThat(alle.get(0).bestandeneCp()).isEqualTo(statistikService.statistikVon(profilId).erreichteCp());
        // Nicht eingeplant: beide Spalten leer.
        PlanerKnoten nichtEingeplant = alle.get(2);
        assertThat(nichtEingeplant.art()).isEqualTo(PlanerKnoten.Art.NICHT_EINGEPLANT);
        assertThat(nichtEingeplant.eingeplanteCp()).isNull();
        assertThat(nichtEingeplant.bestandeneCp()).isNull();
    }

    @Test
    void anerkanntKnotenSummiertStartwertUndAnerkannteModule() {
        // Profil mit Startwert 20 CP und einem nachgetragenen Modul à 6 CP.
        profilId = studiengangService.profilAnlegen("Mit Start", Abschluss.BACHELOR, 1, 180, 6, 20, 4,
                Semesterlage.WINTER).getId();
        nachgetragenesModul("Alt", 6, 2.0);
        leeren();

        PlanerKnoten anerkannt = planerService.knoten(profilId).get(1);
        assertThat(anerkannt.art()).isEqualTo(PlanerKnoten.Art.ANERKANNT);
        assertThat(anerkannt.name()).isEqualTo("Anerkannt (1)");
        assertThat(anerkannt.bestandeneCp()).isEqualTo(26);
        assertThat(anerkannt.eingeplanteCp()).isNull();
        // Wurzel = erreichte CP der Statistik (Startwert + alle bestandenen Module).
        assertThat(planerService.knoten(profilId).get(0).bestandeneCp()).isEqualTo(26);
    }

    @Test
    void anerkanntZaehltAuchBestandeneVersucheOhneSemesterUndStimmtMitDerStatistikUeberein() {
        profilId = studiengangService.profilAnlegen("Mit Start", Abschluss.BACHELOR, 1, 180, 6, 20, 4,
                Semesterlage.WINTER).getId();
        nachgetragenesModul("Alt", 6, 2.0);
        Long ohneSemester = anlegen(profilId, "Ohne Semester", 1).id();
        service.einplanen(ohneSemester, 1);
        service.bestandenEintragen(geplant(ohneSemester), 2.0, null);
        Long fest = anlegen(profilId, "Fest", 2).id();
        service.einplanen(fest, 2);
        service.bestandenEintragen(geplant(fest), 1.7, null);
        leeren();
        assertThat(planerService.knoten(profilId).get(1).name()).as("noch im Semester, nur das nachgetragene Modul").isEqualTo("Anerkannt (1)");

        // Der bestandene Versuch verliert sein Semester (zum Beispiel nach dem Verschieben der Lagen): das Modul wird anerkannt.
        service.versuchSemesterAendern(service.versuche(ohneSemester).get(0).id(), null);
        leeren();

        List<PlanerKnoten> knoten = planerService.knoten(profilId);
        PlanerKnoten anerkannt = knoten.get(1);
        assertThat(anerkannt.name()).isEqualTo("Anerkannt (2)");
        assertThat(anerkannt.bestandeneCp()).isEqualTo(20 + 6 + 6);
        int ueberSemester = knoten.stream().filter(k -> k.art() == PlanerKnoten.Art.SEMESTER)
                .mapToInt(k -> k.bestandeneCp() == null ? 0 : k.bestandeneCp()).sum();
        assertThat(knoten.get(0).bestandeneCp()).as("Wurzel = Statistik = Anerkannt plus alle Semester")
                .isEqualTo(anerkannt.bestandeneCp() + ueberSemester).isEqualTo(20 + 18);
    }

    @Test
    void warnungAlleVersucheVerbraucht() {
        Long id = mathe();
        nachtragen(id, 3);
        service.fehlversuchNachtragen(id, 1, null); // der 4. und letzte, in Semester 1

        assertThat(warnungenIn(id, 1)).containsExactly("Alle 4 Prüfungsversuche sind aufgebraucht. Möglich ist nur noch ein Härtefallantrag.");
        // Nur am letzten Versuch, nicht an den früheren.
        leeren();
        assertThat(service.versuche(id)).flatExtracting(VersuchZeile::warnungen).containsOnlyOnce(
                "Alle 4 Prüfungsversuche sind aufgebraucht. Möglich ist nur noch ein Härtefallantrag.");
    }

    @Test
    void ohneBesonderheitKeineWarnung() {
        Long id = mathe();
        service.einplanen(id, 1); // aktuelles Semester ist 1

        assertThat(warnungenIn(id, 1)).isEmpty();
        assertThat(planerService.knoten(profilId).get(0).warnungen()).isEmpty();
    }

    @Test
    void ausplanenUndVerschiebenWirkenNurAufDasAngegebeneSemester() {
        Long id = mathe();
        service.einplanen(id, 3);
        service.einplanen(id, 4);
        service.einplanen(id, 5);

        service.ausplanen(id, 4);
        assertThat(frisch(id).geplanteSemester()).containsExactly(3, 5);

        service.planungVerschieben(id, 5, 6);
        assertThat(frisch(id).geplanteSemester()).containsExactly(3, 6);

        // R5: Zielsemester schon belegt.
        assertThatThrownBy(() -> service.planungVerschieben(id, 3, 6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in diesem Semester schon eingeplant.");
        assertThat(frisch(id).geplanteSemester()).containsExactly(3, 6);
    }

    @Test
    void modulStehtInJedemSeinerSemesterMitPassenderNummer() {
        Long mehrfach = mathe();
        service.einplanen(mehrfach, 3);
        service.einplanen(mehrfach, 4);
        Long ohne = anlegen(profilId, "Mathe 2", 2).id();

        // R6: in Semester 3 als 1. Versuch, in Semester 4 als 2. Versuch.
        assertThat(service.versucheImSemester(profilId, 3))
                .extracting(PlanerZeile::name, PlanerZeile::versuchText)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Mathe 1", "1 von 4"));
        assertThat(service.versucheImSemester(profilId, 4))
                .extracting(PlanerZeile::name, PlanerZeile::versuchText)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Mathe 1", "2 von 4"));
        assertThat(service.versucheImSemester(profilId, 5)).isEmpty();
        // Ohne jede Einplanung: Liste der eingeplanten Semester ist leer (= "Nicht eingeplant").
        assertThat(frisch(ohne).geplanteSemester()).isEmpty();
    }

    @Test
    void einplanenNurNachDemLetztenVersuch() {
        Long id = mathe();
        service.einplanen(id, 2);
        service.fehlversuchEintragen(geplant(id), null);
        leeren();

        // Gleiches oder früheres Semester als der letzte Versuch: abgelehnt.
        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Semester muss nach " + sem(2, 1) + " liegen, dort ist schon ein Ergebnis eingetragen.");
        assertThatThrownBy(() -> service.einplanen(id, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nach " + sem(2, 1));

        service.einplanen(id, 3);
        assertThat(frisch(id).geplanteSemester()).containsExactly(3);
    }

    @Test
    void versucheOhneSemesterBlockierenDasEinplanenNicht() {
        Long id = mathe();
        nachtragen(id, 2);
        leeren();

        service.einplanen(id, 1);

        assertThat(frisch(id).geplanteSemester()).containsExactly(1);
    }

    @Test
    void einplanenBeiBestandenemModulWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(geplant(id), 2.0, null);
        leeren();

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
    }

    @Test
    void einplanenBeiAufgebrauchtenVersuchenWirdAbgelehnt() {
        Long id = mathe();
        nachtragen(id, 3);
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null); // 4. Fehlversuch
        leeren();

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aufgebraucht");
    }

    @Test
    void ausplanenEntferntNurDenGeplantenVersuch() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);
        service.einplanen(id, 2);
        leeren();

        service.ausplanen(id, 2);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.geplanteSemester()).isEmpty();
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        // Der alte Fehlversuch aus S1 ist noch da.
        assertThat(anzahlVersuche(id)).isEqualTo(1);
    }

    @Test
    void planungVerschiebenOhneEinplanungImSemesterIstFehler() {
        Long id = mathe();
        assertThatThrownBy(() -> service.planungVerschieben(id, 2, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in " + sem(2, 1) + " nicht eingeplant.");
        assertThatThrownBy(() -> service.ausplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in " + sem(2, 1) + " nicht eingeplant.");

        service.einplanen(id, 2);
        service.planungVerschieben(id, 2, 5);

        assertThat(frisch(id).geplanteSemester()).containsExactly(5);
        assertThat(anzahlVersuche(id)).isEqualTo(1);
    }

    @Test
    void ablaufFehlversuchNeuEinplanenAusplanen() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);
        service.einplanen(id, 2);

        assertThat(frisch(id).versuchText()).isEqualTo("2 von 4");

        service.ausplanen(id, 2);
        ModulZeile zeile = frisch(id);
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        assertThat(zeile.geplanteSemester()).isEmpty();
    }

    @Test
    void bestandenEintragenSetztStatusUndNote() {
        Long id = mathe();
        service.einplanen(id, 1);

        service.bestandenEintragen(geplant(id), 1.3, null);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isEqualTo(1.3);
        assertThat(zeile.versuchText()).isEqualTo("1"); // gleich im 1. Versuch bestanden
    }

    // ---------- Spalte "Versuch": Nummer des bestandenen Versuchs ----------

    @Test
    void zweiFehlversucheDannBestandenZeigtDrei() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);
        service.einplanen(id, 2);
        service.fehlversuchEintragen(geplant(id), null);
        service.einplanen(id, 3);
        service.bestandenEintragen(geplant(id), 2.0, null);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.versuchText()).isEqualTo("3");
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.KEINE); // bestanden: keine Warnfarbe
        // Gleiche Nummer wie in der Versuchstabelle: Der bestandene ist dort Nr. 3.
        assertThat(service.versuche(id).get(2).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
    }

    @Test
    void nachgetragenOhneFehlversucheZeigtEins() {
        Long id = nachgetragenesModul("Alt", 6, 2.0);

        assertThat(frisch(id).versuchText()).isEqualTo("1");
    }

    @Test
    void nachgetragenMitZweiFruehrenFehlversuchenZeigtDrei() {
        // Über den Service lässt sich das nicht anlegen: Ein nachgetragenes Modul ist sofort
        // bestanden, und fehlversuchNachtragen lehnt bestandene Module ab. Der Test baut den
        // Zustand deshalb direkt an der Entity, um die Regel "Fehlversuche + 1" abzusichern.
        Long id = nachgetragenesModul("Alt", 6, 2.0);
        Modul modul = modulRepository.findById(id).orElseThrow();
        for (int i = 0; i < 2; i++) {
            Versuch fehlversuch = new Versuch(null);
            fehlversuch.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
            modul.addVersuch(fehlversuch);
        }

        assertThat(frisch(id).versuchText()).isEqualTo("3");
    }

    @Test
    void offenesModulZeigtWeiterVersuchXVonY() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);

        assertThat(frisch(id).versuchText()).isEqualTo("2 von 4");
    }

    @Test
    void fehlversucheNachtragen() {
        Long id = mathe();

        nachtragen(id, 2);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.fehlversuche()).isEqualTo(2);
        assertThat(zeile.versuchText()).isEqualTo("3 von 4");

        assertThat(zeile.nachtragbareFehlversuche()).isEqualTo(2); // 4 erlaubt - 2 vorhanden

        // Pro Aufruf genau EIN Versuch, ohne Semester (vorheriger Studiengang).
        assertThat(service.versuche(id)).extracting(VersuchZeile::semester).containsOnlyNulls();
    }

    @Test
    void vierFehlversucheNachtragenFuehrtZumHaertefall() {
        Long id = mathe();
        assertThat(frisch(id).nachtragbareFehlversuche()).isEqualTo(4);

        nachtragen(id, 4);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.haertefallHinweis()).startsWith("Alle 4 Versuche sind aufgebraucht.");
        assertThat(zeile.nachtragbareFehlversuche()).isZero();
    }

    @Test
    void fuenfterFehlversuchWirdAbgelehnt() {
        Long id = mathe();
        nachtragen(id, 3);
        service.einplanen(id, 1); // der eingeplante zählt mit: 3 + 1 = 4 belegt

        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Es ist kein weiterer Versuch möglich (erlaubt sind 4 Versuche, alle sind schon belegt).");
        assertThat(frisch(id).fehlversuche()).isEqualTo(3);
    }

    @Test
    void dreiNachgetragenEingeplantUndFehlversuchFuehrtZumHaertefall() {
        Long id = mathe();
        nachtragen(id, 3);
        service.einplanen(id, 1);
        // Der eingeplante Versuch zählt: Nachtragen ist jetzt nicht mehr möglich.
        assertThat(frisch(id).nachtragbareFehlversuche()).isZero();

        service.fehlversuchEintragen(geplant(id), null); // der 4. Versuch

        ModulZeile zeile = frisch(id);
        assertThat(zeile.fehlversuche()).isEqualTo(4);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.haertefallHinweis()).isEqualTo("Alle 4 Versuche sind aufgebraucht. "
                + "Möglich ist nur noch ein Härtefallantrag (siehe Prüfungsordnung).");
    }

    @Test
    void ohneModulIdWirdAbgelehnt() {
        assertThatThrownBy(() -> service.einplanen(null, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Bitte zuerst ein Modul auswählen.");
        assertThatThrownBy(() -> service.ausplanen(999_999L, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
    }

    // ---------- B3b: Kommentare, Note korrigieren, Versuchsliste ----------

    /** Hilfsmethode: Modul anlegen, in S1 einplanen und mit Note bestehen. Gibt die Id zurück. */
    private Long bestandenesModul(double note, String kommentar) {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(geplant(id), note, kommentar);
        leeren();
        return id;
    }

    @Test
    void ergebnisseMitKommentarWerdenGespeichert() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), "  krank gewesen  ");
        service.einplanen(id, 2);
        service.bestandenEintragen(geplant(id), 2.0, "Klausur lief gut");

        assertThat(frisch(id).hatKommentar()).isTrue();
        assertThat(service.versuche(id))
                .extracting(VersuchZeile::kommentar)
                .containsExactly("krank gewesen", "Klausur lief gut"); // strip() entfernt Leerzeichen
    }

    @Test
    void ohneKommentarIstHatKommentarFalsch() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);
        service.einplanen(id, 2);
        service.bestandenEintragen(geplant(id), 2.0, "   "); // nur Leerzeichen = kein Kommentar

        assertThat(frisch(id).hatKommentar()).isFalse();
        assertThat(service.versuche(id)).extracting(VersuchZeile::kommentar).containsOnlyNulls();
    }

    @Test
    void kommentarMit501ZeichenWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        String zuLang = "x".repeat(501);

        assertThatThrownBy(() -> service.fehlversuchEintragen(geplant(id), zuLang))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("höchstens 500 Zeichen");
        // Erst prüfen, dann ändern: Der Versuch ist weiter nur geplant.
        assertThat(frisch(id).geplanteSemester()).containsExactly(1);
        assertThat(frisch(id).fehlversuche()).isZero();
    }

    /** Der (einzige) bestandene Versuch als VersuchZeile, frisch aus der DB. */
    private VersuchZeile bestandenerVersuch(Long id) {
        leeren();
        return service.versuche(id).stream()
                .filter(v -> v.note() != null)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void noteKorrigierenSetztVermerkKommentarBleibtNutzertext() {
        Long id = bestandenesModul(2.0, "Klausur lief gut");

        service.noteKorrigieren(id, 1.7, null);

        assertThat(frisch(id).note()).isEqualTo(1.7);
        VersuchZeile versuch = bestandenerVersuch(id);
        assertThat(versuch.aenderungsvermerk()).isEqualTo("Note von 2,0 auf 1,7 geändert");
        assertThat(versuch.kommentar()).isEqualTo("Klausur lief gut"); // keine automatische Zeile
    }

    @Test
    void noteKorrigierenMitNeuemKommentarErsetztNurDenKommentar() {
        Long id = bestandenesModul(2.0, "alt");

        service.noteKorrigieren(id, 1.7, "bei der Einsicht");

        VersuchZeile versuch = bestandenerVersuch(id);
        assertThat(versuch.kommentar()).isEqualTo("bei der Einsicht");
        assertThat(versuch.aenderungsvermerk()).isEqualTo("Note von 2,0 auf 1,7 geändert");
    }

    @Test
    void zweimalKorrigierenErgibtNurDenNeuestenVermerk() {
        Long id = bestandenesModul(4.0, null);
        service.noteKorrigieren(id, 3.7, null);
        leeren();

        service.noteKorrigieren(id, 3.3, null);

        VersuchZeile versuch = bestandenerVersuch(id);
        assertThat(versuch.aenderungsvermerk()).isEqualTo("Note von 3,7 auf 3,3 geändert");
        assertThat(versuch.kommentar()).isNull(); // unverändert leer
    }

    @Test
    void noteKorrigierenUngueltigeFaelleWerdenAbgelehnt() {
        Long offen = mathe();
        service.einplanen(offen, 1);
        assertThatThrownBy(() -> service.noteKorrigieren(offen, 1.7, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur bei bestandenen Modulen kann die Note korrigiert werden.");

        Long bestanden = service.modulAnlegen(profilId, "Programmieren", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        service.einplanen(bestanden, 1);
        service.bestandenEintragen(geplant(bestanden), 2.0, null);
        leeren();

        assertThatThrownBy(() -> service.noteKorrigieren(bestanden, 0.5, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1,0 und 4,0");
        assertThatThrownBy(() -> service.noteKorrigieren(bestanden, 2.0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Die Note ist unverändert.");
    }

    @Test
    void kommentarAendernUndLoeschen() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), "alt");
        leeren();
        Long versuchId = service.versuche(id).get(0).id();

        service.kommentarAendern(id, versuchId, "neu");
        leeren();
        assertThat(service.versuche(id).get(0).kommentar()).isEqualTo("neu");

        // Leerer Text löscht den Kommentar.
        service.kommentarAendern(id, versuchId, "");
        leeren();
        assertThat(service.versuche(id).get(0).kommentar()).isNull();
        assertThat(frisch(id).hatKommentar()).isFalse();
    }

    @Test
    void kommentarAendernMitVersuchEinesAnderenModulsWirdAbgelehnt() {
        Long mathe = mathe();
        Long anderes = service.modulAnlegen(profilId, "Programmieren", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        service.einplanen(anderes, 1);
        leeren();
        Long fremderVersuch = service.versuche(anderes).get(0).id();

        assertThatThrownBy(() -> service.kommentarAendern(mathe, fremderVersuch, "Text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gehört nicht zu diesem Modul");
    }

    @Test
    void versucheKommenInRichtigerReihenfolge() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), "erster Versuch");
        nachtragen(id, 1); // ohne Semester
        service.einplanen(id, 3);
        leeren();

        List<VersuchZeile> versuche = service.versuche(id);

        // Ohne Semester zuerst, dann S1, dann S3.
        assertThat(versuche).extracting(VersuchZeile::semester).containsExactly(null, 1, 3);
        assertThat(versuche.get(1).kommentar()).isEqualTo("erster Versuch");
    }

    // ---------- B4: Regelsemester optional, nachgetragene Module ----------

    /** Hilfsmethode: legt ein nachgetragenes Modul mit Note an und gibt die Id zurück. */
    private Long nachgetragenesModul(String name, int cp, Double note) {
        return service.modulAnlegen(profilId, name, cp, null, null, Semesterlage.BEIDE, true, note).id();
    }

    @Test
    void modulOhneRegelsemesterKlapptUngueltigeWerdenAbgelehnt() {
        Long id = anlegen(profilId, "Mathe 1", null).id();

        assertThat(frisch(id).regelsemester()).isNull();
        assertThatThrownBy(() -> anlegen(profilId, "B", 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1 und 20");
        assertThatThrownBy(() -> anlegen(profilId, "C", 21))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1 und 20");
    }

    @Test
    void nachgetragenesModulIstBestandenMitEinemVersuchOhneSemester() {
        Long id = nachgetragenesModul("Mathe 1", 6, 2.0);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isEqualTo(2.0);
        assertThat(zeile.nachgetragen()).isTrue();
        List<VersuchZeile> versuche = service.versuche(id);
        assertThat(versuche).hasSize(1);
        assertThat(versuche.get(0).semester()).isNull();
    }

    @Test
    void nachgetragenMitUngueltigerNoteWirdAbgelehnt() {
        // Früher wurde auch "ohne Note" abgelehnt; seit der B-Regel ist das erlaubt (eigener Test unten).
        assertThatThrownBy(() -> nachgetragenesModul("Mathe 1", 6, 0.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1,0 und 4,0");
        assertThatThrownBy(() -> nachgetragenesModul("Mathe 1", 6, 4.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1,0 und 4,0");
        assertThat(service.alleModule(profilId)).isEmpty();
    }

    // ---------- B = bestanden ohne Note ----------

    @Test
    void nachgetragenOhneNoteIstB() {
        Long bereich = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 12, 1, null, 0).getId();
        Long id = service.modulAnlegen(profilId, "Alt", 6, null, bereich, Semesterlage.BEIDE, true, null).id();

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isNull();
        assertThat(zeile.versuchText()).isEqualTo("1");

        // Zählt in Gesamt-CP, Bereichs-CP und im Modulzähler, aber nicht zum Schnitt.
        Statistik statistik = statistikService.statistikVon(profilId);
        assertThat(statistik.erreichteCp()).isEqualTo(6);
        assertThat(statistik.bereiche().get(0).erreichteCp()).isEqualTo(6);
        assertThat(statistik.bereiche().get(0).bestandeneModule()).isEqualTo(1);
        assertThat(statistik.notenschnitt()).isNull();
    }

    @Test
    void bestandenEintragenOhneNoteIstB() {
        Long id = mathe();
        service.einplanen(id, 1);

        service.bestandenEintragen(geplant(id), null, null);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isNull();
        assertThat(service.versuche(id).get(0).note()).isNull();
    }

    @Test
    void bestandenEintragenMitUngueltigerNoteWirdWeiterAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);

        assertThatThrownBy(() -> service.bestandenEintragen(geplant(id), 4.5, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1,0 und 4,0");
        assertThat(frisch(id).status()).isEqualTo(ModulStatus.OFFEN);
    }

    @Test
    void noteKorrigierenZuBUndZurueck() {
        Long id = bestandenesModul(1.7, null);

        service.noteKorrigieren(id, null, null);
        VersuchZeile alsB = bestandenerVersuchMitErgebnis(id);
        assertThat(alsB.note()).isNull();
        assertThat(alsB.aenderungsvermerk()).isEqualTo("Note von 1,7 auf B geändert");
        assertThat(frisch(id).status()).isEqualTo(ModulStatus.BESTANDEN);

        service.noteKorrigieren(id, 2.0, null);
        VersuchZeile mitNote = bestandenerVersuchMitErgebnis(id);
        assertThat(mitNote.note()).isEqualTo(2.0);
        assertThat(mitNote.aenderungsvermerk()).isEqualTo("Note von B auf 2,0 geändert");
    }

    @Test
    void noteKorrigierenBaufBIstUnveraendert() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(geplant(id), null, null);

        assertThatThrownBy(() -> service.noteKorrigieren(id, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Die Note ist unverändert.");
    }

    /** Der bestandene Versuch (am Ergebnis erkannt, nicht an der Note), frisch aus der DB. */
    private VersuchZeile bestandenerVersuchMitErgebnis(Long id) {
        leeren();
        return service.versuche(id).stream()
                .filter(v -> v.ergebnis() == Versuchsergebnis.BESTANDEN)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void noteOhneNachgetragenWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulAnlegen(profilId, "Mathe 1", 6, 1, null, Semesterlage.BEIDE, false, 2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Eine Note gibt es nur bei nachgetragenen Modulen.");
    }

    @Test
    void hakenNachgetragenIstUnveraenderlich() {
        Long normal = anlegen(profilId, "Mathe 1", 1).id();
        Long nachgetragen = nachgetragenesModul("Programmieren", 6, 2.0);

        assertThatThrownBy(() -> service.modulAendern(normal, "Mathe 1", 6, 1, null, Semesterlage.BEIDE, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("kann nicht geändert werden");
        assertThatThrownBy(() -> service.modulAendern(nachgetragen, "Programmieren", 6, null, null, Semesterlage.BEIDE, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("kann nicht geändert werden");

        // Gleicher Wert: andere Felder lassen sich ändern.
        service.modulAendern(nachgetragen, "Programmieren 1", 8, 2, null, Semesterlage.WINTER, true);
        ModulZeile zeile = frisch(nachgetragen);
        assertThat(zeile.name()).isEqualTo("Programmieren 1");
        assertThat(zeile.creditPoints()).isEqualTo(8);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
    }

    // ---------- Kommentar beim Anlegen eines nachgetragenen Moduls ----------

    @Test
    void kommentarBeimNachtragenWirdAmBestandenVersuchGespeichert() {
        Long id = service.modulAnlegen(profilId, "Alt", 6, null, null, Semesterlage.BEIDE, true, 2.0,
                "  anerkannt aus FH Musterstadt  ").id();

        List<VersuchZeile> versuche = versucheFrisch(id);
        assertThat(versuche).hasSize(1);
        assertThat(versuche.get(0).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(versuche.get(0).kommentar()).isEqualTo("anerkannt aus FH Musterstadt"); // strip()
        assertThat(frisch(id).hatKommentar()).isTrue();
    }

    @Test
    void ohneKommentarBleibtDerKommentarLeer() {
        Long id = service.modulAnlegen(profilId, "Alt", 6, null, null, Semesterlage.BEIDE, true, 2.0, null).id();

        assertThat(versucheFrisch(id).get(0).kommentar()).isNull();
        assertThat(frisch(id).hatKommentar()).isFalse();
    }

    @Test
    void zuLangerKommentarBeimNachtragenWirdAbgelehnt() {
        String zuLang = "x".repeat(Versuch.MAX_KOMMENTAR_LAENGE + 1);

        assertThatThrownBy(() -> service.modulAnlegen(profilId, "Alt", 6, null, null, Semesterlage.BEIDE,
                true, 2.0, zuLang))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("höchstens 500 Zeichen");
        assertThat(service.alleModule(profilId)).isEmpty(); // nichts halb angelegt
    }

    @Test
    void kommentarOhneNachgetragenWirdAbgelehnt() {
        assertThatThrownBy(() -> service.modulAnlegen(profilId, "Neu", 6, null, null, Semesterlage.BEIDE,
                false, null, "Text"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Einen Kommentar beim Anlegen gibt es nur bei nachgetragenen Modulen.");
    }

    /** Versuche frisch aus der Datenbank. */
    private List<VersuchZeile> versucheFrisch(Long modulId) {
        leeren();
        return service.versuche(modulId);
    }

    @Test
    void noteKorrigierenBeiNachgetragenemModul() {
        Long id = nachgetragenesModul("Mathe 1", 6, 2.0);

        service.noteKorrigieren(id, 1.7, null);

        assertThat(frisch(id).note()).isEqualTo(1.7);
        assertThat(service.versuche(id).get(0).aenderungsvermerk()).isEqualTo("Note von 2,0 auf 1,7 geändert");
        assertThat(service.versuche(id).get(0).kommentar()).isNull();
    }

    @Test
    void nachgetragenesModulKannNichtEingeplantOderBewertetWerden() {
        Long id = nachgetragenesModul("Mathe 1", 6, 2.0);
        leeren();

        assertThatThrownBy(() -> service.einplanen(id, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
        // Es gibt nur den BESTANDEN-Versuch; ein Ergebnis bekommt nur ein eingeplanter Versuch.
        Long bestandenerVersuch = service.versuche(id).get(0).id();
        assertThatThrownBy(() -> service.fehlversuchEintragen(bestandenerVersuch, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur ein eingeplanter Versuch kann ein Ergebnis bekommen.");
        assertThatThrownBy(() -> service.bestandenEintragen(bestandenerVersuch, 1.0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur ein eingeplanter Versuch kann ein Ergebnis bekommen.");
        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
    }

    @Test
    void statistikMitNachgetragenemBestandenemUndOffenemModul() {
        // Profil: 60 Start-CP, 180 Gesamt-CP.
        profilId = studiengangService.profilAnlegen("Statistik", Abschluss.BACHELOR, 1, 180, 6, 60, 4, Semesterlage.WINTER).getId();
        nachgetragenesModul("Alt", 6, 2.0);           // zählt mit: +6 CP
        Long neu = anlegen(profilId, "Neu", 1).id();
        service.einplanen(neu, 1);
        service.bestandenEintragen(geplant(neu), 1.0, null);   // neu bestanden: +6 CP
        anlegen(profilId, "Offen", 2);                // zählt nicht
        leeren();

        // Der Test läuft in einer Transaktion (@DataJpaTest): Die Statistik darf die Versuche lesen.
        Statistik statistik = statistikService.berechne(studiengangRepository.findById(profilId).orElseThrow());

        assertThat(statistik.erreichteCp()).isEqualTo(72);         // 60 Start + 6 nachgetragen + 6 neu
        assertThat(statistik.notenschnitt()).isEqualTo(new BigDecimal("1.50"));      // (6*2,0 + 6*1,0) / 12
    }

    @Test
    void statistikVonLaedtProfilMitBereichenAusDerDatenbank() {
        // 3.4b: So ruft der Planer die Statistik auf (nur Id, Service lädt selbst).
        Long bereich = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 12, null, null, 0).getId();
        Long neu = service.modulAnlegen(profilId, "Mathe 1", 6, null, bereich, Semesterlage.BEIDE, false, null).id();
        service.einplanen(neu, 1);
        service.bestandenEintragen(geplant(neu), 1.7, null);
        service.modulAnlegen(profilId, "Mathe 2", 6, null, bereich, Semesterlage.BEIDE, false, null);
        leeren();

        Statistik statistik = statistikService.statistikVon(profilId);

        assertThat(statistik.hatDaten()).isTrue();
        assertThat(statistik.notenschnitt()).isEqualTo(new BigDecimal("1.70"));
        assertThat(statistik.bereiche()).hasSize(1);
        BereichStatistik pflicht = statistik.bereiche().get(0);
        assertThat(pflicht.name()).isEqualTo("Pflicht");
        assertThat(pflicht.erreichteCp()).isEqualTo(6);             // 6 von 12 CP
        assertThat(pflicht.bestandeneModule()).isEqualTo(1);
        assertThat(pflicht.erfuellt()).isFalse();
    }

    // ---------- P1: Semesterlage beim Einplanen (Profil startet im WINTER) ----------

    /** Hilfsmethode: Modul mit einer bestimmten Semesterlage anlegen, Id zurück. */
    private Long modulMitLage(String name, Semesterlage lage) {
        return service.modulAnlegen(profilId, name, 6, null, null, lage, false, null).id();
    }

    @Test
    void soSeModulNurInGeradenSemesternBeiWinterStart() {
        Long id = modulMitLage("Statistik", Semesterlage.SOMMER);

        assertThatThrownBy(() -> service.einplanen(id, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul wird nur im Sommersemester angeboten, " + sem(1, 1) + " ist ein Wintersemester.");

        service.einplanen(id, 2);
        assertThat(frisch(id).geplanteSemester()).containsExactly(2);
    }

    @Test
    void wiSeModulNurInUngeradenSemesternBeiWinterStart() {
        Long id = modulMitLage("Analysis", Semesterlage.WINTER);

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul wird nur im Wintersemester angeboten, " + sem(2, 1) + " ist ein Sommersemester.");

        service.einplanen(id, 3);
        assertThat(frisch(id).geplanteSemester()).containsExactly(3);
    }

    @Test
    void modulMitBeideIstInJedemSemesterErlaubt() {
        Long id = modulMitLage("Programmieren", Semesterlage.BEIDE);

        service.einplanen(id, 1);
        service.planungVerschieben(id, 1, 2);
        service.planungVerschieben(id, 2, 3);

        assertThat(frisch(id).geplanteSemester()).containsExactly(3);
    }

    @Test
    void verschiebenPrueftDieSemesterlage() {
        Long id = modulMitLage("Statistik", Semesterlage.SOMMER);
        service.einplanen(id, 2);

        assertThatThrownBy(() -> service.planungVerschieben(id, 2, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im Sommersemester");

        service.planungVerschieben(id, 2, 4);
        assertThat(frisch(id).geplanteSemester()).containsExactly(4);
    }

    @Test
    void beiSommerStartSpiegelnSichDieRegeln() {
        // P2: heute ist WiSe; ein Sommerstart passt dazu im 2. Semester (vorher Semester 1: Name "WiSe", Meldung "Sommersemester")
        profilId = studiengangService.profilAnlegen("Sommerstart", Abschluss.BACHELOR, 2, 180, 6, 0, 4,
                Semesterlage.SOMMER).getId();
        Long soSe = modulMitLage("Statistik", Semesterlage.SOMMER);
        Long wiSe = modulMitLage("Analysis", Semesterlage.WINTER);

        service.einplanen(soSe, 1); // Semester 1 ist jetzt ein Sommersemester
        assertThatThrownBy(() -> service.einplanen(wiSe, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul wird nur im Wintersemester angeboten, " + sem(1, 2) + " ist ein Sommersemester.");
        service.einplanen(wiSe, 2);

        assertThat(frisch(soSe).geplanteSemester()).containsExactly(1);
        assertThat(frisch(wiSe).geplanteSemester()).containsExactly(2);
    }

    // ---------- Ergebnis ändern und Versuch löschen ----------

    /** Id des n-ten Versuchs (0 = erster) in der üblichen Reihenfolge, frisch aus der DB. */
    private Long versuchId(Long modulId, int index) {
        leeren();
        return service.versuche(modulId).get(index).id();
    }

    /** Modul mit einem eingetragenen Fehlversuch in Semester 1. */
    private Long modulMitEinemFehlversuch() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), null);
        return id;
    }

    /** Modul, das in Semester 1 mit Note 2,0 bestanden wurde (nicht nachgetragen). */
    private Long modulBestandenInSemesterEins() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(geplant(id), 2.0, null);
        return id;
    }

    @Test
    void ergebnisAendernNichtBestandenZuBestanden() {
        Long id = modulMitEinemFehlversuch();

        service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.BESTANDEN, 2.0);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isEqualTo(2.0);
        assertThat(zeile.fehlversuche()).isZero(); // vorher 1
        assertThat(service.versuche(id).get(0).aenderungsvermerk())
                .isEqualTo("Ergebnis von Nicht bestanden auf Bestanden (Note 2,0) geändert");
    }

    @Test
    void ergebnisAendernBestandenZuNichtBestandenEntferntDieNote() {
        Long id = modulBestandenInSemesterEins();

        service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.NICHT_BESTANDEN, null);

        ModulZeile zeile = frisch(id);
        // Laut Modell: mindestens 1 Fehlversuch und nichts bestanden = NICHT_BESTANDEN.
        assertThat(zeile.status()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(zeile.note()).isNull();
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        assertThat(service.versuche(id).get(0).note()).isNull();
        assertThat(service.versuche(id).get(0).aenderungsvermerk())
                .isEqualTo("Ergebnis von Bestanden auf Nicht bestanden geändert");
    }

    // ---------- H: Ergebnis jedes Versuchs ändern ----------

    @Test
    void fruehererVersuchAufBestandenLoeschtSpaetereVersuche() {
        // Beispiel aus der Anforderung: V1 nicht bestanden, V2 nicht bestanden, V3 bestanden.
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(versuchId(id, 0), null);
        service.einplanen(id, 2);
        service.fehlversuchEintragen(versuchId(id, 1), null);
        service.einplanen(id, 3);
        service.bestandenEintragen(versuchId(id, 2), 2.0, null);
        leeren();

        // Vorschau: V3 (Semester 3, Bestanden 2,0) würde gelöscht.
        ErgebnisFolgen vorschau = service.ergebnisFolgen(versuchId(id, 1), true);
        assertThat(vorschau.geloeschteVersuche())
                .extracting(VersuchZeile::semester, VersuchZeile::ergebnis, VersuchZeile::note)
                .containsExactly(tuple(3, Versuchsergebnis.BESTANDEN, 2.0));
        assertThat(vorschau.semesterAufNichtBestanden()).isEmpty();

        // V2 auf Bestanden: V3 wird gelöscht, V1 bleibt nicht bestanden.
        service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.BESTANDEN, 1.7);
        leeren();

        assertThat(service.versuche(id))
                .extracting(VersuchZeile::semester, VersuchZeile::ergebnis, VersuchZeile::note)
                .containsExactly(tuple(1, Versuchsergebnis.NICHT_BESTANDEN, null),
                        tuple(2, Versuchsergebnis.BESTANDEN, 1.7));
        assertThat(service.versuche(id).get(1).aenderungsvermerk())
                .isEqualTo("Ergebnis von Nicht bestanden auf Bestanden (Note 1,7) geändert");
        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isEqualTo(1.7);
        assertThat(zeile.fehlversuche()).isEqualTo(1);
    }

    @Test
    void aufBestandenLoeschtAuchSpaetereMitErgebnisAberNichtOhneSemester() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, null, "aus dem alten Studiengang");
        service.fehlversuchNachtragen(id, 1, null);
        service.fehlversuchNachtragen(id, 3, null);
        leeren();

        // Versuch in Semester 1 auf Bestanden (ohne Note = B).
        service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.BESTANDEN, null);
        leeren();

        // Semester 3 (nicht bestanden) ist weg, der Versuch ohne Semester bleibt unverändert.
        assertThat(service.versuche(id))
                .extracting(VersuchZeile::semester, VersuchZeile::ergebnis, VersuchZeile::note)
                .containsExactly(tuple(null, Versuchsergebnis.NICHT_BESTANDEN, null),
                        tuple(1, Versuchsergebnis.BESTANDEN, null));
        assertThat(service.versuche(id).get(0).kommentar()).isEqualTo("aus dem alten Studiengang");
    }

    @Test
    void aufNichtBestandenLaesstSpaetereStehenUndSetztFruehereEingeplante() {
        Long id = mathe();
        // Zustand direkt an der Entity bauen: geplant (1), bestanden 2,0 (2), nicht bestanden (3).
        Modul modul = modulRepository.findById(id).orElseThrow();
        einplanen(modul, 1);
        Versuch bestanden = new Versuch(2);
        bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
        bestanden.setNote(2.0);
        modul.addVersuch(bestanden);
        Versuch spaeter = new Versuch(3);
        spaeter.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        modul.addVersuch(spaeter);
        leeren();

        ErgebnisFolgen vorschau = service.ergebnisFolgen(versuchId(id, 1), false);
        assertThat(vorschau.semesterAufNichtBestanden()).containsExactly(1);
        assertThat(vorschau.geloeschteVersuche()).isEmpty();

        service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.NICHT_BESTANDEN, null);
        leeren();

        List<VersuchZeile> versuche = service.versuche(id);
        assertThat(versuche).extracting(VersuchZeile::semester, VersuchZeile::ergebnis)
                .containsExactly(tuple(1, Versuchsergebnis.NICHT_BESTANDEN),
                        tuple(2, Versuchsergebnis.NICHT_BESTANDEN),
                        tuple(3, Versuchsergebnis.NICHT_BESTANDEN));
        assertThat(versuche.get(0).aenderungsvermerk()).isEqualTo(
                "Automatisch auf 'Nicht bestanden' gesetzt, weil für " + sem(2, 1) + " ein Ergebnis eingetragen wurde.");
        assertThat(versuche.get(1).aenderungsvermerk())
                .isEqualTo("Ergebnis von Bestanden auf Nicht bestanden geändert");
        assertThat(versuche.get(1).note()).isNull();
    }

    @Test
    void aufBestandenWirdAbgelehntWennFruehererVersuchSchonBestandenIst() {
        Long id = mathe();
        Modul modul = modulRepository.findById(id).orElseThrow();
        Versuch bestanden = new Versuch(1);
        bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
        modul.addVersuch(bestanden);
        Versuch spaeter = new Versuch(2);
        spaeter.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        modul.addVersuch(spaeter);
        leeren();

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.BESTANDEN, 2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist schon in einem früheren Versuch bestanden.");
    }

    // ---------- I: Ergebnis auf "Geplant" zurücksetzen ----------

    @Test
    void ergebnisZuruecksetzenMachtDenVersuchWiederGeplant() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(versuchId(id, 0), 2.0, null);
        leeren();
        assertThat(service.versuche(id).get(0).zuruecksetzenSperre()).isNull();

        service.ergebnisZuruecksetzen(versuchId(id, 0), null);
        leeren();

        VersuchZeile versuch = service.versuche(id).get(0);
        assertThat(versuch.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(versuch.semester()).isEqualTo(1); // Semester bleibt
        assertThat(versuch.note()).isNull();
        assertThat(versuch.aenderungsvermerk()).isEqualTo("Ergebnis auf 'Geplant' zurückgesetzt.");
        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isNotEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.geplanteSemester()).containsExactly(1);
    }

    @Test
    void zuruecksetzenOhneSemesterBrauchtEinSemesterAlsParameter() {
        Long id = mathe();
        nachtragen(id, 1);
        leeren();
        // Keine Sperre mehr, weil das Semester beim Zurücksetzen mitgegeben wird.
        assertThat(service.versuche(id).get(0).zuruecksetzenSperre()).isNull();

        assertThatThrownBy(() -> service.ergebnisZuruecksetzen(versuchId(id, 0), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Bitte ein Semester wählen");

        service.ergebnisZuruecksetzen(versuchId(id, 0), 2);
        leeren();
        VersuchZeile versuch = service.versuche(id).get(0);
        assertThat(versuch.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(versuch.semester()).isEqualTo(2);
        assertThat(frisch(id).geplanteSemester()).containsExactly(2);
    }

    @Test
    void zuruecksetzenOhneSemesterPrueftLageUndBelegung() {
        // Profil: Semester 1 = WiSe. Ein Nur-WiSe-Modul darf nicht in Semester 2 (SoSe).
        Long id = modulMitLage("Nur WiSe", Semesterlage.WINTER);
        nachtragen(id, 1);
        service.fehlversuchNachtragen(id, 3, null);
        leeren();

        assertThatThrownBy(() -> service.ergebnisZuruecksetzen(versuchId(id, 0), 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im");
        // Semester 3 ist von einem anderen Versuch belegt.
        assertThatThrownBy(() -> service.ergebnisZuruecksetzen(versuchId(id, 0), 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("In diesem Semester liegt schon ein Versuch des Moduls.");
    }

    @Test
    void zuruecksetzenGehtAuchWennSpaetereVersucheErgebnisseHaben() {
        // Keine Fehlermeldung wegen späterer Ergebnisse; es entsteht stattdessen eine Warnung (Fall 5).
        Long id = mathe();
        service.fehlversuchNachtragen(id, 1, null);
        service.fehlversuchNachtragen(id, 2, null);
        leeren();
        assertThat(service.versuche(id)).extracting(VersuchZeile::zuruecksetzenSperre).containsOnlyNulls();

        service.ergebnisZuruecksetzen(versuchId(id, 0), null);
        leeren();

        assertThat(service.versuche(id)).extracting(VersuchZeile::ergebnis)
                .containsExactly(Versuchsergebnis.GEPLANT, Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(warnungenIn(id, 1)).anyMatch(w -> w.contains("für " + sem(2, 1) + " gibt es schon ein Ergebnis"));
    }

    @Test
    void zuruecksetzenEinesGeplantenVersuchsWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        leeren();
        assertThat(service.versuche(id).get(0).zuruecksetzenSperre()).isEqualTo("Der Versuch ist schon eingeplant.");
        assertThatThrownBy(() -> service.ergebnisZuruecksetzen(versuchId(id, 0), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Der Versuch ist schon eingeplant.");
    }

    // ---------- C: Ergebnis über das Formular (ergebnisAendern auch bei eingeplanten Versuchen) ----------

    @Test
    void ergebnisAendernBeiEingeplantemVersuchTraegtDasErgebnisEin() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.einplanen(id, 2);
        leeren();

        // Semester 2 auf Bestanden: Semester 1 (früher, geplant) wird automatisch "Nicht bestanden".
        service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.BESTANDEN, 1.7);
        leeren();

        assertThat(service.versuche(id)).extracting(VersuchZeile::semester, VersuchZeile::ergebnis,
                VersuchZeile::note)
                .containsExactly(tuple(1, Versuchsergebnis.NICHT_BESTANDEN, null),
                        tuple(2, Versuchsergebnis.BESTANDEN, 1.7));
        assertThat(service.versuche(id).get(0).aenderungsvermerk()).contains("Automatisch auf 'Nicht bestanden'");
        assertThat(frisch(id).status()).isEqualTo(ModulStatus.BESTANDEN);
    }

    @Test
    void ergebnisAendernAufGeplantIstKeinZiel() {
        Long id = mathe();
        nachtragen(id, 1);
        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.GEPLANT, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ergebnisZuruecksetzen");
    }

    @Test
    void fruehererVersuchAufNichtBestandenSetztEingeplanteDavorAutomatisch() {
        Long id = mathe();
        versuchAnhaengen(id, 1, Versuchsergebnis.GEPLANT);
        versuchAnhaengen(id, 2, Versuchsergebnis.BESTANDEN);
        leeren();

        service.ergebnisAendern(versuchId(id, 1), Versuchsergebnis.NICHT_BESTANDEN, null);
        leeren();

        assertThat(service.versuche(id)).extracting(VersuchZeile::ergebnis)
                .containsExactly(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.NICHT_BESTANDEN);
    }

    // ---------- Sperrgründe der Knöpfe ----------

    @Test
    void einplanenSperreNenntDenGrund() {
        Long id = mathe();
        assertThat(service.einplanenSperre(id)).isNull();

        nachtragen(id, 2);
        service.einplanen(id, 1);
        service.einplanen(id, 2);
        leeren();
        assertThat(service.einplanenSperre(id)).contains("schon belegt");

        Long alt = nachgetragenesModul("Alt", 6, 2.0);
        leeren();
        assertThat(service.einplanenSperre(alt)).isEqualTo("Das Modul ist schon bestanden.");

        Long voll = anlegen(profilId, "Voll", 1).id();
        nachtragen(voll, 3);
        service.fehlversuchNachtragen(voll, 1, null);
        leeren();
        assertThat(service.einplanenSperre(voll)).isEqualTo("Alle 4 Versuche sind verbraucht.");
        assertThat(service.nachtragenSperre(voll)).isEqualTo("Alle 4 Versuche sind verbraucht.");
    }

    // ---------- D: Auswahllisten zeigen nur, was passt ----------

    @Test
    void einplanbareModuleNurMitPassenderLageUndFrei() {
        // Profil: 1. Fachsemester WiSe, also ist Semester 2 ein SoSe.
        modulMitLage("Nur WiSe", Semesterlage.WINTER);
        modulMitLage("Nur SoSe", Semesterlage.SOMMER);
        modulMitLage("Beide", Semesterlage.BEIDE);
        Long schonDrin = modulMitLage("Schon drin", Semesterlage.BEIDE);
        service.einplanen(schonDrin, 2);
        nachgetragenesModul("Anerkannt", 6, 2.0);
        leeren();

        assertThat(service.einplanbareModule(profilId, 2)).extracting(ModulZeile::name)
                .containsExactly("Beide", "Nur SoSe", "Schon drin"); // "Schon drin": 2. Termin ist frei
        // Gegenprobe: Der Service lehnt das Nur-WiSe-Modul im SoSe weiterhin selbst ab.
        Long wise = service.alleModule(profilId).stream()
                .filter(m -> m.name().equals("Nur WiSe")).findFirst().orElseThrow().id();
        assertThatThrownBy(() -> service.einplanen(wise, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im");
    }

    @Test
    void einplanbareSemesterPassendZurLageFreiUndNachDemLetztenErgebnis() {
        // Regelstudienzeit 6: Auswahl 1 bis 6; WiSe-Semester sind 1, 3, 5.
        Long id = modulMitLage("Nur WiSe", Semesterlage.WINTER);
        assertThat(service.einplanbareSemester(id)).containsExactly(1, 3, 5);

        service.einplanen(id, 3);
        leeren();
        // Semester 3 bleibt in der Liste: Der 2. Termin ist noch frei.
        assertThat(service.einplanbareSemester(id)).containsExactly(1, 3, 5);

        // Ein Ergebnis in Semester 3: Neue Versuche danach, und im Semester 3 noch der 2. Termin.
        service.fehlversuchEintragen(versuchId(id, 0), null);
        leeren();
        assertThat(service.einplanbareSemester(id)).containsExactly(3, 5);
    }

    @Test
    void semesterFuerVersuchUndNachtragbareSemester() {
        Long id = modulMitLage("Nur WiSe", Semesterlage.WINTER);
        service.einplanen(id, 3);
        leeren();

        // Eingeplant: das eigene Semester und alle erlaubten Ziele.
        assertThat(service.semesterFuerVersuch(versuchId(id, 0))).containsExactly(1, 3, 5);
        // Nachtragen: Lage passt und ein Termin ist frei (in Semester 3 der 2. Termin).
        assertThat(service.nachtragbareSemester(id)).containsExactly(1, 3, 5);
    }

    @Test
    void ergebnisAendernBeiNachgetragenemModulWirdAbgelehnt() {
        Long id = nachgetragenesModul("Alt", 6, 2.0);

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.NICHT_BESTANDEN, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Das Modul ist nachgetragen.");
    }

    @Test
    void ergebnisAendernZuBestandenOhneNoteIstB() {
        // Früher abgelehnt ("Note Pflicht"); seit der B-Regel erlaubt.
        Long id = modulMitEinemFehlversuch();

        service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.BESTANDEN, null);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isNull();
        assertThat(service.versuche(id).get(0).aenderungsvermerk())
                .isEqualTo("Ergebnis von Nicht bestanden auf Bestanden (B) geändert");
    }

    @Test
    void ergebnisAendernZuBestandenMitUngueltigerNoteWirdAbgelehnt() {
        Long id = modulMitEinemFehlversuch();

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.BESTANDEN, 4.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zwischen 1,0 und 4,0");
        assertThat(frisch(id).status()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
    }

    @Test
    void ergebnisAendernMitGleichemErgebnisWirdAbgelehnt() {
        Long id = modulMitEinemFehlversuch();

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.NICHT_BESTANDEN, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Ergebnis ist unverändert.");
    }

    @Test
    void fehlversuchLoeschenSenktDieFehlversuche() {
        Long id = mathe();
        nachtragen(id, 2);

        service.versuchLoeschen(versuchId(id, 0));

        assertThat(frisch(id).fehlversuche()).isEqualTo(1); // vorher 2
        assertThat(anzahlVersuche(id)).isEqualTo(1);
    }

    @Test
    void bestandenenVersuchLoeschenMachtModulWiederOffen() {
        Long id = modulBestandenInSemesterEins();

        service.versuchLoeschen(versuchId(id, 0));

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.OFFEN);
        assertThat(zeile.note()).isNull();
    }

    @Test
    void geplantenVersuchLoeschenNimmtModulAusDemPlaner() {
        Long id = mathe();
        service.einplanen(id, 1);

        service.versuchLoeschen(versuchId(id, 0));

        // Wie "Rausnehmen": nicht mehr eingeplant, Versuch weg, Fehlversuche unverändert (0).
        ModulZeile zeile = frisch(id);
        assertThat(zeile.geplanteSemester()).isEmpty();
        assertThat(service.versuche(id)).isEmpty();
        assertThat(zeile.fehlversuche()).isZero();
    }

    @Test
    void geplantenVersuchLoeschenLaesstFruehereFehlversucheStehen() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(geplant(id), "erster Versuch");
        service.einplanen(id, 2);

        // Zweiter Versuch (geplant in S2) ist der letzte in der Liste.
        service.versuchLoeschen(versuchId(id, 1));

        ModulZeile zeile = frisch(id);
        assertThat(zeile.geplanteSemester()).isEmpty();
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        assertThat(service.versuche(id)).extracting(VersuchZeile::kommentar).containsExactly("erster Versuch");
    }

    @Test
    void bestandenenVersuchEinesNachgetragenenModulsLoeschenWirdAbgelehnt() {
        Long id = nachgetragenesModul("Alt", 6, 2.0);

        assertThatThrownBy(() -> service.versuchLoeschen(versuchId(id, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Das Modul ist nachgetragen.");
        assertThat(frisch(id).status()).isEqualTo(ModulStatus.BESTANDEN);
    }

    @Test
    void ergebnisAenderbarBeiJedemVersuchMitErgebnis() {
        Long id = mathe();
        nachtragen(id, 3);
        leeren();

        // Drei nachgetragene Fehlversuche: jeder Versuch mit Ergebnis ist änderbar (seit 3.4k).
        assertThat(service.versuche(id)).extracting(VersuchZeile::ergebnisAenderbar)
                .containsExactly(true, true, true);

        // Nachgetragenes Modul: nie änderbar.
        Long alt = nachgetragenesModul("Alt", 6, 2.0);
        leeren();
        assertThat(service.versuche(alt)).extracting(VersuchZeile::ergebnisAenderbar).containsExactly(false);

        // Auch ein geplanter Versuch ist änderbar (Ergebnis eintragen), solange das Modul nicht nachgetragen ist.
        Long geplant = service.modulAnlegen(profilId, "Programmieren", 6, null, null,
                Semesterlage.BEIDE, false, null).id();
        nachtragen(geplant, 1);
        service.einplanen(geplant, 1);
        leeren();
        assertThat(service.versuche(geplant)).extracting(VersuchZeile::ergebnisAenderbar)
                .containsExactly(true, true);
    }

    @Test
    void pflichtbereichWarnungErreichtDieBereichslisteUeberDenStatistikService() {
        // Die Seite "Modulbereiche" liest BereichStatistik.warnung (Warnspalte "⚠ 1"): 6 von 30 CP angelegt.
        Long bereichId = modulbereichService.modulbereichAnlegen(profilId, "Grundlagen", 30, true, null, null, 0)
                .getId();
        service.modulAnlegen(profilId, "Mathe 1", 6, null, bereichId, Semesterlage.BEIDE, false, null);
        leeren();

        BereichStatistik bereich = statistikService.statistikVon(profilId).bereiche().get(0);
        assertThat(bereich.id()).isEqualTo(bereichId);
        assertThat(bereich.warnung()).isEqualTo("Im Pflichtbereich 'Grundlagen' fehlen noch 24 LP als Module. "
                + "Lege die fehlenden Module an.");

        // Ohne Pflichtbereich (Wahlpflicht): keine Warnung.
        modulbereichService.modulbereichAendern(bereichId, "Grundlagen", 30, false, null, null, 0);
        leeren();
        assertThat(statistikService.statistikVon(profilId).bereiche().get(0).warnung()).isNull();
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
