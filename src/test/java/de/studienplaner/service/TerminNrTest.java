package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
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
 * Testet den 1. und 2. Prüfungstermin je Modul und Semester (Versuch.terminNr).
 * Profil: 1. Fachsemester WiSe, 4 erlaubte Versuche, aktuelles Semester 1.
 */
@DataJpaTest
@Import({ModulService.class, KlausurService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class})
class TerminNrTest {

    /** Der Semestername in den Meldungen (SemesterName: Nummer, aktuelles Semester des Profils, heute). */
    private static String sem(int nummer, int aktuell) {
        return SemesterName.name(nummer, aktuell, java.time.LocalDate.now());
    }


    @Autowired
    private ModulService service;

    @Autowired
    private KlausurService klausurService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;
    private Long modulId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        modulId = service.modulAnlegen(profilId, "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    /** Schreibt alles in die Datenbank, damit neue Versuche eine Id haben. */
    private List<VersuchZeile> versuche() {
        entityManager.flush();
        return service.versuche(modulId);
    }

    private Long versuchId(int semester, int termin) {
        return versuche().stream()
                .filter(v -> v.semester() != null && v.semester() == semester && v.terminNr() == termin)
                .findFirst().orElseThrow().id();
    }

    private VersuchZeile zeile(int semester, int termin) {
        Long id = versuchId(semester, termin);
        return versuche().stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
    }

    /** Semester 3: 1. Termin nicht bestanden, 2. Termin geplant. */
    private void ersterDurchgefallenZweiterGeplant() {
        service.einplanen(modulId, 3, 1);
        service.fehlversuchEintragen(versuchId(3, 1), null);
        service.einplanen(modulId, 3, 2);
    }

    /** Semester 3: 1. und 2. Termin beide GEPLANT (1. Termin wird auf Geplant zurückgesetzt). */
    private void beideGeplant() {
        ersterDurchgefallenZweiterGeplant();
        service.ergebnisZuruecksetzen(versuchId(3, 1), null);
    }

    // ---------- freieTermine ----------

    @Test
    void freieTermineOhneVersuchBeide() {
        assertThat(service.freieTermine(modulId, 3)).containsExactly(1, 2);
    }

    @Test
    void freieTermineNachNichtBestandenemErstenNurDerZweite() {
        service.einplanen(modulId, 3, 1);
        service.fehlversuchEintragen(versuchId(3, 1), null);
        assertThat(service.freieTermine(modulId, 3)).containsExactly(2);
    }

    @Test
    void freieTermineBeiGeplantemErstenDerZweite() {
        service.einplanen(modulId, 3, 1);
        assertThat(service.freieTermine(modulId, 3)).containsExactly(2);
    }

    @Test
    void freieTermineBeiBestandenemErstenNichts() {
        service.einplanen(modulId, 3, 1);
        service.bestandenEintragen(versuchId(3, 1), 2.0, null);
        assertThat(service.freieTermine(modulId, 3)).isEmpty();
        // Das bestandene Modul lässt gar keinen weiteren Versuch mehr zu.
        assertThatThrownBy(() -> service.einplanen(modulId, 3, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void freieTermineNurZweiterTerminGeplantErlaubtDenErsten() {
        service.einplanen(modulId, 3, 2);
        assertThat(service.freieTermine(modulId, 3)).containsExactly(1);
        assertThat(service.einplanbareTermine(modulId, 3)).containsExactly(1);
    }

    @Test
    void freieTermineNurZweiterTerminMitErgebnisNichts() {
        service.einplanen(modulId, 3, 2);
        service.fehlversuchEintragen(versuchId(3, 2), null);
        assertThat(service.freieTermine(modulId, 3)).isEmpty();
    }

    @Test
    void freieTermineBeideVorhandenNichts() {
        ersterDurchgefallenZweiterGeplant();
        assertThat(service.freieTermine(modulId, 3)).isEmpty();
    }

    // ---------- Einplanen ----------

    @Test
    void zweiterTerminOhneErstenKlapptDannKannDerErsteNachgetragenWerden() {
        service.einplanen(modulId, 3, 2);
        assertThatThrownBy(() -> service.einplanen(modulId, 3, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Für " + sem(3, 1) + " ist schon der 2. Termin eingetragen. "
                        + "Es kann kein weiterer Versuch hinzukommen.");
        service.einplanen(modulId, 3, 1);
        assertThat(service.freieTermine(modulId, 3)).isEmpty();
    }

    @Test
    void ersterTerminNachLoeschenWiederEinplanbar() {
        beideGeplant();
        service.versuchLoeschen(versuchId(3, 1));
        assertThat(service.einplanbareTermine(modulId, 3)).containsExactly(1);
        service.einplanen(modulId, 3, 1);
        assertThat(versuche()).extracting(VersuchZeile::terminNr).containsExactly(1, 2);
    }

    @Test
    void zweiterTerminNachFehlversuchImErstenKlappt() {
        service.einplanen(modulId, 3, 1);
        service.fehlversuchEintragen(versuchId(3, 1), null);
        service.einplanen(modulId, 3, 2);
        assertThat(zeile(3, 2).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
    }

    @Test
    void zweiterTerminDarfImVorausBeiGeplantemErstenEingeplantWerden() {
        // Fehler vorher: Bei geplantem 1. Termin war die Semesterliste leer und der 2. Termin gesperrt.
        service.einplanen(modulId, 3, 1);
        assertThat(service.einplanbareSemester(modulId)).contains(3);
        assertThat(service.einplanbareTermine(modulId, 3)).containsExactly(2);
        service.einplanen(modulId, 3, 2);
        assertThat(versuche()).extracting(VersuchZeile::terminNr).containsExactly(1, 2);
        assertThat(service.einplanbareSemester(modulId)).doesNotContain(3);
    }

    @Test
    void erstenTerminNachErgebnisImZweitenNichtMehrMoeglich() {
        service.einplanen(modulId, 3, 2);
        service.fehlversuchEintragen(versuchId(3, 2), null);
        assertThatThrownBy(() -> service.einplanen(modulId, 3, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Für " + sem(3, 1) + " ist der 2. Termin schon abgeschlossen. "
                        + "Ein 1. Termin kann nicht mehr hinzukommen.");
        assertThat(service.einplanbareTermine(modulId, 3)).isEmpty();
    }

    @Test
    void versuchNummerOrdnetSichNachEinfuegenDesErstenNeu() {
        service.einplanen(modulId, 3, 2);
        assertThat(versuche()).extracting(VersuchZeile::terminNr).containsExactly(2);
        service.einplanen(modulId, 3, 1);
        // Der neue 1. Termin ist jetzt Versuch 1, der 2. Termin Versuch 2.
        assertThat(versuche()).extracting(VersuchZeile::terminNr).containsExactly(1, 2);
        assertThat(service.versucheImSemester(profilId, 3)).extracting(PlanerZeile::versuchText)
                .containsExactly("1 von 4", "2 von 4");
    }

    @Test
    void modulMitGeplantemErstenTerminSteheImModulDropdownDesSemesters() {
        service.einplanen(modulId, 3, 1);
        assertThat(service.einplanbareModule(profilId, 3)).extracting(ModulZeile::id).contains(modulId);
        assertThat(service.einplanbareTermine(modulId, 3)).containsExactly(2);
        service.einplanen(modulId, 3, 2);
        assertThat(service.einplanbareModule(profilId, 3)).extracting(ModulZeile::id).doesNotContain(modulId);
    }

    @Test
    void zweiterTerminZaehltAlsEigenerVersuch() {
        service.fehlversuchNachtragen(modulId, 1, 1, null);
        service.fehlversuchNachtragen(modulId, 1, 2, null);
        service.fehlversuchNachtragen(modulId, 2, 1, null);
        service.einplanen(modulId, 5, 1); // der 4. Versuch
        assertThatThrownBy(() -> service.einplanen(modulId, 5, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Es sind nur noch 1 Versuche möglich, davon sind 1 schon eingeplant.");
    }

    @Test
    void beideTermineBelegtMeldung() {
        ersterDurchgefallenZweiterGeplant();
        assertThatThrownBy(() -> service.einplanen(modulId, 3, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Für " + sem(3, 1) + " sind beide Termine belegt.");
    }

    // ---------- Ergebnis-Folgen ----------

    @Test
    void bestandenImErstenTerminLoeschtGeplantenZweiten() {
        beideGeplant();
        // Die Vorschau nennt den 2. Termin als zu löschenden Versuch.
        assertThat(service.ergebnisFolgen(versuchId(3, 1), true).geloeschteVersuche())
                .extracting(VersuchZeile::terminNr).containsExactly(2);
        service.bestandenEintragen(versuchId(3, 1), 1.7, null);
        assertThat(versuche()).hasSize(1);
        assertThat(versuche().get(0).ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
    }

    @Test
    void ergebnisImZweitenTerminSetztGeplantenErstenAufNichtBestanden() {
        beideGeplant();
        service.fehlversuchEintragen(versuchId(3, 2), null);
        VersuchZeile erster = zeile(3, 1);
        assertThat(erster.ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        assertThat(erster.aenderungsvermerk()).isEqualTo("Automatisch auf 'Nicht bestanden' gesetzt, "
                + "weil für " + sem(3, 1) + " (2. Termin) ein Ergebnis eingetragen wurde.");
    }

    @Test
    void versuchNummerFolgtSemesterUndTermin() {
        service.einplanen(modulId, 4, 1);
        ersterDurchgefallenZweiterGeplant();
        // Reihenfolge: (3,1), (3,2), (4,1)
        assertThat(versuche()).extracting(VersuchZeile::semester).containsExactly(3, 3, 4);
        assertThat(versuche()).extracting(VersuchZeile::terminNr).containsExactly(1, 2, 1);
        // Der Planer zählt die Nummer genauso: Versuch 2 von 4.
        assertThat(service.versucheImSemester(profilId, 3)).extracting(PlanerZeile::versuchText)
                .containsExactly("1 von 4", "2 von 4");
    }

    // ---------- Termin ändern, verschieben, zählen ----------

    @Test
    void versuchTerminAendern() {
        service.einplanen(modulId, 3, 1);
        service.versuchTerminAendern(versuchId(3, 1), 2);
        assertThat(zeile(3, 2).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(zeile(3, 2).aenderungsvermerk()).isEqualTo("Termin von 1. auf 2. Termin geändert.");
    }

    @Test
    void versuchTerminAendernMitBelegtemZieltermin() {
        ersterDurchgefallenZweiterGeplant();
        Long erster = versuchId(3, 1);
        assertThatThrownBy(() -> service.versuchTerminAendern(erster, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("In " + sem(3, 1) + " gibt es für dieses Modul schon einen 2. Termin.");
    }

    @Test
    void planungVerschiebenRespektiertFreieTermineImZielsemester() {
        service.einplanen(modulId, 4, 1);
        service.einplanen(modulId, 3, 1);
        assertThatThrownBy(() -> service.planungVerschieben(modulId, 3, 4, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Das Modul ist in diesem Semester schon eingeplant.");
        // In ein freies Semester als 2. Termin ist erlaubt; ebenso als 2. Termin hinter einen geplanten 1.
        service.planungVerschieben(modulId, 3, 4, 2);
        assertThat(zeile(4, 2).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
    }

    @Test
    void erlaubteVersucheZaehlenErstenUndZweitenTerminEinzeln() {
        service.fehlversuchNachtragen(modulId, 1, 1, null);
        service.fehlversuchNachtragen(modulId, 1, 2, null);
        service.fehlversuchNachtragen(modulId, 3, 1, null);
        service.fehlversuchNachtragen(modulId, 3, 2, null);
        assertThat(versuche()).hasSize(4);
        assertThatThrownBy(() -> service.fehlversuchNachtragen(modulId, 5, 1, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.einplanen(modulId, 5, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- Klausurübersicht ----------

    @Test
    void klausurUebersichtZeigtBeideTermineAlsEigeneZeilen() {
        beideGeplant();
        studiengangService.aktuellesSemesterSetzen(profilId, 3);
        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(2);
        assertThat(zeilen).extracting(KlausurZeile::terminNr).containsExactlyInAnyOrder(1, 2);
        assertThat(zeilen).allMatch(z -> z.warnungen().stream().noneMatch(w -> w.startsWith("Das Modul ist auch")));
    }

    @Test
    void klausurUebersichtMitErstemTerminNichtBestandenIstZweiterRelevant() {
        ersterDurchgefallenZweiterGeplant();
        studiengangService.aktuellesSemesterSetzen(profilId, 3);
        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(profilId, false);
        assertThat(zeilen).hasSize(1);
        assertThat(zeilen.get(0).terminNr()).isEqualTo(2);
    }

    @Test
    void warnungenNennenDenTerminNurBeiZweitem() {
        beideGeplant();
        // 1. Termin soll bestanden sein, der 2. ist dann überflüssig: Warnung 6 nennt den 1. Termin ohne Zusatz.
        service.ergebnisAendern(versuchId(3, 1), Versuchsergebnis.BESTANDEN, 2.0);
        assertThat(versuche()).hasSize(1); // der geplante 2. Termin wurde gelöscht
        beideGeplantNeu();
        service.fehlversuchEintragen(versuchId(3, 2), null);
        service.ergebnisZuruecksetzen(versuchId(3, 1), null);
        assertThat(zeile(3, 1).warnungen()).anyMatch(w -> w.startsWith("Dieser Versuch ist noch geplant, "
                + "aber für " + SemesterName.name(3, 1, java.time.LocalDate.now()) + ", 2. Termin gibt es schon ein Ergebnis."));
    }

    private void beideGeplantNeu() {
        service.versuchLoeschen(versuchId(3, 1));
        service.einplanen(modulId, 3, 1);
        service.fehlversuchEintragen(versuchId(3, 1), null);
        service.einplanen(modulId, 3, 2);
    }
}
