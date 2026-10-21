package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.EinsatzAbweichungRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ein einzelnes Vorkommen einer Serie auf ein anderes Datum verschieben (für ALLE wiederholenden Arten): Die Serie bleibt,
 * das Vorkommen steht am neuen Tag, seine Identität (Status, Erledigt, Ausnahmen) ist der ursprüngliche Tag. Jetzt ist
 * Donnerstag, der 15.10.2026, 12:00 Uhr.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class VorkommenVerschiebenTest {

    private static final LocalDate DI = LocalDate.of(2026, 10, 20);
    private static final LocalDate MI = LocalDate.of(2026, 10, 21);
    private static final LocalDate DO = LocalDate.of(2026, 10, 22);
    private static final LocalDate MI_2 = LocalDate.of(2026, 10, 28);
    private static final LocalDate MO = LocalDate.of(2026, 10, 19);
    private static final LocalDate MO_2 = LocalDate.of(2026, 10, 26);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private KalenderService service;
    @Autowired
    private JobService jobService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinsatzAbweichungRepository abweichungRepository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    /** Übung Di und Mi, 15 bis 17 Uhr, vom 20.10. bis 11.11. */
    private Long uebung() {
        return service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNG, "Übung SE1", null, null, "Raum 1",
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), LocalTime.of(15, 0), LocalTime.of(17, 0), DI,
                LocalDate.of(2026, 11, 11), null, null, null, null, null, null)).id();
    }

    /** Übungsblatt jeden Montag ab 08:00, Frist Sonntag 23:59, vom 19.10. bis 9.11. */
    private Long blatt() {
        return service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt", null, null, null,
                null, null, null, MO, LocalDate.of(2026, 11, 9), DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY,
                LocalTime.of(23, 59), null, null)).id();
    }

    private List<KalenderTermin> amTag(Long id, LocalDate tag) {
        return service.termineAmTag(profilId, tag).stream().filter(t -> t.eintragId().equals(id)).toList();
    }

    private List<KalenderTermin> imZeitraum(Long id, LocalDate von, LocalDate bis) {
        return service.termineImZeitraum(profilId, von, bis).stream().filter(t -> t.eintragId().equals(id)).toList();
    }

    @Test
    void einTerminSteht_nachDemVerschiebenAmNeuenTagUndNichtMehrAmAlten() {
        Long id = uebung();
        service.vorkommenVerschieben(id, DI, DO); // Dienstag → Donnerstag, ein Tag, den die Serie sonst nicht hat
        assertThat(amTag(id, DI)).isEmpty();
        KalenderTermin t = amTag(id, DO).get(0);
        assertThat(t.start()).isEqualTo(DO.atTime(15, 0));
        assertThat(t.ende()).isEqualTo(DO.atTime(17, 0));
        assertThat(t.ursprung()).isEqualTo(DI);
        assertThat(t.verschoben()).isTrue();
        assertThat(t.verschobenText()).isEqualTo("Verschoben, ursprünglich Di 20.10.");
        assertThat(KalenderText.tooltip(t, null)).contains("Verschoben, ursprünglich Di 20.10.");
        // die Serie bleibt: der Mittwoch und die Folgewoche sind unberührt
        assertThat(amTag(id, MI)).hasSize(1);
        assertThat(amTag(id, MI).get(0).verschoben()).isFalse();
        assertThat(amTag(id, LocalDate.of(2026, 10, 27))).hasSize(1);
        assertThat(service.vorkommenDatum(id, DI)).isEqualTo(DO);
        assertThat(service.vorkommenDatum(id, MI)).isEqualTo(MI);
    }

    @Test
    void verschiebenInDenFolgemonatUndAufEinDatumAusserhalbDerSerie() {
        Long id = uebung();
        service.vorkommenVerschieben(id, MI_2, LocalDate.of(2026, 11, 5)); // Oktober → November
        assertThat(imZeitraum(id, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)))
                .extracting(t -> t.start().toLocalDate()).doesNotContain(MI_2);
        assertThat(imZeitraum(id, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .extracting(t -> t.start().toLocalDate()).contains(LocalDate.of(2026, 11, 5));
        // nach dem Ende der Serie (11.11.) und vor ihrem Start (20.10.)
        service.vorkommenVerschieben(id, DI, LocalDate.of(2026, 12, 20));
        service.vorkommenVerschieben(id, MI, LocalDate.of(2026, 10, 1));
        assertThat(imZeitraum(id, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))).hasSize(1);
        assertThat(imZeitraum(id, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 1))).hasSize(1);
    }

    @Test
    void dieZeitraumAbfrageFindetEinVorkommenAuchWennSeinUrspruenglicherTagAusserhalbLiegt() {
        Long id = uebung();
        service.vorkommenVerschieben(id, MI_2, LocalDate.of(2026, 12, 15));
        // Gefragt wird nur Dezember: Der ursprüngliche Tag (28.10.) liegt weit davor.
        List<KalenderTermin> dezember = imZeitraum(id, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20));
        assertThat(dezember).hasSize(1);
        assertThat(dezember.get(0).ursprung()).isEqualTo(MI_2);
        // über eine Monatsgrenze: 31.10. bis 02.11. enthält ein auf den 01.11. verschobenes Vorkommen
        service.vorkommenVerschieben(id, DI, LocalDate.of(2026, 11, 1));
        assertThat(imZeitraum(id, LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 2)))
                .extracting(t -> t.start().toLocalDate()).containsExactly(LocalDate.of(2026, 11, 1));
    }

    @Test
    void anEinemTagMitEinemVorkommenDerSerieGehtEsNicht_einFreigewordenerTagSchon() {
        Long id = uebung();
        assertThatThrownBy(() -> service.vorkommenVerschieben(id, DI, MI))
                .hasMessage("An diesem Tag gibt es schon einen Termin dieser Serie.");
        service.vorkommenVerschieben(id, MI, DO);       // der Mittwoch zieht weg …
        service.vorkommenVerschieben(id, DI, MI);       // … dann ist er frei
        assertThat(amTag(id, MI).get(0).ursprung()).isEqualTo(DI);
        assertThat(amTag(id, DO).get(0).ursprung()).isEqualTo(MI);
        // zwei Vorkommen auf denselben neuen Tag: das zweite scheitert
        assertThatThrownBy(() -> service.vorkommenVerschieben(id, LocalDate.of(2026, 10, 27), DO))
                .hasMessage("An diesem Tag gibt es schon einen Termin dieser Serie.");
        // bei Aufgaben heißt es "Aufgabe"
        Long blatt = blatt();
        assertThatThrownBy(() -> service.vorkommenVerschieben(blatt, MO, MO_2))
                .hasMessage("An diesem Tag gibt es schon eine Aufgabe dieser Serie.");
    }

    @Test
    void zuruecksetzenEntferntDieVerschiebung() {
        Long id = uebung();
        service.vorkommenVerschieben(id, DI, DO);
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(1);
        service.vorkommenVerschieben(id, DI, DI); // wieder das ursprüngliche Datum
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
        assertThat(amTag(id, DI)).hasSize(1);
        assertThat(amTag(id, DI).get(0).verschoben()).isFalse();
        assertThat(amTag(id, DO)).isEmpty();
        // mit anderen Ausnahmen bleibt die Zeile, nur die Verschiebung fällt weg
        service.abweichungSetzen(id, DI, new VorkommenZusammenbau.Werte("Sondertermin", LocalTime.of(15, 0),
                LocalTime.of(17, 0), "Raum 1", null));
        service.vorkommenVerschieben(id, DI, DO);
        service.vorkommenVerschieben(id, DI, null); // null = ursprüngliches Datum
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(1);
        assertThat(amTag(id, DI).get(0).titel()).isEqualTo("Sondertermin");
    }

    @Test
    void eineMehrtaegigeAufgabeVerschiebtDenGanzenZeitraumUndBehaeltIhrenHaken() {
        Long id = blatt();
        KalenderTermin original = amTag(id, MO_2).get(0);
        assertThat(original.ende()).isEqualTo(LocalDate.of(2026, 11, 1).atTime(23, 59));
        service.erledigtSetzen(id, original.ursprungStart(), true);
        service.vorkommenVerschieben(id, MO_2, LocalDate.of(2026, 10, 28)); // Montag → Mittwoch, 2 Tage
        KalenderTermin neu = amTag(id, LocalDate.of(2026, 10, 28)).get(0);
        assertThat(neu.start()).isEqualTo(LocalDate.of(2026, 10, 28).atTime(8, 0));
        assertThat(neu.ende()).isEqualTo(LocalDate.of(2026, 11, 3).atTime(23, 59)); // um dieselben Tage verschoben
        assertThat(neu.ursprung()).isEqualTo(MO_2);
        assertThat(neu.abgehakt()).isTrue(); // der Haken bleibt am Vorkommen
        assertThat(neu.schluessel()).isEqualTo(original.schluessel()); // Auswahl und Kennzeichnung bleiben
        assertThat(amTag(id, MO_2)).isEmpty();
        // der Haken lässt sich über den ursprünglichen Beginn wieder entfernen
        service.erledigtSetzen(id, neu.ursprungStart(), false);
        assertThat(amTag(id, LocalDate.of(2026, 10, 28)).get(0).abgehakt()).isFalse();
        assertThat(service.erledigteVorkommen(id)).isEmpty();
    }

    @Test
    void nurWiederholendeEintraegeLassenSichVerschieben() {
        Long frist = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.HAUSARBEIT, "Hausarbeit", null, null,
                null, null, null, null, null, null, null, null, null, null, DI, LocalTime.of(23, 59), null)).id();
        assertThatThrownBy(() -> service.vorkommenVerschieben(frist, DI, DO))
                .hasMessage("Nur bei wiederholenden Einträgen lässt sich ein einzelnes Vorkommen verschieben.");
        Long id = uebung();
        assertThatThrownBy(() -> service.vorkommenVerschieben(id, LocalDate.of(2026, 10, 22), DO))
                .hasMessage("Dieses Vorkommen gibt es nicht."); // der Donnerstag gehört nicht zur Serie
        assertThatThrownBy(() -> service.vorkommenVerschieben(id, DI, LocalDate.of(1999, 1, 1)))
                .hasMessage("Das Datum ist ungültig.");
    }

    @Test
    void dieVerschiebungFaelltMitDerSerieOderMitIhremUrspruenglichenTagWeg() {
        Long id = uebung();
        service.vorkommenVerschieben(id, MI_2, DO);
        // Die Serie endet jetzt vor dem 28.10.: das Vorkommen gibt es nicht mehr, seine Verschiebung wird verworfen.
        service.eintragAendern(id, new KalenderEingabe(KalenderArt.UEBUNG, "Übung SE1", null, null, "Raum 1",
                Set.of(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), LocalTime.of(15, 0), LocalTime.of(17, 0), DI,
                LocalDate.of(2026, 10, 25), null, null, null, null, null, null));
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
        assertThat(amTag(id, DO)).isEmpty();
        // das Löschen der Serie löscht ihre Verschiebungen mit
        service.vorkommenVerschieben(id, DI, DO);
        service.eintragLoeschen(id);
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
    }

    // ---------- Arbeit: Status, Zukunft, Stundenkonto ----------

    private Long arbeitsSerie(Long jobId) {
        return jobService.terminAnlegen(profilId, new TerminEingabe(jobId, null, null, LocalTime.of(8, 0),
                LocalTime.of(16, 0), null, true, Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 10, 26), null));
    }

    private TerminZeile zeile(Long id, YearMonth monat, LocalDate ursprung) {
        return jobService.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> !z.gehaltZeile() && id.equals(z.eintragId()) && ursprung.equals(z.ursprung())).findFirst()
                .orElseThrow();
    }

    @Test
    void einVerschobenerEinsatzBehaeltSeinenStatusUndStehtAmNeuenTag() {
        Long job = jobService.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("12.50"),
                null, LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null)).id();
        Long id = arbeitsSerie(job);
        LocalDate zwoelfter = LocalDate.of(2026, 10, 12);
        jobService.statusSetzen(id, zwoelfter, ArbeitStatus.FERTIG);
        // Montag 12.10. → Mittwoch 14.10. (beides vergangen): Status bleibt am Vorkommen
        jobService.einsatzAendern(id, zwoelfter, Umfang.NUR_DIESER, new TerminEingabe(job, null,
                LocalDate.of(2026, 10, 14), LocalTime.of(8, 0), LocalTime.of(16, 0), null, true, Set.of(DayOfWeek.MONDAY),
                LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26), null), null);
        TerminZeile z = zeile(id, YearMonth.of(2026, 10), zwoelfter);
        assertThat(z.datum()).isEqualTo(LocalDate.of(2026, 10, 14));
        assertThat(z.verschoben()).isTrue();
        assertThat(z.verschobenText()).isEqualTo("Verschoben, ursprünglich Mo 12.10.");
        assertThat(z.status()).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(z.schluessel()).isEqualTo(id + "|" + zwoelfter);
        assertThat(jobService.einsatzDetail(id, zwoelfter).datum()).isEqualTo(LocalDate.of(2026, 10, 14));
        assertThat(jobService.einsatzDetail(id, zwoelfter).ursprung()).isEqualTo(zwoelfter);
        // in die Zukunft geht ein Einsatz mit Status Fertig nicht; erst zurücksetzen
        assertThatThrownBy(() -> jobService.einsatzAendern(id, zwoelfter, Umfang.NUR_DIESER, new TerminEingabe(job, null,
                LocalDate.of(2026, 10, 21), LocalTime.of(8, 0), LocalTime.of(16, 0), null, true,
                Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26), null), null))
                .hasMessageContaining("lässt sich nicht in die Zukunft legen");
        jobService.statusSetzen(id, zwoelfter, ArbeitStatus.GEPLANT);
        jobService.einsatzAendern(id, zwoelfter, Umfang.NUR_DIESER, new TerminEingabe(job, null,
                LocalDate.of(2026, 10, 21), LocalTime.of(8, 0), LocalTime.of(16, 0), null, true, Set.of(DayOfWeek.MONDAY),
                LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26), null), null);
        // ein Einsatz, der jetzt in der Zukunft liegt, kann nur noch Geplant sein
        assertThatThrownBy(() -> jobService.statusSetzen(id, zwoelfter, ArbeitStatus.FERTIG))
                .isInstanceOf(IllegalArgumentException.class);
        // Kollision mit einem anderen Einsatz derselben Serie
        assertThatThrownBy(() -> jobService.einsatzAendern(id, LocalDate.of(2026, 10, 19), Umfang.NUR_DIESER,
                new TerminEingabe(job, null, LocalDate.of(2026, 10, 26), LocalTime.of(8, 0), LocalTime.of(16, 0), null, true,
                        Set.of(DayOfWeek.MONDAY), LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26), null), null))
                .hasMessage("An diesem Tag gibt es schon einen Einsatz dieser Serie.");
    }

    @Test
    void dasStundenkontoUndDieStatistikFolgenDemTatsaechlichenDatum() {
        Long job = jobService.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("520"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                de.studienplaner.model.Gehaltsart.FEST, new BigDecimal("16"), null, null)).id();
        Long id = arbeitsSerie(job); // Montage 07.09., 14.09., 21.09., 28.09., 05.10., 12.10., 19.10., 26.10.
        int septemberVorher = ist(job, YearMonth.of(2026, 9));
        int oktoberVorher = ist(job, YearMonth.of(2026, 10));
        assertThat(septemberVorher).isEqualTo(4 * 480);
        // Der 28.09. (September) zieht auf den 02.10. (Oktober, bis heute): September −8 h, Oktober +8 h
        jobService.einsatzAendern(id, LocalDate.of(2026, 9, 28), Umfang.NUR_DIESER, new TerminEingabe(job, null,
                LocalDate.of(2026, 10, 2), LocalTime.of(8, 0), LocalTime.of(16, 0), null, true, Set.of(DayOfWeek.MONDAY),
                LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 26), null), null);
        assertThat(ist(job, YearMonth.of(2026, 9))).isEqualTo(septemberVorher - 480);
        assertThat(ist(job, YearMonth.of(2026, 10))).isEqualTo(oktoberVorher + 480);
        // Die Monatszeile (Tab Einsätze) und die Konto-Gruppe sehen dasselbe
        assertThat(jobService.kontoGruppen(profilId, YearMonth.of(2026, 9), JobFilter.ALLE).get(0).istMinuten())
                .isEqualTo(septemberVorher - 480);
        // "Stunden gesamt" des Oktobers: die Montage 05., 12., 19., 26. plus der verschobene 02.10. = 5 Einsätze à 8 h
        assertThat(jobService.monatsStatistik(profilId, YearMonth.of(2026, 10), JobFilter.ALLE).minutenGesamt())
                .isEqualTo(5 * 480);
    }

    private int ist(Long job, YearMonth monat) {
        return jobService.stundenkonto(job).monate().stream().filter(m -> m.monat().equals(monat)).findFirst()
                .orElseThrow().istMinuten();
    }
}
