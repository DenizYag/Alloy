package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.JobService.TerminZeile;
import de.studienplaner.service.JobService.Umfang;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Stimmt das Ist des Stundenkontos mit den Stunden der Einsätze-Tabelle überein? Ist = Stunden aller Einsätze des Job-Profils im
 * Monat bis einschließlich heute, ohne Ausgefallen und Krank (mit Ausnahmen und Verschiebungen). Heute: 15.10.2026.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class StundenkontoIstTest {

    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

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
        jobId = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
    }

    private Long einmal(LocalDate tag, LocalTime von, LocalTime bis) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, von, bis, null, false, null, null, null,
                null));
    }

    /** Die Minuten, die die Einsätze-Tabelle zeigt: nicht ausgefallen, nicht krank, Datum bis heute. */
    private int tabellenMinuten() {
        return service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile() && z.status() != ArbeitStatus.AUSGEFALLEN && z.status() != ArbeitStatus.KRANK
                        && !z.datum().isAfter(HEUTE)).mapToInt(TerminZeile::minuten).sum();
    }

    private Stundenkonto.Monat oktober() {
        return service.stundenkonto(jobId).monate().stream().filter(m -> m.monat().equals(OKTOBER)).findFirst().orElseThrow();
    }

    @Test
    void zweiEinsaetzeAElfMinutenErgebenNullKommaSiebenUndDreissigStunden() {
        einmal(LocalDate.of(2026, 10, 5), LocalTime.of(8, 0), LocalTime.of(8, 11));
        einmal(LocalDate.of(2026, 10, 6), LocalTime.of(9, 0), LocalTime.of(9, 11));

        assertThat(oktober().istMinuten()).isEqualTo(22);
        assertThat(Stundenkonto.stundenText(oktober().istMinuten())).isEqualTo("0,37 h");
        TerminZeile monatsZeile = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).get(0);
        assertThat(monatsZeile.monatsZeile()).isTrue();
        assertThat(monatsZeile.stundenText()).isEqualTo("0,37 h"); // Monatszeile = Konto
        assertThat(tabellenMinuten()).isEqualTo(22);
    }

    @Test
    void dasIstStimmtMitDenStundenDerTabelleUeberEin() {
        // einmalige Einsätze: bis heute, heute selbst, in der Zukunft, krank, ausgefallen
        einmal(LocalDate.of(2026, 10, 2), LocalTime.of(8, 0), LocalTime.of(10, 30));
        einmal(HEUTE, LocalTime.of(8, 0), LocalTime.of(9, 5));
        einmal(LocalDate.of(2026, 10, 22), LocalTime.of(8, 0), LocalTime.of(12, 0));
        Long krank = einmal(LocalDate.of(2026, 10, 7), LocalTime.of(8, 0), LocalTime.of(12, 0));
        Long weg = einmal(LocalDate.of(2026, 10, 8), LocalTime.of(8, 0), LocalTime.of(12, 0));
        service.statusSetzen(krank, LocalDate.of(2026, 10, 7), ArbeitStatus.KRANK);
        service.statusSetzen(weg, LocalDate.of(2026, 10, 8), ArbeitStatus.AUSGEFALLEN);
        // eine Serie (montags 12:00 bis 13:00) mit einer Ausnahme (länger) und einer Verschiebung (auf einen anderen Tag)
        Long serie = service.terminAnlegen(profilId, new TerminEingabe(jobId, null, null, LocalTime.of(12, 0),
                LocalTime.of(13, 0), null, true, Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26),
                null));
        LocalDate montag5 = LocalDate.of(2026, 10, 5);
        LocalDate montag12 = LocalDate.of(2026, 10, 12);
        service.einsatzAendern(serie, montag5, Umfang.NUR_DIESER, new TerminEingabe(jobId, null, montag5,
                LocalTime.of(12, 0), LocalTime.of(14, 30), null, true, Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 10, 26), null), null);
        service.einsatzAendern(serie, montag12, Umfang.NUR_DIESER, new TerminEingabe(jobId, null, LocalDate.of(2026, 10, 13),
                LocalTime.of(12, 0), LocalTime.of(13, 0), null, true, Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 10, 26), null), null);

        Stundenkonto.Monat okt = oktober();
        assertThat(okt.istMinuten()).as("Ist des Kontos = Summe der Stunden in der Tabelle").isEqualTo(tabellenMinuten());
        // 150 (2.10.) + 65 (heute) + 150 (Serie 5.10. mit Ausnahme) + 60 (Serie 13.10. verschoben) = 425
        assertThat(okt.istMinuten()).isEqualTo(425);
        // Geplant = Zukunft: 240 (22.10.) + 60 (Serie 19.10.) + 60 (Serie 26.10.) = 360
        assertThat(okt.geplantMinuten()).isEqualTo(360);
        // Die Stunden der Monatszeile sind genau das Ist
        TerminZeile zeile = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(TerminZeile::monatsZeile).findFirst().orElseThrow();
        assertThat(zeile.stundenText()).isEqualTo(Stundenkonto.stundenText(okt.istMinuten()));
        // Die Summe der Tabelle ist die Summe der Einzelwerte (kein Rundungsfehler pro Zeile)
        List<TerminZeile> zeilen = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(zeilen.stream().filter(z -> !z.monatsZeile()).mapToInt(TerminZeile::minuten).sum())
                .isEqualTo(okt.istMinuten() + okt.geplantMinuten() + 240 /* Krank */ + 240 /* Ausgefallen */);
    }

    @Test
    void krankEinsaetzeSindGutschriftenNichtIst() {
        Long krank = einmal(LocalDate.of(2026, 10, 7), LocalTime.of(8, 0), LocalTime.of(12, 0));
        service.statusSetzen(krank, LocalDate.of(2026, 10, 7), ArbeitStatus.KRANK);
        Stundenkonto.Monat okt = oktober();
        assertThat(okt.istMinuten()).isZero();
        assertThat(okt.gutschriftMinuten()).isEqualTo(240);
        // Saldo (voraussichtlich) = Ist + Geplant + Gutschriften − Soll
        assertThat(okt.saldoAnzeigeMinuten()).isEqualTo(okt.istMinuten() + okt.geplantMinuten() + okt.gutschriftMinuten()
                - okt.sollMinuten());
    }
}
