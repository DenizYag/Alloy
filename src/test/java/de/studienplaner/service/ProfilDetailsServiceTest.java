package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Persönliche Angaben, Write-Through und Wunschnote des Profils, mit fester Uhr und erfundenen Daten. */
@DataJpaTest
@Import(StudiengangService.class)
class ProfilDetailsServiceTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 4); // WiSe 26/27

    @Autowired
    private StudiengangService service;

    @Autowired
    private StudiengangRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private Studiengang profil(int aktuell, Semesterlage lage) {
        return service.profilAnlegen("Beispielkunde", Abschluss.BACHELOR, aktuell, 180, 6, 0, 4, lage);
    }

    private Studiengang neuGeladen(Long id) {
        entityManager.flush();
        entityManager.clear();
        return repository.findById(id).orElseThrow();
    }

    @Test
    void altesProfilBleibtUnveraendert() {
        Long id = profil(3, Semesterlage.SOMMER).getId();

        service.alleProfile(HEUTE);

        Studiengang s = neuGeladen(id);
        assertThat(s.getAktuellesSemester()).isEqualTo(3);
        assertThat(s.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
        assertThat(s.getHochschule()).isNull();
        assertThat(s.getStudienbeginn()).isNull();
        assertThat(s.getAngerechneteFachsemester()).isNull();
        assertThat(s.getWunschNote()).isNull();
        assertThat(s.getAvatarFarbe()).isNull();
        assertThat(service.wunschNote(id)).isNull();
    }

    @Test
    void profilMitBeginnBekommtFachsemesterUndLageAusHeute() {
        Long ungerade = profil(1, Semesterlage.SOMMER).getId();
        service.profilDetailsSetzen(ungerade, "Hochschule Beispiel", "2024W", 2, null, 3, HEUTE);
        Long gerade = profil(1, Semesterlage.WINTER).getId();
        service.profilDetailsSetzen(gerade, null, "2025S", null, null, null, HEUTE);

        Studiengang a = neuGeladen(ungerade);
        assertThat(a.getAktuellesSemester()).isEqualTo(7); // 5 Halbjahre seit Beginn plus 2 angerechnet
        assertThat(a.getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER); // 7 ist ungerade: wie heute (Winter)
        assertThat(a.getHochschule()).isEqualTo("Hochschule Beispiel");
        assertThat(a.getAvatarFarbe()).isEqualTo(3);
        Studiengang b = neuGeladen(gerade);
        assertThat(b.getAktuellesSemester()).isEqualTo(4);
        assertThat(b.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER); // 4 ist gerade: andere als heute
    }

    @Test
    void beimLadenRuecktDasSemesterMitDemKalenderWeiter() {
        Long id = profil(1, Semesterlage.WINTER).getId();
        service.profilDetailsSetzen(id, null, "2024W", 2, null, null, HEUTE);
        assertThat(neuGeladen(id).getAktuellesSemester()).isEqualTo(7);

        service.alleProfile(LocalDate.of(2027, 4, 1)); // SoSe 27: ein Halbjahr später

        Studiengang s = neuGeladen(id);
        assertThat(s.getAktuellesSemester()).isEqualTo(8);
        assertThat(s.getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER); // 8 gerade, heute Sommer: das erste war Winter
    }

    @Test
    void beginnInDerZukunftWirdWieLeerBehandeltUndTrotzdemGespeichert() {
        Long id = profil(3, Semesterlage.SOMMER).getId();

        service.profilDetailsSetzen(id, null, "2027S", 1, null, null, HEUTE);
        service.alleProfile(HEUTE);

        Studiengang s = neuGeladen(id);
        assertThat(s.getStudienbeginn()).isEqualTo("2027S");
        assertThat(s.getAktuellesSemester()).isEqualTo(3);
        assertThat(s.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER);
    }

    @Test
    void wunschNoteNurAufEinerStufe() {
        Long id = profil(1, Semesterlage.WINTER).getId();

        service.profilDetailsSetzen(id, null, null, null, new BigDecimal("1.7"), null, HEUTE);
        assertThat(service.wunschNote(id)).isEqualByComparingTo("1.7");
        service.profilDetailsSetzen(id, null, null, null, new BigDecimal("4.0"), null, HEUTE);
        assertThat(service.wunschNote(id)).isEqualByComparingTo("4.0");

        assertThatThrownBy(() -> service.profilDetailsSetzen(id, null, null, null, new BigDecimal("1.5"), null, HEUTE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Notenstufen");
        assertThatThrownBy(() -> service.profilDetailsSetzen(id, null, null, null, new BigDecimal("0.7"), null, HEUTE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.wunschNote(id)).isEqualByComparingTo("4.0"); // nichts geändert
    }

    @Test
    void wunschNoteLiefertNullBeiLeerOderGespeicherterNichtStufe() {
        Studiengang s = profil(1, Semesterlage.WINTER);
        assertThat(service.wunschNote(s.getId())).isNull();

        s.setWunschNote(new BigDecimal("1.5")); // von Hand in die Datenbank geraten
        repository.save(s);
        assertThat(service.wunschNote(s.getId())).isNull();
    }

    @Test
    void ungueltigeAngabenAendernNichts() {
        Long id = profil(1, Semesterlage.WINTER).getId();
        service.profilDetailsSetzen(id, "Alt", "2024W", 1, null, 2, HEUTE);

        assertThatThrownBy(() -> service.profilDetailsSetzen(id, "x".repeat(101), null, null, null, null, HEUTE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100");
        assertThatThrownBy(() -> service.profilDetailsSetzen(id, null, "abc", null, null, null, HEUTE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Studienbeginn");
        assertThatThrownBy(() -> service.profilDetailsSetzen(id, null, null, -1, null, null, HEUTE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.profilDetailsSetzen(id, null, null, null, null, 6, HEUTE))
                .isInstanceOf(IllegalArgumentException.class);

        Studiengang s = neuGeladen(id);
        assertThat(s.getHochschule()).isEqualTo("Alt");
        assertThat(s.getStudienbeginn()).isEqualTo("2024W");
        assertThat(s.getAvatarFarbe()).isEqualTo(2);
    }

    @Test
    void leereHochschuleWirdNull() {
        Long id = profil(1, Semesterlage.WINTER).getId();
        service.profilDetailsSetzen(id, "  Beispiel-Hochschule ", null, null, null, null, HEUTE);
        assertThat(neuGeladen(id).getHochschule()).isEqualTo("Beispiel-Hochschule");

        service.profilDetailsSetzen(id, "   ", null, null, null, null, HEUTE);
        assertThat(neuGeladen(id).getHochschule()).isNull();
    }

    @Test
    void zuruecksetzenLeertDenBeginnUndUebernimmtDasSemester() {
        Long id = profil(1, Semesterlage.WINTER).getId();
        service.profilDetailsSetzen(id, null, "2024W", 2, null, null, HEUTE);

        service.studienbeginnZuruecksetzen(id, 2, HEUTE);
        service.alleProfile(HEUTE); // kein Write-Through mehr

        Studiengang s = neuGeladen(id);
        assertThat(s.getStudienbeginn()).isNull();
        assertThat(s.getAktuellesSemester()).isEqualTo(2);
        assertThat(s.getErsteSemesterLage()).isEqualTo(Semesterlage.SOMMER); // 2 gerade, heute Winter
        assertThat(s.getAngerechneteFachsemester()).isEqualTo(2);
        assertThatThrownBy(() -> service.studienbeginnZuruecksetzen(id, 0, HEUTE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void profilAnlegenMitEingabeSpeichertDieNeuenFelder() {
        ProfilEingabe e = new ProfilEingabe("Beispielkunde", Abschluss.MASTER, 1, 120, 4, 0, 4, Semesterlage.WINTER, "Beispiel",
                "Hochschule Beispiel", "2026W", null, new BigDecimal("2.0"), 1);

        Studiengang s = neuGeladen(service.profilAnlegen(e).getId());

        assertThat(s.getHochschule()).isEqualTo("Hochschule Beispiel");
        assertThat(s.getAktuellesSemester()).isEqualTo(1); // Beginn 2026W, heute WiSe 26/27
        assertThat(s.getWunschNote()).isEqualByComparingTo("2.0");
        assertThat(s.getAvatarFarbe()).isEqualTo(1);
    }

    @Test
    void profilAnlegenMitUngueltigerWunschnoteLegtNichtsAn() {
        int vorher = repository.findAll().size();
        ProfilEingabe e = new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null,
                null, null, null, new BigDecimal("1.5"), null);

        assertThatThrownBy(() -> service.profilAnlegen(e)).isInstanceOf(IllegalArgumentException.class);

        assertThat(repository.findAll()).hasSize(vorher);
    }

    @Test
    void eingabeOhneNeueFelderHatKeineDetails() {
        ProfilEingabe e = new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);
        assertThat(e.hatDetails()).isFalse();
        Studiengang s = service.profilAnlegen(e);
        assertThat(s.getStudienbeginn()).isNull();
    }

    @Test
    void alleProfileBleibenSortiertUndVollstaendig() {
        profil(1, Semesterlage.WINTER);
        List<Studiengang> alle = service.alleProfile(HEUTE);
        assertThat(alle).isNotEmpty();
    }

    @Test
    void einPflichtNameWirdBeimAnlegenUndAendernVerlangtNurWennDasFormularEsFordert() {
        for (String leer : new String[] {null, "", "   "}) {
            ProfilEingabe mit = new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, leer,
                    null, null, null, null, null, true);
            assertThatThrownBy(() -> service.profilAnlegen(mit)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(ProfilText.NAME_PFLICHT);
        }
        assertThat(service.alleProfile()).extracting(Studiengang::getName).doesNotContain("Beispielkunde");

        // ohne Pflicht (Import, Entwürfe, bisherige Aufrufe) bleibt der Name optional
        ProfilEingabe ohne = new ProfilEingabe("Beispielkunde", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null);
        Studiengang s = service.profilAnlegen(ohne);
        assertThat(s.getNutzerName()).isNull();

        // ein bestehendes Profil ohne Namen wird nur beim Speichern geprüft und dabei nicht beschädigt
        ProfilEingabe aendernLeer = new ProfilEingabe("Beispielkunde Neu", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, " ",
                null, null, null, null, null, true);
        assertThatThrownBy(() -> service.profilAendern(s.getId(), aendernLeer)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilText.NAME_PFLICHT);
        assertThat(neuGeladen(s.getId()).getName()).isEqualTo("Beispielkunde");

        ProfilEingabe aendernGut = new ProfilEingabe("Beispielkunde Neu", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER,
                " Beispielname ", null, null, null, null, null, true);
        service.profilAendern(s.getId(), aendernGut);
        assertThat(neuGeladen(s.getId()).getNutzerName()).isEqualTo("Beispielname");
    }
}
