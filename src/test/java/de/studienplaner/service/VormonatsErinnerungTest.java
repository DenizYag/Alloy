package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Erinnerung (WARNUNG auf die Status-Zelle) bei offenen Lohn-Einsätzen aus Vormonaten (Heute: 15.10.2026). */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class VormonatsErinnerungTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private Long jobId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        jobId = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("12.50"), null,
                LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null)).id();
    }

    private Long einsatz(LocalDate tag) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0), LocalTime.of(12, 0),
                null, false, null, null, null, null));
    }

    private TerminZeile vormonatsZeile(Long id) {
        return service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> z.eintragId().equals(id)).findFirst().orElseThrow();
    }

    private List<String> statusWarnungen(TerminZeile zeile) {
        return zeile.warnungen().stream().filter(w -> w.feld() == WarnFeld.STATUS).map(Warnung::text).toList();
    }

    @Test
    void jederOffeneStatusBekommtSeinenSatzAufDieStatusZelle() {
        Long geplant = einsatz(LocalDate.of(2026, 9, 3));
        Long fertig = einsatz(LocalDate.of(2026, 9, 4));
        Long abgeschickt = einsatz(LocalDate.of(2026, 9, 5));
        Long erhalten = einsatz(LocalDate.of(2026, 9, 6));
        service.statusSetzen(fertig, LocalDate.of(2026, 9, 4), ArbeitStatus.FERTIG);
        service.statusSetzen(abgeschickt, LocalDate.of(2026, 9, 5), ArbeitStatus.ABGESCHICKT);
        service.statusSetzen(erhalten, LocalDate.of(2026, 9, 6), ArbeitStatus.ERHALTEN);

        assertThat(statusWarnungen(vormonatsZeile(geplant))).containsExactly("Noch nicht als fertig markiert.");
        assertThat(statusWarnungen(vormonatsZeile(fertig))).containsExactly("Noch nicht abgeschickt.");
        assertThat(statusWarnungen(vormonatsZeile(abgeschickt)))
                .containsExactly("Noch nicht erhalten, seit 0 Tagen abgeschickt.");
        // erhaltene Einsätze sind nicht offen und stehen nicht in der Vormonatsgruppe
        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE))
                .noneMatch(z -> z.eintragId().equals(erhalten));
    }

    @Test
    void dieErinnerungGiltNurFuerVormonateNichtFuerDenGewaehltenMonat() {
        Long laufend = einsatz(LocalDate.of(2026, 10, 2)); // vergangen, aber im gewählten Monat
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> laufend.equals(z.eintragId())).findFirst().orElseThrow().warnungen())
                .noneMatch(w -> w.feld() == WarnFeld.STATUS);
    }
}
