package de.studienplaner.model;

import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prüft, wie Versuche gespeichert, geladen und mitgelöscht werden (Schritt B1).
 * Ein eigenes VersuchRepository gibt es noch nicht; zum Zählen nutzen wir JPQL.
 */
@DataJpaTest
class VersuchPersistenzTest {

    @Autowired
    private StudiengangRepository studiengangRepository;

    @Autowired
    private ModulRepository modulRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long studiengangId;
    private Long modulId;

    @BeforeEach
    void vorbereiten() {
        // Profil mit einem Modul und zwei Versuchen, absichtlich "falsch herum" angelegt.
        Studiengang studiengang = new Studiengang("Informatik", 180, 6);
        Modul modul = new Modul("Mathe 1", 8, 1);
        studiengang.addModul(modul);

        modul.addVersuch(new Versuch(3)); // geplant in S3
        Versuch erster = new Versuch(1);
        erster.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        modul.addVersuch(erster);

        // cascade: Studiengang -> Modul -> Versuch wird in einem Rutsch gespeichert.
        studiengangRepository.save(studiengang);
        studiengangId = studiengang.getId();
        modulId = modul.getId();
        leeren();
    }

    /** Schreibt alles in die DB und leert den Zwischenspeicher. */
    private void leeren() {
        entityManager.flush();
        entityManager.clear();
    }

    /** Zählt alle Versuche in der Datenbank. */
    private long anzahlVersuche() {
        return entityManager.getEntityManager()
                .createQuery("select count(v) from Versuch v", Long.class)
                .getSingleResult();
    }

    private Modul modulLaden() {
        return modulRepository.findById(modulId).orElseThrow();
    }

    @Test
    void neuerVersuchIstGeplantOhneNote() {
        Versuch versuch = new Versuch(2);

        assertThat(versuch.getErgebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(versuch.getNote()).isNull();
    }

    @Test
    void versucheWerdenGespeichertUndNachSemesterSortiertGeladen() {
        List<Versuch> versuche = modulLaden().getVersuche();

        // @OrderBy sortiert nach Semester, obwohl S3 zuerst angelegt wurde.
        assertThat(versuche).extracting(Versuch::getSemester).containsExactly(1, 3);
        assertThat(versuche).extracting(Versuch::getErgebnis)
                .containsExactly(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);
        // Rückverweis zeigt auf das richtige Modul.
        assertThat(versuche.get(0).getModul().getId()).isEqualTo(modulId);
    }

    @Test
    void versuchOhneSemesterWirdGespeichertUndStehtVorne() {
        // Nachgetragener Fehlversuch von vor der App: Semester unbekannt (null).
        Versuch nachgetragen = new Versuch(null);
        nachgetragen.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
        modulLaden().addVersuch(nachgetragen);
        leeren();

        List<Versuch> versuche = modulLaden().getVersuche();
        // Reihenfolge: ohne Semester zuerst, dann S1, dann S3.
        assertThat(versuche).extracting(Versuch::getSemester).containsExactly(null, 1, 3);
    }

    @Test
    void bestandenerVersuchSpeichertNote() {
        Modul modul = modulLaden();
        Versuch geplant = modul.getVersuche().get(1);
        geplant.setErgebnis(Versuchsergebnis.BESTANDEN);
        geplant.setNote(2.3);
        leeren();

        Versuch geladen = modulLaden().getVersuche().get(1);
        assertThat(geladen.getErgebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(geladen.getNote()).isEqualTo(2.3);
    }

    @Test
    void versuchEntfernenLoeschtNurDiesenVersuch() {
        Modul modul = modulLaden();
        // Den geplanten Versuch (S3) "rausnehmen".
        modul.removeVersuch(modul.getVersuche().get(1));
        leeren();

        assertThat(anzahlVersuche()).isEqualTo(1);
        // Das Modul und der alte Fehlversuch bleiben.
        assertThat(modulLaden().getVersuche()).extracting(Versuch::getSemester).containsExactly(1);
    }

    @Test
    void modulLoeschenLoeschtSeineVersuche() {
        Studiengang studiengang = studiengangRepository.findById(studiengangId).orElseThrow();
        studiengang.removeModul(modulLaden());
        leeren();

        assertThat(modulRepository.findById(modulId)).isEmpty();
        assertThat(anzahlVersuche()).isZero();
    }

    @Test
    void profilLoeschenLoeschtModuleUndVersuche() {
        studiengangRepository.deleteById(studiengangId);
        leeren();

        assertThat(modulRepository.findById(modulId)).isEmpty();
        assertThat(anzahlVersuche()).isZero();
    }
}
