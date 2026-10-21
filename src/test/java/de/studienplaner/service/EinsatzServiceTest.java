package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.ArbeitStatusRepository;
import de.studienplaner.repository.EinsatzAbweichungRepository;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.service.JobService.EinsatzDetail;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.NeueTaetigkeit;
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
 * Einsatz-Formular im Service: Serien mit Ausnahmen, Job-Profil auswählen oder neu anlegen, Altbestand ohne Job-Profil
 * und offene Einsätze aus Vormonaten. Jetzt ist Donnerstag, der 15.10.2026, 12:00 Uhr; der 12.10.2026 ist ein Montag.
 */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class EinsatzServiceTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 3, 1);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);
    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final LocalDate MO_5 = LocalDate.of(2026, 10, 5);
    private static final LocalDate MO_12 = LocalDate.of(2026, 10, 12);
    private static final LocalDate MO_19 = LocalDate.of(2026, 10, 19);
    private static final LocalDate MO_26 = LocalDate.of(2026, 10, 26);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinsatzAbweichungRepository abweichungRepository;
    @Autowired
    private ArbeitStatusRepository statusRepository;
    @Autowired
    private KalendereintragRepository eintragRepository;
    @Autowired
    private StudiengangRepository studiengangRepository;
    @Autowired
    private JobRepository jobRepository;
    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    private Long profilId;
    private Long lohnId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        lohnId = service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN,
                new BigDecimal("12.50"), null, SEIT, null, Set.of(), null, null, null, null)).id();
    }

    // ---------- Hilfen ----------

    /** Montags von 9 bis 11 Uhr, 5. bis 26.10.2026 (vier Einsätze). */
    private TerminEingabe serie() {
        return new TerminEingabe(lohnId, "Schicht", MO_5, LocalTime.of(9, 0), LocalTime.of(11, 0), "Bar", true,
                Set.of(DayOfWeek.MONDAY), MO_5, MO_26, "Kasse");
    }

    private TerminEingabe tag(LocalDate datum, LocalTime von, LocalTime bis, String ort) {
        return new TerminEingabe(lohnId, "Schicht", datum, von, bis, ort, true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26,
                "Kasse");
    }

    private TerminZeile zeile(Long id, LocalDate datum) {
        return service.termineImMonat(profilId, YearMonth.from(datum), JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile() && z.eintragId().equals(id) && z.datum().equals(datum))
                .findFirst().orElseThrow();
    }

    /** Ein Arbeits-Eintrag ohne Job-Profil (Altbestand aus der Zeit vor der Pflicht). */
    private Long altbestandSerie() {
        Kalendereintrag e = new Kalendereintrag(studiengangRepository.getReferenceById(profilId), KalenderArt.ARBEIT,
                "Aushilfe");
        e.setWochentage(Set.of(DayOfWeek.MONDAY));
        e.setBeginn(LocalTime.of(9, 0));
        e.setEnde(LocalTime.of(11, 0));
        e.setStartdatum(MO_5);
        e.setEnddatum(MO_26);
        return eintragRepository.save(e).getId();
    }

    // ---------- I: Serie, Ausnahmen ----------

    @Test
    void uhrzeitNurEinesTagesAendernLaesstDieAnderenVorkommenUnberuehrt() {
        Long id = service.terminAnlegen(profilId, serie());

        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(12, 30), "Bar"), null);

        assertThat(zeile(id, MO_12).zeitText()).isEqualTo("10:00–12:30");
        for (LocalDate andere : List.of(MO_5, MO_19, MO_26)) {
            assertThat(zeile(id, andere).zeitText()).as(andere.toString()).isEqualTo("09:00–11:00");
        }
        // Die Serie selbst ist unverändert; es gibt genau eine Ausnahme.
        assertThat(kalender.serieWerte(id).beginn()).isEqualTo(LocalTime.of(9, 0));
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(1);
        // Kalender und Tracker zeigen dieselben Werte.
        KalenderTermin imKalender = kalender.termineAmTag(profilId, MO_12).get(0);
        assertThat(imKalender.start().toLocalTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(imKalender.ende().toLocalTime()).isEqualTo(LocalTime.of(12, 30));
    }

    @Test
    void stundenUndVerdienstRechnenMitDenWertenDerAusnahme() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bar"), null);

        TerminZeile geaendert = zeile(id, MO_12);
        assertThat(geaendert.minuten()).isEqualTo(60);
        assertThat(geaendert.verdienst()).isEqualByComparingTo("12.50");
        assertThat(zeile(id, MO_5).minuten()).isEqualTo(120);
        // 3 x 120 + 60 Minuten
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).minutenGesamt()).isEqualTo(420);
    }

    @Test
    void ausnahmeUeberschreibtNurDieGeaendertenFelder() {
        Long id = service.terminAnlegen(profilId, serie());
        // Nur der Ort ändert sich an diesem Tag.
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(9, 0), LocalTime.of(11, 0), "Terrasse"), null);

        TerminZeile z = zeile(id, MO_12);
        assertThat(z.ort()).isEqualTo("Terrasse");
        assertThat(z.titel()).isEqualTo("Schicht");
        assertThat(z.zeitText()).isEqualTo("09:00–11:00");
        assertThat(zeile(id, MO_19).ort()).isEqualTo("Bar");
        // Ein Ort, der an diesem Tag wegfällt, bleibt leer (und fällt nicht auf den Wert der Serie zurück).
        service.einsatzAendern(id, MO_19, Umfang.NUR_DIESER,
                tag(MO_19, LocalTime.of(9, 0), LocalTime.of(11, 0), ""), null);
        assertThat(zeile(id, MO_19).ort()).isNull();
    }

    @Test
    void ausnahmeFaelltWegWennSieWiederDerSerieEntspricht() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(12, 0), "Bar"), null);
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(1);

        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER, serieAmTag(MO_12), null);

        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
        assertThat(zeile(id, MO_12).zeitText()).isEqualTo("09:00–11:00");
    }

    private TerminEingabe serieAmTag(LocalDate datum) {
        return tag(datum, LocalTime.of(9, 0), LocalTime.of(11, 0), "Bar");
    }

    @Test
    void alleAendernAendertAlleVorkommenOhneAusnahmeUndLaesstAusnahmenBestehen() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bar"), null);

        // Die ganze Serie: neuer Beginn 08:00, neues Ende 12:00, neuer Titel.
        service.einsatzAendern(id, MO_5, Umfang.SERIE, new TerminEingabe(lohnId, "Frühschicht", MO_5,
                LocalTime.of(8, 0), LocalTime.of(12, 0), "Bar", true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26, "Kasse"),
                null);

        for (LocalDate ohne : List.of(MO_5, MO_19, MO_26)) {
            TerminZeile z = zeile(id, ohne);
            assertThat(z.zeitText()).as(ohne.toString()).isEqualTo("08:00–12:00");
            assertThat(z.titel()).isEqualTo("Frühschicht");
        }
        // Die Ausnahme bleibt: Der Beginn 10:00 gilt weiter, Ende und Titel folgen der neuen Serie.
        TerminZeile ausnahme = zeile(id, MO_12);
        assertThat(ausnahme.zeitText()).isEqualTo("10:00–12:00");
        assertThat(ausnahme.titel()).isEqualTo("Frühschicht");
        assertThat(abweichungRepository.findByEintragId(id)).hasSize(1);
    }

    @Test
    void ausnahmeEinesTagsDerNichtMehrVorkommtWirdBeiDerSerienaenderungVerworfen() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bar"), null);

        // Die Serie läuft nur noch bis zum 8.10.: Der 12.10. gibt es nicht mehr.
        service.einsatzAendern(id, MO_5, Umfang.SERIE, new TerminEingabe(lohnId, "Schicht", MO_5, LocalTime.of(9, 0),
                LocalTime.of(11, 0), "Bar", true, Set.of(DayOfWeek.MONDAY), MO_5, LocalDate.of(2026, 10, 8), "Kasse"),
                null);

        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
    }

    @Test
    void loeschenDerSerieRaeumtAusnahmenUndStatusAuf() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bar"), null);
        service.statusSetzen(id, MO_5, ArbeitStatus.FERTIG);
        assertThat(abweichungRepository.findByEintragId(id)).isNotEmpty();
        assertThat(statusRepository.findByEintragId(id)).isNotEmpty();

        service.einsatzLoeschen(id, MO_5, Umfang.SERIE);

        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
        assertThat(statusRepository.findByEintragId(id)).isEmpty();
        assertThat(eintragRepository.findById(id)).isEmpty();
    }

    @Test
    void loeschenNurDiesesEinsatzesSetztAusgefallenUndIstRueckgaengigMachbar() {
        Long id = service.terminAnlegen(profilId, serie());

        service.einsatzLoeschen(id, MO_12, Umfang.NUR_DIESER);

        assertThat(zeile(id, MO_12).status()).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThat(zeile(id, MO_19).status()).isEqualTo(ArbeitStatus.GEPLANT);
        // Ausgefallene Einsätze zählen nirgends.
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).einsaetze()).isEqualTo(3);
        service.statusSetzen(id, MO_12, ArbeitStatus.GEPLANT);
        assertThat(zeile(id, MO_12).status()).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void einzelnerEinsatzWirdBeiBeidenWegenGanzGeaendertUndGeloescht() {
        Long id = service.terminAnlegen(profilId, new TerminEingabe(lohnId, null, MO_12, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));

        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER, new TerminEingabe(lohnId, null, MO_19,
                LocalTime.of(10, 0), LocalTime.of(12, 0), null, false, null, null, null, null), null);
        assertThat(zeile(id, MO_19).zeitText()).isEqualTo("10:00–12:00");
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();

        service.einsatzLoeschen(id, MO_19, Umfang.NUR_DIESER);
        assertThat(eintragRepository.findById(id)).isEmpty();
    }

    @Test
    void ausnahmeWirdGeprueft() {
        Long id = service.terminAnlegen(profilId, serie());

        assertThatThrownBy(() -> service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(12, 0), LocalTime.of(10, 0), "Bar"), null))
                .hasMessage("Das Ende muss nach dem Beginn liegen.");
        assertThatThrownBy(() -> service.einsatzAendern(id, LocalDate.of(2026, 10, 13), Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "Bar"), null))
                .hasMessage("Dieses Vorkommen gibt es nicht.");
        assertThatThrownBy(() -> service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(11, 0), "o".repeat(101)), null))
                .hasMessage("Der Ort darf höchstens 100 Zeichen haben.");
        assertThat(abweichungRepository.findByEintragId(id)).isEmpty();
    }

    @Test
    void einsatzDetailLiefertTagUndSerie() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(12, 0), "Terrasse"), null);

        EinsatzDetail tagDetail = service.einsatzDetail(id, MO_12);
        assertThat(tagDetail.serie()).isTrue();
        assertThat(tagDetail.hatAbweichung()).isTrue();
        assertThat(tagDetail.beginn()).isEqualTo(LocalTime.of(10, 0));
        assertThat(tagDetail.ort()).isEqualTo("Terrasse");
        assertThat(tagDetail.serieBeginn()).isEqualTo(LocalTime.of(9, 0));
        assertThat(tagDetail.serieOrt()).isEqualTo("Bar");
        assertThat(tagDetail.wochentage()).containsExactly(DayOfWeek.MONDAY);
        assertThat(tagDetail.wiederholtBis()).isEqualTo(MO_26);

        EinsatzDetail anderer = service.einsatzDetail(id, MO_19);
        assertThat(anderer.hatAbweichung()).isFalse();
        assertThat(anderer.beginn()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void statusGiltImmerNurFuerEinenEinsatzAuchBeiAusnahmen() {
        Long id = service.terminAnlegen(profilId, serie());
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER,
                tag(MO_12, LocalTime.of(10, 0), LocalTime.of(12, 0), "Bar"), null);
        service.statusSetzen(id, MO_12, ArbeitStatus.FERTIG);

        assertThat(zeile(id, MO_12).status()).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(zeile(id, MO_5).status()).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void ausgefallenWirdGespeichertUndGelesenUndEnumSpaltenSindVarchar() {
        Long id = service.terminAnlegen(profilId, serie());
        service.statusSetzen(id, MO_12, ArbeitStatus.AUSGEFALLEN);
        entityManager.flush();
        entityManager.clear();

        assertThat(service.statusAm(id, MO_12)).isEqualTo(ArbeitStatus.AUSGEFALLEN);
        assertThat(statusRepository.findByEintragId(id)).extracting(z -> z.getStatus())
                .containsExactly(ArbeitStatus.AUSGEFALLEN);
        // Hibernate legt keine ENUM-Spalten mehr an (sie lehnen neue Werte ab).
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE DATA_TYPE = 'ENUM' "
                + "AND TABLE_SCHEMA = 'PUBLIC'", Integer.class)).isZero();
    }

    // ---------- J: Job-Profil auswählen oder neu anlegen ----------

    @Test
    void einsatzOhneTaetigkeitWirdAbgelehnt() {
        TerminEingabe ohne = new TerminEingabe(null, "Schicht", MO_12, LocalTime.of(9, 0), LocalTime.of(11, 0), null,
                false, null, null, null, null);

        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, ohne, null))
                .hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
        assertThatThrownBy(() -> service.terminAnlegen(profilId, ohne))
                .hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
        assertThat(eintragRepository.findByStudiengangIdAndArt(profilId, KalenderArt.ARBEIT)).isEmpty();
    }

    @Test
    void neueTaetigkeitUndEinsatzEntstehenZusammen() {
        TerminEingabe e = new TerminEingabe(null, null, MO_12, LocalTime.of(9, 0), LocalTime.of(10, 30), null, false,
                null, null, null, null);

        Long id = service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Nachhilfe", Verguetung.LOHN,
                new BigDecimal("25.00"), 45, SEIT, "Schule"));

        JobZeile job = service.jobsListe(profilId).stream().filter(j -> j.name().equals("Nachhilfe")).findFirst()
                .orElseThrow();
        assertThat(job.verguetungText()).isEqualTo("25,00 € / 45 Min.");
        assertThat(job.arbeitgeber()).isEqualTo("Schule");
        TerminZeile z = zeile(id, MO_12);
        assertThat(z.jobId()).isEqualTo(job.id());
        // 90 Minuten bei 25 € je 45 Minuten = 50 €
        assertThat(z.verdienst()).isEqualByComparingTo("50.00");
    }

    @Test
    void neueTaetigkeitMitFehlernWirdAbgelehnt() {
        TerminEingabe e = new TerminEingabe(null, null, MO_12, LocalTime.of(9, 0), LocalTime.of(10, 0), null, false,
                null, null, null, null);

        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, e, new NeueTaetigkeit(" ", Verguetung.LOHN,
                new BigDecimal("10"), null, SEIT, "Firma"))).hasMessage("Gib einen Namen ein.");
        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Büro", Verguetung.GEHALT,
                null, null, SEIT, "Firma"))).hasMessage("Das Monatsgehalt muss größer als 0 sein.");
        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Büro", Verguetung.LOHN,
                BigDecimal.ZERO, null, SEIT, "Firma"))).hasMessage("Der Betrag muss größer als 0 sein.");
        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Büro", Verguetung.LOHN,
                new BigDecimal("10"), 2000, SEIT, "Firma"))).hasMessage("Die Einheit muss zwischen 1 und 1440 Minuten liegen.");
        assertThatThrownBy(() -> service.einsatzAnlegen(profilId, e, new NeueTaetigkeit("Büro", Verguetung.LOHN,
                new BigDecimal("10"), null, SEIT, null))).hasMessage("Gib den Arbeitgeber ein.");
    }

    // ---------- K: Einträge ohne Job-Profil ----------

    @Test
    void altbestandBleibtMitWarnungBestehenUndIstNachDerZuordnungDerSerieOhneWarnung() {
        Long id = altbestandSerie();
        List<TerminZeile> vorher = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(vorher).hasSize(4).allSatisfy(z -> {
            assertThat(z.warnungen()).extracting(Warnung::feld).contains(WarnFeld.TAETIGKEIT);
            assertThat(z.warnungen()).extracting(Warnung::text).contains("Keinem Job-Profil zugeordnet.");
            assertThat(z.verdienst()).isNull();
        });
        // Der Status lässt sich trotzdem setzen.
        service.statusSetzen(id, MO_5, ArbeitStatus.FERTIG);

        // Die Zuordnung eines einzelnen Tages gilt für die ganze Serie.
        service.einsatzAendern(id, MO_12, Umfang.NUR_DIESER, new TerminEingabe(lohnId, "Aushilfe", MO_12,
                LocalTime.of(9, 0), LocalTime.of(11, 0), null, true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26, null),
                null);

        List<TerminZeile> nachher = service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile()).toList();
        assertThat(nachher).hasSize(4).allSatisfy(z -> {
            assertThat(z.jobId()).isEqualTo(lohnId);
            assertThat(z.warnungen()).extracting(Warnung::feld).doesNotContain(WarnFeld.TAETIGKEIT);
            assertThat(z.verdienst()).isEqualByComparingTo("25.00");
        });
        // Der Status bleibt erhalten.
        assertThat(zeile(id, MO_5).status()).isEqualTo(ArbeitStatus.FERTIG);
    }

    @Test
    void altbestandLaesstSichMitNeuerTaetigkeitZuordnen() {
        Long id = altbestandSerie();

        service.einsatzAendern(id, MO_5, Umfang.SERIE, new TerminEingabe(null, "Aushilfe", MO_5, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26, null), new NeueTaetigkeit(
                "Aushilfe", Verguetung.LOHN, new BigDecimal("14.00"), null, SEIT, "Firma"));

        assertThat(service.termineImMonat(profilId, OKTOBER, JobFilter.ALLE).stream().filter(z -> !z.monatsZeile()).toList())
                .allSatisfy(z -> {
            assertThat(z.jobName()).isEqualTo("Aushilfe");
            assertThat(z.verdienst()).isEqualByComparingTo("28.00");
        });
    }

    @Test
    void zugeordneteEinsaetzeKoennenKeineTaetigkeitMehrEntfernen() {
        Long id = service.terminAnlegen(profilId, serie());

        assertThatThrownBy(() -> service.einsatzAendern(id, MO_5, Umfang.SERIE, new TerminEingabe(null, "Schicht",
                MO_5, LocalTime.of(9, 0), LocalTime.of(11, 0), "Bar", true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26,
                null), null)).hasMessage("Wähle ein Job-Profil aus oder lege ein neues an.");
    }

    @Test
    void statistikZaehltEinsaetzeOhneTaetigkeit() {
        Long id = altbestandSerie();
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).einsaetzeOhneTaetigkeit()).isEqualTo(4);
        // Ein ausgefallener Einsatz zählt nicht mit.
        service.statusSetzen(id, MO_26, ArbeitStatus.AUSGEFALLEN);
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).einsaetzeOhneTaetigkeit()).isEqualTo(3);

        service.einsatzAendern(id, MO_5, Umfang.SERIE, new TerminEingabe(lohnId, "Aushilfe", MO_5, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, true, Set.of(DayOfWeek.MONDAY), MO_5, MO_26, null), null);
        assertThat(service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE).einsaetzeOhneTaetigkeit()).isZero();
    }

    @Test
    void tooltipDerKachelNenntFehlendeTaetigkeitUndNurDann() {
        altbestandSerie();
        KalenderTermin ohne = kalender.termineAmTag(profilId, MO_5).get(0);
        assertThat(KalenderText.tooltip(ohne, null)).contains("Ohne Job-Profil").contains("⚠ Keinem Job-Profil zugeordnet.");

        Long id = service.terminAnlegen(profilId, new TerminEingabe(lohnId, null, MO_12, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));
        KalenderTermin mit = kalender.termineAmTag(profilId, MO_12).stream().filter(t -> t.eintragId().equals(id))
                .findFirst().orElseThrow();
        assertThat(KalenderText.tooltip(mit, null)).contains("Job-Profil: Kellner · Geplant")
                .doesNotContain("Keinem Job-Profil zugeordnet.");
    }

    // ---------- L: Vormonate ----------

    /** Ein Einsatz im September 2026 mit Status (zwei Stunden, 25 € bei 12,50 €/h). */
    private Long septemberEinsatz(int tag, ArbeitStatus status) {
        return septemberEinsatz(lohnId, tag, status);
    }

    private Long septemberEinsatz(Long jobId, int tag, ArbeitStatus status) {
        LocalDate datum = LocalDate.of(2026, 9, tag);
        Long id = service.terminAnlegen(profilId, new TerminEingabe(jobId, null, datum, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));
        if (status != ArbeitStatus.GEPLANT) {
            service.statusSetzen(id, datum, status);
        }
        return id;
    }

    @Test
    void vormonateZeigenNurOffeneLohnEinsaetze() {
        septemberEinsatz(1, ArbeitStatus.GEPLANT);      // vergangen, nie abgerechnet: offen
        septemberEinsatz(2, ArbeitStatus.FERTIG);        // offen
        septemberEinsatz(3, ArbeitStatus.ABGESCHICKT);   // offen
        septemberEinsatz(4, ArbeitStatus.ERHALTEN);      // bezahlt
        septemberEinsatz(5, ArbeitStatus.AUSGEFALLEN);   // zählt nicht
        // Gehalt-Job-Profil und Einsatz ohne Job-Profil sind nie dabei.
        Long gehalt = service.jobAnlegen(profilId, new JobEingabe("Büro", "Firma", Verguetung.GEHALT, null,
                new BigDecimal("400"), SEIT, null, Set.of(), null, null, null, null)).id();
        septemberEinsatz(gehalt, 6, ArbeitStatus.GEPLANT);
        Kalendereintrag alt = new Kalendereintrag(studiengangRepository.getReferenceById(profilId), KalenderArt.ARBEIT,
                "Alt");
        alt.setWochentage(Set.of(DayOfWeek.FRIDAY));
        alt.setBeginn(LocalTime.of(9, 0));
        alt.setEnde(LocalTime.of(11, 0));
        alt.setStartdatum(LocalDate.of(2026, 9, 18));
        alt.setEnddatum(LocalDate.of(2026, 9, 18));
        eintragRepository.save(alt);

        List<TerminZeile> offen = service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE);

        assertThat(offen).extracting(z -> z.datum().getDayOfMonth()).containsExactly(1, 2, 3);
        assertThat(offen).allSatisfy(z -> assertThat(z.monat()).isEqualTo(SEPTEMBER));
        // Die Statistik rechnet nur den gewählten Monat: Die Vormonats-Einsätze stehen nicht darin (im Oktober zählt nur das
        // Gehalt von 400 €).
        MonatsStatistik s = service.monatsStatistik(profilId, OKTOBER, JobFilter.ALLE);
        assertThat(s.gesamt()).isEqualByComparingTo("400.00");
        assertThat(s.offen()).isEqualByComparingTo("0");
    }

    @Test
    void einsatzDerAufErhaltenWechseltVerschwindetAusDemBlock() {
        Long id = septemberEinsatz(2, ArbeitStatus.ABGESCHICKT);
        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE)).hasSize(1);

        service.statusSetzen(id, LocalDate.of(2026, 9, 2), ArbeitStatus.ERHALTEN);

        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE)).isEmpty();
    }

    @Test
    void derFilterGiltAuchFuerDieVormonate() {
        Long zweite = service.jobAnlegen(profilId, new JobEingabe("Nachhilfe", "Firma", Verguetung.LOHN,
                new BigDecimal("20"), null, SEIT, null, Set.of(), null, null, null, null)).id();
        septemberEinsatz(lohnId, 2, ArbeitStatus.FERTIG);
        septemberEinsatz(zweite, 3, ArbeitStatus.FERTIG);

        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.ALLE)).hasSize(2);
        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.job(zweite))).hasSize(1)
                .allSatisfy(z -> assertThat(z.jobId()).isEqualTo(zweite));
        assertThat(service.offeneAusVormonaten(profilId, OKTOBER, JobFilter.OHNE_JOB)).isEmpty();
    }

    @Test
    void monatsgruppenStehenAmAnfangDerAnzeige() {
        septemberEinsatz(2, ArbeitStatus.FERTIG);
        service.terminAnlegen(profilId, new TerminEingabe(lohnId, null, MO_12, LocalTime.of(9, 0),
                LocalTime.of(11, 0), null, false, null, null, null, null));

        List<TerminZeile> zeilen = service.einsatzZeilen(profilId, OKTOBER, JobFilter.ALLE);

        // Gruppenkopf, Monatszeile des Job-Profils, seine Einsätze - der Vormonat zuerst, der gewählte Monat zuletzt
        assertThat(zeilen).extracting(EinsatzServiceTest::art).containsExactly("K:September 2026 · noch offen",
                "M:Lohn September 2026", "E", "K:Oktober 2026 · aktuell", "M:Lohn Oktober 2026", "E");
        // Im September selbst gibt es keine früheren offenen Einsätze: nur seine eigene Gruppe.
        assertThat(service.einsatzZeilen(profilId, SEPTEMBER, JobFilter.ALLE)).extracting(EinsatzServiceTest::art)
                .containsExactly("K:September 2026", "M:Lohn September 2026", "E");
    }

    @Test
    void kopfzeilenSindKeineEinsaetzeUndHabenEinenEigenenSchluessel() {
        TerminZeile kopf = TerminZeile.kopf(SEPTEMBER, "September 2026 · noch offen");

        assertThat(kopf.istKopf()).isTrue();
        assertThat(kopf.monatsZeile()).isFalse();
        assertThat(kopf.schluessel()).isEqualTo("kopf|2026-09");
        assertThat(kopf.titel()).isEqualTo("September 2026 · noch offen");
        assertThat(zeile(service.terminAnlegen(profilId, serie()), MO_5).istKopf()).isFalse();
    }

    @Test
    void ohneOffenesGibtEsKeineFruehereGruppeUndKeineMonatszeileDafuer() {
        septemberEinsatz(2, ArbeitStatus.ERHALTEN);
        // Der September ist erhalten (nichts Offenes): keine Gruppe. Der Oktober hat keine Einsätze: die Liste ist leer.
        assertThat(service.einsatzZeilen(profilId, OKTOBER, JobFilter.ALLE)).isEmpty();
    }

    /** Beschreibt eine Zeile kurz: K:<Kopftext>, M:<Titel der Monatszeile>, T (Trennzeile) oder E (Einsatz). */
    private static String art(TerminZeile z) {
        return z.istTrenner() ? "T" : z.istKopf() ? "K:" + z.titel() : z.monatsZeile() ? "M:" + z.titel() : "E";
    }

    // ---------- F: Datumsangaben der Status ----------

    private static StatusDaten daten(String fertig, String abgeschickt, String erhalten) {
        return new StatusDaten(fertig == null ? null : LocalDate.parse(fertig),
                abgeschickt == null ? null : LocalDate.parse(abgeschickt),
                erhalten == null ? null : LocalDate.parse(erhalten));
    }

    @Test
    void statusMitDatenWirdGespeichertUndImTooltipAngezeigt() {
        Long id = service.terminAnlegen(profilId, serie());

        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ABGESCHICKT, daten("2026-10-06", "2026-10-08", null));

        assertThat(service.statusAm(id, MO_5)).isEqualTo(ArbeitStatus.ABGESCHICKT);
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten("2026-10-06", "2026-10-08", null));
        assertThat(service.einsatzDetail(id, MO_5).statusDaten()).isEqualTo(daten("2026-10-06", "2026-10-08", null));
        // Der Tooltip zeigt das geänderte Datum (heute ist der 15.10.).
        TerminZeile z = zeile(id, MO_5);
        assertThat(StatusText.tooltip(z.status(), z.daten(), LocalDate.of(2026, 10, 15))).contains("08.10.");
        // Die Daten gelten nur für diesen einen Einsatz, auch bei einer Serie.
        assertThat(service.statusDatenAm(id, MO_12)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void datenWerdenGeprueft() {
        Long id = service.terminAnlegen(profilId, serie());

        assertThatThrownBy(() -> service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.FERTIG,
                daten("2026-10-16", null, null))).hasMessage("Ein Datum darf nicht in der Zukunft liegen.");
        // Alles andere wird nie abgelehnt, sondern geklammert (mit HINWEIS): Reihenfolge Fertig ≤ Abgeschickt ≤ Erhalten ...
        assertThat(service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ABGESCHICKT, daten("2026-10-09", "2026-10-08", null)))
                .containsExactly(StatusRegeln.HINWEIS_KLAMMER);
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten("2026-10-09", "2026-10-09", null));
        assertThat(service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ERHALTEN, daten("2026-10-06", "2026-10-10", "2026-10-09")))
                .isNotEmpty();
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten("2026-10-06", "2026-10-10", "2026-10-10"));
        // ... und kein Datum liegt vor dem Einsatz (Montag 05.10.)
        assertThat(service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.FERTIG, daten("2026-10-04", null, null)))
                .containsExactly(StatusRegeln.HINWEIS_KLAMMER);
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten("2026-10-05", null, null));
        // Übersprungene Status: nur zwischen gesetzten Daten wird verglichen.
        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ERHALTEN, daten("2026-10-06", null, "2026-10-14"));
        assertThat(service.statusAm(id, MO_5)).isEqualTo(ArbeitStatus.ERHALTEN);
    }

    @Test
    void zuruecksetzenLeertDieDatenSpaeterer() {
        Long id = service.terminAnlegen(profilId, serie());
        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ERHALTEN, daten("2026-10-06", "2026-10-08", "2026-10-14"));

        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.FERTIG, daten("2026-10-06", "2026-10-08", "2026-10-14"));
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten("2026-10-06", null, null));

        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.GEPLANT, daten("2026-10-06", null, null));
        assertThat(service.statusAm(id, MO_5)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void datenLassenSichLoeschenUndAendern() {
        Long id = service.terminAnlegen(profilId, serie());
        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ABGESCHICKT, daten("2026-10-06", "2026-10-08", null));

        service.statusMitDatenSetzen(id, MO_5, ArbeitStatus.ABGESCHICKT, daten(null, "2026-10-09", null));

        assertThat(service.statusDatenAm(id, MO_5)).isEqualTo(daten(null, "2026-10-09", null));
    }

    @Test
    void gehaltMonatSpeichertStatusUndDaten() {
        Long gehalt = service.jobAnlegen(profilId, new JobEingabe("Büro", "Firma", Verguetung.GEHALT, null,
                new BigDecimal("400"), SEIT, null, Set.of(), null, null, null, null)).id();

        // Beim Gehalt gibt es nur "Erhalten am"
        service.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN, daten(null, null, "2026-10-02"));

        assertThat(service.monatsStatus(gehalt, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(service.monatsDaten(gehalt, SEPTEMBER)).isEqualTo(daten(null, null, "2026-10-02"));
        // Ein Datum vor dem Monatsanfang rückt auf den Monatsanfang (mit HINWEIS, kein Fehler)
        assertThat(service.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN,
                daten(null, null, "2026-08-30"))).containsExactly(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(service.monatsDaten(gehalt, SEPTEMBER)).isEqualTo(daten(null, null, "2026-09-01"));
        assertThatThrownBy(() -> service.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN,
                daten(null, null, "2026-10-20"))).hasMessageContaining("Ein Datum darf nicht in der Zukunft liegen.");
        // Erhalten geht jederzeit, auch bei einem Monat, der noch nicht begonnen hat (Datum: Monatsanfang)
        YearMonth november = YearMonth.of(2026, 11);
        assertThat(service.monatsStatusMitDatenSetzen(gehalt, november, ArbeitStatus.ERHALTEN,
                daten(null, null, "2026-10-10"))).containsExactly(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(service.monatsDaten(gehalt, november)).isEqualTo(daten(null, null, "2026-11-01"));
        service.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.GEPLANT, StatusDaten.LEER);
        assertThat(service.monatsStatus(gehalt, SEPTEMBER)).isEqualTo(ArbeitStatus.GEPLANT);
    }
}
