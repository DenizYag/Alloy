package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** P7: Ein Einsatz mit Ende vor dem Beginn endet am Folgetag (nur Arbeit). Jetzt ist der 15.10.2026, 12:00 Uhr. */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class NachtschichtTest {

    private static final LocalDate FREITAG = LocalDate.of(2026, 10, 30);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private Long jobId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        jobId = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Firma", Verguetung.LOHN, new BigDecimal("13.00"),
                null, LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null)).id();
    }

    private Long einsatz(LocalDate tag, LocalTime von, LocalTime bis) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, von, bis, null, false, null, null, null, null));
    }

    @Test
    void nachtschichtZaehltAchtStundenAmStarttag() {
        einsatz(FREITAG, LocalTime.of(22, 0), LocalTime.of(6, 0));
        TerminZeile zeile = service.termineImMonat(profilId, YearMonth.of(2026, 10), JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile()).findFirst().orElseThrow();
        assertThat(zeile.minuten()).isEqualTo(480);
        assertThat(zeile.verdienst()).isEqualByComparingTo("104.00");
        assertThat(zeile.zeitText()).isEqualTo("22:00–06:00 (+1)");
        assertThat(zeile.warnungen()).isEmpty();
        // Arbeitsstunden-PDF und Werkstudent-Stunden lesen dieselben Minuten
        assertThat(service.arbeitsstundenEinsaetze(profilId, FREITAG, FREITAG, JobFilter.ALLE))
                .singleElement().satisfies(e -> assertThat(e.minuten()).isEqualTo(480));
    }

    @Test
    void kalenderZeigtDieNachtschichtAnBeidenTagen() {
        einsatz(LocalDate.of(2026, 10, 31), LocalTime.of(22, 0), LocalTime.of(6, 0));
        List<KalenderTermin> samstag = kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 31));
        List<KalenderTermin> sonntag = kalender.termineAmTag(profilId, LocalDate.of(2026, 11, 1));
        assertThat(samstag).singleElement().satisfies(t -> {
            assertThat(t.start()).isEqualTo(LocalDateTime.of(2026, 10, 31, 22, 0));
            assertThat(t.ende()).isEqualTo(LocalDateTime.of(2026, 11, 1, 6, 0));
            assertThat(t.zeitText()).isEqualTo("22:00–06:00 (+1)");
        });
        assertThat(sonntag).singleElement().satisfies(t -> assertThat(t.start()).isEqualTo(LocalDateTime.of(2026, 10, 31, 22, 0)));
        // Der Arbeit zählt den Einsatz nur an seinem Starttag (Oktober), nicht noch einmal im November.
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 11), JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile())).isEmpty();
    }

    @Test
    void endeGleichBeginnBleibtUngueltig() {
        assertThatThrownBy(() -> einsatz(FREITAG, LocalTime.of(9, 0), LocalTime.of(9, 0)))
                .hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);
    }

    @Test
    void andereKalenderartenBleibenAnEinemTag() {
        KalenderEingabe uebung = new KalenderEingabe(KalenderArt.UEBUNG, "Übung", null, null, null, Set.of(DayOfWeek.FRIDAY),
                LocalTime.of(22, 0), LocalTime.of(6, 0), FREITAG, FREITAG, null, null, null, null, null, null);
        assertThatThrownBy(() -> kalender.eintragAnlegen(profilId, uebung)).hasMessage("Das Ende muss nach dem Beginn liegen.");
    }
}
