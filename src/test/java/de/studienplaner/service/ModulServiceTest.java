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

/**
 * Testet den ModulService mit einer Datenbank im Arbeitsspeicher.
 * Die anderen Services importieren wir mit, um Profile und Bereiche bequem anzulegen.
 */
@DataJpaTest
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        StatistikService.class})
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
        Long bereichId = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, true, null, null, 0).getId();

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
        Long pflicht = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 60, true, null, null, 0).getId();
        Long wahl = modulbereichService.modulbereichAnlegen(profilId, "Wahl", 30, false, null, null, 0).getId();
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
        assertThat(zeile.haertefallHinweis()).isNull(); // ein Versuch ist noch übrig
    }

    @Test
    void nachVierFehlversuchenEndgueltigNichtBestanden() {
        ModulZeile zeile = modulMitFehlversuchen(4);

        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.versuchText()).isEqualTo("endgültig nicht bestanden");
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

    @Test
    void einplanenKlapptZweitesEinplanenWirdAbgelehnt() {
        Long id = mathe();

        service.einplanen(id, 2);

        assertThat(frisch(id).geplantesSemester()).isEqualTo(2);
        assertThatThrownBy(() -> service.einplanen(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist schon in Semester 2 eingeplant.");
    }

    @Test
    void einplanenNurNachDemLetztenVersuch() {
        Long id = mathe();
        service.einplanen(id, 2);
        service.fehlversuchEintragen(id, null);
        leeren();

        // Gleiches oder früheres Semester als der letzte Versuch: abgelehnt.
        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Semester muss nach Semester 2 liegen (letzter Versuch).");
        assertThatThrownBy(() -> service.einplanen(id, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nach Semester 2");

        service.einplanen(id, 3);
        assertThat(frisch(id).geplantesSemester()).isEqualTo(3);
    }

    @Test
    void versucheOhneSemesterBlockierenDasEinplanenNicht() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 2);
        leeren();

        service.einplanen(id, 1);

        assertThat(frisch(id).geplantesSemester()).isEqualTo(1);
    }

    @Test
    void einplanenBeiBestandenemModulWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(id, 2.0, null);
        leeren();

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
    }

    @Test
    void einplanenBeiAufgebrauchtenVersuchenWirdAbgelehnt() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 3);
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, null); // 4. Fehlversuch
        leeren();

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("aufgebraucht");
    }

    @Test
    void ausplanenEntferntNurDenGeplantenVersuch() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, null);
        service.einplanen(id, 2);
        leeren();

        service.ausplanen(id);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.geplantesSemester()).isNull();
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        // Der alte Fehlversuch aus S1 ist noch da.
        assertThat(anzahlVersuche(id)).isEqualTo(1);
    }

    @Test
    void planungVerschiebenKlapptOhneGeplantenVersuchFehler() {
        Long id = mathe();
        assertThatThrownBy(() -> service.planungVerschieben(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist nicht eingeplant.");
        assertThatThrownBy(() -> service.ausplanen(id))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist nicht eingeplant.");

        service.einplanen(id, 2);
        service.planungVerschieben(id, 5);

        assertThat(frisch(id).geplantesSemester()).isEqualTo(5);
        assertThat(anzahlVersuche(id)).isEqualTo(1);
    }

    @Test
    void ablaufFehlversuchNeuEinplanenAusplanen() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, null);
        service.einplanen(id, 2);

        assertThat(frisch(id).versuchText()).isEqualTo("Versuch 2 von 4");

        service.ausplanen(id);
        ModulZeile zeile = frisch(id);
        assertThat(zeile.fehlversuche()).isEqualTo(1);
        assertThat(zeile.geplantesSemester()).isNull();
    }

    @Test
    void bestandenEintragenSetztStatusUndNote() {
        Long id = mathe();
        service.einplanen(id, 1);

        service.bestandenEintragen(id, 1.3, null);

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
        service.fehlversuchEintragen(id, null);
        service.einplanen(id, 2);
        service.fehlversuchEintragen(id, null);
        service.einplanen(id, 3);
        service.bestandenEintragen(id, 2.0, null);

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
        service.fehlversuchEintragen(id, null);

        assertThat(frisch(id).versuchText()).isEqualTo("Versuch 2 von 4");
    }

    @Test
    void fehlversucheNachtragen() {
        Long id = mathe();

        service.fehlversuchNachtragen(id, 2);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.fehlversuche()).isEqualTo(2);
        assertThat(zeile.versuchText()).isEqualTo("Versuch 3 von 4");

        assertThat(zeile.nachtragbareFehlversuche()).isEqualTo(2); // 4 erlaubt - 2 vorhanden

        // Noch 3 dazu wären 5: mehr als die 4 erlaubten Versuche.
        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Es können höchstens 2 Fehlversuche nachgetragen werden "
                        + "(erlaubt sind 4 Versuche, 2 sind schon belegt).");
    }

    @Test
    void vierFehlversucheNachtragenFuehrtZumHaertefall() {
        Long id = mathe();
        assertThat(frisch(id).nachtragbareFehlversuche()).isEqualTo(4);

        service.fehlversuchNachtragen(id, 4);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(zeile.warnstufe()).isEqualTo(Warnstufe.AUFGEBRAUCHT);
        assertThat(zeile.haertefallHinweis()).startsWith("Alle 4 Versuche sind aufgebraucht.");
        assertThat(zeile.nachtragbareFehlversuche()).isZero();
    }

    @Test
    void fuenfFehlversucheNachtragenWirdAbgelehnt() {
        Long id = mathe();

        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("höchstens 4 Fehlversuche");
        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("mindestens 1");
        assertThat(anzahlVersuche(id)).isZero();
    }

    @Test
    void dreiNachgetragenEingeplantUndFehlversuchFuehrtZumHaertefall() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 3);
        service.einplanen(id, 1);
        // Der eingeplante Versuch zählt: Nachtragen ist jetzt nicht mehr möglich.
        assertThat(frisch(id).nachtragbareFehlversuche()).isZero();

        service.fehlversuchEintragen(id, null); // der 4. Versuch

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
        assertThatThrownBy(() -> service.ausplanen(999_999L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("wurde nicht gefunden");
    }

    // ---------- B3b: Kommentare, Note korrigieren, Versuchsliste ----------

    /** Hilfsmethode: Modul anlegen, in S1 einplanen und mit Note bestehen. Gibt die Id zurück. */
    private Long bestandenesModul(double note, String kommentar) {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(id, note, kommentar);
        leeren();
        return id;
    }

    @Test
    void ergebnisseMitKommentarWerdenGespeichert() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, "  krank gewesen  ");
        service.einplanen(id, 2);
        service.bestandenEintragen(id, 2.0, "Klausur lief gut");

        assertThat(frisch(id).hatKommentar()).isTrue();
        assertThat(service.versuche(id))
                .extracting(VersuchZeile::kommentar)
                .containsExactly("krank gewesen", "Klausur lief gut"); // strip() entfernt Leerzeichen
    }

    @Test
    void ohneKommentarIstHatKommentarFalsch() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, null);
        service.einplanen(id, 2);
        service.bestandenEintragen(id, 2.0, "   "); // nur Leerzeichen = kein Kommentar

        assertThat(frisch(id).hatKommentar()).isFalse();
        assertThat(service.versuche(id)).extracting(VersuchZeile::kommentar).containsOnlyNulls();
    }

    @Test
    void kommentarMit501ZeichenWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);
        String zuLang = "x".repeat(501);

        assertThatThrownBy(() -> service.fehlversuchEintragen(id, zuLang))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("höchstens 500 Zeichen");
        // Erst prüfen, dann ändern: Der Versuch ist weiter nur geplant.
        assertThat(frisch(id).geplantesSemester()).isEqualTo(1);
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
        service.bestandenEintragen(bestanden, 2.0, null);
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
        service.fehlversuchEintragen(id, "alt");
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
        service.fehlversuchEintragen(id, "erster Versuch");
        service.fehlversuchNachtragen(id, 1); // ohne Semester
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
        Long bereich = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 12, true, 1, null, 0).getId();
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

        service.bestandenEintragen(id, null, null);

        ModulZeile zeile = frisch(id);
        assertThat(zeile.status()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(zeile.note()).isNull();
        assertThat(service.versuche(id).get(0).note()).isNull();
    }

    @Test
    void bestandenEintragenMitUngueltigerNoteWirdWeiterAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);

        assertThatThrownBy(() -> service.bestandenEintragen(id, 4.5, null))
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
        service.bestandenEintragen(id, null, null);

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
        assertThatThrownBy(() -> service.fehlversuchEintragen(id, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
        assertThatThrownBy(() -> service.bestandenEintragen(id, 1.0, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bereits bestanden");
        assertThatThrownBy(() -> service.fehlversuchNachtragen(id, 1))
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
        service.bestandenEintragen(neu, 1.0, null);   // neu bestanden: +6 CP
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
        Long bereich = modulbereichService.modulbereichAnlegen(profilId, "Pflicht", 12, true, null, null, 0).getId();
        Long neu = service.modulAnlegen(profilId, "Mathe 1", 6, null, bereich, Semesterlage.BEIDE, false, null).id();
        service.einplanen(neu, 1);
        service.bestandenEintragen(neu, 1.7, null);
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
                .hasMessage("Das Modul wird nur im Sommersemester angeboten, Semester 1 ist ein Wintersemester.");

        service.einplanen(id, 2);
        assertThat(frisch(id).geplantesSemester()).isEqualTo(2);
    }

    @Test
    void wiSeModulNurInUngeradenSemesternBeiWinterStart() {
        Long id = modulMitLage("Analysis", Semesterlage.WINTER);

        assertThatThrownBy(() -> service.einplanen(id, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul wird nur im Wintersemester angeboten, Semester 2 ist ein Sommersemester.");

        service.einplanen(id, 3);
        assertThat(frisch(id).geplantesSemester()).isEqualTo(3);
    }

    @Test
    void modulMitBeideIstInJedemSemesterErlaubt() {
        Long id = modulMitLage("Programmieren", Semesterlage.BEIDE);

        service.einplanen(id, 1);
        service.planungVerschieben(id, 2);
        service.planungVerschieben(id, 3);

        assertThat(frisch(id).geplantesSemester()).isEqualTo(3);
    }

    @Test
    void verschiebenPrueftDieSemesterlage() {
        Long id = modulMitLage("Statistik", Semesterlage.SOMMER);
        service.einplanen(id, 2);

        assertThatThrownBy(() -> service.planungVerschieben(id, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nur im Sommersemester");

        service.planungVerschieben(id, 4);
        assertThat(frisch(id).geplantesSemester()).isEqualTo(4);
    }

    @Test
    void beiSommerStartSpiegelnSichDieRegeln() {
        profilId = studiengangService.profilAnlegen("Sommerstart", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.SOMMER).getId();
        Long soSe = modulMitLage("Statistik", Semesterlage.SOMMER);
        Long wiSe = modulMitLage("Analysis", Semesterlage.WINTER);

        service.einplanen(soSe, 1); // Semester 1 ist jetzt ein Sommersemester
        assertThatThrownBy(() -> service.einplanen(wiSe, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul wird nur im Wintersemester angeboten, Semester 1 ist ein Sommersemester.");
        service.einplanen(wiSe, 2);

        assertThat(frisch(soSe).geplantesSemester()).isEqualTo(1);
        assertThat(frisch(wiSe).geplantesSemester()).isEqualTo(2);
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
        service.fehlversuchEintragen(id, null);
        return id;
    }

    /** Modul, das in Semester 1 mit Note 2,0 bestanden wurde (nicht nachgetragen). */
    private Long modulBestandenInSemesterEins() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.bestandenEintragen(id, 2.0, null);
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

    @Test
    void ergebnisAendernNurBeimLetztenVersuch() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 2);

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.BESTANDEN, 2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nur der letzte Versuch kann geändert werden.");
    }

    @Test
    void ergebnisAendernBeiGeplantemVersuchWirdAbgelehnt() {
        Long id = mathe();
        service.einplanen(id, 1);

        assertThatThrownBy(() -> service.ergebnisAendern(versuchId(id, 0), Versuchsergebnis.BESTANDEN, 2.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Der Versuch ist eingeplant.");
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
        service.fehlversuchNachtragen(id, 2);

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
        assertThat(zeile.geplantesSemester()).isNull();
        assertThat(service.versuche(id)).isEmpty();
        assertThat(zeile.fehlversuche()).isZero();
    }

    @Test
    void geplantenVersuchLoeschenLaesstFruehereFehlversucheStehen() {
        Long id = mathe();
        service.einplanen(id, 1);
        service.fehlversuchEintragen(id, "erster Versuch");
        service.einplanen(id, 2);

        // Zweiter Versuch (geplant in S2) ist der letzte in der Liste.
        service.versuchLoeschen(versuchId(id, 1));

        ModulZeile zeile = frisch(id);
        assertThat(zeile.geplantesSemester()).isNull();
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
    void ergebnisAenderbarNurBeimLetztenNichtGeplantenVersuch() {
        Long id = mathe();
        service.fehlversuchNachtragen(id, 3);
        leeren();

        // Drei nachgetragene Fehlversuche: nur der dritte (letzte) ist änderbar.
        assertThat(service.versuche(id)).extracting(VersuchZeile::ergebnisAenderbar)
                .containsExactly(false, false, true);

        // Nachgetragenes Modul: nie änderbar.
        Long alt = nachgetragenesModul("Alt", 6, 2.0);
        leeren();
        assertThat(service.versuche(alt)).extracting(VersuchZeile::ergebnisAenderbar).containsExactly(false);

        // Letzter Versuch ist geplant: keiner änderbar.
        Long geplant = service.modulAnlegen(profilId, "Programmieren", 6, null, null,
                Semesterlage.BEIDE, false, null).id();
        service.fehlversuchNachtragen(geplant, 1);
        service.einplanen(geplant, 1);
        leeren();
        assertThat(service.versuche(geplant)).extracting(VersuchZeile::ergebnisAenderbar)
                .containsExactly(false, false);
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
