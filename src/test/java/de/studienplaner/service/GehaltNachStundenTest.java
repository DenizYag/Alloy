package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Job;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.NeueTaetigkeit;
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
 * Gehalt (monatlich) mit der Berechnung "Nach Stunden (Stundenlohn)": Der Monatsbetrag ist die Summe der Stunden aller
 * Einsätze des Monats mal Stundenlohn. Jetzt ist Donnerstag, der 15.10.2026, 12:00 Uhr.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class GehaltNachStundenTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 3, 1);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final BigDecimal STUNDENLOHN = new BigDecimal("13.50");

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private JobRepository jobRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private JobEingabe nachStunden(String name) {
        return new JobEingabe(name, "Firma", Verguetung.GEHALT, null, STUNDENLOHN, SEIT, null, Set.of(), null, null,
                null, null, null, Gehaltsart.NACH_STUNDEN);
    }

    private JobEingabe festesGehalt(String name) {
        return new JobEingabe(name, "Firma", Verguetung.GEHALT, null, new BigDecimal("520.00"), SEIT, null, Set.of(),
                null, null, null, null);
    }

    private Long einsatz(Long jobId, LocalDate tag, int vonStunde, int vonMinute, int dauerMinuten) {
        LocalTime von = LocalTime.of(vonStunde, vonMinute);
        return service.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, von, von.plusMinutes(dauerMinuten),
                null, false, null, null, null, null));
    }

    /** 40 Stunden bis heute (5 mal 8 Stunden) plus 30 min am 20.10. (noch in der Zukunft): zusammen 40 h 30 min. */
    private Long jobMitVierzigEinhalbStunden() {
        Long jobId = service.jobAnlegen(profilId, nachStunden("Werkstudent")).id();
        for (int tag : new int[]{1, 2, 5, 6, 7}) {
            einsatz(jobId, LocalDate.of(2026, 10, tag), 8, 0, 480);
        }
        einsatz(jobId, LocalDate.of(2026, 10, 20), 9, 0, 30);
        return jobId;
    }

    private TerminZeile monatsZeile(Long jobId, YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> z.gehaltZeile() && z.jobId().equals(jobId)).findFirst().orElseThrow();
    }

    @Test
    void monatsbetragIstStundenMalStundenlohn() {
        Long jobId = jobMitVierzigEinhalbStunden();
        TerminZeile zeile = monatsZeile(jobId, OKTOBER);
        assertThat(zeile.verdienst()).isEqualByComparingTo("546.75"); // 40 h 30 min × 13,50 €
        assertThat(zeile.verdienstText()).isEqualTo("546,75 €");
        assertThat(zeile.stundenText()).isEqualTo("40,00 h"); // Ist bis heute (die 30 min am 20.10. liegen in der Zukunft)
        assertThat(zeile.zeitText()).isEmpty(); // die Monatszeile hat keine Zeit
        assertThat(zeile.berechnungTooltip()).isEqualTo("nach Ist-Stunden: 40,50 Std. × 13,50 €/Std.");
    }

    @Test
    void minutenWerdenErstSummiertDannEinmalGerundet() {
        Long jobId = service.jobAnlegen(profilId, nachStunden("Rundung")).id();
        einsatz(jobId, LocalDate.of(2026, 10, 1), 8, 0, 1);
        einsatz(jobId, LocalDate.of(2026, 10, 2), 8, 0, 1);
        einsatz(jobId, LocalDate.of(2026, 10, 5), 8, 0, 1);
        // 3 min × 13,50 € ÷ 60 = 0,675 → 0,68 (einmal HALF_UP; einzeln gerundet wären es 3 × 0,23 = 0,69)
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("0.68");
    }

    @Test
    void ausgefalleneEinsaetzeZaehlenNicht() {
        Long jobId = jobMitVierzigEinhalbStunden();
        Job job = jobRepository.findById(jobId).orElseThrow();
        List<ArbeitVorkommen> vorkommen = List.of(
                new ArbeitVorkommen(1L, LocalDate.of(2026, 10, 1), jobId, Verguetung.GEHALT, null, 480,
                        ArbeitStatus.GEPLANT),
                new ArbeitVorkommen(2L, LocalDate.of(2026, 10, 2), jobId, Verguetung.GEHALT, null, 480,
                        ArbeitStatus.AUSGEFALLEN));
        assertThat(ArbeitRechnung.gehaltImMonat(job, OKTOBER, vorkommen)).isEqualByComparingTo("108.00"); // nur 8 h
    }

    @Test
    void monatOhneEinsaetzeErgibtNull() {
        Long jobId = jobMitVierzigEinhalbStunden();
        TerminZeile september = monatsZeile(jobId, YearMonth.of(2026, 9));
        assertThat(september.verdienst()).isEqualByComparingTo("0.00");
        assertThat(september.stundenText()).isEqualTo("0,00 h");
    }

    @Test
    void aenderungenAnDenEinsaetzenWirkenSofort() {
        Long jobId = jobMitVierzigEinhalbStunden();
        Long neu = einsatz(jobId, LocalDate.of(2026, 10, 8), 10, 0, 60);
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("560.25"); // 41 h 30 min
        service.terminAendern(neu, new TerminEingabe(jobId, null, LocalDate.of(2026, 10, 8), LocalTime.of(10, 0),
                LocalTime.of(12, 0), null, false, null, null, null, null));
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("573.75"); // 42 h 30 min
        service.terminLoeschen(neu);
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("546.75");
    }

    @Test
    void statusGehoertZumMonatUndFliesstInDieStatistik() {
        Long jobId = jobMitVierzigEinhalbStunden();
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).geplant()).isEqualByComparingTo("546.75");
        service.monatsStatusSetzen(jobId, OKTOBER, ArbeitStatus.ERHALTEN);
        var erhalten = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(erhalten.erhalten()).isEqualByComparingTo("546.75");
        assertThat(erhalten.geplant()).isEqualByComparingTo("0.00");
        assertThat(erhalten.offen()).isEqualByComparingTo("0.00");
        // Ein Einsatz hat bei Gehalt einen eigenen Status, aber nur Geplant, Fertig, Krank und Ausgefallen.
        Long einsatzId = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> !z.gehaltZeile()).findFirst().orElseThrow().eintragId();
        assertThatThrownBy(() -> service.statusSetzen(einsatzId, LocalDate.of(2026, 10, 1), ArbeitStatus.ERHALTEN))
                .isInstanceOf(IllegalArgumentException.class);
        service.statusSetzen(einsatzId, LocalDate.of(2026, 10, 1), ArbeitStatus.FERTIG);
    }

    @Test
    void jobStatistikRechnetDenGanzenMonatUndDenDurchschnitt() {
        Long jobId = jobMitVierzigEinhalbStunden();
        service.monatsStatusSetzen(jobId, OKTOBER, ArbeitStatus.ERHALTEN);
        JobStatistik statistik = service.jobStatistik(jobId);
        assertThat(statistik.monate()).isEqualTo(8); // März bis Oktober 2026
        assertThat(statistik.gesamtVerdienst()).isEqualByComparingTo("546.75"); // der Oktober zählt voll
        assertThat(statistik.verdienstProMonat()).isEqualByComparingTo("68.34"); // 546,75 ÷ 8
        assertThat(statistik.erhalten()).isEqualByComparingTo("546.75");
        assertThat(statistik.offen()).isEqualByComparingTo("0.00");
        assertThat(statistik.minutenGesamt()).isEqualTo(2400); // gearbeitet bis heute: 40 h
    }

    @Test
    void umschaltenDerBerechnungsartAendertDenMonatsbetrag() {
        Long jobId = jobMitVierzigEinhalbStunden();
        JobEingabe fest = new JobEingabe("Werkstudent", "Firma", Verguetung.GEHALT, null, new BigDecimal("520.00"),
                SEIT, null, Set.of(), null, null, null, null, null, Gehaltsart.FEST);
        JobZeile festZeile = service.jobAendern(jobId, fest);
        assertThat(festZeile.verguetungText()).isEqualTo("520,00 € / Monat");
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("520.00");
        assertThat(monatsZeile(jobId, OKTOBER).zeitText()).isEmpty();
        JobZeile stundenZeile = service.jobAendern(jobId, nachStunden("Werkstudent"));
        assertThat(stundenZeile.verguetungText()).isEqualTo("13,50 € / Std.");
        assertThat(stundenZeile.eingabe().gehaltsart()).isEqualTo(Gehaltsart.NACH_STUNDEN);
        assertThat(monatsZeile(jobId, OKTOBER).verdienst()).isEqualByComparingTo("546.75");
    }

    @Test
    void bestehendeGehaltProfileBleibenUnveraendert() {
        Long jobId = service.jobAnlegen(profilId, festesGehalt("Altbestand")).id(); // ohne Angabe = fest
        einsatz(jobId, LocalDate.of(2026, 10, 1), 8, 0, 480);
        Job job = jobRepository.findById(jobId).orElseThrow();
        assertThat(job.getGehaltsart()).isEqualTo(Gehaltsart.FEST);
        assertThat(job.istGehaltNachStunden()).isFalse();
        TerminZeile zeile = monatsZeile(jobId, OKTOBER);
        assertThat(zeile.verdienst()).isEqualByComparingTo("520.00");
        assertThat(zeile.stundenText()).isEqualTo("8,00 h"); // Ist-Stunden des Monats bis heute
        assertThat(service.jobAnlegen(profilId, festesGehalt("Zweites")).verguetungText())
                .isEqualTo("520,00 € / Monat");
    }

    @Test
    void stundenlohnIstPflichtUndLohnVerwirftDieBerechnungsart() {
        JobEingabe ohneBetrag = new JobEingabe("X", "Firma", Verguetung.GEHALT, null, null, SEIT, null, Set.of(), null,
                null, null, null, null, Gehaltsart.NACH_STUNDEN);
        assertThatThrownBy(() -> service.jobAnlegen(profilId, ohneBetrag))
                .hasMessage("Der Stundenlohn muss größer als 0 sein.");
        Long jobId = service.jobAnlegen(profilId, nachStunden("Wechsel")).id();
        JobEingabe lohn = new JobEingabe("Wechsel", "Firma", Verguetung.LOHN, new BigDecimal("12.50"), null, SEIT, null,
                Set.of(), null, null, null, null, null, Gehaltsart.NACH_STUNDEN);
        service.jobAendern(jobId, lohn);
        assertThat(jobRepository.findById(jobId).orElseThrow().getGehaltsart()).isEqualTo(Gehaltsart.FEST);
    }

    @Test
    void neueJobProfilAusDemEinsatzFormularKannNachStundenSein() {
        TerminEingabe e = new TerminEingabe(null, null, LocalDate.of(2026, 10, 1), LocalTime.of(8, 0),
                LocalTime.of(10, 30), null, false, null, null, null, null);
        Long id = service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Nachhilfe", Verguetung.GEHALT, STUNDENLOHN, null,
                SEIT, "Praxis", Gehaltsart.NACH_STUNDEN));
        TerminZeile zeile = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(TerminZeile::gehaltZeile).findFirst().orElseThrow();
        assertThat(id).isNotNull();
        assertThat(zeile.verdienst()).isEqualByComparingTo("33.75"); // 2 h 30 min × 13,50 €
    }

    @Test
    void einsaetzeEinesGehaltsNachStundenSindInVormonatenNieOffen() {
        Long jobId = service.jobAnlegen(profilId, nachStunden("Vormonat")).id();
        einsatz(jobId, LocalDate.of(2026, 9, 10), 8, 0, 120);
        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE)).isEmpty();
        // Die Einsätze sind nie offen; offen ist das nicht erhaltene Gehalt des Vormonats (2 h × 13,50 €)
        MonatsStatistik s = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(s.fruehere().nichtFertig()).isEqualByComparingTo("0.00");
        assertThat(s.fruehere().gehaltOffen()).isEqualByComparingTo("27.00");
    }
}
