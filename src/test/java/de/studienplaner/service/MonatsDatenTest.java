package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** "Fertig am" und "Erhalten am" der Gehaltszahlung: Vorbelegung, Anheben, Vergleichstext, Freigabe (Heute: 15.10.2026). */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class MonatsDatenTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;
    private Long gehaltId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        gehaltId = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null, null,
                Gehaltsart.NACH_SOLL_STUNDEN, new BigDecimal("16"), null, null)).id();
    }

    private Long einsatz(LocalDate tag) {
        return service.terminAnlegen(profilId, new TerminEingabe(gehaltId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(12, 0), null, false, null, null, null, null));
    }

    private TerminZeile monatsZeile(YearMonth monat) {
        return service.termineImMonat(profilId, monat, JobFilter.ALLE).stream()
                .filter(z -> z.monatsZeile() && z.jobId().equals(gehaltId)).findFirst().orElseThrow();
    }

    private void septemberFertig() {
        Long a = einsatz(LocalDate.of(2026, 9, 3));
        Long b = einsatz(LocalDate.of(2026, 9, 24));
        service.statusMitDatenSetzen(a, LocalDate.of(2026, 9, 3), ArbeitStatus.FERTIG,
                new StatusDaten(LocalDate.of(2026, 9, 4), null, null));
        service.statusMitDatenSetzen(b, LocalDate.of(2026, 9, 24), ArbeitStatus.FERTIG,
                new StatusDaten(LocalDate.of(2026, 9, 30), null, null));
    }

    @Test
    void fertigAmIstMitDemSpaetestenFertigAmDerEinsaetzeVorbelegt() {
        septemberFertig();
        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.monatsFormularDaten(gehaltId, SEPTEMBER)).isEqualTo(
                new StatusDaten(LocalDate.of(2026, 9, 30), null, null));
        // ohne Fertig-Einsätze (Status Geplant): leer
        assertThat(service.monatsFormularDaten(gehaltId, YearMonth.of(2026, 10))).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void erhaltenAmVorFertigAmWirdAngehobenMitHinweisUndMonatsanfangGilt() {
        septemberFertig();
        var hinweise = service.monatsDatenSpeichern(gehaltId, SEPTEMBER, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 9, 20));
        assertThat(hinweise).contains("Erhalten am wurde auf Fertig am gesetzt.");
        assertThat(service.monatsDaten(gehaltId, SEPTEMBER)).isEqualTo(
                new StatusDaten(LocalDate.of(2026, 9, 30), null, LocalDate.of(2026, 9, 30)));
        // Fertig am vor dem Monatsanfang rückt auf den 01.09.
        var zweite = service.monatsDatenSpeichern(gehaltId, SEPTEMBER, LocalDate.of(2026, 8, 20), LocalDate.of(2026, 10, 5));
        assertThat(zweite).contains(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(service.monatsDaten(gehaltId, SEPTEMBER).fertigAm()).isEqualTo(LocalDate.of(2026, 9, 1));
        // Ein Datum in der Zukunft ist ein FEHLER
        assertThatThrownBy(() -> service.monatsDatenSpeichern(gehaltId, SEPTEMBER, null, HEUTE.plusDays(1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Zukunft");
    }

    @Test
    void ohneErhaltenAmBleibenDieEinsaetzeFertigUndFertigAmWirdGespeichert() {
        septemberFertig();
        service.monatsDatenSpeichern(gehaltId, SEPTEMBER, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 12));
        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);

        service.monatsDatenSpeichern(gehaltId, SEPTEMBER, LocalDate.of(2026, 10, 2), null);

        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.monatsFormularDaten(gehaltId, SEPTEMBER)).isEqualTo(
                new StatusDaten(LocalDate.of(2026, 10, 2), null, null));
    }

    @Test
    void dieDatumSpalteZeigtErhaltenAmUndDieZeileTraegtBeideDatenFuerDenVergleich() {
        septemberFertig();
        service.monatsDatenSpeichern(gehaltId, SEPTEMBER, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 12));
        TerminZeile zeile = monatsZeile(SEPTEMBER);
        assertThat(zeile.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(StatusText.vergleich(zeile.daten().fertigAm(), zeile.daten().erhaltenAm(), HEUTE))
                .isEqualTo("Fertig am 30.09. · erhalten am 12.10. (12 Tage später)");
    }

    @Test
    void derVergleichstextOhneEinesDerDatenUndBeiGleichemTag() {
        assertThat(StatusText.vergleich(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 20)))
                .isEqualTo("Fertig am 31.10. · erhalten am 12.11. (12 Tage später)");
        assertThat(StatusText.vergleich(LocalDate.of(2026, 10, 31), null, HEUTE)).isEqualTo("Fertig am 31.10.");
        assertThat(StatusText.vergleich(null, LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 20)))
                .isEqualTo("Erhalten am 12.11.");
        assertThat(StatusText.vergleich(null, null, HEUTE)).isNull();
        assertThat(StatusText.vergleich(HEUTE, HEUTE, HEUTE)).endsWith("(am selben Tag)");
        assertThat(StatusText.vergleich(HEUTE, HEUTE.plusDays(1), HEUTE)).endsWith("(1 Tag später)");
    }

    @Test
    void dieFreigabeDerFelderFolgtDemStatus() {
        // Fertig am: bei Fertig und Erhalten; Erhalten am: nur bei Erhalten; bei Geplant beide gesperrt
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.GEPLANT, StatusDatenFreigabe.Feld.FERTIG)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.GEPLANT, StatusDatenFreigabe.Feld.ERHALTEN)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.FERTIG, StatusDatenFreigabe.Feld.FERTIG)).isTrue();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.FERTIG, StatusDatenFreigabe.Feld.ERHALTEN)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.ERHALTEN, StatusDatenFreigabe.Feld.FERTIG)).isTrue();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.ERHALTEN, StatusDatenFreigabe.Feld.ERHALTEN)).isTrue();
    }
}
