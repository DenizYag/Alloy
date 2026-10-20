package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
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

/** Pflichtfelder des Job-Profils und der wirksame Beginn ("seit" ist freiwillig). Heute ist der 15.10.2026. */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class JobProfilTest {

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

    private JobEingabe ohneSeit(String name, Verguetung art) {
        boolean lohn = art == Verguetung.LOHN;
        return new JobEingabe(name, "Firma", art, lohn ? new BigDecimal("12.50") : null,
                lohn ? null : new BigDecimal("400"), null, null, Set.of(), null, null, null, null);
    }

    private void einsatz(Long jobId, LocalDate datum) {
        service.terminAnlegen(profilId, new TerminEingabe(jobId, null, datum, LocalTime.of(9, 0), LocalTime.of(11, 0),
                null, false, null, null, null, null));
    }

    // ---------- Pflichtfelder (reine Logik) ----------

    @Test
    void grundNenntNurDieFehlendenPflichtfelder() {
        assertThat(JobProfilPflicht.grund("", "", true, "")).isEqualTo("Gib zuerst Name, Arbeitgeber und Betrag ein.");
        assertThat(JobProfilPflicht.grund("Kellner", "", true, "12,50")).isEqualTo("Gib zuerst Arbeitgeber ein.");
        assertThat(JobProfilPflicht.grund("Kellner", "Bar", true, " ")).isEqualTo("Gib zuerst Betrag ein.");
        assertThat(JobProfilPflicht.grund(" ", "Bar", true, "12")).isEqualTo("Gib zuerst Name ein.");
        assertThat(JobProfilPflicht.grund("Kellner", "Bar", true, "12,50")).isNull();
        assertThat(JobProfilPflicht.grund("Kellner", "Bar", false, "12,50")).isEqualTo("Wähle zuerst die Vergütung.");
    }

    // ---------- Service ----------

    @Test
    void fehlendePflichtfelderErgebenFehler() {
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe(" ", "Firma", Verguetung.LOHN,
                new BigDecimal("12"), null, null, null, Set.of(), null, null, null, null)))
                .hasMessage("Gib einen Namen ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", null, Verguetung.LOHN,
                new BigDecimal("12"), null, null, null, Set.of(), null, null, null, null)))
                .hasMessage("Gib den Arbeitgeber ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", null, null, null, null, null,
                Set.of(), null, null, null, null))).hasMessage("Wähle die Vergütung.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN, null, null,
                null, null, Set.of(), null, null, null, null))).hasMessage("Der Betrag muss größer als 0 sein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.GEHALT, null,
                null, null, null, Set.of(), null, null, null, null)))
                .hasMessage("Das Monatsgehalt muss größer als 0 sein.");
    }

    @Test
    void anlegenOhneSeitIstMoeglich() {
        JobZeile zeile = service.jobAnlegen(profilId, ohneSeit("Kellner", Verguetung.LOHN));

        assertThat(zeile.seit()).isNull();
        assertThat(zeile.wirksamerBeginn()).isNull(); // noch kein Einsatz
    }

    @Test
    void wirksamerBeginnIstDasDatumDesErstenEinsatzes() {
        JobZeile job = service.jobAnlegen(profilId, ohneSeit("Kellner", Verguetung.LOHN));
        einsatz(job.id(), LocalDate.of(2026, 9, 14));
        einsatz(job.id(), LocalDate.of(2026, 8, 3));

        assertThat(service.jobDetail(job.id()).wirksamerBeginn()).isEqualTo(LocalDate.of(2026, 8, 3));
        JobStatistik s = service.jobStatistik(job.id());
        assertThat(s.abgeleitet()).isTrue();
        assertThat(s.seit()).isEqualTo(LocalDate.of(2026, 8, 3));
        // August, September, Oktober
        assertThat(s.monate()).isEqualTo(3);
    }

    @Test
    void angegebenesSeitHatVorrangVorDemErstenEinsatz() {
        JobZeile job = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Firma", Verguetung.LOHN,
                new BigDecimal("12"), null, LocalDate.of(2026, 6, 1), null, Set.of(), null, null, null, null));
        einsatz(job.id(), LocalDate.of(2026, 9, 14));

        assertThat(service.jobDetail(job.id()).wirksamerBeginn()).isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(service.jobStatistik(job.id()).abgeleitet()).isFalse();
    }

    @Test
    void gehaltMonateStartenAbDemWirksamenBeginn() {
        JobZeile job = service.jobAnlegen(profilId, ohneSeit("Büro", Verguetung.GEHALT));
        // Ohne Einsatz und ohne "seit" gibt es keine Gehalt-Monate.
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 10), JobFilter.ALLE)).isEmpty();

        einsatz(job.id(), LocalDate.of(2026, 9, 14));

        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 8), JobFilter.ALLE)).isEmpty();
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 9), JobFilter.ALLE))
                .anyMatch(z -> z.gehaltZeile() && z.titel().equals("Gehalt September 2026"));
        service.monatsStatusSetzen(job.id(), YearMonth.of(2026, 9), ArbeitStatus.ERHALTEN);
        assertThatThrownBy(() -> service.monatsStatusSetzen(job.id(), YearMonth.of(2026, 8), ArbeitStatus.FERTIG))
                .hasMessage("Das Job-Profil ist in diesem Monat nicht beschäftigt.");
        // Ø-Berechnung: September und Oktober, 2 Monate à 400 €
        JobStatistik s = service.jobStatistik(job.id());
        assertThat(s.monate()).isEqualTo(2);
        assertThat(s.gesamtVerdienst()).isEqualByComparingTo("800.00");
    }

    @Test
    void ohneBeginnGibtEsKeineMonate() {
        JobZeile job = service.jobAnlegen(profilId, ohneSeit("Kellner", Verguetung.LOHN));

        JobStatistik s = service.jobStatistik(job.id());

        assertThat(s.seit()).isNull();
        assertThat(s.monate()).isZero();
        assertThat(s.seitText()).isEqualTo("noch keine Einsätze");
        assertThat(ArbeitRechnung.beschaeftigtIm(null, null, YearMonth.of(2026, 10))).isFalse();
        assertThat(ArbeitRechnung.wirksamerBeginn(null, null)).isNull();
    }
}
