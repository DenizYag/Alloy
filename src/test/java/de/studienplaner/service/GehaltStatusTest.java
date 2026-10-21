package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Status der Einsätze bei Gehalt (Geplant, Fertig, Krank, Ausgefallen) und seine Folgen für das Stundenkonto und die Statistik.
 * Jetzt ist Donnerstag, der 15.10.2026, 12:00 Uhr.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class GehaltStatusTest {

    private static final LocalDate SEPTEMBER_TAG = LocalDate.of(2026, 9, 7);
    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final int SOLL = 4157;

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private Long soll16() {
        return service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.FEST, new BigDecimal("16"), null, null)).id();
    }

    private Long einsatz(Long jobId, LocalDate tag, int stunden) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(8, 0).plusHours(stunden), null, false, null, null, null, null));
    }

    private Stundenkonto.Monat september(Long jobId) {
        return service.stundenkonto(jobId).monate().stream().filter(m -> m.monat().equals(SEPTEMBER)).findFirst()
                .orElseThrow();
    }

    @Test
    void einVergangenerEinsatzZaehltAlsGearbeitetAuchOhneFertig() {
        Long job = soll16();
        Long id = einsatz(job, SEPTEMBER_TAG, 6);
        assertThat(september(job).istMinuten()).isEqualTo(360); // Geplant in der Vergangenheit
        service.statusSetzen(id, SEPTEMBER_TAG, ArbeitStatus.FERTIG);
        assertThat(september(job).istMinuten()).isEqualTo(360); // Fertig ändert nichts
    }

    @Test
    void krankIstEineGutschriftUndKeinIst() {
        Long job = soll16();
        Long id = einsatz(job, SEPTEMBER_TAG, 6);
        service.statusSetzen(id, SEPTEMBER_TAG, ArbeitStatus.KRANK);
        Stundenkonto.Monat monat = september(job);
        assertThat(monat.istMinuten()).isZero();
        assertThat(monat.gutschriftMinuten()).isEqualTo(360); // volle Dauer
        assertThat(monat.saldoMinuten()).isEqualTo(360 - SOLL); // wie gearbeitet
    }

    @Test
    void ausgefallenZaehltNirgends() {
        Long job = soll16();
        Long id = einsatz(job, SEPTEMBER_TAG, 6);
        service.statusSetzen(id, SEPTEMBER_TAG, ArbeitStatus.AUSGEFALLEN);
        Stundenkonto.Monat monat = september(job);
        assertThat(monat.istMinuten()).isZero();
        assertThat(monat.gutschriftMinuten()).isZero();
    }

    @Test
    void krankInDerZukunftIstNichtErlaubt() {
        Long job = soll16();
        LocalDate morgen = LocalDate.of(2026, 10, 20);
        Long id = einsatz(job, morgen, 4);
        assertThatThrownBy(() -> service.statusSetzen(id, morgen, ArbeitStatus.KRANK))
                .hasMessage(JobService.ZUKUNFT_TERMIN);
        assertThat(service.erlaubteStatus(Verguetung.GEHALT, morgen))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.AUSGEFALLEN);
    }

    @Test
    void dieStatuswerteHaengenAnDerVerguetung() {
        LocalDate vergangen = SEPTEMBER_TAG;
        assertThat(service.erlaubteStatus(Verguetung.GEHALT, vergangen))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.KRANK, ArbeitStatus.AUSGEFALLEN);
        assertThat(service.erlaubteStatus(Verguetung.LOHN, vergangen)).containsExactly(ArbeitStatus.GEPLANT,
                ArbeitStatus.FERTIG, ArbeitStatus.ABGESCHICKT, ArbeitStatus.ERHALTEN, ArbeitStatus.AUSGEFALLEN);
        assertThat(service.erlaubteStatus(null, vergangen)).isEqualTo(service.erlaubteStatus(Verguetung.LOHN, vergangen));
        assertThat(StatusRegeln.alle(StatusRegeln.Ebene.MONAT_GEHALT))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.ERHALTEN);
    }

    @Test
    void krankGibtEsNurBeiGehalt() {
        Long lohn = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN,
                new BigDecimal("12.50"), null, LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null)).id();
        Long id = einsatz(lohn, SEPTEMBER_TAG, 2);
        assertThatThrownBy(() -> service.statusSetzen(id, SEPTEMBER_TAG, ArbeitStatus.KRANK))
                .hasMessage(StatusRegeln.KRANK_NUR_GEHALT);
    }

    @Test
    void beiIstStundenZaehltKrankNichtAlsVerdienstUndNichtAlsGeleistet() {
        Long job = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("10"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.NACH_STUNDEN, null, null, null)).id();
        einsatz(job, SEPTEMBER_TAG, 4);
        Long krank = einsatz(job, SEPTEMBER_TAG.plusDays(1), 4);
        service.statusSetzen(krank, SEPTEMBER_TAG.plusDays(1), ArbeitStatus.KRANK);
        var zeile = service.termineImMonat(profilId, SEPTEMBER, JobFilter.ALLE).stream()
                .filter(z -> z.monatsZeile()).findFirst().orElseThrow();
        assertThat(zeile.verdienst()).isEqualByComparingTo("40.00"); // nur die 4 gearbeiteten Stunden
        assertThat(service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE).minutenGeleistet()).isEqualTo(240);
    }

    @Test
    void beiGehaltLaesstSichEinEinzelnerEinsatzEinerSerieAbsagen() {
        Long job = soll16();
        Long serie = service.terminAnlegen(profilId, new TerminEingabe(job, null, null, LocalTime.of(8, 0),
                LocalTime.of(12, 0), null, true, Set.of(java.time.DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 9, 28), null));
        LocalDate montag = LocalDate.of(2026, 9, 14);

        service.einsatzLoeschen(serie, montag, JobService.Umfang.NUR_DIESER); // früher: nur "Ganze Serie"

        assertThat(service.statusAm(serie, montag)).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThat(service.statusAm(serie, LocalDate.of(2026, 9, 21))).isEqualTo(ArbeitStatus.GEPLANT);
    }
}
