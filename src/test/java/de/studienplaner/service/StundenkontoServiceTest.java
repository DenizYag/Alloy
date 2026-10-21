package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Job;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.StundenkontoKorrektur;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.StundenkontoBuchungRepository;
import de.studienplaner.repository.StundenkontoKorrekturRepository;
import de.studienplaner.service.JobService.BuchungEingabe;
import de.studienplaner.service.JobService.BuchungZeile;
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
    @Autowired
    private StundenkontoBuchungRepository buchungRepository;
    @Autowired
    private javax.sql.DataSource dataSource;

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

    private BuchungEingabe buchung(int tag, BuchungsGrund grund, String stunden) {
        return new BuchungEingabe(LocalDate.of(2026, 9, tag), grund, new BigDecimal(stunden), null);
    }

    @Test
    void urlaubErhoehtSaldoUndKonto() {
        Long id = hilfskraft();
        int ohne = service.stundenkonto(id).kontostandMinuten();
        service.buchungAnlegen(id, new BuchungEingabe(LocalDate.of(2026, 9, 10), BuchungsGrund.URLAUB,
                new BigDecimal("8"), "Brückentag"));
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne + 480);
        assertThat(monatsZeile(id, SEPTEMBER).saldoMinuten()).isEqualTo(360 - SOLL + 480);
        assertThat(service.stundenkonto(id).monate().stream().filter(m -> m.monat().equals(SEPTEMBER)).findFirst()
                .orElseThrow().gutschriftMinuten()).isEqualTo(480);
        assertThat(service.buchungen(id, SEPTEMBER)).singleElement().satisfies(b -> {
            assertThat(b.grund()).isEqualTo(BuchungsGrund.URLAUB);
            assertThat(b.kommentar()).isEqualTo("Brückentag");
            assertThat(b.stundenText()).isEqualTo("+8,00 h");
        });
        assertThat(service.buchungen(id, AUGUST)).isEmpty();
    }

    @Test
    void sonstigesDarfNegativSeinUndMehrereBuchungenImMonatZaehlenZusammen() {
        Long id = hilfskraft();
        int ohne = service.stundenkonto(id).kontostandMinuten();
        service.buchungAnlegen(id, buchung(1, BuchungsGrund.SONSTIGES, "-2.5"));
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne - 150);
        service.buchungAnlegen(id, buchung(2, BuchungsGrund.URLAUB, "8"));
        service.buchungAnlegen(id, buchung(3, BuchungsGrund.KRANK, "4"));
        service.buchungAnlegen(id, buchung(4, BuchungsGrund.FEIERTAG, "8"));
        // -2,5 + 8 + 4 + 8 = 17,5 Stunden
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne + 1050);
        assertThat(service.buchungen(id, SEPTEMBER)).hasSize(4).extracting(BuchungZeile::datum)
                .isSorted();
    }

    @Test
    void buchungAendernUndLoeschenAktualisiertDasKonto() {
        Long id = hilfskraft();
        int ohne = service.stundenkonto(id).kontostandMinuten();
        Long b = service.buchungAnlegen(id, buchung(10, BuchungsGrund.URLAUB, "8"));
        // ändern: anderer Grund, Stunden und Monat (August)
        service.buchungAendern(b, new BuchungEingabe(LocalDate.of(2026, 8, 20), BuchungsGrund.SONSTIGES,
                new BigDecimal("-1"), "Abzug"));
        assertThat(service.buchungen(id, SEPTEMBER)).isEmpty();
        assertThat(service.buchungen(id, AUGUST)).singleElement().extracting(BuchungZeile::stundenText)
                .isEqualTo("\u22121,00 h");
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne - 60);
        service.buchungLoeschen(b);
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne);
        assertThatThrownBy(() -> service.buchungLoeschen(b)).hasMessage("Die Buchung wurde nicht gefunden.");
    }

    @Test
    void buchungImLaufendenMonatFliesstNurInVoraussichtlichEin() {
        Long id = hilfskraft();
        int ohne = service.stundenkonto(id).kontostandMinuten();
        service.buchungAnlegen(id, new BuchungEingabe(LocalDate.of(2026, 10, 14), BuchungsGrund.KRANK,
                new BigDecimal("4"), null));
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne);
        assertThat(service.stundenkonto(id).laufend().voraussichtlichMinuten()).isEqualTo(720 - SOLL + 240);
        // ein Tag später im selben Monat ist erlaubt, ein künftiger Monat nicht
        service.buchungAnlegen(id, new BuchungEingabe(LocalDate.of(2026, 10, 28), BuchungsGrund.URLAUB,
                new BigDecimal("8"), null));
        assertThat(service.stundenkonto(id).laufend().gutschriftMinuten()).isEqualTo(240 + 480);
    }

    @Test
    void buchungPruefungen() {
        Long id = hilfskraft();
        BuchungEingabe ok = buchung(10, BuchungsGrund.URLAUB, "8");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(LocalDate.of(2026, 11, 2),
                BuchungsGrund.URLAUB, BigDecimal.ONE, null))).hasMessage("Für einen künftigen Monat gibt es noch keine Buchung.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(LocalDate.of(2026, 7, 2),
                BuchungsGrund.URLAUB, BigDecimal.ONE, null))).hasMessage("Das Job-Profil ist in diesem Monat nicht beschäftigt.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(null, BuchungsGrund.URLAUB, BigDecimal.ONE,
                null))).hasMessage("Gib das Datum ein.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(ok.datum(), null, BigDecimal.ONE, null)))
                .hasMessage("Wähle einen Grund.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(ok.datum(), BuchungsGrund.URLAUB, null,
                null))).hasMessage("Gib die Stunden ein.");
        // Urlaub, Krank und Feiertag: größer als 0; Sonstiges: ungleich 0
        for (BuchungsGrund g : new BuchungsGrund[] {BuchungsGrund.URLAUB, BuchungsGrund.KRANK, BuchungsGrund.FEIERTAG}) {
            assertThatThrownBy(() -> service.buchungAnlegen(id, buchung(10, g, "-1")))
                    .hasMessage("Bei " + g.getAnzeigename() + " müssen die Stunden größer als 0 sein.");
            assertThatThrownBy(() -> service.buchungAnlegen(id, buchung(10, g, "0")))
                    .hasMessage("Bei " + g.getAnzeigename() + " müssen die Stunden größer als 0 sein.");
        }
        assertThatThrownBy(() -> service.buchungAnlegen(id, buchung(10, BuchungsGrund.SONSTIGES, "0")))
                .hasMessage("Bei Sonstiges dürfen die Stunden nicht 0 sein.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, buchung(10, BuchungsGrund.URLAUB, "800")))
                .hasMessage("Ein Monat hat höchstens 744 Stunden.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, buchung(10, BuchungsGrund.URLAUB, "1.234")))
                .hasMessage("Bitte höchstens zwei Nachkommastellen angeben.");
        assertThatThrownBy(() -> service.buchungAnlegen(id, new BuchungEingabe(ok.datum(), BuchungsGrund.URLAUB,
                BigDecimal.ONE, "x".repeat(101)))).hasMessage("Der Kommentar darf höchstens 100 Zeichen haben.");
        Long ohneKonto = service.jobAnlegen(profilId, gehalt("Ohne", Gehaltsart.FEST, new BigDecimal("300"), null)).id();
        assertThatThrownBy(() -> service.buchungAnlegen(ohneKonto, ok)).hasMessage("Dieses Job-Profil hat kein Stundenkonto.");
        assertThat(service.stundenkonto(ohneKonto)).isNull();
        assertThat(buchungRepository.findByJobId(id)).isEmpty();
    }

    @Test
    void nurJobProfileMitVereinbartenStundenHabenEinStundenkonto() {
        // Leerzustand: ohne Job-Profil mit vereinbarten Stunden zeigt der Tab die Erklärung "Job-Profil einrichten".
        assertThat(service.jobsListe(profilId).stream().filter(JobService.JobZeile::hatStundenkonto)).isEmpty();
        service.jobAnlegen(profilId, gehalt("Fest", Gehaltsart.FEST, new BigDecimal("300"), null));
        service.jobAnlegen(profilId, gehalt("Ist", Gehaltsart.NACH_STUNDEN, new BigDecimal("13"), new BigDecimal("16")));
        service.jobAnlegen(profilId, new JobEingabe("Lohn", "Firma", Verguetung.LOHN, new BigDecimal("12"), null, SEIT, null,
                Set.of(), null, null, null, null));
        assertThat(service.jobsListe(profilId).stream().filter(JobService.JobZeile::hatStundenkonto)).isEmpty();
        service.jobAnlegen(profilId, gehalt("Mit", Gehaltsart.FEST, new BigDecimal("300"), new BigDecimal("10")));
        service.jobAnlegen(profilId, gehalt("Soll", Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("20"), new BigDecimal("16")));
        assertThat(service.jobsListe(profilId).stream().filter(JobService.JobZeile::hatStundenkonto))
                .extracting(JobService.JobZeile::name).containsExactlyInAnyOrder("Mit", "Soll");
    }

    @Test
    void fruehereKorrekturenWerdenEinmaligAlsBuchungUebernommen() {
        Long id = hilfskraft();
        korrekturRepository.saveAndFlush(new StundenkontoKorrektur(id, SEPTEMBER, new BigDecimal("-3.5"), "alt"));
        int ohne = service.stundenkonto(id).kontostandMinuten();
        StundenkontoUebernahme uebernahme = new StundenkontoUebernahme(dataSource);
        assertThat(uebernahme.uebernehmen()).isEqualTo(1);
        BuchungZeile b = service.buchungen(id, SEPTEMBER).get(0);
        assertThat(b.grund()).isEqualTo(BuchungsGrund.SONSTIGES);
        assertThat(b.datum()).isEqualTo(LocalDate.of(2026, 9, 1)); // erster Tag des Monats
        assertThat(b.stunden()).isEqualByComparingTo("-3.50");
        assertThat(b.kommentar()).isEqualTo("alt");
        assertThat(service.stundenkonto(id).kontostandMinuten()).isEqualTo(ohne - 210);
        // zweiter Start: nichts doppelt
        assertThat(uebernahme.uebernehmen()).isZero();
        assertThat(service.buchungen(id, SEPTEMBER)).hasSize(1);
        // auch nach dem Löschen der Buchung kommt die alte Korrektur nicht zurück; die alte Zeile bleibt liegen
        service.buchungLoeschen(b.id());
        assertThat(uebernahme.uebernehmen()).isZero();
        assertThat(service.buchungen(id, SEPTEMBER)).isEmpty();
        assertThat(korrekturRepository.findByJobId(id)).hasSize(1);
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
            assertThat(zeile.zeitText()).isEqualTo("–");
            assertThat(zeile.berechnungTooltip()).isEqualTo("nach Soll-Stunden: 16 Std./Woche × 4,33 × 20,00 €/Std.");
            assertThat(zeile.stundenText()).isEqualTo("–");
        }
        assertThat(service.jobDetail(id).verguetungText()).isEqualTo("20,00 € / Std.");
        assertThat(service.jobDetail(id).verguetungVoll()).contains("Stundenlohn × Soll-Stunden")
                .contains("1.385,60 € pro Monat").contains("16 Std./Woche vereinbart");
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
                .hasMessage("Gib die vereinbarten Stunden pro Woche ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId,
                gehalt("Y", Gehaltsart.NACH_SOLL_STUNDEN, null, new BigDecimal("16"))))
                .hasMessage("Der Stundenlohn muss größer als 0 sein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, gehalt("Z", Gehaltsart.FEST, new BigDecimal("300"),
                new BigDecimal("200")))).hasMessage("Die vereinbarten Stunden pro Woche müssen zwischen 0 und 168 liegen.");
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
        assertThat(monatsZeile(ist, OKTOBER).zeitText()).isEqualTo("–");
        assertThat(monatsZeile(fest, OKTOBER).berechnungTooltip()).isNull();
        Job job = jobRepository.findById(fest).orElseThrow();
        assertThat(job.hatStundenkonto()).isFalse();
        assertThat(job.getGehaltsart()).isEqualTo(Gehaltsart.FEST);
        assertThat(jobRepository.findById(ist).orElseThrow().getGehaltsart()).isEqualTo(Gehaltsart.NACH_STUNDEN);
    }

    @Test
    void loeschenEinesJobProfilsLoeschtSeineBuchungenUndKorrekturen() {
        Long id = service.jobAnlegen(profilId, gehalt("Weg", Gehaltsart.FEST, new BigDecimal("300"),
                new BigDecimal("10"))).id();
        service.buchungAnlegen(id, buchung(2, BuchungsGrund.URLAUB, "2"));
        korrekturRepository.saveAndFlush(new StundenkontoKorrektur(id, SEPTEMBER, BigDecimal.ONE, null));
        service.jobLoeschen(id);
        assertThat(buchungRepository.findByJobId(id)).isEmpty();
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

    @Test
    void beiIstStundenWerdenVereinbarteStundenVerworfenUndNieGespeichert() {
        // Im Formular können die Werte noch stehen; der Service speichert zur Wahl nicht Passendes nie.
        JobEingabe e = new JobEingabe("Ist", "Uni", Verguetung.GEHALT, null, new BigDecimal("13.50"), SEIT, null, Set.of(),
                null, null, null, null, null, Gehaltsart.NACH_STUNDEN, new BigDecimal("16"), new BigDecimal("4.5"),
                new BigDecimal("3"));
        JobService.JobZeile zeile = service.jobAnlegen(profilId, e);
        assertThat(zeile.eingabe().sollStundenProWoche()).isNull();
        assertThat(zeile.eingabe().wochenProMonat()).isNull();
        assertThat(zeile.eingabe().startsaldoStunden()).isNull();
        assertThat(service.stundenkonto(zeile.id())).isNull();
        // Wechselt man zu "Festes Monatsgehalt" mit Stunden, gibt es das Konto; wechselt man zurück, ist es wieder weg.
        service.jobAendern(zeile.id(), gehalt("Ist", Gehaltsart.FEST, new BigDecimal("520"), new BigDecimal("16")));
        assertThat(service.stundenkonto(zeile.id())).isNotNull();
        service.jobAendern(zeile.id(), e);
        assertThat(service.stundenkonto(zeile.id())).isNull();
    }

    @Test
    void dieTabellenspalteIstKurzUndDerVolleTextNenntDieBerechnung() {
        Long fest = service.jobAnlegen(profilId, gehalt("Fest", Gehaltsart.FEST, new BigDecimal("520"),
                new BigDecimal("16"))).id();
        assertThat(service.jobDetail(fest).verguetungText()).isEqualTo("520,00 € / Monat");
        assertThat(service.jobDetail(fest).verguetungVoll()).isEqualTo("Gehalt (monatlich), Festes Monatsgehalt: "
                + "520,00 € pro Monat, 16 Std./Woche vereinbart");
        Long ist = service.jobAnlegen(profilId, gehalt("Ist", Gehaltsart.NACH_STUNDEN, new BigDecimal("13.5"), null)).id();
        assertThat(service.jobDetail(ist).verguetungText()).isEqualTo("13,50 € / Std.");
        assertThat(service.jobDetail(ist).verguetungVoll()).isEqualTo(
                "Gehalt (monatlich), Stundenlohn × Ist-Stunden: 13,50 € pro Stunde");
    }
}
