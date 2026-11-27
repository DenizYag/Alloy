package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.service.JobService.NeueTaetigkeit;
import de.studienplaner.service.JobService.TerminEingabe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * "Neues Job-Profil plus Einsatz" läuft in einer Transaktion: Schlägt der Einsatz fehl, gibt es auch die Job-Profil nicht.
 * Der Test läuft ohne die übliche Test-Transaktion (jeder Service-Aufruf ist eine echte Transaktion mit Rollback) und
 * räumt sein Profil selbst wieder weg.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class EinsatzTransaktionTest {

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JobRepository jobRepository;
    @Autowired
    private KalendereintragRepository eintragRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Transaktionstest", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    @AfterEach
    void aufraeumen() {
        studiengangService.profilLoeschen(profilId);
    }

    @Test
    void schlaegtDerEinsatzFehlGibtEsAuchDieNeueTaetigkeitNicht() {
        // Das Ende ist gleich dem Beginn (P7: davor wäre eine Nachtschicht): Die Job-Profil ist gültig, der Einsatz nicht.
        TerminEingabe fehlerhaft = new TerminEingabe(null, null, LocalDate.of(2026, 10, 12), LocalTime.of(10, 0),
                LocalTime.of(10, 0), null, false, null, null, null, null);

        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, fehlerhaft, new NeueTaetigkeit("Nachhilfe",
                Verguetung.LOHN, new BigDecimal("20.00"), null, LocalDate.of(2026, 3, 1), "Firma")))
                .hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);

        assertThat(jobRepository.findByStudiengangId(profilId)).isEmpty();
        assertThat(eintragRepository.findByStudiengangIdAndArt(profilId, KalenderArt.ARBEIT)).isEmpty();
    }

    @Test
    void gelingtAllesGibtEsBeides() {
        TerminEingabe gueltig = new TerminEingabe(null, null, LocalDate.of(2026, 10, 12), LocalTime.of(10, 0),
                LocalTime.of(12, 0), null, false, null, null, null, null);

        service.einsatzAnlegen(profilId, gueltig, new NeueTaetigkeit("Nachhilfe", Verguetung.LOHN,
                new BigDecimal("20.00"), null, LocalDate.of(2026, 3, 1), "Firma"));

        assertThat(jobRepository.findByStudiengangId(profilId)).hasSize(1);
        assertThat(eintragRepository.findByStudiengangIdAndArt(profilId, KalenderArt.ARBEIT)).hasSize(1);
    }
}
