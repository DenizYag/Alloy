package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.JobMonatStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.JobMonatStatusRepository;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.JobService.TerminZeile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Monatszeile "Gehalt <Monat Jahr>": Status nur Geplant und Erhalten, Datum = "Erhalten am", Zeit leer, Stunden = Ist
 * bis heute, Ort aus dem Job-Profil; Altwerte Fertig und Abgeschickt bleiben gespeichert und gelten als Geplant (15.10.2026).
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class GehaltMonatsStatusTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JobMonatStatusRepository monatStatusRepository;

    private Long profilId;
    private Long jobId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        jobId = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, "Büro 2", null, null,
                Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
    }

    private void einsatz(LocalDate tag, int stunden) {
        service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(8, 0).plusHours(stunden), null, false, null, null, null, null));
    }

    private TerminZeile monatsZeile(YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream().filter(TerminZeile::gehaltZeile).findFirst()
                .orElseThrow();
    }

    @Test
    void dieMonatszeileHatDieNeuenSpalten() {
        einsatz(LocalDate.of(2026, 10, 5), 8);
        einsatz(LocalDate.of(2026, 10, 6), 4); // Krank: zählt nicht als Ist
        einsatz(LocalDate.of(2026, 10, 7), 2); // Ausgefallen: zählt nirgends
        einsatz(LocalDate.of(2026, 10, 20), 5); // Zukunft: noch nicht geleistet
        for (TerminZeile z : service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE)) {
            if (!z.gehaltZeile() && z.datum().equals(LocalDate.of(2026, 10, 6))) {
                service.statusSetzen(z.eintragId(), z.ursprung(), ArbeitStatus.KRANK);
            }
            if (!z.gehaltZeile() && z.datum().equals(LocalDate.of(2026, 10, 7))) {
                service.statusSetzen(z.eintragId(), z.ursprung(), ArbeitStatus.AUSGEFALLEN);
            }
        }
        TerminZeile zeile = monatsZeile(OKTOBER);
        assertThat(zeile.status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(zeile.erhaltenAm()).isNull(); // Datum leer bei Geplant
        assertThat(zeile.zeitText()).isEmpty();
        assertThat(zeile.stundenText()).isEqualTo("8,00 h");
        assertThat(zeile.ort()).isEqualTo("Büro 2"); // aus dem Job-Profil

        service.monatsStatusMitDatenSetzen(jobId, OKTOBER, ArbeitStatus.ERHALTEN, new StatusDaten(null, null,
                LocalDate.of(2026, 10, 12)));
        assertThat(monatsZeile(OKTOBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 12));
        // Das Menü der Monatszeile kennt nur Geplant und Erhalten
        assertThat(monatsZeile(OKTOBER).statusWerte(LocalDate.of(2026, 10, 15)))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.ERHALTEN);
    }

    @Test
    void ohneOrtImJobProfilStehtKeinOrt() {
        Long ohne = service.jobAnlegen(profilId, new JobEingabe("Ohne Ort", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.NACH_STUNDEN, null, null, null)).id();
        TerminZeile zeile = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> z.gehaltZeile() && z.jobId().equals(ohne)).findFirst().orElseThrow();
        assertThat(zeile.ort()).isNull();
    }

    @Test
    void erhaltenOhneDatumNimmtHeute() {
        service.monatsStatusSetzen(jobId, SEPTEMBER, ArbeitStatus.ERHALTEN);
        assertThat(monatsZeile(SEPTEMBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 15));
        service.monatsStatusSetzen(jobId, SEPTEMBER, ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(SEPTEMBER).erhaltenAm()).isNull();
    }

    @Test
    void alteWerteFertigUndAbgeschicktBleibenGespeichertUndGeltenAlsGeplant() {
        JobMonatStatus alt = new JobMonatStatus(jobId, SEPTEMBER, ArbeitStatus.ABGESCHICKT);
        alt.setDaten(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 30), null);
        monatStatusRepository.save(alt);

        assertThat(service.monatsStatus(jobId, SEPTEMBER)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.monatsDaten(jobId, SEPTEMBER)).isEqualTo(StatusDaten.LEER);
        assertThat(monatsZeile(SEPTEMBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
        // nichts wurde verändert oder gelöscht
        var gespeichert = monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, 2026, 9).orElseThrow();
        assertThat(gespeichert.getStatus()).isEqualTo(ArbeitStatus.ABGESCHICKT);
        assertThat(gespeichert.getAbgeschicktAm()).isEqualTo(LocalDate.of(2026, 9, 30));
        // ein vergangener, nicht erhaltener Monat gilt als offen
        MonatsStatistik statistik = service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE);
        assertThat(statistik.offen()).isEqualByComparingTo("1385.60");
        assertThat(statistik.erhalten()).isEqualByComparingTo("0.00");
    }

    @Test
    void einVergangenerNichtErhaltenerMonatIstOffenDerLaufendeNicht() {
        assertThat(service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE).offen()).isEqualByComparingTo("1385.60");
        MonatsStatistik laufend = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(laufend.offen()).isEqualByComparingTo("0.00");
        assertThat(laufend.geplant()).isEqualByComparingTo("1385.60");
        service.monatsStatusSetzen(jobId, SEPTEMBER, ArbeitStatus.ERHALTEN);
        assertThat(service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE).offen()).isEqualByComparingTo("0.00");
    }
}
