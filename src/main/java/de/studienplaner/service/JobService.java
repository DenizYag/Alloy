package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.ArbeitStatusEintrag;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Job;
import de.studienplaner.model.JobMonatStatus;
import de.studienplaner.model.MonatFertigSicherung;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.model.StundenkontoBuchung;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.ArbeitStatusRepository;
import de.studienplaner.repository.JobMonatStatusRepository;
import de.studienplaner.repository.MonatFertigSicherungRepository;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.repository.StundenkontoBuchungRepository;
import de.studienplaner.repository.StundenkontoKorrekturRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Der Arbeit: Jobs und Arbeitstermine mit Status und Verdienst. Ein Arbeitstermin ist ein Kalendereintrag der Art
 * ARBEIT plus Job und Status pro Vorkommen; es gibt keine zweite Kopie. Tracker und Kalender zeigen dieselben Daten:
 * ein im Tracker angelegter Termin erscheint im Kalender, ein im Kalender angelegter Arbeitseintrag erscheint im
 * Tracker (ohne Job). Alle Regeln stehen hier, die UI zeigt nur an.
 * <ul>
 *   <li>Lohn: Status pro Vorkommen, Verdienst = Stunden × Stundenlohn. Gehalt: Status pro Monat ("Gehalt Oktober 2026"),
 *       die Termine zählen nur Stunden. Ohne Job: kein Verdienst, Status pro Vorkommen möglich.</li>
 *   <li>Ein Vorkommen in der Zukunft kann nur GEPLANT sein; ein Monat kann erst auf Fertig/Abgeschickt/Erhalten, wenn er
 *       begonnen hat. Die Reihenfolge der Status wird nicht erzwungen.</li>
 * </ul>
 */
@Service
@Transactional
public class JobService {

    private static final BigDecimal HOECHSTBETRAG = new BigDecimal("100000");

    public static final String ZUKUNFT_TERMIN = StatusRegeln.ZUKUNFT_EINSATZ;
    public static final String JOB_HAT_TERMINE =
            Sprache.t("Zu diesem Job-Profil gibt es noch Einsätze. Beende das Job-Profil stattdessen mit einem Enddatum.",
                    "This job profile still has shifts. End the job profile with an end date instead.");

    private final JobRepository jobRepository;
    private final KalendereintragRepository eintragRepository;
    private final StudiengangRepository studiengangRepository;
    private final ArbeitStatusRepository statusRepository;
    private final JobMonatStatusRepository monatStatusRepository;
    private final StundenkontoKorrekturRepository korrekturRepository;
    private final StundenkontoBuchungRepository buchungRepository;
    private final KalenderService kalender;
    private final MonatFertigSicherungRepository sicherungRepository;

    public JobService(JobRepository jobRepository, KalendereintragRepository eintragRepository,
                      StudiengangRepository studiengangRepository, ArbeitStatusRepository statusRepository,
                      JobMonatStatusRepository monatStatusRepository,
                      StundenkontoKorrekturRepository korrekturRepository, StundenkontoBuchungRepository buchungRepository,
                      KalenderService kalender, MonatFertigSicherungRepository sicherungRepository,
                      org.springframework.beans.factory.ObjectProvider<EinstellungService> einstellungen) {
        this.einstellungen = einstellungen;
        this.jobRepository = jobRepository;
        this.eintragRepository = eintragRepository;
        this.studiengangRepository = studiengangRepository;
        this.statusRepository = statusRepository;
        this.monatStatusRepository = monatStatusRepository;
        this.korrekturRepository = korrekturRepository;
        this.buchungRepository = buchungRepository;
        this.kalender = kalender;
        this.sicherungRepository = sicherungRepository;
    }

    // ================= Datenzeilen für die UI =================

    /** Alle Eingabefelder eines Jobs. Der nicht passende Betrag (Gehalt bei LOHN) wird beim Speichern verworfen. */
    public record JobEingabe(String name, String arbeitgeber, Verguetung verguetung, BigDecimal stundenlohn,
                             BigDecimal monatsgehalt, LocalDate seit, LocalDate bis, Set<DayOfWeek> festeTage,
                             LocalTime zeitVon, LocalTime zeitBis, String ort, String kommentar,
                             Integer einheitMinuten, Gehaltsart gehaltsart, BigDecimal sollStundenProWoche,
                             BigDecimal wochenProMonat, BigDecimal startsaldoStunden, Integer wegMinuten) {

        /** Ohne Wegzeit. */
        public JobEingabe(String name, String arbeitgeber, Verguetung verguetung, BigDecimal stundenlohn,
                          BigDecimal monatsgehalt, LocalDate seit, LocalDate bis, Set<DayOfWeek> festeTage,
                          LocalTime zeitVon, LocalTime zeitBis, String ort, String kommentar,
                          Integer einheitMinuten, Gehaltsart gehaltsart, BigDecimal sollStundenProWoche,
                          BigDecimal wochenProMonat, BigDecimal startsaldoStunden) {
            this(name, arbeitgeber, verguetung, stundenlohn, monatsgehalt, seit, bis, festeTage, zeitVon, zeitBis, ort, kommentar,
                    einheitMinuten, gehaltsart, sollStundenProWoche, wochenProMonat, startsaldoStunden, null);
        }

        /** Ohne Stundenkonto (keine Soll-Stunden). */
        public JobEingabe(String name, String arbeitgeber, Verguetung verguetung, BigDecimal stundenlohn,
                          BigDecimal monatsgehalt, LocalDate seit, LocalDate bis, Set<DayOfWeek> festeTage,
                          LocalTime zeitVon, LocalTime zeitBis, String ort, String kommentar, Integer einheitMinuten,
                          Gehaltsart gehaltsart) {
            this(name, arbeitgeber, verguetung, stundenlohn, monatsgehalt, seit, bis, festeTage, zeitVon, zeitBis,
                    ort, kommentar, einheitMinuten, gehaltsart, null, null, null);
        }

        /** Ohne Gehaltsart (null = festes Monatsgehalt). */
        public JobEingabe(String name, String arbeitgeber, Verguetung verguetung, BigDecimal stundenlohn,
                          BigDecimal monatsgehalt, LocalDate seit, LocalDate bis, Set<DayOfWeek> festeTage,
                          LocalTime zeitVon, LocalTime zeitBis, String ort, String kommentar, Integer einheitMinuten) {
            this(name, arbeitgeber, verguetung, stundenlohn, monatsgehalt, seit, bis, festeTage, zeitVon, zeitBis,
                    ort, kommentar, einheitMinuten, null);
        }

        /** Ohne Einheit: Der Betrag gilt je Stunde (60 Minuten). */
        public JobEingabe(String name, String arbeitgeber, Verguetung verguetung, BigDecimal stundenlohn,
                          BigDecimal monatsgehalt, LocalDate seit, LocalDate bis, Set<DayOfWeek> festeTage,
                          LocalTime zeitVon, LocalTime zeitBis, String ort, String kommentar) {
            this(name, arbeitgeber, verguetung, stundenlohn, monatsgehalt, seit, bis, festeTage, zeitVon, zeitBis,
                    ort, kommentar, null);
        }
    }

    /**
     * Eine Zeile der Jobtabelle.
     *
     * @param festeZeitenText "Mo, Mi · 14:00–16:00" oder null
     * @param aktiv           false bei beendeten Jobs (Bis liegt in der Vergangenheit)
     * @param eingabe         die gespeicherten Werte, damit das Formular beim Bearbeiten gefüllt werden kann
     * @param wirksamerBeginn "seit", sonst das Datum des ersten Einsatzes; null ohne beides
     */
    public record JobZeile(Long id, String name, String arbeitgeber, Verguetung verguetung, String verguetungText,
                           String verguetungVoll, LocalDate seit, LocalDate bis, String festeZeitenText, boolean aktiv,
                           List<Warnung> warnungen, JobEingabe eingabe, LocalDate wirksamerBeginn) {

        /** Hat das Job-Profil ein Stundenkonto? Gehalt (monatlich) mit vereinbarten Stunden, nicht bei Ist-Stunden. */
        public boolean hatStundenkonto() {
            return verguetung == Verguetung.GEHALT && eingabe.gehaltsart() != Gehaltsart.NACH_STUNDEN
                    && Stundenkonto.hatKonto(eingabe.sollStundenProWoche());
        }
    }

    /** Alle Eingabefelder eines Arbeitstermins (Formular des Trackers). */
    public record TerminEingabe(Long jobId, String titel, LocalDate datum, LocalTime beginn, LocalTime ende,
                                String ort, boolean woechentlich, Set<DayOfWeek> wochentage,
                                LocalDate wiederholtVon, LocalDate wiederholtBis, String kommentar) {
    }

    /** Gilt eine Änderung oder das Löschen nur für einen Einsatz oder für alle Einsätze der Serie? */
    public enum Umfang {
        NUR_DIESER, SERIE
    }

    /**
     * Eine neue Job-Profil, die zusammen mit dem Einsatz angelegt wird (kompakter Block im Einsatz-Formular). Der Betrag ist
     * bei Lohn der Betrag je Einheit, bei Gehalt das Monatsgehalt; feste Zeiten ergänzt man später im Tab "Job-Profile".
     */
    public record NeueTaetigkeit(String name, Verguetung verguetung, BigDecimal betrag, Integer einheitMinuten,
                                 LocalDate seit, String arbeitgeber, Gehaltsart gehaltsart,
                                 BigDecimal sollStundenProWoche) {

        /** Ohne Soll-Stunden (kein Stundenkonto). */
        public NeueTaetigkeit(String name, Verguetung verguetung, BigDecimal betrag, Integer einheitMinuten,
                              LocalDate seit, String arbeitgeber, Gehaltsart gehaltsart) {
            this(name, verguetung, betrag, einheitMinuten, seit, arbeitgeber, gehaltsart, null);
        }

        /** Ohne Gehaltsart (festes Monatsgehalt). */
        public NeueTaetigkeit(String name, Verguetung verguetung, BigDecimal betrag, Integer einheitMinuten,
                              LocalDate seit, String arbeitgeber) {
            this(name, verguetung, betrag, einheitMinuten, seit, arbeitgeber, null, null);
        }
    }

    /**
     * Alles, was das Einsatz-Formular zum Bearbeiten braucht: die Werte des gewählten Tages (Serie plus Ausnahme),
     * die Werte der Serie und die Wiederholung.
     *
     * @param serie         der Einsatz gehört zu einer Serie (mehr als ein Datum)
     * @param datum         das Datum, an dem das Vorkommen steht (bei einem verschobenen das neue Datum)
     * @param ursprung      der ursprüngliche Tag des Vorkommens: seine Identität für Status, Ausnahmen und Verschieben
     * @param hatAbweichung dieser Tag hat eine Ausnahme
     * @param status        Status dieses Vorkommens; null bei Gehalt-Job-Profile
     */
    public record EinsatzDetail(Long eintragId, Long jobId, boolean gehaltJob, boolean serie, LocalDate datum,
                                String titel, LocalTime beginn, LocalTime ende, String ort, String kommentar,
                                String serieTitel, LocalTime serieBeginn, LocalTime serieEnde, String serieOrt,
                                String serieKommentar, boolean hatAbweichung, Set<DayOfWeek> wochentage,
                                LocalDate wiederholtVon, LocalDate wiederholtBis, ArbeitStatus status,
                                StatusDaten statusDaten, LocalDate ursprung) {
    }

    /**
     * Eine Zeile der Terminliste: ein Vorkommen oder (bei Gehalt-Jobs) die Monatszeile "Gehalt Oktober 2026".
     *
     * @param monatsZeile true bei der Monatszeile eines Gehalt-Jobs
     * @param verdienst   bei Lohn Stunden × Stundenlohn, bei der Gehaltszeile das Monatsgehalt, sonst null
     * @param status      Status des Vorkommens bzw. der Gehaltszahlung; null = kein Statussymbol (Termin eines Gehalt-Jobs)
     * @param monat       der Monat (bei der Gehaltszeile; sonst der Monat des Datums)
     * @param serie       der Eintrag wiederholt sich (eine Änderung gilt für alle Termine der Serie)
     * @param gehaltJob   der Termin gehört zu einem Gehalt-Job
     */
    public record TerminZeile(boolean monatsZeile, Long eintragId, LocalDate datum, Long jobId, String jobName,
                              String titel, LocalTime von, LocalTime bis, int minuten, BigDecimal verdienst,
                              String ort, ArbeitStatus status, YearMonth monat, List<Warnung> warnungen,
                              boolean serie, boolean gehaltJob, StatusDaten daten, Gehaltsart gehaltsart,
                              Integer saldoMinuten, LocalDate ursprung, String berechnungText, boolean trenner) {

        /** Ohne Angabe zur Trennzeile (die meisten Zeilen). */
        public TerminZeile(boolean monatsZeile, Long eintragId, LocalDate datum, Long jobId, String jobName,
                           String titel, LocalTime von, LocalTime bis, int minuten, BigDecimal verdienst,
                           String ort, ArbeitStatus status, YearMonth monat, List<Warnung> warnungen,
                           boolean serie, boolean gehaltJob, StatusDaten daten, Gehaltsart gehaltsart,
                           Integer saldoMinuten, LocalDate ursprung, String berechnungText) {
            this(monatsZeile, eintragId, datum, jobId, jobName, titel, von, bis, minuten, verdienst, ort, status, monat,
                    warnungen, serie, gehaltJob, daten, gehaltsart, saldoMinuten, ursprung, berechnungText, false);
        }

        /** Ohne ursprünglichen Tag: Das Vorkommen ist nicht verschoben. */
        public TerminZeile {
            if (ursprung == null) {
                ursprung = datum;
            }
        }

        /** Mit Berechnungsart und Saldo, ohne ursprünglichen Tag. */
        public TerminZeile(boolean monatsZeile, Long eintragId, LocalDate datum, Long jobId, String jobName,
                           String titel, LocalTime von, LocalTime bis, int minuten, BigDecimal verdienst,
                           String ort, ArbeitStatus status, YearMonth monat, List<Warnung> warnungen,
                           boolean serie, boolean gehaltJob, StatusDaten daten, Gehaltsart gehaltsart,
                           Integer saldoMinuten) {
            this(monatsZeile, eintragId, datum, jobId, jobName, titel, von, bis, minuten, verdienst, ort, status, monat,
                    warnungen, serie, gehaltJob, daten, gehaltsart, saldoMinuten, null, null);
        }

        /** Ohne Berechnungsart und Saldo (fester Betrag, kein Stundenkonto). */
        public TerminZeile(boolean monatsZeile, Long eintragId, LocalDate datum, Long jobId, String jobName,
                           String titel, LocalTime von, LocalTime bis, int minuten, BigDecimal verdienst,
                           String ort, ArbeitStatus status, YearMonth monat, List<Warnung> warnungen,
                           boolean serie, boolean gehaltJob, StatusDaten daten) {
            this(monatsZeile, eintragId, datum, jobId, jobName, titel, von, bis, minuten, verdienst, ort, status, monat,
                    warnungen, serie, gehaltJob, daten, null, null, null, null);
        }

        /** Dieselbe Zeile mit einer zusätzlichen Warnung (z. B. der Erinnerung bei einem offenen Vormonats-Einsatz). */
        public TerminZeile mitWarnung(Warnung warnung) {
            List<Warnung> neu = new ArrayList<>(warnungen);
            neu.add(warnung);
            return new TerminZeile(monatsZeile, eintragId, datum, jobId, jobName, titel, von, bis, minuten, verdienst, ort,
                    status, monat, neu, serie, gehaltJob, daten, gehaltsart, saldoMinuten, ursprung, berechnungText, trenner);
        }

        /** Die Ebene der Statusregeln: Monatszeile, Gehalt-Einsatz, Lohn oder ohne Job-Profil. */
        public StatusRegeln.Ebene ebene() {
            return monatsZeile ? (gehaltJob ? StatusRegeln.Ebene.MONAT_GEHALT : StatusRegeln.Ebene.MONAT_LOHN)
                    : gehaltJob ? StatusRegeln.Ebene.EINSATZ_GEHALT
                    : jobId == null ? StatusRegeln.Ebene.EINSATZ_OHNE_PROFIL : StatusRegeln.Ebene.EINSATZ_LOHN;
        }

        /** Das Datum, nach dem die Statusregeln rechnen: das tatsächliche Datum, bei der Monatszeile der Monatsanfang. */
        public LocalDate regelDatum() {
            return monatsZeile ? monat.atDay(1) : datum;
        }

        /** Die Werte im Statusmenü dieser Zeile (aus den StatusRegeln, nur was jetzt möglich ist). */
        public List<ArbeitStatus> statusWerte(LocalDate heute) {
            return StatusRegeln.erlaubt(ebene(), regelDatum(), heute);
        }

        /** Wurde dieser Einsatz auf ein anderes Datum verschoben? */
        public boolean verschoben() {
            return !monatsZeile && !istKopf() && !ursprung.equals(datum);
        }

        /** "Verschoben, ursprünglich Mo 05.10." für den Tooltip der Datumszelle; null, wenn nicht verschoben. */
        public String verschobenText() {
            return verschoben() ? Sprache.t("Verschoben, ursprünglich ", "Moved, originally ") + KalenderText.kurz(ursprung.getDayOfWeek()) + " "
                    + String.format("%02d.%02d.", ursprung.getDayOfMonth(), ursprung.getMonthValue()) : null;
        }

        /** Der Titel für Meldungen und Rückfragen: der eigene Titel, sonst der Name des Job-Profils. */
        public String anzeigeTitel() {
            if (titel != null && !titel.isBlank()) {
                return titel;
            }
            return jobName != null ? jobName : Sprache.t("Arbeit", "Work");
        }

        /** Ausgefallen: durchgestrichen und gedämpft, zählt nirgends. */
        public boolean ausgefallen() {
            return status == ArbeitStatus.AUSGEFALLEN;
        }

        /**
         * Eine Kopfzeile der Monatsgruppen ("September 2026 · noch offen"): keine Aktionen, nicht wählbar. Der Text steht
         * im Titel.
         */
        public static TerminZeile kopf(YearMonth monat, String text) {
            return new TerminZeile(false, null, monat.atDay(1), null, null, text, null, null, 0, null, null, null, monat,
                    List.of(), false, false, StatusDaten.LEER);
        }

        /**
         * Eine niedrige Trennzeile zwischen zwei Blöcken (Job-Profilen) einer Monatsgruppe: nicht wählbar, ohne Aktionen und
         * ohne Inhalt. Sie zählt wie die Gruppenkopfzeile als Kopf ({@link #istKopf()}).
         */
        public static TerminZeile trenner(YearMonth monat, Long naechsterJobId) {
            return new TerminZeile(false, null, monat.atDay(1), naechsterJobId, null, "", null, null, 0, null, null, null,
                    monat, List.of(), false, false, StatusDaten.LEER, null, null, null, null, true);
        }

        /** Ist das eine Kopfzeile einer Monatsgruppe oder eine Trennzeile? (Echte Einsätze haben immer eine Eintrag-Id.) */
        public boolean istKopf() {
            return !monatsZeile && eintragId == null;
        }

        /** Ist das eine Trennzeile zwischen zwei Blöcken? */
        public boolean istTrenner() {
            return trenner;
        }

        /** Ist das die Kopfzeile des laufenden Monats ("Oktober 2026 · aktuell", hellblau)? */
        public boolean kopfAktuell() {
            return istKopf() && !trenner && titel != null && (titel.endsWith("· aktuell") || titel.endsWith("· current")); // beide Sprachen: Kopfzeile kommt aus VormonatsOffen
        }

        /** Eindeutiger Schlüssel der Zeile (für Auswahl und Bearbeiten). */
        public String schluessel() {
            return trenner ? "trenner|" + monat + "|" + jobId : istKopf() ? "kopf|" + monat : monatsZeile ? "gehalt|" + jobId + "|" + monat
                    : eintragId + "|" + ursprung;
        }

        /** "14:00–16:00", "22:00–06:00 (+1)" oder "–"; die Monatszeile hat keine Zeit (leer). */
        public String zeitText() {
            return monatsZeile ? "" : ArbeitRechnung.zeitText(von, bis);
        }

        /** "2,50 h"; bei der Monatszeile die Ist-Stunden des Monats bis heute (ohne Krank und Ausgefallene). */
        public String stundenText() {
            return ArbeitRechnung.stundenText(minuten);
        }

        /** Der volle Name der Monatszeile mit Monat und Jahr ("Gehalt Oktober 2026") für Tooltips; der Titel ist nur "Gehalt" bzw. "Lohn". */
        public String monatsName() {
            return (gehaltJob ? Sprache.t("Gehalt ", "Salary ") : Sprache.t("Lohn ", "Wage ")) + ArbeitRechnung.monatText(monat);
        }

        /** Das Datum der Monatszeile: "Erhalten am"; null bei Geplant. */
        public LocalDate erhaltenAm() {
            return monatsZeile && daten != null ? daten.erhaltenAm() : null;
        }

        /**
         * Tooltip der Zelle "Verdienst" der Monatszeile: wie sich der Betrag zusammensetzt ("nach Soll-Stunden: 16 Std./Woche
         * × 4,33 × 20,00 €/Std."); null bei festem Gehalt und bei Einsätzen.
         */
        public String berechnungTooltip() {
            return monatsZeile ? berechnungText : null;
        }

        /** "Saldo +2,50 h" in der Monatszeile eines abgeschlossenen Monats mit Stundenkonto; sonst "–". */
        public String saldoText() {
            return saldoMinuten == null ? "–" : Sprache.t("Saldo ", "Balance ") + Stundenkonto.vorzeichenText(saldoMinuten);
        }

        /** "31,25 €" oder "–". */
        public String verdienstText() {
            return ArbeitRechnung.geld(verdienst);
        }
    }

    /**
     * Die Werte eines Arbeitstermins zum Bearbeiten im Formular.
     *
     * @param datum  das gewählte Vorkommen (bei Serien: der angeklickte Tag)
     * @param status Status dieses Vorkommens; null bei Gehalt-Jobs
     */
    public record TerminDetail(Long eintragId, Long jobId, boolean gehaltJob, String titel, LocalDate datum,
                               LocalTime beginn, LocalTime ende, String ort, boolean woechentlich,
                               Set<DayOfWeek> wochentage, LocalDate wiederholtVon, LocalDate wiederholtBis,
                               String kommentar, ArbeitStatus status) {
    }

    private final org.springframework.beans.factory.ObjectProvider<EinstellungService> einstellungen;

    /** Runde 8: die Art der Beschäftigung aus den Stammdaten (für die Hinweise im Job-Formular); leer = nicht angegeben. */
    @Transactional(readOnly = true)
    public java.util.Optional<Stammdaten.Beschaeftigung> beschaeftigung(Long profilId) {
        EinstellungService e = einstellungen.getIfAvailable();
        if (e == null) {
            return java.util.Optional.empty();
        }
        return e.datenLesen(profilId, Stammdaten.PRAEFIX + "BESCHAEFTIGUNG").flatMap(w -> {
            try {
                return java.util.Optional.of(Stammdaten.Beschaeftigung.valueOf(w));
            } catch (IllegalArgumentException unbekannt) {
                return java.util.Optional.empty();
            }
        });
    }

    /**
     * Runde 9 (F1): Brutto eines Steuerjahres aus allen Job-Profilen ({@link JobBrutto}): vergangene Monate tatsächlich (Monatsstatistik des
     * Jobs: Einsätze × Lohn bzw. Gehalt), künftige nach Soll bzw. Gehalt. Leer ohne Job-Profil.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<Double> bruttoJahr(Long profilId, int jahr) {
        List<Job> alle = jobRepository.findByStudiengangId(profilId);
        if (alle.isEmpty()) {
            return java.util.Optional.empty();
        }
        YearMonth jetzt = YearMonth.from(kalender.heute());
        // P5: Jobs und Einsätze des Jahres einmal lesen (früher 12 × Jobs × alle Einsätze)
        Map<Long, Job> nachId = jobsNachId(profilId);
        List<KalenderTermin> imJahr = kalender.arbeitTermine(profilId, LocalDate.of(jahr, 1, 1), LocalDate.of(jahr, 12, 31));
        List<JobBrutto.Job> jobs = new java.util.ArrayList<>();
        for (Job j : alle) {
            Map<YearMonth, BigDecimal> ist = new HashMap<>();
            JobFilter filter = JobFilter.job(j.getId());
            for (int m = 1; m <= 12; m++) {
                YearMonth monat = YearMonth.of(jahr, m);
                MonatsStatistik st = monatsStatistik(nachId, imMonat(imJahr, monat, filter), monat, filter);
                ist.put(monat, st.gesamt()); // gesamt enthält Geplant, Fertig, Abgeschickt, Erhalten und offenes Gehalt
            }
            // P1: Gehalt auch künftig aus der Monatsstatistik (ArbeitRechnung.gehaltImMonat: Art, Soll, anteilige Monate); im Feld
            // „monatsgehalt“ steht bei „nach Stunden“ der Stundenlohn
            boolean gehalt = j.getVerguetung() == Verguetung.GEHALT;
            jobs.add(new JobBrutto.Job(wirksamerBeginn(j), j.getBeschaeftigtBis(), gehalt ? null : j.getStundenlohn(), null,
                    j.getSollStundenProWoche(), j.getWochenProMonat(), ist));
        }
        return java.util.Optional.of(JobBrutto.jahr(jahr, jetzt, jobs));
    }

    /** P1: die Monate des Jahres mit Beschäftigung in mindestens einem Job-Profil ({@link JobBrutto#monate}); 0 ohne. */
    @Transactional(readOnly = true)
    public int bruttoMonate(Long profilId, int jahr) {
        return JobBrutto.monate(jahr, jobRepository.findByStudiengangId(profilId).stream()
                .map(j -> new JobBrutto.Job(wirksamerBeginn(j), j.getBeschaeftigtBis(), null, null, null, null, Map.of())).toList());
    }

    /** Runde 9 (F2): Hinweise nach den tatsächlichen Stunden als Werkstudent (Vorlesungszeit, 26-Wochen-Regel); leer, wenn nicht Werkstudent. */
    @Transactional(readOnly = true)
    public List<String> werkstudentHinweise(Long profilId) {
        if (beschaeftigung(profilId).orElse(null) != Stammdaten.Beschaeftigung.WERKSTUDENT) {
            return List.of();
        }
        LocalDate heute = kalender.heute();
        return JobGrenzen.werkstudentIst(arbeitsstundenEinsaetze(profilId, heute.minusDays(365), heute, JobFilter.ALLE).stream()
                .map(e -> new JobGrenzen.Einsatz(e.datum(), e.minuten())).toList(), heute);
    }

    // ================= Jobs =================

    /** Alle Jobs eines Profils: aktive zuerst, dann nach Name (Groß-/Kleinschreibung egal). */
    @Transactional(readOnly = true)
    public List<JobZeile> jobsListe(Long studiengangId) {
        LocalDate heute = kalender.heute();
        return jobRepository.findByStudiengangId(studiengangId).stream()
                .map(j -> zeile(j, heute))
                .sorted(Comparator.comparing((JobZeile z) -> !z.aktiv())
                        .thenComparing(JobZeile::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Runde 13c (P5): nur Nummer, Name und Vergütung der Job-Profile, mit einer Abfrage (die Finanzseite braucht keine Statistik je Job). */
    public record JobName(Long id, String name, Verguetung verguetung) { }

    @Transactional(readOnly = true)
    public List<JobName> jobNamen(Long studiengangId) {
        return jobRepository.findByStudiengangId(studiengangId).stream().map(j -> new JobName(j.getId(), j.getName(), j.getVerguetung()))
                .sorted(Comparator.comparing(JobName::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Transactional(readOnly = true)
    public JobZeile jobDetail(Long jobId) {
        return zeile(jobLaden(jobId), kalender.heute());
    }

    public JobZeile jobAnlegen(Long studiengangId, JobEingabe e) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        pruefen(studiengangId, null, e);
        Job job = new Job(studiengang, e.name().strip(), e.verguetung(), e.seit());
        uebernehmen(job, e);
        return zeile(jobRepository.save(job), kalender.heute());
    }

    public JobZeile jobAendern(Long jobId, JobEingabe e) {
        Job job = jobLaden(jobId);
        pruefen(job.getStudiengang().getId(), jobId, e);
        job.setName(e.name().strip());
        job.setVerguetung(e.verguetung());
        job.setBeschaeftigtSeit(e.seit());
        uebernehmen(job, e);
        return zeile(job, kalender.heute());
    }

    /**
     * Löscht einen Job. Gibt es noch Termine, die zu ihm gehören, lehnt der Service ab: Man beendet den Job stattdessen
     * mit einem Enddatum.
     */
    public void jobLoeschen(Long jobId) {
        Job job = jobLaden(jobId);
        if (eintragRepository.existsByJobId(jobId)) {
            throw new IllegalArgumentException(JOB_HAT_TERMINE);
        }
        monatStatusRepository.deleteByJobId(jobId);
        sicherungRepository.deleteByJobId(jobId);
        korrekturRepository.deleteByJobId(jobId);
        buchungRepository.deleteByJobId(jobId);
        jobRepository.delete(job);
    }

    private Job jobLaden(Long id) {
        return jobRepository.findById(id).orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Job-Profil wurde nicht gefunden.", "The job profile was not found.")));
    }

    private void pruefen(Long studiengangId, Long eigeneId, JobEingabe e) {
        if (e.name() == null || e.name().isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Gib einen Namen ein.", "Enter a name."));
        }
        if (e.name().strip().length() > Job.MAX_NAME_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Name darf höchstens " + Job.MAX_NAME_LAENGE + " Zeichen haben.",
                    "The name may have at most " + Job.MAX_NAME_LAENGE + " characters."));
        }
        var gleicherName = jobRepository.findByStudiengangIdAndNameIgnoreCase(studiengangId, e.name().strip());
        if (gleicherName.isPresent() && !gleicherName.get().getId().equals(eigeneId)) {
            throw new IllegalArgumentException(Sprache.t("Ein Job-Profil mit diesem Namen gibt es schon.", "A job profile with this name already exists."));
        }
        if (e.arbeitgeber() != null && e.arbeitgeber().strip().length() > Job.MAX_ARBEITGEBER_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Arbeitgeber darf höchstens " + Job.MAX_ARBEITGEBER_LAENGE
                    + " Zeichen haben.", "The employer may have at most " + Job.MAX_ARBEITGEBER_LAENGE + " characters."));
        }
        if (e.verguetung() == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle die Vergütung.", "Choose the pay type."));
        }
        // Pflicht sind Name, Arbeitgeber, Vergütung und Betrag; "Beschäftigt seit" ist freiwillig.
        if (e.arbeitgeber() == null || e.arbeitgeber().isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Gib den Arbeitgeber ein.", "Enter the employer."));
        }
        if (e.seit() != null && e.bis() != null && e.bis().isBefore(e.seit())) {
            throw new IllegalArgumentException(Sprache.t("Das Ende darf nicht vor dem Beginn liegen.", "The end must not be before the start."));
        }
        if (e.verguetung() == Verguetung.LOHN) {
            betragPruefen(e.stundenlohn(), Sprache.t("Der Betrag muss größer als 0 sein.", "The amount must be greater than 0."));
            if (e.einheitMinuten() != null && (e.einheitMinuten() < 1 || e.einheitMinuten() > 1440)) {
                throw new IllegalArgumentException(Sprache.t("Die Einheit muss zwischen 1 und 1440 Minuten liegen.", "The unit must be between 1 and 1440 minutes."));
            }
        } else if (e.gehaltsart() != null && e.gehaltsart().hatStundenlohn()) {
            betragPruefen(e.monatsgehalt(), Sprache.t("Der Stundenlohn muss größer als 0 sein.", "The hourly wage must be greater than 0."));
        } else {
            betragPruefen(e.monatsgehalt(), Sprache.t("Das Monatsgehalt muss größer als 0 sein.", "The monthly salary must be greater than 0."));
        }
        if (e.verguetung() == Verguetung.GEHALT && e.gehaltsart() != Gehaltsart.NACH_STUNDEN) {
            stundenkontoPruefen(e);
        }
        if (Wegzeit.pruefe(e.wegMinuten()) == Wegzeit.Art.UNMOEGLICH) {
            throw new IllegalArgumentException(Wegzeit.FEHLER);
        }
        boolean hatTage = e.festeTage() != null && !e.festeTage().isEmpty();
        boolean hatZeit = e.zeitVon() != null || e.zeitBis() != null;
        if (hatTage || hatZeit) {
            if (!hatTage) {
                throw new IllegalArgumentException(Sprache.t("Wähle mindestens einen Wochentag.", "Choose at least one weekday."));
            }
            if (e.zeitVon() == null || e.zeitBis() == null) {
                throw new IllegalArgumentException(Sprache.t("Gib Beginn und Ende der festen Zeiten an.", "Enter the start and end of the fixed times."));
            }
            if (ArbeitRechnung.minuten(e.zeitVon(), e.zeitBis()) == 0) { // P7: Ende vor Beginn ist eine Nachtschicht, nur gleich ist ungültig
                throw new IllegalArgumentException(ArbeitRechnung.ENDE_GLEICH_BEGINN);
            }
        }
        if (e.ort() != null && e.ort().strip().length() > Job.MAX_ORT_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Ort darf höchstens " + Job.MAX_ORT_LAENGE + " Zeichen haben.",
                    "The location may have at most " + Job.MAX_ORT_LAENGE + " characters."));
        }
        if (e.kommentar() != null && e.kommentar().strip().length() > Job.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Kommentar darf höchstens " + Job.MAX_KOMMENTAR_LAENGE
                    + " Zeichen haben.", "The comment may have at most " + Job.MAX_KOMMENTAR_LAENGE + " characters."));
        }
    }

    /** Soll-Stunden, Wochen pro Monat und Startsaldo (nur bei Gehalt); "Stundenlohn × Soll-Stunden" braucht die Soll-Stunden. */
    private static void stundenkontoPruefen(JobEingabe e) {
        BigDecimal soll = e.sollStundenProWoche();
        if (soll == null) {
            if (e.gehaltsart() == Gehaltsart.NACH_SOLL_STUNDEN) {
                throw new IllegalArgumentException(Sprache.t("Gib die vereinbarten Stunden pro Woche ein.", "Enter the agreed hours per week."));
            }
            return;
        }
        if (soll.signum() <= 0 || soll.compareTo(BigDecimal.valueOf(168)) > 0) {
            throw new IllegalArgumentException(Sprache.t("Die vereinbarten Stunden pro Woche müssen zwischen 0 und 168 liegen.",
                    "The agreed hours per week must be between 0 and 168."));
        }
        zweiStellenPruefen(soll);
        BigDecimal wochen = e.wochenProMonat();
        if (wochen != null) {
            if (wochen.signum() <= 0 || wochen.compareTo(BigDecimal.valueOf(5)) > 0) {
                throw new IllegalArgumentException(Sprache.t("Wochen pro Monat müssen zwischen 0 und 5 liegen.", "Weeks per month must be between 0 and 5."));
            }
            zweiStellenPruefen(wochen);
        }
        BigDecimal start = e.startsaldoStunden();
        if (start != null) {
            if (start.abs().compareTo(BigDecimal.valueOf(10000)) >= 0) {
                throw new IllegalArgumentException(Sprache.t("Der Startsaldo ist zu groß.", "The starting balance is too large."));
            }
            zweiStellenPruefen(start);
        }
    }

    private static void zweiStellenPruefen(BigDecimal wert) {
        if (wert.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(Sprache.t("Bitte höchstens zwei Nachkommastellen angeben.", "Please enter at most two decimal places."));
        }
    }

    private static void betragPruefen(BigDecimal betrag, String fehler) {
        if (betrag == null || betrag.signum() <= 0) {
            throw new IllegalArgumentException(fehler);
        }
        if (betrag.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(Sprache.t("Beträge haben höchstens zwei Nachkommastellen.", "Amounts have at most two decimal places."));
        }
        if (betrag.compareTo(HOECHSTBETRAG) >= 0) {
            throw new IllegalArgumentException(Sprache.t("Der Betrag ist zu groß.", "The amount is too large."));
        }
    }

    private static void uebernehmen(Job job, JobEingabe e) {
        job.setArbeitgeber(leerAlsNull(e.arbeitgeber()));
        // Nur der passende Betrag bleibt; der andere wird verworfen.
        job.setStundenlohn(e.verguetung() == Verguetung.LOHN ? e.stundenlohn().setScale(2) : null);
        // Die Einheit gibt es nur bei Lohn; 60 Minuten (der Normalfall) wird als "leer" gespeichert.
        job.setEinheitMinuten(e.verguetung() == Verguetung.LOHN && e.einheitMinuten() != null
                && e.einheitMinuten() != 60 ? e.einheitMinuten() : null);
        job.setMonatsgehalt(e.verguetung() == Verguetung.GEHALT ? e.monatsgehalt().setScale(2) : null);
        job.setGehaltsart(e.verguetung() == Verguetung.GEHALT ? e.gehaltsart() : null);
        // Das Stundenkonto gibt es nur bei Gehalt und nur mit Soll-Stunden; ohne sie werden Wochen und Startsaldo verworfen.
        // Bei "Stundenlohn × Ist-Stunden" gibt es keine vereinbarten Stunden: Die Werte werden verworfen.
        boolean konto = e.verguetung() == Verguetung.GEHALT && e.gehaltsart() != Gehaltsart.NACH_STUNDEN
                && e.sollStundenProWoche() != null;
        job.setSollStundenProWoche(konto ? e.sollStundenProWoche() : null);
        job.setWochenProMonat(konto ? e.wochenProMonat() : null);
        job.setStartsaldoStunden(konto ? e.startsaldoStunden() : null);
        job.setWegMinuten(e.wegMinuten());
        job.setBeschaeftigtBis(e.bis());
        boolean festeZeiten = e.festeTage() != null && !e.festeTage().isEmpty();
        job.setFesteWochentage(festeZeiten ? e.festeTage() : Set.of());
        job.setZeitVon(festeZeiten ? e.zeitVon() : null);
        job.setZeitBis(festeZeiten ? e.zeitBis() : null);
        job.setOrt(leerAlsNull(e.ort()));
        job.setKommentar(leerAlsNull(e.kommentar()));
    }

    private static String leerAlsNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    private JobZeile zeile(Job j, LocalDate heute) {
        Set<DayOfWeek> tage = j.getFesteWochentage().isEmpty() ? Set.of() : EnumSet.copyOf(j.getFesteWochentage());
        JobEingabe eingabe = new JobEingabe(j.getName(), j.getArbeitgeber(), j.getVerguetung(), j.getStundenlohn(),
                j.getMonatsgehalt(), j.getBeschaeftigtSeit(), j.getBeschaeftigtBis(), tage, j.getZeitVon(),
                j.getZeitBis(), j.getOrt(), j.getKommentar(), j.getEinheitMinuten(),
                j.getVerguetung() == Verguetung.GEHALT ? j.getGehaltsart() : null, j.getSollStundenProWoche(),
                j.getWochenProMonat(), j.getStartsaldoStunden(), j.getWegMinuten());
        String verguetungText = verguetungKurz(j);
        String verguetungVoll = verguetungVoll(j);
        String zeiten = null;
        if (!tage.isEmpty() && j.getZeitVon() != null && j.getZeitBis() != null) {
            zeiten = tage.stream().sorted().map(KalenderText::kurz).collect(Collectors.joining(", ")) + " · "
                    + ArbeitRechnung.zeitText(j.getZeitVon(), j.getZeitBis());
        }
        boolean aktiv = j.getBeschaeftigtBis() == null || !j.getBeschaeftigtBis().isBefore(heute);
        return new JobZeile(j.getId(), j.getName(), j.getArbeitgeber(), j.getVerguetung(), verguetungText, verguetungVoll,
                j.getBeschaeftigtSeit(), j.getBeschaeftigtBis(), zeiten, aktiv, jobWarnungen(j), eingabe,
                wirksamerBeginn(j));
    }

    /**
     * Die Vergütung kurz für die Tabelle, ohne Wörter wie "Lohn (direkt)" und ohne Punkt: "23,00 € / 45 Min.",
     * "23,00 € / Std.", "520,00 € / Monat", "13,50 € / Std." (Stundenlohn mal Ist-Stunden), "20,00 € / Std." (Soll-Stunden).
     */
    static String verguetungKurz(Job j) {
        if (j.getVerguetung() == Verguetung.LOHN) {
            Integer einheit = j.getEinheitMinuten();
            return ArbeitRechnung.geld(j.getStundenlohn()) + " / "
                    + (einheit == null || einheit == 60 ? Sprache.t("Std.", "hr") : einheit + " " + Sprache.t("Min.", "min"));
        }
        return ArbeitRechnung.geld(j.getMonatsgehalt()) + (j.getGehaltsart().hatStundenlohn()
                ? Sprache.t(" / Std.", " / hr") : Sprache.t(" / Monat", " / month"));
    }

    /** Der volle Text für Tooltip, Statistik und Meldungen (nennt die Vergütung und die Berechnung ausgeschrieben). */
    static String verguetungVoll(Job j) {
        if (j.getVerguetung() == Verguetung.LOHN) {
            Integer einheit = j.getEinheitMinuten();
            return Verguetung.LOHN.getAnzeigename() + ": " + ArbeitRechnung.geld(j.getStundenlohn()) + Sprache.t(" je ", " per ")
                    + (einheit == null || einheit == 60 ? Sprache.t("Stunde", "hour") : einheit + Sprache.t(" Minuten", " minutes"));
        }
        Gehaltsart art = j.getGehaltsart();
        String text = Verguetung.GEHALT.getAnzeigename() + ", " + art.getAnzeigename() + ": ";
        if (art == Gehaltsart.FEST) {
            text += ArbeitRechnung.geld(j.getMonatsgehalt()) + Sprache.t(" pro Monat", " per month");
        } else {
            text += ArbeitRechnung.geld(j.getMonatsgehalt()) + Sprache.t(" pro Stunde", " per hour");
        }
        if (art == Gehaltsart.NACH_SOLL_STUNDEN) {
            text += ", " + ArbeitRechnung.geld(ArbeitRechnung.gehaltImMonat(j, null, List.of())) + Sprache.t(" pro Monat", " per month");
        }
        if (j.hatStundenkonto()) {
            text += ", " + Stundenkonto.zahlOhneNullen(j.getSollStundenProWoche()) + Sprache.t(" Std./Woche vereinbart", " hrs/week agreed");
        }
        return text;
    }

    /**
     * Der wirksame Beginn eines Job-Profils: "Beschäftigt seit", sonst das Datum des ersten Einsatzes (null, wenn es
     * weder das eine noch das andere gibt). Gehalt-Monate und Durchschnitte rechnen ab diesem Datum.
     */
    private LocalDate wirksamerBeginn(Job j) {
        LocalDate erster = j.getBeschaeftigtSeit() != null ? null : eintragRepository.findByJobId(j.getId()).stream()
                .map(Kalendereintrag::getStartdatum).filter(d -> d != null).min(LocalDate::compareTo).orElse(null);
        return ArbeitRechnung.wirksamerBeginn(j.getBeschaeftigtSeit(), erster);
    }

    /** Warnungen eines Jobs: Termine vor dem Beginn (Feld SEIT) oder nach dem Ende (Feld BIS) der Beschäftigung. */
    private List<Warnung> jobWarnungen(Job job) {
        List<Warnung> liste = new ArrayList<>();
        List<Kalendereintrag> termine = eintragRepository.findByJobId(job.getId());
        if (termine.isEmpty()) {
            return liste;
        }
        LocalDate fruehester = termine.stream().map(Kalendereintrag::getStartdatum).min(LocalDate::compareTo)
                .orElse(null);
        if (fruehester != null && job.getBeschaeftigtSeit() != null && fruehester.isBefore(job.getBeschaeftigtSeit())) {
            liste.add(new Warnung(WarnFeld.SEIT, Sprache.t("Es gibt Einsätze vor dem Beginn der Beschäftigung.", "There are shifts before the start of employment.")));
        }
        if (job.getBeschaeftigtBis() != null) {
            boolean offen = termine.stream().anyMatch(t -> t.getEnddatum() == null);
            LocalDate spaetester = termine.stream().map(Kalendereintrag::getEnddatum)
                    .filter(d -> d != null).max(LocalDate::compareTo).orElse(null);
            if (offen || spaetester != null && spaetester.isAfter(job.getBeschaeftigtBis())) {
                liste.add(new Warnung(WarnFeld.BIS, Sprache.t("Es gibt Einsätze nach dem Ende der Beschäftigung.", "There are shifts after the end of employment.")));
            }
        }
        return liste;
    }

    // ================= Termine =================

    /**
     * Alle Zeilen eines Monats: zuerst die Monatszeilen "Gehalt …" der Gehalt-Jobs (oberhalb ihrer Termine), dann alle
     * Vorkommen nach Datum und Uhrzeit.
     */
    @Transactional(readOnly = true)
    public List<TerminZeile> termineImMonat(Long studiengangId, YearMonth monat, JobFilter filter) {
        Map<Long, Job> jobs = jobsNachId(studiengangId);
        List<TerminZeile> ergebnis = new ArrayList<>();
        List<KalenderTermin> termine = termineDesMonats(studiengangId, monat, filter);
        List<ArbeitVorkommen> vorkommen = termine.stream().map(t -> vorkommen(t, jobs)).toList();
        LocalDate heute = kalender.heute();
        // Eine Monatszeile je Job-Profil (nach Name), ganz oben: Lohn nur mit Einsätzen im Monat, Gehalt solange beschäftigt.
        for (Job job : jobs.values().stream().filter(j -> filter.passtJob(j.getId()))
                .sorted(Comparator.comparing(Job::getName, String.CASE_INSENSITIVE_ORDER)).toList()) {
            boolean gehalt = job.getVerguetung() == Verguetung.GEHALT;
            if (gehalt && !ArbeitRechnung.beschaeftigtIm(wirksamerBeginn(job), job.getBeschaeftigtBis(), monat)) {
                continue;
            }
            List<ArbeitVorkommen> deshJobs = vorkommen.stream().filter(v -> job.getId().equals(v.jobId())).toList();
            ArbeitStatus status = monatsStatusVon(job, monat, deshJobs);
            if (status == null) {
                continue; // Lohn ohne Einsätze im Monat: keine Zeile
            }
            // Stunden der Monatszeile: Ist bis heute, ohne Krank und Ausgefallen (wie im Stundenkonto)
            int istMinuten = deshJobs.stream().filter(v -> !v.ausgefallen() && !v.krank() && !v.datum().isAfter(heute))
                    .mapToInt(ArbeitVorkommen::minuten).sum();
            BigDecimal verdienst = gehalt ? ArbeitRechnung.gehaltImMonat(job, monat, vorkommen)
                    : VormonatsOffen.summe(deshJobs.stream().filter(v -> !v.ausgefallen()).map(ArbeitVorkommen::verdienst)
                    .toList());
            // Datum = "Erhalten am": bei Gehalt das gesetzte Datum, bei Lohn das späteste "Erhalten am" der Einsätze; dazu
            // "Fertig am" (Gehalt: gespeichert, sonst das späteste der Einsätze; Lohn: das späteste der Einsätze)
            LocalDate fertigMax = termine.stream().filter(t -> job.getId().equals(t.arbeit().jobId())
                    && t.arbeit().daten() != null && t.arbeit().status() != ArbeitStatus.AUSGEFALLEN)
                    .map(t -> t.arbeit().daten().fertigAm()).filter(java.util.Objects::nonNull)
                    .max(LocalDate::compareTo).orElse(null);
            StatusDaten gespeichert = gehalt ? monatsDaten(job.getId(), monat) : StatusDaten.LEER;
            LocalDate fertigAm = status == ArbeitStatus.GEPLANT ? null
                    : gespeichert.fertigAm() != null ? gespeichert.fertigAm() : fertigMax;
            LocalDate erhaltenAm = status != ArbeitStatus.ERHALTEN ? null : gehalt ? gespeichert.erhaltenAm()
                    : termine.stream().filter(t -> job.getId().equals(t.arbeit().jobId())
                    && t.arbeit().status() == ArbeitStatus.ERHALTEN && t.arbeit().daten() != null)
                    .map(t -> t.arbeit().daten().erhaltenAm()).filter(java.util.Objects::nonNull)
                    .max(LocalDate::compareTo).orElse(null);
            StatusDaten daten = new StatusDaten(fertigAm, null, erhaltenAm);
            ergebnis.add(new TerminZeile(true, null, monat.atDay(1), job.getId(), job.getName(),
                    (gehalt ? "Gehalt" : "Lohn"), null, null, istMinuten, verdienst, // bleibt deutsch: UiRegelnTest prüft diesen Quelltext; Tooltip monatsName() ist übersetzt
                    job.getOrt(), status, monat, List.of(), false, gehalt, daten, gehalt ? job.getGehaltsart() : null,
                    gehalt ? abgeschlossenerSaldo(job, monat) : null, null,
                    gehalt ? berechnungText(job, monat, vorkommen) : null));
        }
        for (KalenderTermin t : termine) {
            ergebnis.add(terminZeile(t, jobs));
        }
        return ergebnis;
    }

    private List<KalenderTermin> termineDesMonats(Long studiengangId, YearMonth monat, JobFilter filter) {
        return imMonat(kalender.arbeitTermine(studiengangId, monat.atDay(1), monat.atEndOfMonth()), monat, filter);
    }

    /** Die Einsätze, die im Monat beginnen und zum Filter passen (aus einer größeren Liste, z. B. dem ganzen Jahr). */
    private static List<KalenderTermin> imMonat(List<KalenderTermin> termine, YearMonth monat, JobFilter filter) {
        return termine.stream()
                .filter(t -> YearMonth.from(t.start()).equals(monat))
                .filter(t -> filter.passt(t.arbeit().jobId()))
                .toList();
    }

    /** Semester und Name des Profils für den Dialog "Arbeitsstunden als PDF". */
    @Transactional(readOnly = true)
    public ArbeitsstundenAngaben arbeitsstundenAngaben(Long studiengangId) {
        de.studienplaner.model.Studiengang s = studiengangRepository.findById(studiengangId).orElseThrow();
        return new ArbeitsstundenAngaben(s.getAktuellesSemester(), s.getRegelstudienzeit(), s.getNutzerName(), s.isStudiumAngelegt());
    }

    /**
     * Die Einsätze für das Arbeitsstunden-PDF in einem freien Zeitraum (von bis bis einschließlich), nach Datum und Beginn.
     * Gleiche Quelle und gleiche Minuten-Regel wie die Arbeitsseite ({@link ArbeitRechnung#minuten}); Ausgefallene fehlen,
     * weil sie nirgends zählen. Die Wegzeit ist der Wert des Job-Profils (ohne Angabe 0).
     */
    @Transactional(readOnly = true)
    public List<ArbeitsstundenEinsatz> arbeitsstundenEinsaetze(Long studiengangId, LocalDate von, LocalDate bis,
                                                              JobFilter filter) {
        return kalender.arbeitTermine(studiengangId, von, bis).stream()
                .filter(t -> filter.passt(t.arbeit().jobId()) && !t.arbeit().ausgefallen()
                        && !t.start().toLocalDate().isBefore(von) && !t.start().toLocalDate().isAfter(bis))
                .map(t -> new ArbeitsstundenEinsatz(t.start().toLocalDate(), t.start().toLocalTime(),
                        t.ende() == null ? null : t.ende().toLocalTime(),
                        ArbeitRechnung.minuten(t.start().toLocalTime(), t.ende() == null ? null : t.ende().toLocalTime()),
                        t.arbeit().jobName(), t.arbeit().wegMinuten() == null ? 0 : t.arbeit().wegMinuten()))
                .toList();
    }

    private TerminZeile terminZeile(KalenderTermin t, Map<Long, Job> jobs) {
        Job job = t.arbeit().jobId() == null ? null : jobs.get(t.arbeit().jobId());
        int minuten = ArbeitRechnung.minuten(t.start().toLocalTime(), t.ende() == null ? null : t.ende().toLocalTime());
        BigDecimal verdienst = job != null && job.getVerguetung() == Verguetung.LOHN
                ? ArbeitRechnung.lohn(minuten, job.getStundenlohn(), job.getEinheitMinuten()) : null;
        List<Warnung> warnungen = ArbeitRechnung.warnungen(minuten, t.start().toLocalDate(), job != null,
                job == null ? null : job.getBeschaeftigtSeit(), job == null ? null : job.getBeschaeftigtBis());
        Kalendereintrag eintrag = eintragRepository.findById(t.eintragId()).orElse(null);
        boolean serie = eintrag != null && !einzeltermin(eintrag);
        return new TerminZeile(false, t.eintragId(), t.start().toLocalDate(), t.arbeit().jobId(),
                t.arbeit().jobName(), t.arbeit().titel(), t.start().toLocalTime(),
                t.ende() == null ? null : t.ende().toLocalTime(), minuten, verdienst, t.ort(), t.arbeit().status(),
                YearMonth.from(t.start()), warnungen, serie, t.arbeit().gehalt(), t.arbeit().daten(), null, null,
                t.ursprung(), null);
    }

    /** Ein Eintrag mit genau einem Datum (Start gleich Ende) ist ein Einzeltermin, sonst eine Serie. */
    private static boolean einzeltermin(Kalendereintrag e) {
        return e.getStartdatum() != null && e.getStartdatum().equals(e.getEnddatum());
    }

    // ---------- Stundenkonto ----------

    /**
     * Das Stundenkonto eines Job-Profils (Soll, Ist, Buchungen, Saldo und Konto je Monat, der laufende Monat, der Kontostand);
     * null, wenn das Job-Profil keins hat (kein Gehalt oder keine Soll-Stunden).
     */
    @Transactional(readOnly = true)
    public Stundenkonto.Ergebnis stundenkonto(Long jobId) {
        Job job = jobLaden(jobId);
        if (!job.hatStundenkonto()) {
            return null;
        }
        LocalDate heute = kalender.heute();
        LocalDate beginn = wirksamerBeginn(job);
        List<ArbeitVorkommen> vorkommen = List.of();
        if (beginn != null) {
            Map<Long, Job> jobs = Map.of(job.getId(), job);
            vorkommen = kalender.arbeitTermine(job.getStudiengang().getId(), beginn,
                    YearMonth.from(heute).atEndOfMonth()).stream()
                    .filter(t -> jobId.equals(t.arbeit().jobId())).map(t -> vorkommen(t, jobs)).toList();
        }
        // Buchungen zählen im Monat ihres Datums (jede für sich auf ganze Minuten gerundet).
        Map<YearMonth, Integer> buchungen = new HashMap<>();
        for (StundenkontoBuchung b : buchungRepository.findByJobId(jobId)) {
            buchungen.merge(b.getMonat(), Stundenkonto.minuten(b.getStunden()), Integer::sum);
        }
        return Stundenkonto.berechnen(job.getSollStundenProWoche(), job.getWochenProMonat(),
                Stundenkonto.minuten(job.getStartsaldoStunden()), beginn, job.getBeschaeftigtBis(), heute, vorkommen,
                buchungen);
    }

    /** Wie sich das Gehalt eines Monats zusammensetzt (Tooltip der Monatszeile); null bei festem Gehalt. */
    private static String berechnungText(Job job, YearMonth monat, List<ArbeitVorkommen> vorkommen) {
        String lohn = ArbeitRechnung.geld(job.getMonatsgehalt()) + Sprache.t("/Std.", "/hr");
        if (job.istGehaltNachSoll()) {
            return Sprache.t("nach Soll-Stunden: ", "by target hours: ") + Stundenkonto.zahlOhneNullen(job.getSollStundenProWoche())
                    + Sprache.t(" Std./Woche × ", " hrs/week × ")
                    + Stundenkonto.zahlOhneNullen(job.getWochenProMonat() == null ? Stundenkonto.STANDARD_WOCHEN
                    : job.getWochenProMonat()) + " × " + lohn;
        }
        if (job.istGehaltNachStunden()) {
            return Sprache.t("nach Ist-Stunden: ", "by actual hours: ") + ArbeitRechnung.stundenText(ArbeitRechnung.monatsMinuten(job.getId(), monat,
                    vorkommen)).replace(" h", Sprache.t(" Std.", " hrs")) + " × " + lohn;
        }
        return null;
    }

    /** Saldo eines abgeschlossenen Monats für die Monatszeile; null bei laufendem oder künftigem Monat oder ohne Konto. */
    private Integer abgeschlossenerSaldo(Job job, YearMonth monat) {
        if (!job.hatStundenkonto() || !monat.isBefore(YearMonth.from(kalender.heute()))) {
            return null;
        }
        Stundenkonto.Ergebnis konto = stundenkonto(job.getId());
        return konto.monate().stream().filter(m -> m.monat().equals(monat) && !m.laufend()).findFirst()
                .map(Stundenkonto.Monat::saldoMinuten).orElse(null);
    }

    // ---------- Buchungen ----------

    /** Eine Buchung im Stundenkonto (Anzeige und Formular). */
    public record BuchungZeile(Long id, LocalDate datum, BuchungsGrund grund, BigDecimal stunden, String kommentar) {

        /** "+8,00 h" bzw. "−2,50 h" (Vorzeichen immer als Zeichen). */
        public String stundenText() {
            return Stundenkonto.vorzeichenText(Stundenkonto.minuten(stunden));
        }
    }

    /** Die Eingabe einer Buchung. */
    public record BuchungEingabe(LocalDate datum, BuchungsGrund grund, BigDecimal stunden, String kommentar) {
    }

    /** Die Buchungen eines Monats, nach Datum (dann Anlage) sortiert. */
    @Transactional(readOnly = true)
    public List<BuchungZeile> buchungen(Long jobId, YearMonth monat) {
        return buchungRepository.findByJobId(jobId).stream().filter(b -> b.getMonat().equals(monat))
                .sorted(Comparator.comparing(StundenkontoBuchung::getDatum).thenComparing(StundenkontoBuchung::getId))
                .map(b -> new BuchungZeile(b.getId(), b.getDatum(), b.getGrund(), b.getStunden(), b.getKommentar()))
                .toList();
    }

    /** Legt eine Buchung an (Fehler: IllegalArgumentException mit dem Text für den Nutzer). */
    public Long buchungAnlegen(Long jobId, BuchungEingabe e) {
        Job job = jobLaden(jobId);
        buchungPruefen(job, e);
        return buchungRepository.save(new StundenkontoBuchung(jobId, e.datum(), e.grund(), e.stunden()
                .setScale(2, java.math.RoundingMode.HALF_UP), leerAlsNull(e.kommentar()))).getId();
    }

    /** Ändert eine Buchung (auch Datum und Grund). */
    public void buchungAendern(Long buchungId, BuchungEingabe e) {
        StundenkontoBuchung buchung = buchungLaden(buchungId);
        buchungPruefen(jobLaden(buchung.getJobId()), e);
        buchung.setzen(e.datum(), e.grund(), e.stunden().setScale(2, java.math.RoundingMode.HALF_UP),
                leerAlsNull(e.kommentar()));
    }

    public void buchungLoeschen(Long buchungId) {
        buchungRepository.delete(buchungLaden(buchungId));
    }

    @Transactional(readOnly = true)
    public BuchungZeile buchung(Long buchungId) {
        StundenkontoBuchung b = buchungLaden(buchungId);
        return new BuchungZeile(b.getId(), b.getDatum(), b.getGrund(), b.getStunden(), b.getKommentar());
    }

    private StundenkontoBuchung buchungLaden(Long id) {
        return buchungRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Die Buchung wurde nicht gefunden.", "The entry was not found.")));
    }

    /**
     * Regeln einer Buchung: Das Job-Profil braucht ein Stundenkonto, Datum und Grund sind Pflicht, der Monat darf nicht in der
     * Zukunft liegen und muss zur Beschäftigung gehören; Urlaub, Krank und Feiertag brauchen Stunden über 0, Sonstiges
     * Stunden ungleich 0 (höchstens 744 Stunden, zwei Nachkommastellen).
     */
    private void buchungPruefen(Job job, BuchungEingabe e) {
        if (!job.hatStundenkonto()) {
            throw new IllegalArgumentException(Sprache.t("Dieses Job-Profil hat kein Stundenkonto.", "This job profile has no hour balance."));
        }
        if (e.datum() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib das Datum ein.", "Enter the date."));
        }
        if (e.grund() == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle einen Grund.", "Choose a reason."));
        }
        if (e.stunden() == null) {
            throw new IllegalArgumentException(Sprache.t("Gib die Stunden ein.", "Enter the hours."));
        }
        YearMonth monat = YearMonth.from(e.datum());
        if (monat.isAfter(YearMonth.from(kalender.heute()))) {
            throw new IllegalArgumentException(Sprache.t("Für einen künftigen Monat gibt es noch keine Buchung.", "There is no entry for a future month yet."));
        }
        if (!ArbeitRechnung.beschaeftigtIm(wirksamerBeginn(job), job.getBeschaeftigtBis(), monat)) {
            throw new IllegalArgumentException(Sprache.t("Das Job-Profil ist in diesem Monat nicht beschäftigt.", "The job profile is not employed in this month."));
        }
        if (e.grund().istNurGutschrift() ? e.stunden().signum() <= 0 : e.stunden().signum() == 0) {
            throw new IllegalArgumentException(e.grund().istNurGutschrift()
                    ? Sprache.t("Bei " + e.grund().getAnzeigename() + " müssen die Stunden größer als 0 sein.",
                            "For " + e.grund().getAnzeigename() + " the hours must be greater than 0.")
                    : Sprache.t("Bei Sonstiges dürfen die Stunden nicht 0 sein.", "For Other the hours must not be 0."));
        }
        if (e.stunden().abs().compareTo(BigDecimal.valueOf(744)) > 0) {
            throw new IllegalArgumentException(Sprache.t("Ein Monat hat höchstens 744 Stunden.", "A month has at most 744 hours."));
        }
        zweiStellenPruefen(e.stunden());
        String text = leerAlsNull(e.kommentar());
        if (text != null && text.length() > StundenkontoBuchung.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException(Sprache.t("Der Kommentar darf höchstens " + StundenkontoBuchung.MAX_KOMMENTAR_LAENGE
                    + " Zeichen haben.", "The comment may have at most " + StundenkontoBuchung.MAX_KOMMENTAR_LAENGE + " characters."));
        }
    }

    /**
     * Eine Gruppe des Stundenkontos in der Statistik eines Monats (Tab Einsätze): Soll und Ist des gewählten Monats, bei einem
     * abgeschlossenen Monat sein Saldo, beim laufenden die Voraussage, dazu der aktuelle Kontostand (abgeschlossene Monate).
     */
    public record KontoGruppe(Long jobId, String jobName, Art art, int sollMinuten, int istMinuten, int saldoMinuten,
                              int kontostandMinuten) {
        public enum Art { ABGESCHLOSSEN, LAUFEND, ZUKUNFT }
    }

    /** Die Konto-Gruppen für die Statistik eines Monats; bei einem Job-Filter nur dieses Job-Profil. */
    @Transactional(readOnly = true)
    public List<KontoGruppe> kontoGruppen(Long studiengangId, YearMonth monat, JobFilter filter) {
        YearMonth aktuell = YearMonth.from(kalender.heute());
        List<KontoGruppe> gruppen = new ArrayList<>();
        for (Job job : jobRepository.findByStudiengangId(studiengangId).stream()
                .filter(j -> j.hatStundenkonto() && filter.passtJob(j.getId()))
                .sorted(Comparator.comparing(Job::getName, String.CASE_INSENSITIVE_ORDER)).toList()) {
            Stundenkonto.Ergebnis konto = stundenkonto(job.getId());
            var zeile = konto.monate().stream().filter(m -> m.monat().equals(monat)).findFirst();
            KontoGruppe.Art art = monat.isAfter(aktuell) ? KontoGruppe.Art.ZUKUNFT
                    : monat.equals(aktuell) ? KontoGruppe.Art.LAUFEND : KontoGruppe.Art.ABGESCHLOSSEN;
            int soll = zeile.map(Stundenkonto.Monat::sollMinuten).orElseGet(() -> Stundenkonto.sollImMonat(
                    job.getSollStundenProWoche(), job.getWochenProMonat(), monat, wirksamerBeginn(job),
                    job.getBeschaeftigtBis()));
            int ist = zeile.map(Stundenkonto.Monat::istMinuten).orElse(0);
            int saldo = zeile.map(m -> art == KontoGruppe.Art.LAUFEND ? m.voraussichtlichMinuten() : m.saldoMinuten())
                    .orElse(0);
            gruppen.add(new KontoGruppe(job.getId(), job.getName(), art, soll, ist, saldo, konto.kontostandMinuten()));
        }
        return gruppen;
    }

    /** Die Statistik eines Monats; bei einem Job-Filter nur dessen Werte. */
    @Transactional(readOnly = true)
    public MonatsStatistik monatsStatistik(Long studiengangId, YearMonth monat, JobFilter filter) {
        return monatsStatistik(jobsNachId(studiengangId), termineDesMonats(studiengangId, monat, filter), monat, filter);
    }

    /** Wie oben mit schon geladenen Jobs und den Einsätzen des Monats ({@link #imMonat}). */
    private MonatsStatistik monatsStatistik(Map<Long, Job> jobs, List<KalenderTermin> termine, YearMonth monat, JobFilter filter) {
        List<ArbeitVorkommen> vorkommen = termine.stream()
                .map(t -> vorkommen(t, jobs)).toList();
        List<GehaltsMonat> gehalt = jobs.values().stream()
                .filter(j -> j.getVerguetung() == Verguetung.GEHALT && filter.passtJob(j.getId())
                        && ArbeitRechnung.beschaeftigtIm(wirksamerBeginn(j), j.getBeschaeftigtBis(), monat))
                .map(j -> new GehaltsMonat(j.getId(), monat, ArbeitRechnung.gehaltImMonat(j, monat, vorkommen),
                        monatsStatusVon(j, monat, vorkommen)))
                .toList();
        Map<Long, String> namen = new HashMap<>();
        jobs.values().forEach(j -> namen.put(j.getId(), j.getName()));
        return MonatsStatistik.berechnen(monat, vorkommen, gehalt, kalender.heute(), namen);
    }

    // ---------- Vormonate: Offenes sehen ----------

    /**
     * Die Einsätze früherer Monate, die noch offen sind (nur Lohn-Job-Profile: Geplant in der Vergangenheit, Fertig,
     * Abgeschickt; siehe {@link VormonatsOffen}). Der Filter gilt auch hier.
     */
    @Transactional(readOnly = true)
    public List<TerminZeile> offeneAusVormonaten(Long studiengangId, YearMonth monat, JobFilter filter) {
        Map<Long, Job> jobs = jobsNachId(studiengangId);
        LocalDate heute = kalender.heute();
        // Ab dem frühesten Einsatz einer Lohn-Job-Profil bis zum Ende des Vormonats.
        LocalDate ab = eintragRepository.findByStudiengangIdAndArt(studiengangId, KalenderArt.ARBEIT).stream()
                .filter(e -> e.getJob() != null && e.getJob().getVerguetung() == Verguetung.LOHN
                        && e.getStartdatum() != null)
                .map(Kalendereintrag::getStartdatum).min(LocalDate::compareTo).orElse(null);
        LocalDate bis = monat.minusMonths(1).atEndOfMonth();
        if (ab == null || ab.isAfter(bis)) {
            return List.of();
        }
        List<TerminZeile> offen = new ArrayList<>();
        for (KalenderTermin t : kalender.arbeitTermine(studiengangId, ab, bis)) {
            Long jobId = t.arbeit().jobId();
            Job job = jobId == null ? null : jobs.get(jobId);
            if (job == null || !filter.passt(jobId)) {
                continue;
            }
            if (VormonatsOffen.offen(job.getVerguetung(), t.arbeit().status(), t.start().toLocalDate(), heute)) {
                // Erinnerung (WARNUNG auf die Status-Zelle): was bei diesem Einsatz noch fehlt
                String erinnerung = StatusRegeln.erinnerung(t.arbeit().status(), t.start().toLocalDate(),
                        t.arbeit().daten() == null ? null : t.arbeit().daten().abgeschicktAm(), heute);
                TerminZeile zeile = terminZeile(t, jobs);
                offen.add(erinnerung == null ? zeile : zeile.mitWarnung(new Warnung(WarnFeld.STATUS, erinnerung)));
            }
        }
        offen.sort(Comparator.comparing(TerminZeile::datum).thenComparing(z -> z.von() == null ? LocalTime.MIN : z.von()));
        return offen;
    }

    /**
     * Runde 13b: die offenen Einsätze eines Lohn-Job-Profils bis zu einem Tag ({@link StatusRegeln#wartetAufGeld}: Fertig oder Abgeschickt, nie
     * Geplant; Runde 13c), nur in der Beschäftigung und mit Verdienst über 0,
     * älteste zuerst. Gehalt-Job-Profile haben keine offenen Einsätze (dort zählt der Monat).
     * shortcut: nur die letzten {@link #GEHALT_RUECKBLICK_MONATE} Monate vor dem Tag; ältere Posten bei Bedarf über das Statusmenü.
     */
    @Transactional(readOnly = true)
    public List<LohnTeilsumme.Posten> offeneLohnPosten(Long jobId, LocalDate bis) {
        Job job = jobLaden(jobId);
        if (job.getVerguetung() != Verguetung.LOHN) {
            return List.of();
        }
        Long studiengangId = job.getStudiengang().getId();
        Map<Long, Job> jobs = jobsNachId(studiengangId);
        LocalDate heute = kalender.heute();
        LocalDate beginn = wirksamerBeginn(job);
        List<LohnTeilsumme.Posten> offen = new ArrayList<>();
        for (KalenderTermin t : kalender.arbeitTermine(studiengangId, bis.minusMonths(GEHALT_RUECKBLICK_MONATE), bis)) {
            LocalDate tag = t.start().toLocalDate();
            boolean beschaeftigt = (beginn == null || !tag.isBefore(beginn)) && (job.getBeschaeftigtBis() == null || !tag.isAfter(job.getBeschaeftigtBis()));
            if (!jobId.equals(t.arbeit().jobId()) || !beschaeftigt || !StatusRegeln.wartetAufGeld(t.arbeit().status(), tag, heute)) {
                continue;
            }
            TerminZeile z = terminZeile(t, jobs);
            if (z.verdienst() != null && z.verdienst().signum() > 0) {
                offen.add(new LohnTeilsumme.Posten(z.eintragId(), z.ursprung(), z.datum(), z.verdienst()));
            }
        }
        offen.sort(Comparator.comparing(LohnTeilsumme.Posten::datum));
        return offen;
    }

    /** So viele Monate vor dem gewählten Monat werden für nicht erhaltenes Gehalt höchstens gezeigt (Schutz vor sehr langen Listen). */
    static final int GEHALT_RUECKBLICK_MONATE = 12;

    /**
     * Alle Zeilen der Einsätze-Tabelle in der Reihenfolge der Anzeige ({@link ZeilenFolge}): frühere Monate nur, wenn dort noch
     * Offenes liegt (Lohn: nicht alle Einsätze Erhalten, mit den offenen Einsätzen; Gehalt: nicht Erhalten, nur die Monatszeile),
     * zuletzt der gewählte Monat mit allen Job-Profilen. Der Filter gilt überall.
     */
    @Transactional(readOnly = true)
    public List<TerminZeile> einsatzZeilen(Long studiengangId, YearMonth monat, JobFilter filter) {
        YearMonth aktuell = YearMonth.from(kalender.heute());
        List<TerminZeile> offene = offeneAusVormonaten(studiengangId, monat, filter);
        Map<YearMonth, List<TerminZeile>> offeneJeMonat = new java.util.TreeMap<>();
        for (TerminZeile z : offene) {
            offeneJeMonat.computeIfAbsent(z.monat(), k -> new ArrayList<>()).add(z);
        }
        java.util.TreeSet<YearMonth> kandidaten = new java.util.TreeSet<>(offeneJeMonat.keySet());
        for (Job job : jobsNachId(studiengangId).values()) {
            LocalDate beginn = wirksamerBeginn(job);
            if (job.getVerguetung() != Verguetung.GEHALT || !filter.passtJob(job.getId()) || beginn == null) {
                continue;
            }
            YearMonth von = YearMonth.from(beginn).isBefore(monat.minusMonths(GEHALT_RUECKBLICK_MONATE))
                    ? monat.minusMonths(GEHALT_RUECKBLICK_MONATE) : YearMonth.from(beginn);
            for (YearMonth m = von; m.isBefore(monat) && m.isBefore(aktuell); m = m.plusMonths(1)) {
                if (ArbeitRechnung.beschaeftigtIm(beginn, job.getBeschaeftigtBis(), m)) {
                    kandidaten.add(m);
                }
            }
        }
        List<ZeilenFolge.MonatsInhalt> inhalte = new ArrayList<>();
        for (YearMonth m : kandidaten) {
            // Monatszeile nur, wenn in dem Monat noch Offenes liegt (nicht Erhalten); die Einsätze darunter sind die offenen.
            List<TerminZeile> zeilen = termineImMonat(studiengangId, m, filter).stream()
                    .filter(z -> z.monatsZeile() && z.status() != ArbeitStatus.ERHALTEN).toList();
            List<TerminZeile> einsaetze = offeneJeMonat.getOrDefault(m, List.of());
            if (!zeilen.isEmpty() || !einsaetze.isEmpty()) {
                inhalte.add(new ZeilenFolge.MonatsInhalt(m, true, zeilen, einsaetze));
            }
        }
        List<TerminZeile> alle = termineImMonat(studiengangId, monat, filter);
        inhalte.add(new ZeilenFolge.MonatsInhalt(monat, false, alle.stream().filter(TerminZeile::monatsZeile).toList(),
                alle.stream().filter(z -> !z.monatsZeile()).toList()));
        return ZeilenFolge.bauen(inhalte, aktuell);
    }

    /** Die Statistik eines Jobs über die gesamte Laufzeit (bis heute). */
    @Transactional(readOnly = true)
    public JobStatistik jobStatistik(Long jobId) {
        Job job = jobLaden(jobId);
        LocalDate heute = kalender.heute();
        LocalDate bisDatum = job.getBeschaeftigtBis() != null && job.getBeschaeftigtBis().isBefore(heute)
                ? job.getBeschaeftigtBis() : heute;
        Map<Long, Job> jobs = Map.of(job.getId(), job);
        LocalDate beginn = wirksamerBeginn(job);
        List<ArbeitVorkommen> vorkommen = beginn == null || beginn.isAfter(bisDatum) ? List.of()
                : kalender.arbeitTermine(job.getStudiengang().getId(), beginn, bisDatum).stream()
                .filter(t -> jobId.equals(t.arbeit().jobId())).map(t -> vorkommen(t, jobs)).toList();
        List<GehaltsMonat> gehalt = new ArrayList<>();
        if (job.getVerguetung() == Verguetung.GEHALT && beginn != null) {
            YearMonth letzter = YearMonth.from(bisDatum);
            // Ganze Monate (auch die Einsätze nach heute): für den Betrag nach Ist-Stunden und den abgeleiteten Status.
            List<ArbeitVorkommen> ganzeMonate = kalender.arbeitTermine(job.getStudiengang().getId(), beginn,
                    letzter.atEndOfMonth()).stream().filter(t -> jobId.equals(t.arbeit().jobId()))
                    .map(t -> vorkommen(t, jobs)).toList();
            for (YearMonth m = YearMonth.from(beginn); !m.isAfter(letzter); m = m.plusMonths(1)) {
                YearMonth monat = m;
                List<ArbeitVorkommen> imMonat = ganzeMonate.stream().filter(v -> YearMonth.from(v.datum()).equals(monat))
                        .toList();
                gehalt.add(new GehaltsMonat(jobId, m, ArbeitRechnung.gehaltImMonat(job, m, imMonat),
                        monatsStatusVon(job, m, imMonat)));
            }
        }
        return JobStatistik.berechnen(beginn, job.getBeschaeftigtSeit() == null, job.getBeschaeftigtBis(), vorkommen,
                gehalt, heute);
    }

    private ArbeitVorkommen vorkommen(KalenderTermin t, Map<Long, Job> jobs) {
        Job job = t.arbeit().jobId() == null ? null : jobs.get(t.arbeit().jobId());
        int minuten = ArbeitRechnung.minuten(t.start().toLocalTime(), t.ende() == null ? null : t.ende().toLocalTime());
        return new ArbeitVorkommen(t.eintragId(), t.start().toLocalDate(), t.arbeit().jobId(),
                job == null ? null : job.getVerguetung(), job == null ? null : job.getStundenlohn(),
                job == null ? null : job.getEinheitMinuten(), minuten, t.arbeit().status());
    }

    private Map<Long, Job> jobsNachId(Long studiengangId) {
        Map<Long, Job> karte = new HashMap<>();
        for (Job job : jobRepository.findByStudiengangId(studiengangId)) {
            karte.put(job.getId(), job);
        }
        return karte;
    }

    // ---------- Termine anlegen, ändern, löschen ----------

    /**
     * Legt einen Arbeitstermin an: einen Kalendereintrag der Art ARBEIT mit denselben Regeln wie im Kalender, dazu den
     * Job. Ohne Titel gilt der Jobname. Ohne Wiederholung ist es ein Einzeltermin (Start gleich Ende). Gibt die Id des
     * Eintrags zurück; er erscheint sofort im Kalender.
     */
    public Long terminAnlegen(Long studiengangId, TerminEingabe e) {
        return einsatzAnlegen(studiengangId, e, null);
    }

    /**
     * Legt einen Einsatz an. Die Job-Profil ist Pflicht: entweder eine bestehende ({@code e.jobId()}) oder eine neue
     * ({@code neu}); dann entstehen Job-Profil und Einsatz in einer Transaktion (schlägt der Einsatz fehl, gibt es auch
     * die Job-Profil nicht). Fehlt beides, lautet der Fehler "Wähle ein Job-Profil aus oder lege ein neues an."
     */
    public Long einsatzAnlegen(Long studiengangId, TerminEingabe e, NeueTaetigkeit neu) {
        Job job = taetigkeitWaehlen(studiengangId, e.jobId(), neu);
        if (job == null) {
            throw new IllegalArgumentException(KalenderService.TAETIGKEIT_FEHLT);
        }
        // Der Titel ist optional, solange es eine Job-Profil gibt (sonst fehlt jeder Name).
        return kalender.eintragAnlegen(studiengangId, kalenderEingabe(e), true, job).id();
    }

    /** Eine bestehende Job-Profil oder (wenn {@code neu} gesetzt ist) eine neu angelegte; null, wenn keine gewählt ist. */
    private Job taetigkeitWaehlen(Long studiengangId, Long jobId, NeueTaetigkeit neu) {
        if (neu == null) {
            return jobFuerTermin(studiengangId, jobId);
        }
        boolean lohn = neu.verguetung() == Verguetung.LOHN;
        JobZeile angelegt = jobAnlegen(studiengangId, new JobEingabe(neu.name(), neu.arbeitgeber(), neu.verguetung(),
                lohn ? neu.betrag() : null, lohn ? null : neu.betrag(), neu.seit(), null, Set.of(), null, null, null,
                null, lohn ? neu.einheitMinuten() : null, lohn ? null : neu.gehaltsart(),
                lohn ? null : neu.sollStundenProWoche(), null, null));
        return jobLaden(angelegt.id());
    }

    /**
     * Ändert einen Arbeitstermin. Bei einer Serie gilt die Änderung für alle Termine der Serie, genau wie im Kalender.
     * Der Status eines einzelnen Vorkommens wird getrennt gesetzt (statusSetzen).
     */
    public void terminAendern(Long eintragId, TerminEingabe e) {
        einsatzAendern(eintragId, null, Umfang.SERIE, e, null);
    }

    /**
     * Ändert einen Einsatz.
     * <ul>
     *   <li>{@code SERIE} (und bei einem einzelnen Einsatz immer): alle Felder gelten für die ganze Serie; bestehende
     *       Ausnahmen einzelner Tage bleiben erhalten. Die Job-Profil darf gewechselt, aber nicht entfernt werden; nur
     *       ein Altbestand ohne Job-Profil darf ohne bleiben.</li>
     *   <li>{@code NUR_DIESER} (nur bei einer Serie): Titel, Beginn, Ende, Ort und Kommentar gelten nur für den Tag
     *       {@code vorkommen} (als Ausnahme). Datum und Wiederholung bleiben unberührt. Eine Job-Profil wird nur
     *       übernommen, wenn der Einsatz noch keine hat (Altbestand); sie gilt dann für die ganze Serie.</li>
     * </ul>
     * Der Status gilt immer nur für einen einzelnen Einsatz (statusSetzen).
     */
    public List<String> einsatzAendern(Long eintragId, LocalDate vorkommen, Umfang umfang, TerminEingabe e,
                                       NeueTaetigkeit neu) {
        Kalendereintrag eintrag = arbeitEintrag(eintragId);
        Long studiengangId = eintrag.getStudiengang().getId();
        boolean nurDieser = umfang == Umfang.NUR_DIESER && !einzeltermin(eintrag);
        List<String> hinweise = new ArrayList<>();
        if (nurDieser) {
            if (vorkommen == null) {
                throw new IllegalArgumentException(Sprache.t("Dieses Vorkommen gibt es nicht.", "This occurrence does not exist."));
            }
            if (eintrag.getJob() == null) {
                Job zugeordnet = taetigkeitWaehlen(studiengangId, e.jobId(), neu);
                if (zugeordnet != null) {
                    eintrag.setJob(zugeordnet);
                }
            }
            kalender.abweichungSetzen(eintragId, vorkommen, new VorkommenZusammenbau.Werte(e.titel(), e.beginn(),
                    e.ende(), e.ort(), e.kommentar()));
            // Ein anderes Datum verschiebt nur dieses Vorkommen; die Serie bleibt, sein Status bleibt am ursprünglichen Tag
            // (Identität = Ursprung). Das Datum wird nie wegen des Status abgelehnt: StatusRegeln passt den Status an.
            if (e.datum() != null && !e.datum().equals(kalender.vorkommenDatum(eintragId, vorkommen))) {
                kalender.vorkommenVerschieben(eintragId, vorkommen, e.datum());
                statusAnDatumAnpassen(eintrag, vorkommen, e.datum(), hinweise);
            }
            return hinweise;
        }

        // Ein einzelner Einsatz: Sein Status hängt am Starttag, der sich mit dem Datum ändert. Status und Daten werden VOR der
        // Änderung gemerkt (der Kalender räumt Markierungen verschwundener Tage weg) und danach am neuen Tag wieder gesetzt.
        boolean einzeln = einzeltermin(eintrag);
        LocalDate alterTag = eintrag.getStartdatum();
        var alt = einzeln ? statusRepository.findByEintragIdAndVorkommenDatum(eintragId, alterTag) : java.util.Optional
                .<ArbeitStatusEintrag>empty();
        ArbeitStatus altStatus = alt.map(ArbeitStatusEintrag::getStatus).orElse(ArbeitStatus.GEPLANT);
        StatusDaten altDaten = alt.map(z -> new StatusDaten(z.getFertigAm(), z.getAbgeschicktAm(), z.getErhaltenAm()))
                .orElse(StatusDaten.LEER);

        Job job = taetigkeitWaehlen(studiengangId, e.jobId(), neu);
        if (job == null && eintrag.getJob() != null) {
            throw new IllegalArgumentException(KalenderService.TAETIGKEIT_FEHLT);
        }
        kalender.eintragAendern(eintragId, kalenderEingabe(e), job != null);
        eintrag.setJob(job);
        LocalDate neuerTag = eintrag.getStartdatum();
        if (einzeln && alt.isPresent() && einzeltermin(eintrag) && neuerTag != null && !neuerTag.equals(alterTag)) {
            StatusRegeln.Ergebnis r = StatusRegeln.nachDatumsaenderung(ebeneVon(eintrag), altStatus, altDaten, neuerTag,
                    kalender.heute());
            statusSchreiben(eintragId, neuerTag, r.status(), r.daten());
            if (r.hinweis() != null) {
                hinweise.add(r.hinweis());
            }
        }
        return hinweise;
    }

    /**
     * Speichert einen Einsatz UND seinen Status in einer Transaktion (Einsatz-Formular): Scheitert eines von beiden, bleibt
     * alles unverändert. {@code status} ist null, wenn der Nutzer den Status nicht geändert hat.
     *
     * @param statusTag das Vorkommen, dessen Status gesetzt wird (bei einem einzelnen Einsatz das neue Datum)
     * @return die HINWEISE (z. B. "Status wurde auf Geplant gesetzt, weil das Datum in der Zukunft liegt.")
     */
    public List<String> einsatzSpeichern(Long eintragId, LocalDate vorkommen, Umfang umfang, TerminEingabe e,
                                         NeueTaetigkeit neu, LocalDate statusTag, ArbeitStatus status, StatusDaten daten) {
        List<String> hinweise = new ArrayList<>(einsatzAendern(eintragId, vorkommen, umfang, e, neu));
        if (status != null && statusTag != null) {
            hinweise.addAll(statusMitDatenSetzen(eintragId, statusTag, status, daten));
        }
        return hinweise;
    }

    private StatusRegeln.Ebene ebeneVon(Kalendereintrag eintrag) {
        return StatusRegeln.Ebene.einsatz(eintrag.getJob() == null ? null : eintrag.getJob().getVerguetung());
    }

    /** Passt Status und Daten eines verschobenen Vorkommens an das neue Datum an (nie ein Fehler). */
    private void statusAnDatumAnpassen(Kalendereintrag eintrag, LocalDate ursprung, LocalDate neuesDatum,
                                       List<String> hinweise) {
        var vorhanden = statusRepository.findByEintragIdAndVorkommenDatum(eintrag.getId(), ursprung);
        if (vorhanden.isEmpty()) {
            return; // Geplant bleibt Geplant
        }
        ArbeitStatusEintrag z = vorhanden.get();
        StatusDaten daten = new StatusDaten(z.getFertigAm(), z.getAbgeschicktAm(), z.getErhaltenAm());
        StatusRegeln.Ergebnis r = StatusRegeln.nachDatumsaenderung(ebeneVon(eintrag), z.getStatus(), daten, neuesDatum,
                kalender.heute());
        if (r.status() != z.getStatus() || !r.daten().equals(daten)) {
            statusSchreiben(eintrag.getId(), ursprung, r.status(), r.daten());
        }
        if (r.hinweis() != null) {
            hinweise.add(r.hinweis());
        }
    }

    /** Schreibt Status und Daten eines Vorkommens; Geplant löscht die Zeile (kein Eintrag bedeutet Geplant). */
    private void statusSchreiben(Long eintragId, LocalDate ursprung, ArbeitStatus status, StatusDaten daten) {
        var vorhanden = statusRepository.findByEintragIdAndVorkommenDatum(eintragId, ursprung);
        if (status == ArbeitStatus.GEPLANT) {
            vorhanden.ifPresent(statusRepository::delete);
            return;
        }
        ArbeitStatusEintrag zeile = vorhanden.orElseGet(
                () -> new ArbeitStatusEintrag(eintragId, ursprung, status, kalender.jetzt()));
        zeile.setStatus(status, kalender.jetzt());
        zeile.setDaten(daten.fertigAm(), daten.abgeschicktAm(), daten.erhaltenAm());
        if (vorhanden.isEmpty()) {
            statusRepository.save(zeile);
        }
    }

    /**
     * Löscht einen Arbeitstermin mit allen Wiederholungen; Status und Ausnahmen werden mitgelöscht (KalenderService).
     */
    public void terminLoeschen(Long eintragId) {
        arbeitEintrag(eintragId);
        kalender.eintragLoeschen(eintragId);
    }

    /**
     * ✕ bei einem Einsatz: {@code SERIE} löscht die ganze Serie samt Ausnahmen und Status; {@code NUR_DIESER} sagt nur
     * diesen Einsatz ab (Status Ausgefallen, rückgängig machbar). Bei einem einzelnen Einsatz wird immer gelöscht.
     */
    public void einsatzLoeschen(Long eintragId, LocalDate vorkommen, Umfang umfang) {
        Kalendereintrag eintrag = arbeitEintrag(eintragId);
        if (umfang == Umfang.SERIE || einzeltermin(eintrag)) {
            kalender.eintragLoeschen(eintragId);
            return;
        }
        statusSetzen(eintragId, vorkommen, ArbeitStatus.AUSGEFALLEN); // auch bei Gehalt: Ausgefallen ist ein Status
    }

    private Kalendereintrag arbeitEintrag(Long eintragId) {
        Kalendereintrag eintrag = eintragRepository.findById(eintragId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Der Einsatz wurde nicht gefunden.", "The shift was not found.")));
        if (eintrag.getArt() != KalenderArt.ARBEIT) {
            throw new IllegalArgumentException(Sprache.t("Dieser Eintrag ist kein Arbeitseinsatz.", "This entry is not a work shift."));
        }
        return eintrag;
    }

    private Job jobFuerTermin(Long studiengangId, Long jobId) {
        if (jobId == null) {
            return null;
        }
        Job job = jobLaden(jobId);
        if (!job.getStudiengang().getId().equals(studiengangId)) {
            throw new IllegalArgumentException(Sprache.t("Das Job-Profil gehört nicht zu diesem Profil.", "The job profile does not belong to this profile."));
        }
        return job;
    }

    private KalenderEingabe kalenderEingabe(TerminEingabe e) {
        // Der Titel bleibt, wie er ist (auch leer): Kalender und Listen zeigen dann den Namen der Job-Profil.
        String titel = e.titel();
        LocalDate start;
        LocalDate ende;
        Set<DayOfWeek> tage;
        if (e.woechentlich()) {
            tage = e.wochentage() == null || e.wochentage().isEmpty() ? Set.of() : EnumSet.copyOf(e.wochentage());
            start = e.wiederholtVon() != null ? e.wiederholtVon() : e.datum();
            if (start == null) {
                throw new IllegalArgumentException(Sprache.t("Gib an, ab wann sich der Einsatz wiederholt.", "Enter when the shift starts repeating."));
            }
            ende = e.wiederholtBis();
        } else {
            if (e.datum() == null) {
                throw new IllegalArgumentException(Sprache.t("Gib das Datum ein.", "Enter the date."));
            }
            tage = EnumSet.of(e.datum().getDayOfWeek());
            start = e.datum();
            ende = e.datum();
        }
        return new KalenderEingabe(KalenderArt.ARBEIT, titel, null, e.kommentar(), e.ort(), tage, e.beginn(),
                e.ende(), start, ende, null, null, null, null, null, null);
    }

    /**
     * Die Werte eines Arbeitstermins für das Formular. {@code datum} ist das gewählte Vorkommen (null = der Starttag);
     * der Status gilt für genau dieses Vorkommen und fehlt bei Gehalt-Jobs.
     */
    @Transactional(readOnly = true)
    public TerminDetail terminDetail(Long eintragId, LocalDate datum) {
        Kalendereintrag e = arbeitEintrag(eintragId);
        LocalDate tag = datum != null ? datum : e.getStartdatum();
        Job job = e.getJob();
        boolean gehalt = job != null && job.getVerguetung() == Verguetung.GEHALT;
        boolean serie = !einzeltermin(e);
        return new TerminDetail(e.getId(), job == null ? null : job.getId(), gehalt, e.getTitel(), tag, e.getBeginn(),
                e.getEnde(), e.getOrt(), serie, e.getWochentage().isEmpty() ? Set.of()
                : EnumSet.copyOf(e.getWochentage()), e.getStartdatum(), e.getEnddatum(), e.getKommentar(),
                statusAm(eintragId, tag));
    }

    /**
     * Die Werte eines Einsatzes für das Einsatz-Formular. {@code datum} ist das gewählte Vorkommen (null = der Starttag).
     */
    @Transactional(readOnly = true)
    public EinsatzDetail einsatzDetail(Long eintragId, LocalDate datum) {
        Kalendereintrag e = arbeitEintrag(eintragId);
        LocalDate tag = datum != null ? datum : e.getStartdatum();
        Job job = e.getJob();
        boolean gehalt = job != null && job.getVerguetung() == Verguetung.GEHALT;
        VorkommenZusammenbau.Werte serie = kalender.serieWerte(eintragId);
        VorkommenZusammenbau.Werte heute = kalender.vorkommenWerte(eintragId, tag);
        // "tag" ist der ursprüngliche Tag (Identität); angezeigt wird das Datum, an dem das Vorkommen heute steht.
        return new EinsatzDetail(e.getId(), job == null ? null : job.getId(), gehalt, !einzeltermin(e),
                kalender.vorkommenDatum(eintragId, tag),
                heute.titel(), heute.beginn(), heute.ende(), heute.ort(), heute.kommentar(), serie.titel(),
                serie.beginn(), serie.ende(), serie.ort(), serie.kommentar(), kalender.hatAbweichung(eintragId, tag),
                e.getWochentage().isEmpty() ? Set.of() : EnumSet.copyOf(e.getWochentage()), e.getStartdatum(),
                e.getEnddatum(), statusAm(eintragId, tag), statusDatenAm(eintragId, tag), tag);
    }

    // ================= Status =================

    /** Die Status, die für ein Datum erlaubt sind (Einsatz ohne Job-Profil bzw. Lohn; Regeln in {@link StatusRegeln}). */
    public List<ArbeitStatus> erlaubteStatus(LocalDate datum) {
        return erlaubteStatus(null, datum);
    }

    /**
     * Die Werte des Statusmenüs eines Einsatzes: bei Gehalt Geplant, Fertig, Krank, Ausgefallen; bei Lohn und ohne Job-Profil
     * (null) Geplant, Fertig, Abgeschickt, Erhalten, Ausgefallen. In der Zukunft nur Geplant und Ausgefallen.
     */
    public List<ArbeitStatus> erlaubteStatus(Verguetung verguetung, LocalDate datum) {
        return StatusRegeln.erlaubt(StatusRegeln.Ebene.einsatz(verguetung), datum, kalender.heute());
    }

    /**
     * Setzt den Status eines einzelnen Vorkommens (Lohn und ohne Job). Ein Vorkommen in der Zukunft kann nur GEPLANT
     * sein; bei Gehalt-Jobs gilt der Status für den Monat (monatsStatusSetzen). GEPLANT löscht die gespeicherte Zeile
     * (kein Eintrag bedeutet GEPLANT); wer schon den gewünschten Status hat, ändert nichts.
     */
    public void statusSetzen(Long eintragId, LocalDate datum, ArbeitStatus status) {
        vorkommenPruefen(eintragId, datum, status);
        var vorhanden = statusRepository.findByEintragIdAndVorkommenDatum(eintragId, datum);
        if (status == ArbeitStatus.GEPLANT) {
            vorhanden.ifPresent(statusRepository::delete);
        } else if (vorhanden.isPresent()) {
            ArbeitStatusEintrag zeile = vorhanden.get();
            if (zeile.getStatus() != status) {
                StatusDaten alt = new StatusDaten(zeile.getFertigAm(), zeile.getAbgeschicktAm(), zeile.getErhaltenAm());
                StatusDaten neu = StatusDaten.setzen(alt, status, kalender.heute());
                zeile.setStatus(status, kalender.jetzt());
                zeile.setDaten(neu.fertigAm(), neu.abgeschicktAm(), neu.erhaltenAm());
            }
        } else {
            ArbeitStatusEintrag zeile = new ArbeitStatusEintrag(eintragId, datum, status, kalender.jetzt());
            StatusDaten neu = StatusDaten.setzen(StatusDaten.LEER, status, kalender.heute());
            zeile.setDaten(neu.fertigAm(), neu.abgeschicktAm(), neu.erhaltenAm());
            statusRepository.save(zeile);
        }
    }

    private void vorkommenPruefen(Long eintragId, LocalDate datum, ArbeitStatus status) {
        Kalendereintrag eintrag = arbeitEintrag(eintragId);
        if (!kalender.istVorkommen(eintragId, datum)) {
            throw new IllegalArgumentException(Sprache.t("Dieses Vorkommen gibt es nicht.", "This occurrence does not exist."));
        }
        // Alle Regeln (Werte je Vergütungsart, Zukunft; das tatsächliche Datum zählt) stehen in StatusRegeln.
        String grund = StatusRegeln.kannSetzen(StatusRegeln.Ebene.einsatz(eintrag.getJob() == null ? null
                : eintrag.getJob().getVerguetung()), status, kalender.vorkommenDatum(eintragId, datum), kalender.heute());
        if (grund != null) {
            throw new IllegalArgumentException(grund);
        }
    }

    /**
     * Setzt Status UND Datumsangaben eines einzelnen Vorkommens (Einsatz-Formular). Die Daten SPÄTERER Status werden
     * geleert; kein Datum liegt vor dem Einsatz und die Reihenfolge Fertig ≤ Abgeschickt ≤ Erhalten stimmt (zu frühe Daten
     * rücken nach unten, mit HINWEIS statt Fehler); nur ein Datum in der Zukunft wird abgelehnt. Die Daten gelten nur für
     * diesen einen Einsatz.
     *
     * @return die HINWEISE (leer, wenn nichts angepasst wurde)
     */
    public List<String> statusMitDatenSetzen(Long eintragId, LocalDate datum, ArbeitStatus status, StatusDaten daten) {
        vorkommenPruefen(eintragId, datum, status);
        LocalDate tag = kalender.vorkommenDatum(eintragId, datum);
        StatusRegeln.Ergebnis r = StatusRegeln.datenKlammern(status, daten, tag, StatusRegeln.HINWEIS_KLAMMER);
        String fehler = StatusDaten.pruefen(r.daten(), tag, kalender.heute());
        if (fehler != null) {
            throw new IllegalArgumentException(fehler);
        }
        statusSchreiben(eintragId, datum, status, r.daten());
        return r.hinweis() == null ? List.of() : List.of(r.hinweis());
    }

    /** Die Datumsangaben des Status eines Vorkommens (leer ohne gespeicherten Status). */
    @Transactional(readOnly = true)
    public StatusDaten statusDatenAm(Long eintragId, LocalDate datum) {
        return statusRepository.findByEintragIdAndVorkommenDatum(eintragId, datum)
                .map(z -> new StatusDaten(z.getFertigAm(), z.getAbgeschicktAm(), z.getErhaltenAm()))
                .orElse(StatusDaten.LEER);
    }

    /** Der Status eines Vorkommens; kein gespeicherter Eintrag bedeutet GEPLANT. */
    @Transactional(readOnly = true)
    public ArbeitStatus statusAm(Long eintragId, LocalDate datum) {
        return statusRepository.findByEintragIdAndVorkommenDatum(eintragId, datum).map(ArbeitStatusEintrag::getStatus)
                .orElse(ArbeitStatus.GEPLANT);
    }

    /**
     * Setzt den Status der Monatszeile eines Gehalt-Jobs (nur Gehalt; bei Lohn ergibt er sich aus den Einsätzen).
     * <ul>
     *   <li>Fertig: setzt alle Einsätze des Monats mit Status Geplant (nicht ausgefallen, nicht krank) auf Fertig, in EINER
     *       Transaktion; vorher wird je Einsatz sein bisheriger Status samt Daten gesichert. Zukünftige Einsätze bleiben Geplant
     *       (die Zeile bleibt es dann auch), ein HINWEIS nennt die Zahl.</li>
     *   <li>Erhalten: setzt vorher alle Einsätze wie bei Fertig (mit Sicherung, gleiche Zukunftsregel), dann den Monat auf Erhalten
     *       (Datum heute). Die Einsätze bleiben Fertig.</li>
     *   <li>Geplant (Rückgängig): stellt jeden Einsatz auf den Status vor der Sammelaktion zurück (Sicherung), nimmt Erhalten
     *       zurück und löscht die Sicherung. Einsätze, die der Nutzer danach selbst geändert hat, bleiben unverändert. Ohne
     *       Sicherung (Einsätze von Hand auf Fertig gesetzt) werden die Fertig-Einsätze des Monats Geplant.</li>
     * </ul>
     *
     * @return die HINWEISE
     */
    public List<String> monatsStatusSetzen(Long jobId, YearMonth monat, ArbeitStatus status) {
        return monatsStatusMitDatenSetzen(jobId, monat, status, StatusDaten.LEER);
    }

    /** Die Sammelaktion "Fertig": siehe {@link #monatsStatusSetzen}. Gibt den HINWEIS zu Einsätzen in der Zukunft zurück. */
    private List<String> fertigSammeln(Long jobId, YearMonth monat) {
        Job job = jobLaden(jobId);
        LocalDate heute = kalender.heute();
        int zukunft = 0;
        for (KalenderTermin t : termineDesMonats(job.getStudiengang().getId(), monat, JobFilter.job(jobId))) {
            if (t.arbeit().status() != ArbeitStatus.GEPLANT) {
                continue; // Fertig, Krank und Ausgefallene bleiben, wie sie sind
            }
            LocalDate tag = t.start().toLocalDate();
            if (tag.isAfter(heute)) {
                zukunft++;
                continue;
            }
            // Je Einsatz höchstens EINE Sicherung: eine ältere bleibt, die zweite Sammelaktion überschreibt sie nicht.
            if (sicherungRepository.findByEintragIdAndVorkommenDatum(t.eintragId(), t.ursprung()).isEmpty()) {
                StatusDaten vorher = statusDatenAm(t.eintragId(), t.ursprung());
                sicherungRepository.save(new MonatFertigSicherung(jobId, monat, t.eintragId(), t.ursprung(),
                        t.arbeit().status(), vorher.fertigAm(), vorher.abgeschicktAm(), vorher.erhaltenAm()));
            }
            statusSchreiben(t.eintragId(), t.ursprung(), ArbeitStatus.FERTIG,
                    StatusDaten.setzen(StatusDaten.LEER, ArbeitStatus.FERTIG, heute));
        }
        return zukunft == 0 ? List.of() : List.of(zukunft == 1 ? Sprache.t("1 Einsatz liegt noch in der Zukunft.", "1 shift is still in the future.")
                : Sprache.t(zukunft + " Einsätze liegen noch in der Zukunft.", zukunft + " shifts are still in the future."));
    }

    /** "Geplant": stellt die Einsätze aus der Sicherung wieder her, nimmt Erhalten zurück, löscht die Sicherung. */
    private void rueckgaengig(Long jobId, YearMonth monat) {
        var sicherungen = sicherungRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue());
        if (sicherungen.isEmpty()) {
            // Ohne Sicherung (Einsätze von Hand auf Fertig gesetzt): Die Fertig-Einsätze des Monats werden Geplant.
            Job job = jobLaden(jobId);
            for (KalenderTermin t : termineDesMonats(job.getStudiengang().getId(), monat, JobFilter.job(jobId))) {
                if (t.arbeit().status() == ArbeitStatus.FERTIG) {
                    statusSchreiben(t.eintragId(), t.ursprung(), ArbeitStatus.GEPLANT, StatusDaten.LEER);
                }
            }
        } else {
            for (MonatFertigSicherung s : sicherungen) {
                // Nur was noch von der Sammelaktion stammt (Fertig) wird zurückgestellt; spätere eigene Änderungen bleiben.
                if (statusAm(s.getEintragId(), s.getVorkommenDatum()) == ArbeitStatus.FERTIG) {
                    statusSchreiben(s.getEintragId(), s.getVorkommenDatum(), s.getVorherigerStatus(),
                            new StatusDaten(s.getVorherFertigAm(), s.getVorherAbgeschicktAm(), s.getVorherErhaltenAm()));
                }
            }
            sicherungRepository.deleteAll(sicherungen);
        }
        monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue())
                .ifPresent(monatStatusRepository::delete);
    }

    private void erhaltenZuruecknehmen(Long jobId, YearMonth monat) {
        monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue())
                .ifPresent(monatStatusRepository::delete);
    }

    /** "Erhalten": erst alle Einsätze auf Fertig (mit Sicherung), dann der Monat auf Erhalten mit "Erhalten am". */
    private List<String> erhaltenSetzen(Long jobId, YearMonth monat, StatusDaten daten) {
        List<String> hinweise = new ArrayList<>(fertigSammeln(jobId, monat));
        LocalDate am = daten.erhaltenAm() != null ? daten.erhaltenAm() : kalender.heute();
        var vorhanden = monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue());
        // Ein schon gespeichertes "Fertig am" bleibt, wenn keines mitgegeben wird
        LocalDate fertig = daten.fertigAm() != null ? daten.fertigAm() : vorhanden.map(JobMonatStatus::getFertigAm).orElse(null);
        StatusRegeln.Ergebnis r = StatusRegeln.datenKlammern(ArbeitStatus.ERHALTEN, new StatusDaten(fertig, null, am),
                monat.atDay(1), StatusRegeln.HINWEIS_KLAMMER_MONAT);
        monatDatenPruefen(monat, r.daten());
        JobMonatStatus zeile = vorhanden.orElseGet(() -> new JobMonatStatus(jobId, monat, ArbeitStatus.ERHALTEN));
        zeile.setStatus(ArbeitStatus.ERHALTEN);
        zeile.setDaten(r.daten().fertigAm(), null, r.daten().erhaltenAm());
        monatStatusRepository.save(zeile);
        LocalDate anfang = monat.atDay(1);
        if (am.isBefore(anfang) || fertig != null && fertig.isBefore(anfang)) {
            hinweise.add(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        } else if (r.daten().erhaltenAm().isAfter(am)) {
            hinweise.add(Sprache.t("Erhalten am wurde auf Fertig am gesetzt.", "Received on was set to Done on."));
        }
        return hinweise;
    }

    /** Kein Datum der Gehaltszahlung liegt in der Zukunft (bei einem Monat, der schon begonnen hat). */
    private void monatDatenPruefen(YearMonth monat, StatusDaten d) {
        LocalDate heute = kalender.heute();
        if (monat.atDay(1).isAfter(heute)) {
            return;
        }
        if (d.fertigAm() != null && d.fertigAm().isAfter(heute) || d.erhaltenAm() != null && d.erhaltenAm().isAfter(heute)) {
            throw new IllegalArgumentException(Sprache.t("Ein Datum darf nicht in der Zukunft liegen. Wähle heute oder früher.",
                    "A date must not be in the future. Choose today or earlier."));
        }
    }

    /**
     * Runde 13b: Setzt das Gehalt eines Monats auf Erhalten mit {@code am} als „Erhalten am“ (über {@link #monatsStatusMitDatenSetzen}), wenn
     * das erlaubt ist ({@link #monatPruefen}) und der Monat noch nicht Erhalten ist; sonst bleibt alles. @return ob gesetzt wurde
     */
    public boolean gehaltErhaltenAm(Long jobId, YearMonth monat, LocalDate am) {
        if (monatGrund(jobId, monat, ArbeitStatus.ERHALTEN) != null || monatsStatus(jobId, monat) == ArbeitStatus.ERHALTEN) {
            return false;
        }
        monatsStatusMitDatenSetzen(jobId, monat, ArbeitStatus.ERHALTEN, new StatusDaten(null, null, am));
        return true;
    }

    private void monatPruefen(Long jobId, YearMonth monat, ArbeitStatus status) {
        String grund = monatGrund(jobId, monat, status);
        if (grund != null) {
            throw new IllegalArgumentException(grund);
        }
    }

    /** Warum der Status der Gehaltszahlung dieses Monats nicht gesetzt werden kann; null = er kann. */
    private String monatGrund(Long jobId, YearMonth monat, ArbeitStatus status) {
        Job job = jobLaden(jobId);
        if (job.getVerguetung() != Verguetung.GEHALT) {
            return StatusRegeln.LOHN_MONAT_GRUND;
        }
        if (!ArbeitRechnung.beschaeftigtIm(wirksamerBeginn(job), job.getBeschaeftigtBis(), monat)) {
            return Sprache.t("Das Job-Profil ist in diesem Monat nicht beschäftigt.", "The job profile is not employed in this month.");
        }
        return StatusRegeln.kannSetzen(StatusRegeln.Ebene.MONAT_GEHALT, status, monat.atDay(1), kalender.heute());
    }

    /**
     * Der EINE Weg, den Status der Gehaltszahlung zu setzen (Menü der Monatszeile und Monatsformular): wie
     * {@link #monatsStatusSetzen}, nur mit den Daten "Fertig am" und "Erhalten am" aus dem Formular (leere Daten: Menü, dann
     * gilt heute bzw. das Datum der Einsätze). Fertig legt ein abweichendes "Fertig am" ab, Erhalten speichert beide Daten; Geplant
     * macht alles rückgängig. Zu frühe Daten rücken auf den Monatsanfang und "Erhalten am" nie vor "Fertig am" (jeweils mit
     * HINWEIS), ein Datum in der Zukunft ist bei einem Monat, der schon begonnen hat, ein FEHLER.
     *
     * @return die HINWEISE
     */
    public List<String> monatsStatusMitDatenSetzen(Long jobId, YearMonth monat, ArbeitStatus status, StatusDaten daten) {
        monatPruefen(jobId, monat, status);
        StatusDaten d = daten == null ? StatusDaten.LEER : daten;
        return switch (status) {
            case ERHALTEN -> erhaltenSetzen(jobId, monat, new StatusDaten(d.fertigAm(), null, d.erhaltenAm()));
            case FERTIG -> {
                erhaltenZuruecknehmen(jobId, monat);
                List<String> hinweise = new ArrayList<>(fertigSammeln(jobId, monat));
                hinweise.addAll(fertigDatumAblegen(jobId, monat, d.fertigAm()));
                yield hinweise;
            }
            default -> {
                rueckgaengig(jobId, monat);
                yield List.of();
            }
        };
    }

    /**
     * Legt ein vom Formular gewähltes "Fertig am" ab (Zeile mit Status Fertig, ohne Erhalten); entspricht es dem spätesten
     * "Fertig am" der Einsätze oder ist der Monat nicht Fertig, wird nichts gespeichert.
     */
    private List<String> fertigDatumAblegen(Long jobId, YearMonth monat, LocalDate fertigAm) {
        var vorhanden = monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue());
        if (fertigAm == null || monatsStatus(jobId, monat) != ArbeitStatus.FERTIG) {
            vorhanden.ifPresent(monatStatusRepository::delete);
            return List.of();
        }
        StatusRegeln.Ergebnis r = StatusRegeln.datenKlammern(ArbeitStatus.FERTIG, new StatusDaten(fertigAm, null, null),
                monat.atDay(1), StatusRegeln.HINWEIS_KLAMMER_MONAT);
        monatDatenPruefen(monat, r.daten());
        if (r.daten().fertigAm().equals(monatsFertigVorbelegung(jobId, monat))) {
            vorhanden.ifPresent(monatStatusRepository::delete); // entspricht den Einsätzen: nichts extra speichern
        } else {
            JobMonatStatus zeile = vorhanden.orElseGet(() -> new JobMonatStatus(jobId, monat, ArbeitStatus.FERTIG));
            zeile.setStatus(ArbeitStatus.FERTIG);
            zeile.setDaten(r.daten().fertigAm(), null, null);
            monatStatusRepository.save(zeile);
        }
        return r.hinweis() == null ? List.of() : List.of(r.hinweis());
    }

    /**
     * Die gespeicherten Datumsangaben der Gehaltszahlung eines Monats: "Fertig am" (wenn eingetragen) und "Erhalten am" (nur,
     * wenn der Nutzer Erhalten gesetzt hat).
     */
    @Transactional(readOnly = true)
    public StatusDaten monatsDaten(Long jobId, YearMonth monat) {
        return monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue())
                .map(z -> new StatusDaten(z.getFertigAm(), null, z.getStatus() == ArbeitStatus.ERHALTEN ? z.getErhaltenAm() : null))
                .orElse(StatusDaten.LEER);
    }

    /** Das späteste "Fertig am" der Einsätze des Monats (Vorbelegung des Formulars); null, wenn keines da ist. */
    @Transactional(readOnly = true)
    public LocalDate monatsFertigVorbelegung(Long jobId, YearMonth monat) {
        Job job = jobLaden(jobId);
        return termineDesMonats(job.getStudiengang().getId(), monat, JobFilter.job(jobId)).stream()
                .filter(t -> t.arbeit().daten() != null && t.arbeit().status() != ArbeitStatus.AUSGEFALLEN)
                .map(t -> t.arbeit().daten().fertigAm()).filter(java.util.Objects::nonNull)
                .max(LocalDate::compareTo).orElse(null);
    }

    /**
     * Die Daten für das Formular der Gehaltszahlung: "Fertig am" = das gespeicherte, sonst das späteste der Einsätze (nur bei
     * Fertig oder Erhalten), "Erhalten am" = das gespeicherte (nur bei Erhalten).
     */
    @Transactional(readOnly = true)
    public StatusDaten monatsFormularDaten(Long jobId, YearMonth monat) {
        ArbeitStatus status = monatsStatus(jobId, monat);
        StatusDaten gespeichert = monatsDaten(jobId, monat);
        LocalDate fertig = status == ArbeitStatus.GEPLANT || status == null ? null
                : gespeichert.fertigAm() != null ? gespeichert.fertigAm() : monatsFertigVorbelegung(jobId, monat);
        return new StatusDaten(fertig, null, status == ArbeitStatus.ERHALTEN ? gespeichert.erhaltenAm() : null);
    }

    /** Ein gespeichertes Erhalten (vom Nutzer gesetzt); ältere Werte Fertig und Abgeschickt werden ignoriert. */
    private java.util.Optional<JobMonatStatus> erhaltenGespeichert(Long jobId, YearMonth monat) {
        return monatStatusRepository.findByJobIdAndJahrAndMonat(jobId, monat.getYear(), monat.getMonthValue())
                .filter(z -> z.getStatus() == ArbeitStatus.ERHALTEN);
    }

    /**
     * Der abgeleitete Status der Monatszeile eines Job-Profils (Geplant, Fertig, Erhalten); bei Lohn ohne Einsätze im Monat
     * {@code null} (keine Zeile). Regeln in {@link StatusRegeln#monatsStatus}.
     */
    @Transactional(readOnly = true)
    public ArbeitStatus monatsStatus(Long jobId, YearMonth monat) {
        Job job = jobLaden(jobId);
        Map<Long, Job> jobs = Map.of(job.getId(), job);
        return monatsStatusVon(job, monat, termineDesMonats(job.getStudiengang().getId(), monat, JobFilter.job(jobId))
                .stream().map(t -> vorkommen(t, jobs)).toList());
    }

    private ArbeitStatus monatsStatusVon(Job job, YearMonth monat, List<ArbeitVorkommen> vorkommen) {
        boolean gehalt = job.getVerguetung() == Verguetung.GEHALT;
        return StatusRegeln.monatsStatus(gehalt ? StatusRegeln.Ebene.MONAT_GEHALT : StatusRegeln.Ebene.MONAT_LOHN,
                vorkommen.stream().filter(v -> job.getId().equals(v.jobId())).map(ArbeitVorkommen::status).toList(),
                gehalt && erhaltenGespeichert(job.getId(), monat).isPresent());
    }

    /** Heute laut Clock (für Formulare des Trackers). */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig
    public LocalDate heute() {
        return kalender.heute();
    }

    /** Jetzt laut Clock. */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig
    public LocalDateTime jetzt() {
        return kalender.jetzt();
    }
}
