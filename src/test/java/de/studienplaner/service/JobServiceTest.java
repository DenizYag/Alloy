package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.repository.ArbeitStatusRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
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
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Jobs, Arbeitstermine, Status, Verdienst und Statistik im JobService (mit Test-Datenbank). Jetzt ist Donnerstag, der
 * 15.10.2026, 12:00 Uhr; der 12.10.2026 ist ein Montag.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class JobServiceTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 3, 1);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ArbeitStatusRepository statusRepository;
    @Autowired
    private KalendereintragRepository eintragRepository;
    @Autowired
    private StudiengangRepository studiengangRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    // ---------- Hilfen ----------

    private JobEingabe lohnJob(String name) {
        return new JobEingabe(name, "Firma", Verguetung.LOHN, new BigDecimal("12.50"), null, SEIT, null, Set.of(), null,
                null, null, null);
    }

    private JobEingabe gehaltJob(String name) {
        return new JobEingabe(name, "Firma", Verguetung.GEHALT, null, new BigDecimal("520.00"), SEIT, null, Set.of(),
                null, null, null, null);
    }

    private Long einzelTermin(Long jobId, LocalDate datum, LocalTime von, LocalTime bis) {
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, datum, von, bis, null, false, null, null,
                null, null));
    }

    /** Ein Arbeits-Eintrag ohne Job-Profil, wie er aus der Zeit vor der Pflicht stammt (Altbestand). */
    private Long altbestand(String titel, Set<DayOfWeek> tage, LocalDate start, LocalDate ende, LocalTime von,
                            LocalTime bis, String ort) {
        Kalendereintrag e = new Kalendereintrag(studiengangRepository.getReferenceById(profilId), KalenderArt.ARBEIT,
                titel);
        e.setWochentage(tage);
        e.setBeginn(von);
        e.setEnde(bis);
        e.setStartdatum(start);
        e.setEnddatum(ende);
        e.setOrt(ort);
        return eintragRepository.save(e).getId();
    }

    private TerminZeile zeileVon(Long eintragId, YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile() && z.eintragId().equals(eintragId)).findFirst().orElseThrow();
    }

    // ---------- Jobs ----------

    @Test
    void jobWirdAngelegtGeaendertUndGeloescht() {
        JobZeile angelegt = service.jobAnlegen(profilId, lohnJob("Kellner"));
        assertThat(angelegt.verguetungText()).isEqualTo("12,50 € / Std.");
        assertThat(angelegt.aktiv()).isTrue();

        JobZeile geaendert = service.jobAendern(angelegt.id(), new JobEingabe("Barkeeper", "Bar", Verguetung.GEHALT,
                new BigDecimal("99.00"), new BigDecimal("520"), SEIT, null, Set.of(), null, null, null, null));
        assertThat(geaendert.name()).isEqualTo("Barkeeper");
        assertThat(geaendert.verguetungText()).isEqualTo("520,00 € / Monat");
        // Der nicht passende Betrag (Stundenlohn bei GEHALT) wird verworfen.
        assertThat(geaendert.eingabe().stundenlohn()).isNull();

        service.jobLoeschen(angelegt.id());
        assertThat(service.jobsListe(profilId)).isEmpty();
    }

    @Test
    void jobNameIstProProfilEindeutigOhneBeachtungDerGrossKleinschreibung() {
        service.jobAnlegen(profilId, lohnJob("Kellner"));
        assertThatThrownBy(() -> service.jobAnlegen(profilId, lohnJob("kellner")))
                .hasMessage("Ein Job-Profil mit diesem Namen gibt es schon.");
    }

    @Test
    void jobEingabenWerdenGeprueft() {
        assertThatThrownBy(() -> service.jobAnlegen(profilId, lohnJob(" ")))
                .hasMessage("Gib einen Namen ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", " ", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, null, Set.of(), null, null, null, null)))
                .hasMessage("Gib den Arbeitgeber ein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, SEIT.minusDays(1), Set.of(), null, null, null, null)))
                .hasMessage("Das Ende darf nicht vor dem Beginn liegen.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN,
                BigDecimal.ZERO, null, SEIT, null, Set.of(), null, null, null, null)))
                .hasMessage("Der Betrag muss größer als 0 sein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.GEHALT, null,
                new BigDecimal("-5"), SEIT, null, Set.of(), null, null, null, null)))
                .hasMessage("Das Monatsgehalt muss größer als 0 sein.");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN,
                new BigDecimal("12.505"), null, SEIT, null, Set.of(), null, null, null, null)))
                .hasMessage("Beträge haben höchstens zwei Nachkommastellen.");
    }

    @Test
    void festeZeitenWerdenGeprueft() {
        // P7: Ende gleich Beginn ist ungültig; Ende vor Beginn ist eine Nachtschicht (Folgetag)
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, null, Set.of(DayOfWeek.MONDAY), LocalTime.of(16, 0),
                LocalTime.of(16, 0), null, null))).hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);
        assertThat(service.jobAnlegen(profilId, new JobEingabe("Nacht", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, null, Set.of(DayOfWeek.MONDAY), LocalTime.of(22, 0),
                LocalTime.of(6, 0), null, null)).festeZeitenText()).isEqualTo("Mo · 22:00–06:00 (+1)");
        // Zeiten, aber kein Wochentag
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("A", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, null, Set.of(), LocalTime.of(14, 0), LocalTime.of(16, 0), null,
                null))).hasMessage("Wähle mindestens einen Wochentag.");
        // gültig: wird als "Mo, Mi · 14:00–16:00" angezeigt
        JobZeile ok = service.jobAnlegen(profilId, new JobEingabe("B", "Firma", Verguetung.LOHN, new BigDecimal("12.50"),
                null, SEIT, null, Set.of(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY), LocalTime.of(14, 0),
                LocalTime.of(16, 0), null, null));
        assertThat(ok.festeZeitenText()).isEqualTo("Mo, Mi · 14:00–16:00");
    }

    @Test
    void jobMitTerminenKannNichtGeloeschtWerdenOhneTermineSchon() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long termin = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(14, 0), LocalTime.of(16, 0));

        assertThatThrownBy(() -> service.jobLoeschen(job.id())).hasMessage(
                "Zu diesem Job-Profil gibt es noch Einsätze. Beende das Job-Profil stattdessen mit einem Enddatum.");

        service.terminLoeschen(termin);
        service.jobLoeschen(job.id());
        assertThat(service.jobsListe(profilId)).isEmpty();
    }

    @Test
    void beendeteJobsSindNichtAktivUndStehenHinterDenAktiven() {
        service.jobAnlegen(profilId, new JobEingabe("Alt", "Firma", Verguetung.LOHN, new BigDecimal("10"), null, SEIT,
                LocalDate.of(2026, 6, 30), Set.of(), null, null, null, null));
        service.jobAnlegen(profilId, lohnJob("Zeitung"));
        service.jobAnlegen(profilId, lohnJob("Bar"));
        List<JobZeile> liste = service.jobsListe(profilId);
        assertThat(liste).extracting(JobZeile::name).containsExactly("Bar", "Zeitung", "Alt");
        assertThat(liste.get(2).aktiv()).isFalse();
    }

    // ---------- Termine: eine gemeinsame Datenquelle mit dem Kalender ----------

    @Test
    void terminUeberDenJobServiceIstEinKalendereintragDerArtArbeitMitJob() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(14, 0), LocalTime.of(16, 30));

        // Im Kalender: ein Eintrag der Art ARBEIT; der Titel ist der Jobname
        List<EintragZeile> eintraege = kalender.alleEintraege(profilId);
        assertThat(eintraege).hasSize(1);
        assertThat(eintraege.get(0).art()).isEqualTo(KalenderArt.ARBEIT);
        assertThat(eintraege.get(0).titel()).isEqualTo("Kellner");
        // der Kalender kennt Job und Status des Vorkommens
        KalenderTermin t = kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 12)).get(0);
        assertThat(t.arbeit().jobId()).isEqualTo(job.id());
        assertThat(t.arbeit().jobName()).isEqualTo("Kellner");
        assertThat(t.arbeit().status()).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(KalenderText.tooltip(t, null)).contains("Job-Profil: Kellner · Geplant");

        // 2 h 30 min x 12,50 € = 31,25 €
        TerminZeile zeile = zeileVon(id, OKTOBER);
        assertThat(zeile.minuten()).isEqualTo(150);
        assertThat(zeile.verdienst()).isEqualByComparingTo("31.25");
        assertThat(zeile.verdienstText()).isEqualTo("31,25 €");
        assertThat(zeile.stundenText()).isEqualTo("2,50 h");
        assertThat(zeile.zeitText()).isEqualTo("14:00–16:30");
    }

    @Test
    void imKalenderAngelegteArbeitErscheintImTrackerOhneJob() {
        altbestand("Aushilfe", Set.of(DayOfWeek.TUESDAY), LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 27),
                LocalTime.of(9, 0), LocalTime.of(13, 0), "Laden");

        List<TerminZeile> zeilen = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE);
        // Dienstage im Oktober ab dem 6.: 6., 13., 20., 27.
        assertThat(zeilen).hasSize(4);
        assertThat(zeilen).allSatisfy(z -> {
            assertThat(z.jobId()).isNull();
            assertThat(z.jobName()).isNull();
            assertThat(z.verdienst()).isNull();
            assertThat(z.verdienstText()).isEqualTo("–");
            assertThat(z.serie()).isTrue();
        });
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.OHNE_JOB)).hasSize(4);
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.job(job.id()))).isEmpty();
    }

    @Test
    void terminDesTrackersFolgtDenRegelnDesKalenders() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        assertThatThrownBy(() -> service.terminAnlegen(profilId, new TerminEingabe(job.id(), null, null,
                LocalTime.of(9, 0), LocalTime.of(10, 0), null, false, null, null, null, null)))
                .hasMessage("Gib das Datum ein.");
        // P7: 16–14 wäre eine Nachtschicht; ungültig bleibt Ende gleich Beginn.
        assertThatThrownBy(() -> einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(16, 0),
                LocalTime.of(16, 0))).hasMessage(ArbeitRechnung.ENDE_GLEICH_BEGINN);
        assertThatThrownBy(() -> service.terminAnlegen(profilId, new TerminEingabe(job.id(), null, null,
                LocalTime.of(9, 0), LocalTime.of(10, 0), null, true, Set.of(), null, null, null)))
                .hasMessage("Gib an, ab wann sich der Einsatz wiederholt.");
    }

    @Test
    void serieWirdGemeinsamGeaendertUndLiefertDieVorkommenImMonat() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = service.terminAnlegen(profilId, new TerminEingabe(job.id(), "Schicht", LocalDate.of(2026, 10, 5),
                LocalTime.of(18, 0), LocalTime.of(22, 0), "Bar", true, Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null));
        // Montage (5., 12., 19., 26.) und Freitage (2., 9., 16., 23., 30.) = 9 Termine plus die Monatszeile
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE)).hasSize(10).first()
                .satisfies(z -> assertThat(z.monatsZeile()).isTrue());

        // Eine Änderung gilt für die ganze Serie: neuer Titel und neue Zeit überall
        service.terminAendern(id, new TerminEingabe(job.id(), "Spätschicht", LocalDate.of(2026, 10, 5),
                LocalTime.of(19, 0), LocalTime.of(23, 0), "Bar", true, Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), null));
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream().filter(z -> !z.monatsZeile()).toList())
                .allSatisfy(z -> {
            assertThat(z.titel()).isEqualTo("Spätschicht");
            assertThat(z.zeitText()).isEqualTo("19:00–23:00");
        });
    }

    @Test
    void terminDetailLiefertDieWerteFuerDasFormular() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long einzeln = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(14, 0), LocalTime.of(16, 0));
        JobService.TerminDetail d = service.terminDetail(einzeln, LocalDate.of(2026, 10, 12));
        assertThat(d.woechentlich()).isFalse();
        assertThat(d.jobId()).isEqualTo(job.id());
        assertThat(d.datum()).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(d.status()).isEqualTo(ArbeitStatus.GEPLANT);

        Long serie = service.terminAnlegen(profilId, new TerminEingabe(job.id(), "S", LocalDate.of(2026, 10, 5),
                LocalTime.of(9, 0), LocalTime.of(10, 0), null, true, Set.of(DayOfWeek.MONDAY),
                LocalDate.of(2026, 10, 5), null, null));
        JobService.TerminDetail ds = service.terminDetail(serie, LocalDate.of(2026, 10, 12));
        assertThat(ds.woechentlich()).isTrue();
        assertThat(ds.wiederholtBis()).isNull();
        assertThat(ds.wochentage()).containsExactly(DayOfWeek.MONDAY);
    }

    // ---------- Status pro Vorkommen ----------

    @Test
    void statusGiltProVorkommenEinerSerie() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = service.terminAnlegen(profilId, new TerminEingabe(job.id(), null, LocalDate.of(2026, 10, 5),
                LocalTime.of(9, 0), LocalTime.of(11, 0), null, true, Set.of(DayOfWeek.MONDAY),
                LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 26), null));

        service.statusSetzen(id, LocalDate.of(2026, 10, 5), ArbeitStatus.ERHALTEN);
        service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.FERTIG);

        List<TerminZeile> zeilen = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile()).toList();
        assertThat(zeilen).extracting(TerminZeile::status).containsExactly(ArbeitStatus.ERHALTEN, ArbeitStatus.FERTIG,
                ArbeitStatus.GEPLANT, ArbeitStatus.GEPLANT);
        // dieselbe Information kommt im Kalender an
        assertThat(kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 5)).get(0).arbeit().status())
                .isEqualTo(ArbeitStatus.ERHALTEN);
        // Reihenfolge wird nicht erzwungen: von Geplant direkt auf Erhalten ging; zurück auf Geplant ebenso.
        service.statusSetzen(id, LocalDate.of(2026, 10, 5), ArbeitStatus.GEPLANT);
        assertThat(service.statusAm(id, LocalDate.of(2026, 10, 5))).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(statusRepository.findByEintragId(id)).hasSize(1); // GEPLANT löscht die Zeile
    }

    @Test
    void einVorkommenInDerZukunftKannNurGeplantSein() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 16), LocalTime.of(9, 0), LocalTime.of(11, 0));

        assertThatThrownBy(() -> service.statusSetzen(id, LocalDate.of(2026, 10, 16), ArbeitStatus.FERTIG))
                .hasMessage(StatusRegeln.ZUKUNFT_EINSATZ);
        service.statusSetzen(id, LocalDate.of(2026, 10, 16), ArbeitStatus.GEPLANT); // erlaubt
        assertThat(service.erlaubteStatus(LocalDate.of(2026, 10, 16)))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.AUSGEFALLEN);
        assertThat(service.erlaubteStatus(LocalDate.of(2026, 10, 15))).containsExactlyElementsOf(StatusRegeln.alle(StatusRegeln.Ebene.EINSATZ_LOHN));

        // Heute ist erlaubt: Der Tag hat begonnen.
        Long heute = einzelTermin(job.id(), LocalDate.of(2026, 10, 15), LocalTime.of(9, 0), LocalTime.of(11, 0));
        service.statusSetzen(heute, LocalDate.of(2026, 10, 15), ArbeitStatus.FERTIG);
        assertThat(service.statusAm(heute, LocalDate.of(2026, 10, 15))).isEqualTo(ArbeitStatus.FERTIG);
    }

    @Test
    void terminOhneJobHatStatusProVorkommenAberKeinenVerdienst() {
        Long id = altbestand("Aushilfe", Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 10, 12),
                LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0), null);
        service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.FERTIG);

        TerminZeile zeile = zeileVon(id, OKTOBER);
        assertThat(zeile.jobId()).isNull();
        assertThat(zeile.status()).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(zeile.verdienst()).isNull();
        assertThat(zeile.verdienstText()).isEqualTo("–");
        // Neue Einsätze brauchen eine Job-Profil.
        assertThatThrownBy(() -> einzelTermin(null, LocalDate.of(2026, 10, 13), LocalTime.of(9, 0),
                LocalTime.of(11, 0))).hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
    }

    @Test
    void unbekanntesVorkommenUndFalscherEintragWerdenAbgelehnt() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));
        assertThatThrownBy(() -> service.statusSetzen(id, LocalDate.of(2026, 10, 13), ArbeitStatus.FERTIG))
                .hasMessage("Dieses Vorkommen gibt es nicht.");

        Long vorlesung = kalender.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNG, "Übung", null, null,
                null, Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0), LocalDate.of(2026, 10, 5),
                null, null, null, null, null, null, null)).id();
        assertThatThrownBy(() -> service.statusSetzen(vorlesung, LocalDate.of(2026, 10, 12), ArbeitStatus.FERTIG))
                .hasMessage("Dieser Eintrag ist kein Arbeitseinsatz.");
    }

    @Test
    void loeschenEinesTerminsEntferntSeinenStatus() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));
        service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.ERHALTEN);
        assertThat(statusRepository.findByEintragId(id)).hasSize(1);

        service.terminLoeschen(id);

        assertThat(statusRepository.findByEintragId(id)).isEmpty();
        assertThat(kalender.alleEintraege(profilId)).isEmpty();
    }

    @Test
    void imKalenderGeloeschteArbeitEntferntAuchIhrenStatus() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));
        service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.FERTIG);

        kalender.eintragLoeschen(id); // der Kalender löscht, nicht der Tracker

        assertThat(statusRepository.findByEintragId(id)).isEmpty();
    }

    @Test
    void verschiebtSichEinEinzelnerEinsatzBleibtSeinStatusAmNeuenTag() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));
        service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.ERHALTEN);

        // Der Termin zieht auf den 13.10. (nicht in der Zukunft): Der Status geht mit, nichts wird still gelöscht.
        service.terminAendern(id, new TerminEingabe(job.id(), null, LocalDate.of(2026, 10, 13), LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));

        assertThat(statusRepository.findByEintragId(id)).hasSize(1);
        assertThat(service.statusAm(id, LocalDate.of(2026, 10, 13))).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(service.statusAm(id, LocalDate.of(2026, 10, 12))).isEqualTo(ArbeitStatus.GEPLANT);
    }

    // ---------- Gehalt ----------

    @Test
    void gehaltJobHatEineMonatszeileMitMonatsstatusUndTermineOhneEigenenStatus() {
        JobZeile job = service.jobAnlegen(profilId, gehaltJob("Werkstudent"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(13, 0));

        List<TerminZeile> zeilen = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE);
        // zuerst die Monatszeile, dann der Termin
        assertThat(zeilen).hasSize(2);
        TerminZeile gehalt = zeilen.get(0);
        assertThat(gehalt.monatsZeile()).isTrue();
        assertThat(gehalt.titel()).isEqualTo("Gehalt");
        assertThat(gehalt.verdienstText()).isEqualTo("520,00 €");
        assertThat(gehalt.status()).isEqualTo(ArbeitStatus.GEPLANT);
        TerminZeile termin = zeilen.get(1);
        assertThat(termin.status()).isEqualTo(ArbeitStatus.GEPLANT); // auch Gehalt-Einsätze haben ein Statussymbol
        assertThat(termin.verdienst()).isNull();
        assertThat(termin.gehaltJob()).isTrue();
        // im Kalender: Statussymbol mit den vier Werten des Gehalts
        assertThat(kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 12)).get(0).arbeit().statusWerte(LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 15)))
                .containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.KRANK, ArbeitStatus.AUSGEFALLEN);

        // Die Zahlung gehört zum Monat; am Einsatz selbst gibt es Abgeschickt und Erhalten nicht.
        assertThatThrownBy(() -> service.statusSetzen(id, LocalDate.of(2026, 10, 12), ArbeitStatus.ERHALTEN))
                .hasMessageContaining("nur Geplant, Fertig, Krank und Ausgefallen");
        service.monatsStatusSetzen(job.id(), OKTOBER, ArbeitStatus.ERHALTEN);
        assertThat(service.monatsStatus(job.id(), OKTOBER)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).get(0).status())
                .isEqualTo(ArbeitStatus.ERHALTEN);
        // und wieder zurück auf Geplant (löscht die Zeile)
        service.monatsStatusSetzen(job.id(), OKTOBER, ArbeitStatus.GEPLANT);
        assertThat(service.monatsStatus(job.id(), OKTOBER)).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void erhaltenGehtBeimGehaltJederzeit() {
        JobZeile job = service.jobAnlegen(profilId, gehaltJob("Werkstudent"));
        service.monatsStatusSetzen(job.id(), YearMonth.of(2026, 11), ArbeitStatus.ERHALTEN); // auch vor dem Monatsanfang
        service.monatsStatusSetzen(job.id(), YearMonth.of(2026, 11), ArbeitStatus.GEPLANT); // nimmt es zurück
        // der laufende Monat hat begonnen
        service.monatsStatusSetzen(job.id(), OKTOBER, ArbeitStatus.ERHALTEN);
        // Abgeschickt gibt es für die Monatszeile nicht (Ausweg im Text)
        assertThatThrownBy(() -> service.monatsStatusSetzen(job.id(), OKTOBER, ArbeitStatus.ABGESCHICKT))
                .hasMessage(StatusRegeln.NUR_GEHALT_MONAT);
    }

    @Test
    void gehaltGibtEsNurInBeschaeftigtenMonaten() {
        JobZeile job = service.jobAnlegen(profilId, new JobEingabe("Werkstudent", "Firma", Verguetung.GEHALT, null,
                new BigDecimal("520"), LocalDate.of(2026, 5, 20), LocalDate.of(2026, 8, 10), Set.of(), null, null,
                null, null));
        // vor Seit
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 4), JobFilter.ALLE)).isEmpty();
        // im Seit-Monat und im Bis-Monat: ja
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 5), JobFilter.ALLE)).hasSize(1);
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 8), JobFilter.ALLE)).hasSize(1);
        // nach Bis
        assertThat(service.termineImMonat(profilId, YearMonth.of(2026, 9), JobFilter.ALLE)).isEmpty();
        assertThatThrownBy(() -> service.monatsStatusSetzen(job.id(), YearMonth.of(2026, 9), ArbeitStatus.GEPLANT))
                .hasMessage("Das Job-Profil ist in diesem Monat nicht beschäftigt.");
    }

    @Test
    void denMonatsstatusSetztManNurBeiGehalt() {
        JobZeile lohn = service.jobAnlegen(profilId, lohnJob("Kellner"));
        assertThatThrownBy(() -> service.monatsStatusSetzen(lohn.id(), OKTOBER, ArbeitStatus.FERTIG))
                .hasMessage(StatusRegeln.LOHN_MONAT_GRUND);
    }

    // ---------- Warnungen ----------

    @Test
    void terminAusserhalbDerBeschaeftigungWarntAberSpeichert() {
        JobZeile job = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, LocalDate.of(2026, 10, 14), null, Set.of(), null, null, null, null));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));

        TerminZeile zeile = zeileVon(id, OKTOBER);
        assertThat(zeile.warnungen()).containsExactly(
                new Warnung(WarnFeld.DATUM, "Einsatz liegt außerhalb der Beschäftigung."));
        // Der Job selbst warnt: Es gibt Termine vor dem Beginn.
        assertThat(service.jobDetail(job.id()).warnungen())
                .containsExactly(new Warnung(WarnFeld.SEIT, "Es gibt Einsätze vor dem Beginn der Beschäftigung."));
    }

    // ---------- Statistik ----------

    @Test
    void monatsStatistikTrenntNachStatusUndFiltertNachJob() {
        JobZeile kellner = service.jobAnlegen(profilId, lohnJob("Kellner"));
        JobZeile werk = service.jobAnlegen(profilId, gehaltJob("Werkstudent"));
        Long a = einzelTermin(kellner.id(), LocalDate.of(2026, 10, 1), LocalTime.of(14, 0), LocalTime.of(16, 30));
        Long b = einzelTermin(kellner.id(), LocalDate.of(2026, 10, 2), LocalTime.of(14, 0), LocalTime.of(16, 30));
        einzelTermin(kellner.id(), LocalDate.of(2026, 10, 20), LocalTime.of(14, 0), LocalTime.of(16, 30)); // Zukunft
        einzelTermin(werk.id(), LocalDate.of(2026, 10, 5), LocalTime.of(9, 0), LocalTime.of(13, 0));
        service.statusSetzen(a, LocalDate.of(2026, 10, 1), ArbeitStatus.ERHALTEN);
        service.statusSetzen(b, LocalDate.of(2026, 10, 2), ArbeitStatus.FERTIG);
        service.monatsStatusSetzen(werk.id(), OKTOBER, ArbeitStatus.ERHALTEN);

        MonatsStatistik alle = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(alle.einsaetze()).isEqualTo(4);
        assertThat(alle.minutenGesamt()).isEqualTo(150 * 3 + 240);
        assertThat(alle.minutenGeleistet()).isEqualTo(150 * 2 + 240); // der 20.10. liegt in der Zukunft
        assertThat(alle.erhalten()).isEqualByComparingTo("551.25"); // 31,25 € Einsatz + 520 € Gehalt
        assertThat(alle.fertig()).isEqualByComparingTo("31.25");
        assertThat(alle.abgeschickt()).isEqualByComparingTo("0.00");
        assertThat(alle.geplant()).isEqualByComparingTo("31.25");
        assertThat(alle.gesamt()).isEqualByComparingTo("613.75");
        assertThat(alle.offen()).isEqualByComparingTo("31.25");

        MonatsStatistik nurKellner = service.monatsStatistik(profilId, OKTOBER, JobFilter.job(kellner.id()));
        assertThat(nurKellner.einsaetze()).isEqualTo(3);
        assertThat(nurKellner.gesamt()).isEqualByComparingTo("93.75");
    }

    @Test
    void statuswechselVeraendertDieMonatsstatistikSofort() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 1), LocalTime.of(14, 0), LocalTime.of(16, 30));

        MonatsStatistik geplant = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(geplant.minutenGesamt()).isEqualTo(150);
        assertThat(geplant.minutenGeleistet()).isZero(); // nur geplant: nichts geleistet, auch wenn das Datum vorbei ist
        assertThat(geplant.geplant()).isEqualByComparingTo("31.25");

        service.statusSetzen(id, LocalDate.of(2026, 10, 1), ArbeitStatus.FERTIG);
        MonatsStatistik fertig = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(fertig.minutenGeleistet()).isEqualTo(150);
        assertThat(fertig.geplant()).isEqualByComparingTo("0.00");
        assertThat(fertig.fertig()).isEqualByComparingTo("31.25");

        service.statusSetzen(id, LocalDate.of(2026, 10, 1), ArbeitStatus.AUSGEFALLEN);
        MonatsStatistik ausgefallen = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(ausgefallen.einsaetze()).isZero();
        assertThat(ausgefallen.minutenGesamt()).isZero();
        assertThat(ausgefallen.gesamt()).isEqualByComparingTo("0.00");
        assertThat(ausgefallen.wochenstunden()).isEmpty();
    }

    @Test
    void statusDatenWerdenGespeichertUndBeimZuruecksetzenGeloescht() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 1), LocalTime.of(14, 0), LocalTime.of(16, 0));
        LocalDate tag = LocalDate.of(2026, 10, 1);

        service.statusSetzen(id, tag, ArbeitStatus.ERHALTEN); // Geplant direkt Erhalten: übersprungene Daten bleiben leer
        TerminZeile erhalten = zeileVon(id, OKTOBER);
        assertThat(erhalten.daten()).isEqualTo(new StatusDaten(null, null, LocalDate.of(2026, 10, 15)));

        uhr.setzen("2026-10-20T12:00:00Z");
        service.statusSetzen(id, tag, ArbeitStatus.ABGESCHICKT); // zurück auf einen früheren Status
        assertThat(zeileVon(id, OKTOBER).daten())
                .isEqualTo(new StatusDaten(null, LocalDate.of(2026, 10, 20), null));
        // dieselben Daten kennt der Kalender (für den Tooltip)
        assertThat(kalender.termineAmTag(profilId, tag).get(0).arbeit().daten().abgeschicktAm())
                .isEqualTo(LocalDate.of(2026, 10, 20));
    }

    @Test
    void ausgefallenIstAuchInDerZukunftErlaubtAberNichtBeiGehaltMonaten() {
        JobZeile lohn = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long id = einzelTermin(lohn.id(), LocalDate.of(2026, 10, 30), LocalTime.of(9, 0), LocalTime.of(11, 0));
        service.statusSetzen(id, LocalDate.of(2026, 10, 30), ArbeitStatus.AUSGEFALLEN);
        assertThat(service.statusAm(id, LocalDate.of(2026, 10, 30))).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThatThrownBy(() -> service.statusSetzen(id, LocalDate.of(2026, 10, 30), ArbeitStatus.FERTIG))
                .hasMessage(StatusRegeln.ZUKUNFT_EINSATZ);

        JobZeile gehalt = service.jobAnlegen(profilId, gehaltJob("Werkstudent"));
        assertThatThrownBy(() -> service.monatsStatusSetzen(gehalt.id(), OKTOBER, ArbeitStatus.AUSGEFALLEN))
                .hasMessage(StatusRegeln.NUR_GEHALT_MONAT);
    }

    @Test
    void honorarMitEinheitWirdImEinsatzUndInDerAnzeigeGerechnet() {
        JobZeile job = service.jobAnlegen(profilId, new JobEingabe("Nachhilfe", "Firma", Verguetung.LOHN,
                new BigDecimal("25.00"), null, SEIT, null, Set.of(), null, null, null, null, 45));
        assertThat(job.verguetungText()).isEqualTo("25,00 € / 45 Min.");
        Long id = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(14, 0), LocalTime.of(15, 30));
        assertThat(zeileVon(id, OKTOBER).verdienst()).isEqualByComparingTo("50.00");
        assertThatThrownBy(() -> service.jobAnlegen(profilId, new JobEingabe("X", "Firma", Verguetung.LOHN,
                new BigDecimal("25.00"), null, SEIT, null, Set.of(), null, null, null, null, 0)))
                .hasMessage("Die Einheit muss zwischen 1 und 1440 Minuten liegen.");
    }

    @Test
    void titelIstOptionalUndKalenderZeigenDenNamenDerTaetigkeit() {
        JobZeile job = service.jobAnlegen(profilId, lohnJob("Kellner"));
        Long ohneTitel = einzelTermin(job.id(), LocalDate.of(2026, 10, 12), LocalTime.of(9, 0), LocalTime.of(11, 0));
        Long mitTitel = service.terminAnlegen(profilId, new TerminEingabe(job.id(), "Sonderschicht",
                LocalDate.of(2026, 10, 13), LocalTime.of(9, 0), LocalTime.of(11, 0), null, false, null, null, null, null));

        TerminZeile leer = zeileVon(ohneTitel, OKTOBER);
        assertThat(leer.titel()).isEmpty(); // die Tabelle zeigt "–"
        assertThat(leer.anzeigeTitel()).isEqualTo("Kellner");
        assertThat(zeileVon(mitTitel, OKTOBER).titel()).isEqualTo("Sonderschicht");
        // Kalender und Listen zeigen den Namen der Job-Profil als Anzeigetitel
        assertThat(kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 12)).get(0).titel()).isEqualTo("Kellner");
        assertThat(kalender.termineAmTag(profilId, LocalDate.of(2026, 10, 13)).get(0).titel()).isEqualTo("Sonderschicht");
    }

    @Test
    void wochenstundenJeTaetigkeitKommenAusDemService() {
        JobZeile kellner = service.jobAnlegen(profilId, lohnJob("Kellner"));
        einzelTermin(kellner.id(), LocalDate.of(2026, 10, 12), LocalTime.of(8, 0), LocalTime.of(16, 0));
        altbestand("Aushilfe", Set.of(DayOfWeek.TUESDAY), LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 13),
                LocalTime.of(8, 0), LocalTime.of(12, 0), null);
        MonatsStatistik s = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(s.wochenstunden()).extracting(MonatsStatistik.WochenStunden::name)
                .containsExactly("Kellner", "Ohne Job-Profil");
        // 8 h bzw. 4 h im Oktober (31 Tage): 8 * 7 / 31 = 1,81 bzw. 0,90
        assertThat(s.wochenstunden().get(0).stunden()).isEqualByComparingTo("1.81");
        assertThat(s.wochenstunden().get(1).stunden()).isEqualByComparingTo("0.90");
    }

    @Test
    void jobStatistikRechnetUeberDieLaufzeit() {
        JobZeile job = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Firma", Verguetung.LOHN,
                new BigDecimal("12.50"), null, LocalDate.of(2026, 8, 20), null, Set.of(), null, null, null, null));
        Long a = einzelTermin(job.id(), LocalDate.of(2026, 8, 25), LocalTime.of(10, 0), LocalTime.of(15, 0));
        einzelTermin(job.id(), LocalDate.of(2026, 9, 10), LocalTime.of(10, 0), LocalTime.of(13, 0));
        einzelTermin(job.id(), LocalDate.of(2026, 10, 14), LocalTime.of(10, 0), LocalTime.of(12, 0));
        einzelTermin(job.id(), LocalDate.of(2026, 10, 30), LocalTime.of(10, 0), LocalTime.of(20, 0)); // Zukunft
        service.statusSetzen(a, LocalDate.of(2026, 8, 25), ArbeitStatus.ERHALTEN);

        JobStatistik s = service.jobStatistik(job.id());
        assertThat(s.monate()).isEqualTo(3);
        assertThat(s.termine()).isEqualTo(3);
        assertThat(s.minutenGesamt()).isEqualTo(600);
        assertThat(s.stundenProMonat()).isEqualByComparingTo("3.33");
        assertThat(s.gesamtVerdienst()).isEqualByComparingTo("125.00");
        assertThat(s.erhalten()).isEqualByComparingTo("62.50");
        assertThat(s.seit()).isEqualTo(LocalDate.of(2026, 8, 20));
    }
}
