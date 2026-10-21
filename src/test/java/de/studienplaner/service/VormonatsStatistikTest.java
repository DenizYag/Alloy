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

/** Der Block "Aus früheren Monaten": Jeder Statuswechsel ändert sofort eine Zahl, "Gesamt" bleibt unberührt (15.10.2026). */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class VormonatsStatistikTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final LocalDate TAG = LocalDate.of(2026, 9, 10);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private Long einsatzId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        Long job = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("10"), null,
                LocalDate.of(2026, 9, 1), null, Set.of(), null, null, null, null)).id();
        einsatzId = service.terminAnlegen(profilId, new TerminEingabe(job, null, TAG, LocalTime.of(8, 0),
                LocalTime.of(12, 0), null, false, null, null, null, null)); // 4 h = 40 €
    }

    private MonatsStatistik.Fruehere block() {
        return service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).fruehere();
    }

    @Test
    void jederStatuswechselVerschiebtSofortEineZahl() {
        assertThat(block().nichtFertig()).isEqualByComparingTo("40.00");
        assertThat(block().offen()).isEqualByComparingTo("40.00");

        service.statusSetzen(einsatzId, TAG, ArbeitStatus.FERTIG);
        assertThat(block().nichtFertig()).isEqualByComparingTo("0.00");
        assertThat(block().fertig()).isEqualByComparingTo("40.00");

        service.statusSetzen(einsatzId, TAG, ArbeitStatus.ABGESCHICKT);
        assertThat(block().fertig()).isEqualByComparingTo("0.00");
        assertThat(block().abgeschickt()).isEqualByComparingTo("40.00");
        assertThat(block().offen()).isEqualByComparingTo("40.00");

        // Erhalten (heute = im gewählten Monat): nicht mehr offen, aber "erhalten in diesem Monat"
        service.statusSetzen(einsatzId, TAG, ArbeitStatus.ERHALTEN);
        assertThat(block().offen()).isEqualByComparingTo("0.00");
        assertThat(block().erhalten()).isEqualByComparingTo("40.00");
    }

    @Test
    void gesamtFuerDenMonatBleibtUnveraendert() {
        MonatsStatistik vorher = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        service.statusSetzen(einsatzId, TAG, ArbeitStatus.ERHALTEN);
        MonatsStatistik nachher = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(nachher.gesamt()).isEqualByComparingTo(vorher.gesamt());
        assertThat(nachher.erhalten()).isEqualByComparingTo(vorher.erhalten());
    }

    @Test
    void erhaltenInEinemAnderenMonatZaehltNichtImOktober() {
        service.statusSetzen(einsatzId, TAG, ArbeitStatus.ERHALTEN);
        uhr.setzen("2026-11-03T12:00:00Z"); // "Erhalten am" (15.10.) liegt im Oktober, der November zählt nichts
        assertThat(service.monatsStatistik(profilId, YearMonth.of(2026, 11), JobFilter.ALLE).fruehere().erhalten())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void gehaltEinesVergangenenMonatsIstOffenBisErErhaltenIst() {
        Long gehalt = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 9, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
        assertThat(block().gehaltOffen()).isEqualByComparingTo("1385.60"); // September nicht erhalten
        service.monatsStatusSetzen(gehalt, YearMonth.of(2026, 9), ArbeitStatus.ERHALTEN); // heute = im Oktober
        assertThat(block().gehaltOffen()).isEqualByComparingTo("0.00");
        assertThat(block().erhalten()).isEqualByComparingTo("1385.60");
    }
}
