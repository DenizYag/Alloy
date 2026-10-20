package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Job;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.StundenkontoKorrekturRepository;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.KontoGruppe;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Stundenkonto im JobService (mit Test-Datenbank). Jetzt ist Donnerstag, der 15.10.2026, 12:00 Uhr. Soll: 16 h pro Woche
 * × 4,33 = 4.157 Minuten pro Monat; das Job-Profil besteht seit dem 01.08.2026.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class StundenkontoServiceTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 8, 1);
    private static final YearMonth AUGUST = YearMonth.of(2026, 8);
    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final int SOLL = 4157;

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JobRepository jobRepository;
    @Autowired
    private StundenkontoKorrekturRepository korrekturRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private JobEingabe gehalt(String name, Gehaltsart art, BigDecimal betrag, BigDecimal soll) {
        return new JobEingabe(name, "Uni", Verguetung.GEHALT, null, betrag, SEIT, null, Set.of(), null, null, null, null,
                null, art, soll, null, null);
    }

    private Long einsatz(Long jobId, LocalDate tag, int stunden) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(8, 0).plusHours(stunden), null, false, null, null, null, null));
    }

    /** Hilfskraft mit festem Gehalt und Soll 16 h/Woche; August 8 h, September 6 h, Oktober 8 h bis heute und 4 h danach. */
    private Long hilfskraft() {
        Long id = service.jobAnlegen(profilId, gehalt("Hilfskraft", Gehaltsart.FEST, new BigDecimal("520"),
                new BigDecimal("16"))).id();
        einsatz(id, LocalDate.of(2026, 8, 3), 8);
        einsatz(id, LocalDate.of(2026, 9, 7), 6);
        einsatz(id, LocalDate.of(2026, 10, 1), 8);
        einsatz(id, LocalDate.of(2026, 10, 20), 4);
        return id;
    }

    private TerminZeile monatsZeile(Long jobId, YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> z.gehaltZeile() && z.jobId().equals(jobId)).findFirst().orElseThrow();
    }

    @Test
    void kontoUeberMehrereMonate() {
        Long id = hilfskraft();
        Stundenkonto.Ergebnis konto = service.stundenkonto(id);
        assertThat(konto.sollProMonatMinuten()).isEqualTo(SOLL);
        assertThat(konto.monate()).extracting(Stundenkonto.Monat::monat).containsExactly(OKTOBER, SEPTEMBER, AUGUST);
        // August: 480 − 4157, September: 360 − 4157; der Oktober läuft noch und zählt nicht zum Kontostand
        assertThat(konto.kontostandMinuten()).isEqualTo(480 - SOLL + 360 - SOLL);
        // Oktober: Ist bisher 8 h, geplant 4 h
        assertThat(konto.laufend().istMinuten()).isEqualTo(480);
        assertThat(konto.laufend().restMinuten()).isEqualTo(240);
        assertThat(konto.kontoVoraussichtlichMinuten()).isEqualTo(480 - SOLL + 360 - SOLL + 720 - SOLL);
    }

    @Test
    void monatszeileZeigtDenSaldoNurBeiAbgeschlossenenMonaten() {
        Long id = hilfskraft();
        TerminZeile september = monatsZeile(id, SEPTEMBER);
        assertThat(september.saldoMinuten()).isEqualTo(360 - SOLL);
        assertThat(september.saldoText()).isEqualTo("Saldo −63,28 h");
        assertThat(monatsZeile(id, OKTOBER).saldoMinuten()).isNull();
        assertThat(monatsZeile(id, OKTOBER).saldoText()).isEqualTo("–");
    }

    @Test
    void korrekturSpeichernAendernUndLoeschen() {
        Long id = hilfskraft();
        int ohne = service.stundenkonto(id).kontostandMinuten();
        service.korrekturSetzen(id, SEPTEMBER, new BigDecimal("8"), "Urlaub");
        assertThat(service.korrektur(id, SEPTEMBER).kommentar()).isEqualTo("Urlaub");
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne + 480);
        assertThat(monatsZeile(id, SEPTEMBER).saldoMinuten()).isEqualTo(360 - SOLL + 480);
        // ändern: pro Monat gibt es nur eine Korrektur
        service.korrekturSetzen(id, SEPTEMBER, new BigDecimal("-2.5"), null);
        assertThat(korrekturRepository.findByJobId(id)).hasSize(1);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne - 150);
        // Wert 0 löscht
        service.korrekturSetzen(id, SEPTEMBER, BigDecimal.ZERO, "egal");
        assertThat(service.korrektur(id, SEPTEMBER)).isNull();
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne);
        // eine Korrektur im laufenden Monat fließt nur in "voraussichtlich" ein
        service.korrekturSetzen(id, OKTOBER, new BigDecimal("4"), null);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne);
        assertThat(service.stundenkonto(id).laufend().voraussichtlichMinuten()).isEqualTo(720 - SOLL + 240);
    }

    @Test
    void korrekturPruefungen() {
        Long id = hilfskraft();
        assertThatThrownBy(() -> service.korrekturSetzen(id, YearMonth.of(2026, 11), BigDecimal.ONE, null))
                .hasMessage("Für einen künftigen Monat gibt es noch keine Korrektur.");
        assertThatThrownBy(() -> service.korrekturSetzen(id, YearMonth.of(2026, 7), BigDecimal.ONE, null))
                .hasMessage("Das Job-Profil ist in diesem Monat nicht beschäftigt.");
        assertThatThrownBy(() -> service.korrekturSetzen(id, SEPTEMBER, null, null))
                .hasMessage("Gib die Korrektur in Stunden ein.");
        assertThatThrownBy(() -> service.korrekturSetzen(id, SEPTEMBER, new BigDecimal("800"), null))
                .hasMessage("Ein Monat hat höchstens 744 Stunden.");
        assertThatThrownBy(() -> service.korrekturSetzen(id, SEPTEMBER, new BigDecimal("1.234"), null))
                .hasMessage("Bitte höchstens zwei Nachkommastellen angeben.");
        assertThatThrownBy(() -> service.korrekturSetzen(id, SEPTEMBER, BigDecimal.ONE, "x".repeat(101)))
                .hasMessage("Der Kommentar darf höchstens 100 Zeichen haben.");
        Long ohneKonto = service.jobAnlegen(profilId, gehalt("Ohne", Gehaltsart.FEST, new BigDecimal("300"), null)).id();
        assertThatThrownBy(() -> service.korrekturSetzen(ohneKonto, SEPTEMBER, BigDecimal.ONE, null))
                .hasMessage("Dieses Job-Profil hat kein Stundenkonto.");
        assertThat(service.stundenkonto(ohneKonto)).isNull();
    }

    @Test
    void einsatzHinzufuegenAendernUndLoeschenVeraendertDasKonto() {
        Long id = hilfskraft();
        int vorher = service.stundenkonto(id).kontostandMinuten();
        Long neu = einsatz(id, LocalDate.of(2026, 9, 8), 2);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(vorher + 120);
        service.terminAendern(neu, new TerminEingabe(id, null, LocalDate.of(2026, 9, 8), LocalTime.of(8, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(vorher + 180);
        service.terminLoeschen(neu);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(vorher);
        // ein Einsatz in der Zukunft verändert den Kontostand nicht, nur "voraussichtlich"
        int voraus = service.stundenkonto(id).kontoVoraussichtlichMinuten();
        einsatz(id, LocalDate.of(2026, 10, 25), 1);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(vorher);
        assertThat(service.stundenkonto(id).kontoVoraussichtlichMinuten()).isEqualTo(voraus + 60);
    }

    @Test
    void ohneBeginnImMonatGibtEsKeineMonateAberDenStartsaldo() {
        JobEingabe e = new JobEingabe("Neu", "Uni", Verguetung.GEHALT, null, new BigDecimal("300"), null, null, Set.of(),
                null, null, null, null, null, Gehaltsart.FEST, new BigDecimal("10"), null, new BigDecimal("-3.5"));
        Long id = service.jobAnlegen(profilId, e).id();
        Stundenkonto.Ergebnis konto = service.stundenkonto(id);
        assertThat(konto.monate()).isEmpty();
        assertThat(konto.kontostandMinuten()).isEqualTo(-210);
    }

    @Test
    void gehaltNachSollStundenIstJedenMonatGleich() {
        Long id = service.jobAnlegen(profilId, gehalt("Tutor", Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("20"),
                new BigDecimal("16"))).id();
        einsatz(id, LocalDate.of(2026, 9, 7), 3); // wenig gearbeitet: das Gehalt bleibt gleich
        for (YearMonth monat : new YearMonth[] {AUGUST, SEPTEMBER, OKTOBER}) {
            TerminZeile zeile = monatsZeile(id, monat);
            assertThat(zeile.verdienst()).isEqualByComparingTo("1385.60"); // 16 × 4,33 × 20 €
            assertThat(zeile.zeitText()).isEqualTo("nach Soll-Stunden");
            assertThat(zeile.stundenText()).isEqualTo("–");
        }
        assertThat(service.jobDetail(id).verguetungText()).isEqualTo("Gehalt (monatlich) · 1.385,60 € nach Soll");
        // Statistik: Status am Monat, Betrag fest
        service.monatsStatusSetzen(id, SEPTEMBER, ArbeitStatus.ERHALTEN);
        service.monatsStatusSetzen(id, AUGUST, ArbeitStatus.ABGESCHICKT);
        MonatsStatistik september = service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE);
        assertThat(september.erhalten()).isEqualByComparingTo("1385.60");
        assertThat(september.gesamt()).isEqualByComparingTo("1385.60");
        assertThat(service.monatsStatistik(profilId, AUGUST, JobFilter.ALLE).offen()).isEqualByComparingTo("1385.60");
        // Gesamtstatistik: August bis Oktober = 3 Monate à 1.385,60 €
        JobStatistik gesamt = service.jobStatistik(id);
        assertThat(gesamt.monate()).isEqualTo(3);
        assertThat(gesamt.gesamtVerdienst()).isEqualByComparingTo("4156.80");
        assertThat(gesamt.verdienstProMonat()).isEqualByComparingTo("1385.60");
        assertThat(gesamt.erhalten()).isEqualByComparingTo("1385.60");
        assertThat(gesamt.offen()).isEqualByComparingTo("1385.60");
        // Das Stundenkonto läuft trotzdem mit (Soll 16 h pro Woche), das Gehalt wird nie gekürzt.
        assertThat(service.stundenkonto(id)).isNotNull();
    }

    @Test
    void berechnungNachSollStundenBrauchtSollStundenUndStundenlohn() {
        assertThatThrownBy(() -> service.jobAnlegen(profilId,
                gehalt("X", Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("20"), null)))
                .hasMessage("Gib die Soll-Stunden pro Woche ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId,
                gehalt("Y", Gehaltsart.NACH_SOLL_STUNDEN, null, new BigDecimal("16"))))
                .hasMessage("Der Stundenlohn muss größer als 0 sein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, gehalt("Z", Gehaltsart.FEST, new BigDecimal("300"),
                new BigDecimal("200")))).hasMessage("Die Soll-Stunden pro Woche müssen zwischen 0 und 168 liegen.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("W", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("300"), SEIT, null, Set.of(), null, null, null, null, null, Gehaltsart.FEST,
                new BigDecimal("16"), new BigDecimal("6"), null)))
                .hasMessage("Wochen pro Monat müssen zwischen 0 und 5 liegen.");
    }

    @Test
    void festesGehaltUndGehaltNachIstStundenBleibenUnveraendert() {
        Long fest = service.jobAnlegen(profilId, gehalt("Fest", Gehaltsart.FEST, new BigDecimal("520"), null)).id();
        Long ist = service.jobAnlegen(profilId, gehalt("Ist", Gehaltsart.NACH_STUNDEN, new BigDecimal("13.50"), null)).id();
        einsatz(ist, LocalDate.of(2026, 10, 1), 8);
        assertThat(monatsZeile(fest, OKTOBER).verdienst()).isEqualByComparingTo("520.00");
        assertThat(monatsZeile(fest, OKTOBER).saldoMinuten()).isNull();
        assertThat(monatsZeile(ist, OKTOBER).verdienst()).isEqualByComparingTo("108.00");
        assertThat(monatsZeile(ist, OKTOBER).zeitText()).isEqualTo("nach Stunden");
        Job job = jobRepository.findById(fest).orElseThrow();
        assertThat(job.hatStundenkonto()).isFalse();
        assertThat(job.getGehaltsart()).isEqualTo(Gehaltsart.FEST);
        assertThat(jobRepository.findById(ist).orElseThrow().getGehaltsart()).isEqualTo(Gehaltsart.NACH_STUNDEN);
    }

    @Test
    void loeschenEinesJobProfilsLoeschtSeineKorrekturen() {
        Long id = service.jobAnlegen(profilId, gehalt("Weg", Gehaltsart.FEST, new BigDecimal("300"),
                new BigDecimal("10"))).id();
        service.korrekturSetzen(id, SEPTEMBER, new BigDecimal("2"), null);
        assertThat(korrekturRepository.findByJobId(id)).hasSize(1);
        service.jobLoeschen(id);
        assertThat(korrekturRepository.findByJobId(id)).isEmpty();
    }

    @Test
    void kontoGruppenFuerDieStatistikEinesMonats() {
        Long id = hilfskraft();
        service.jobAnlegen(profilId, gehalt("Ohne Konto", Gehaltsart.FEST, new BigDecimal("100"), null));
        // abgeschlossener Monat: Soll, Ist und Saldo
        KontoGruppe sept = service.kontoGruppen(profilId, SEPTEMBER, JobFilter.ALLE).get(0);
        assertThat(service.kontoGruppen(profilId, SEPTEMBER, JobFilter.ALLE)).hasSize(1); // nur Job-Profile mit Konto
        assertThat(sept.art()).isEqualTo(KontoGruppe.Art.ABGESCHLOSSEN);
        assertThat(sept.sollMinuten()).isEqualTo(SOLL);
        assertThat(sept.istMinuten()).isEqualTo(360);
        assertThat(sept.saldoMinuten()).isEqualTo(360 - SOLL);
        assertThat(sept.kontostandMinuten()).isEqualTo(service.stundenkonto(id).kontostandMinuten());
        // laufender Monat: Saldo ist die Voraussage
        KontoGruppe okt = service.kontoGruppen(profilId, OKTOBER, JobFilter.ALLE).get(0);
        assertThat(okt.art()).isEqualTo(KontoGruppe.Art.LAUFEND);
        assertThat(okt.istMinuten()).isEqualTo(480);
        assertThat(okt.saldoMinuten()).isEqualTo(720 - SOLL);
        // künftiger Monat: nur Soll und Kontostand
        KontoGruppe nov = service.kontoGruppen(profilId, YearMonth.of(2026, 11), JobFilter.ALLE).get(0);
        assertThat(nov.art()).isEqualTo(KontoGruppe.Art.ZUKUNFT);
        assertThat(nov.sollMinuten()).isEqualTo(SOLL);
        // Filter auf ein anderes Job-Profil blendet die Gruppe aus
        assertThat(service.kontoGruppen(profilId, SEPTEMBER, JobFilter.job(id + 1000))).isEmpty();
    }
}

