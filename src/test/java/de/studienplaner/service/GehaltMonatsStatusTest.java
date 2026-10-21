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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Die Monatszeile ("Gehalt Oktober 2026" bzw. "Lohn Oktober 2026") für jedes Job-Profil: abgeleiteter Status, Spalten, Bedienung
 * bei Gehalt (Erhalten, Fertig als Sammelaktion, Geplant), Altwerte in job_monat_status (Heute: 15.10.2026).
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
    @Autowired
    private de.studienplaner.repository.MonatFertigSicherungRepository sicherungRepository;

    private Long profilId;
    private Long gehaltId;
    private Long lohnId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        gehaltId = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, "Büro 2", null, null,
                Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
        lohnId = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("10"), null,
                LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null)).id();
    }

    private Long einsatz(Long jobId, LocalDate tag, int stunden) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(8, 0).plusHours(stunden), null, false, null, null, null, null));
    }

    private TerminZeile monatsZeile(Long jobId, YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> z.monatsZeile() && z.jobId().equals(jobId)).findFirst().orElseThrow();
    }

    private boolean hatMonatsZeile(Long jobId, YearMonth monat, JobFilter filter) {
        return service.termineImMonat(profilId, monat, filter).stream()
                .anyMatch(z -> z.monatsZeile() && z.jobId().equals(jobId));
    }

    // ---------- Zeilen und Spalten ----------

    @Test
    void jedesJobProfilHatEineMonatszeileGanzObenNachName() {
        einsatz(lohnId, LocalDate.of(2026, 10, 5), 4);
        einsatz(gehaltId, LocalDate.of(2026, 10, 6), 4);
        List<TerminZeile> zeilen = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(zeilen).extracting(TerminZeile::monatsZeile).startsWith(true, true, false, false);
        assertThat(zeilen.subList(0, 2)).extracting(TerminZeile::jobName).containsExactly("Hilfskraft", "Kellner");
        assertThat(zeilen.subList(0, 2)).extracting(TerminZeile::titel).containsExactly("Gehalt Oktober 2026",
                "Lohn Oktober 2026");
        // Filter auf ein Job-Profil: nur dessen Zeile
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.job(lohnId)).stream()
                .filter(TerminZeile::monatsZeile)).extracting(TerminZeile::jobName).containsExactly("Kellner");
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.OHNE_JOB).stream()
                .filter(TerminZeile::monatsZeile)).isEmpty();
    }

    @Test
    void einLohnProfilOhneEinsaetzeHatKeineZeileEinGehaltProfilSolangeEsBeschaeftigtIst() {
        assertThat(hatMonatsZeile(lohnId, OKTOBER, JobFilter.ALLE)).isFalse();
        assertThat(hatMonatsZeile(gehaltId, OKTOBER, JobFilter.ALLE)).isTrue();
        // Ein Lohn-Profil, dessen Einsätze alle ausgefallen sind, hat keine Zeile
        Long id = einsatz(lohnId, LocalDate.of(2026, 10, 5), 4);
        assertThat(hatMonatsZeile(lohnId, OKTOBER, JobFilter.ALLE)).isTrue();
        service.statusSetzen(id, LocalDate.of(2026, 10, 5), ArbeitStatus.AUSGEFALLEN);
        assertThat(hatMonatsZeile(lohnId, OKTOBER, JobFilter.ALLE)).isFalse();
        // Vor dem Beginn der Beschäftigung gibt es auch beim Gehalt keine Zeile
        assertThat(hatMonatsZeile(gehaltId, YearMonth.of(2026, 7), JobFilter.ALLE)).isFalse();
    }

    @Test
    void dieMonatszeileHatDieSpaltenDerVorgabe() {
        einsatz(gehaltId, LocalDate.of(2026, 10, 5), 8);
        Long krank = einsatz(gehaltId, LocalDate.of(2026, 10, 6), 4); // zählt nicht als Ist
        Long weg = einsatz(gehaltId, LocalDate.of(2026, 10, 7), 2); // zählt nirgends
        einsatz(gehaltId, LocalDate.of(2026, 10, 20), 5); // Zukunft: noch nicht geleistet
        service.statusSetzen(krank, LocalDate.of(2026, 10, 6), ArbeitStatus.KRANK);
        service.statusSetzen(weg, LocalDate.of(2026, 10, 7), ArbeitStatus.AUSGEFALLEN);

        TerminZeile gehalt = monatsZeile(gehaltId, OKTOBER);
        assertThat(gehalt.status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(gehalt.erhaltenAm()).isNull(); // Datum leer ("–")
        assertThat(gehalt.zeitText()).isEmpty();
        assertThat(gehalt.stundenText()).isEqualTo("8,00 h");
        assertThat(gehalt.ort()).isEqualTo("Büro 2"); // aus dem Job-Profil
        assertThat(gehalt.verdienst()).isEqualByComparingTo("1385.60");

        // Lohn: Verdienst = Summe der Einsatz-Verdienste ohne Ausgefallene, Ort leer
        einsatz(lohnId, LocalDate.of(2026, 10, 5), 4);
        Long lohnWeg = einsatz(lohnId, LocalDate.of(2026, 10, 6), 3);
        service.statusSetzen(lohnWeg, LocalDate.of(2026, 10, 6), ArbeitStatus.AUSGEFALLEN);
        TerminZeile lohn = monatsZeile(lohnId, OKTOBER);
        assertThat(lohn.verdienst()).isEqualByComparingTo("40.00");
        assertThat(lohn.stundenText()).isEqualTo("4,00 h");
        assertThat(lohn.ort()).isNull();
        assertThat(lohn.berechnungTooltip()).isNull();
    }

    // ---------- Lohn: Status folgt den Einsätzen ----------

    @Test
    void derStatusDerLohnZeileFolgtDenEinsaetzenUndIstNichtBedienbar() {
        Long a = einsatz(lohnId, LocalDate.of(2026, 10, 2), 4);
        Long b = einsatz(lohnId, LocalDate.of(2026, 10, 3), 4);
        assertThat(monatsZeile(lohnId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);

        service.statusSetzen(a, LocalDate.of(2026, 10, 2), ArbeitStatus.FERTIG);
        assertThat(monatsZeile(lohnId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT); // einer ist noch Geplant
        service.statusSetzen(b, LocalDate.of(2026, 10, 3), ArbeitStatus.ABGESCHICKT);
        assertThat(monatsZeile(lohnId, OKTOBER).status()).isEqualTo(ArbeitStatus.FERTIG); // alle mindestens Fertig
        service.statusSetzen(a, LocalDate.of(2026, 10, 2), ArbeitStatus.ERHALTEN);
        assertThat(monatsZeile(lohnId, OKTOBER).status()).isEqualTo(ArbeitStatus.FERTIG);
        service.statusSetzen(b, LocalDate.of(2026, 10, 3), ArbeitStatus.ERHALTEN);
        TerminZeile erhalten = monatsZeile(lohnId, OKTOBER);
        assertThat(erhalten.status()).isEqualTo(ArbeitStatus.ERHALTEN);
        // Datum = spätestes "Erhalten am" der Einsätze
        assertThat(erhalten.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(erhalten.statusWerte(LocalDate.of(2026, 10, 15))).isEmpty();
        assertThatThrownBy(() -> service.monatsStatusSetzen(lohnId, OKTOBER, ArbeitStatus.ERHALTEN))
                .hasMessage(StatusRegeln.LOHN_MONAT_GRUND);
    }

    // ---------- Gehalt: Bedienung ----------

    @Test
    void erhaltenGiltJederzeitUndLaesstSichZuruecknehmen() {
        Long id = einsatz(gehaltId, LocalDate.of(2026, 10, 5), 4);
        service.statusSetzen(id, LocalDate.of(2026, 10, 5), ArbeitStatus.FERTIG);
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.FERTIG);

        assertThat(service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN)).isEmpty();
        TerminZeile erhalten = monatsZeile(gehaltId, OKTOBER);
        assertThat(erhalten.status()).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(erhalten.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 15)); // Standard heute

        // Geplant nimmt Erhalten zurück; ohne Sicherung (Einsatz von Hand auf Fertig gesetzt) werden die Fertig-Einsätze Geplant
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isNull();
        assertThat(service.statusAm(id, LocalDate.of(2026, 10, 5))).isEqualTo(ArbeitStatus.GEPLANT);

        // auch bei einem Monat, der noch nicht begonnen hat
        service.monatsStatusSetzen(gehaltId, YearMonth.of(2026, 11), ArbeitStatus.ERHALTEN);
        assertThat(monatsZeile(gehaltId, YearMonth.of(2026, 11)).status()).isEqualTo(ArbeitStatus.ERHALTEN);
    }

    @Test
    void fertigSetztAlleVergangenenGeplantenEinsaetzeInEinerAktion() {
        Long a = einsatz(gehaltId, LocalDate.of(2026, 10, 5), 4);
        Long krank = einsatz(gehaltId, LocalDate.of(2026, 10, 6), 4);
        Long weg = einsatz(gehaltId, LocalDate.of(2026, 10, 7), 4);
        Long schonFertig = einsatz(gehaltId, LocalDate.of(2026, 10, 8), 4);
        service.statusSetzen(krank, LocalDate.of(2026, 10, 6), ArbeitStatus.KRANK);
        service.statusSetzen(weg, LocalDate.of(2026, 10, 7), ArbeitStatus.AUSGEFALLEN);
        service.statusSetzen(schonFertig, LocalDate.of(2026, 10, 8), ArbeitStatus.FERTIG);

        assertThat(service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG)).isEmpty();

        assertThat(service.statusAm(a, LocalDate.of(2026, 10, 5))).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.statusAm(krank, LocalDate.of(2026, 10, 6))).isEqualTo(ArbeitStatus.KRANK); // bleibt
        assertThat(service.statusAm(weg, LocalDate.of(2026, 10, 7))).isEqualTo(ArbeitStatus.AUSGEFALLEN); // bleibt
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.FERTIG);
    }

    @Test
    void liegenNochEinsaetzeInDerZukunftBleibenSieGeplantUndDieZeileAuch() {
        Long vergangen = einsatz(gehaltId, LocalDate.of(2026, 10, 5), 4);
        Long z1 = einsatz(gehaltId, LocalDate.of(2026, 10, 20), 4);
        Long z2 = einsatz(gehaltId, LocalDate.of(2026, 10, 21), 4);

        List<String> hinweise = service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);

        assertThat(hinweise).containsExactly("2 Einsätze liegen noch in der Zukunft.");
        assertThat(service.statusAm(vergangen, LocalDate.of(2026, 10, 5))).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.statusAm(z1, LocalDate.of(2026, 10, 20))).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(z2, LocalDate.of(2026, 10, 21))).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG))
                .containsExactly("2 Einsätze liegen noch in der Zukunft.");
    }

    @Test
    void einMonatOhneEinsaetzeIstBeimGehaltGeplantUndFertigBleibtGeplant() {
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG)).isEmpty();
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void erhaltenAmLiegtNieVorDemMonatsanfang() {
        List<String> hinweise = service.monatsStatusMitDatenSetzen(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN,
                new StatusDaten(null, null, LocalDate.of(2026, 9, 20)));
        assertThat(hinweise).containsExactly(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    // ---------- Altdaten und Statistik ----------

    @Test
    void alteMonatsstatusFertigUndAbgeschicktWerdenIgnoriertErhaltenBleibtBestehen() {
        JobMonatStatus alt = new JobMonatStatus(gehaltId, SEPTEMBER, ArbeitStatus.ABGESCHICKT);
        alt.setDaten(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 30), null);
        monatStatusRepository.save(alt);
        JobMonatStatus manuell = new JobMonatStatus(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN);
        manuell.setDaten(null, null, LocalDate.of(2026, 10, 12));
        monatStatusRepository.save(manuell);

        assertThat(monatsZeile(gehaltId, SEPTEMBER).status()).isEqualTo(ArbeitStatus.GEPLANT); // abgeleitet, Altwert ignoriert
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.ERHALTEN); // manuell gesetztes Erhalten
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 12));
        // nichts wurde verändert oder gelöscht
        var gespeichert = monatStatusRepository.findByJobIdAndJahrAndMonat(gehaltId, 2026, 9).orElseThrow();
        assertThat(gespeichert.getStatus()).isEqualTo(ArbeitStatus.ABGESCHICKT);
        assertThat(gespeichert.getAbgeschicktAm()).isEqualTo(LocalDate.of(2026, 9, 30));
    }

    @Test
    void dieStatistikRechnetMitDemAbgeleitetenMonatsstatus() {
        Long id = einsatz(gehaltId, LocalDate.of(2026, 9, 7), 4);
        // September: Einsatz Geplant -> Gehalt Geplant; ein vergangener, nicht erhaltener Monat gilt als offen
        MonatsStatistik offen = service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE);
        assertThat(offen.offen()).isEqualByComparingTo("1385.60");
        assertThat(offen.erhalten()).isEqualByComparingTo("0.00");

        service.monatsStatusSetzen(gehaltId, SEPTEMBER, ArbeitStatus.ERHALTEN);
        MonatsStatistik erhalten = service.monatsStatistik(profilId, SEPTEMBER, JobFilter.ALLE);
        assertThat(erhalten.offen()).isEqualByComparingTo("0.00");
        assertThat(erhalten.erhalten()).isEqualByComparingTo("1385.60");

        // laufender Monat: Geplant, dann alle Einsätze Fertig -> Fertig (noch nicht offen, der Monat läuft)
        Long okt = einsatz(gehaltId, LocalDate.of(2026, 10, 5), 4);
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).geplant()).isEqualByComparingTo("1385.60");
        service.statusSetzen(okt, LocalDate.of(2026, 10, 5), ArbeitStatus.FERTIG);
        MonatsStatistik fertig = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(fertig.fertig()).isEqualByComparingTo("1385.60");
        assertThat(fertig.geplant()).isEqualByComparingTo("0.00");
        assertThat(id).isNotNull();
    }

    // ---------- Sammelaktion mit Sicherung und Rückgängig ----------

    private static final LocalDate D5 = LocalDate.of(2026, 10, 5);
    private static final LocalDate D6 = LocalDate.of(2026, 10, 6);
    private static final LocalDate D7 = LocalDate.of(2026, 10, 7);
    private static final LocalDate D8 = LocalDate.of(2026, 10, 8);
    private static final LocalDate ZUKUNFT = LocalDate.of(2026, 10, 20);

    private long sicherungen() {
        return sicherungRepository.findByJobIdAndJahrAndMonat(gehaltId, 2026, 10).size();
    }

    /** Mischstatus: zwei Geplante in der Vergangenheit, einer Krank, einer Ausgefallen, einer in der Zukunft. */
    private Long[] mischmonat() {
        Long a = einsatz(gehaltId, D5, 4);
        Long b = einsatz(gehaltId, D6, 4);
        Long krank = einsatz(gehaltId, D7, 4);
        Long weg = einsatz(gehaltId, D8, 4);
        Long zukunft = einsatz(gehaltId, ZUKUNFT, 4);
        service.statusSetzen(krank, D7, ArbeitStatus.KRANK);
        service.statusSetzen(weg, D8, ArbeitStatus.AUSGEFALLEN);
        return new Long[] {a, b, krank, weg, zukunft};
    }

    @Test
    void fertigSetztAlleVergangenenEinsaetzeAusserKrankUndAusgefallenUndSichertDenVorzustand() {
        Long[] e = mischmonat();

        List<String> hinweise = service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);

        assertThat(hinweise).containsExactly("1 Einsatz liegt noch in der Zukunft.");
        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.statusAm(e[2], D7)).isEqualTo(ArbeitStatus.KRANK);
        assertThat(service.statusAm(e[3], D8)).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThat(service.statusAm(e[4], ZUKUNFT)).isEqualTo(ArbeitStatus.GEPLANT); // Zukunftsregel
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT); // der Zukunfts-Einsatz fehlt noch
        assertThat(sicherungen()).isEqualTo(2); // nur für die geänderten Einsätze
    }

    @Test
    void geplantStelltDenVorzustandWiederHerUndLoeschtDieSicherung() {
        Long[] e = mischmonat();
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);

        assertThat(service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT)).isEmpty();

        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusDatenAm(e[0], D5)).isEqualTo(StatusDaten.LEER);
        assertThat(service.statusAm(e[2], D7)).isEqualTo(ArbeitStatus.KRANK);
        assertThat(service.statusAm(e[3], D8)).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThat(sicherungen()).isZero();
    }

    @Test
    void einsaetzeDieDerNutzerNachDerSammelaktionSelbstAendertBleibenBeimRueckgaengig() {
        Long[] e = mischmonat();
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);
        service.statusSetzen(e[1], D6, ArbeitStatus.KRANK); // nicht mehr Fertig aus der Sammelaktion

        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT);

        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.GEPLANT); // zurückgestellt
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.KRANK); // bleibt, wie der Nutzer es setzte
        assertThat(sicherungen()).isZero();
    }

    @Test
    void erhaltenSetztVorherAlleAufFertigUndMerktSichDenVorzustandDannGeplantStelltAllesZurueck() {
        Long[] e = mischmonat();

        List<String> hinweise = service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN);

        assertThat(hinweise).containsExactly("1 Einsatz liegt noch in der Zukunft.");
        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.FERTIG); // die Einsätze bleiben Fertig
        TerminZeile zeile = monatsZeile(gehaltId, OKTOBER);
        assertThat(zeile.status()).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(zeile.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(sicherungen()).isEqualTo(2);

        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT);

        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(e[2], D7)).isEqualTo(ArbeitStatus.KRANK);
        assertThat(monatsZeile(gehaltId, OKTOBER).status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isNull();
        assertThat(sicherungen()).isZero();
    }

    @Test
    void erhaltenMitDatumAusDemFormularMachtDasGleiche() {
        Long[] e = mischmonat();
        service.monatsStatusMitDatenSetzen(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN,
                new StatusDaten(null, null, LocalDate.of(2026, 10, 12)));
        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 12));
        // leeres Datum (Geplant) im Formular = Rückgängig
        service.monatsStatusMitDatenSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT, StatusDaten.LEER);
        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(monatsZeile(gehaltId, OKTOBER).erhaltenAm()).isNull();
    }

    @Test
    void eineZweiteSammelaktionLegtKeineDoppelteSicherungAnUndBehaeltDieAeltere() {
        Long[] e = mischmonat();
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);
        assertThat(sicherungen()).isEqualTo(2);
        // Der Nutzer setzt einen Einsatz selbst zurück, danach läuft die Sammelaktion noch einmal (auch über Erhalten)
        service.statusSetzen(e[0], D5, ArbeitStatus.GEPLANT);
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.ERHALTEN);
        assertThat(sicherungen()).isEqualTo(2); // höchstens eine Sicherung je Einsatz

        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(e[0], D5)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void einGeloeschterEinsatzNimmtSeineSicherungMit() {
        Long[] e = mischmonat();
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.FERTIG);
        service.terminLoeschen(e[0]);
        assertThat(sicherungen()).isEqualTo(1);
        service.monatsStatusSetzen(gehaltId, OKTOBER, ArbeitStatus.GEPLANT); // läuft ohne Fehler durch
        assertThat(service.statusAm(e[1], D6)).isEqualTo(ArbeitStatus.GEPLANT);
    }
}
