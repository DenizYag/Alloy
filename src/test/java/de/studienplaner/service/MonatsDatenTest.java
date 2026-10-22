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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * "Fertig am" und "Erhalten am" der Gehaltszahlung und das Monatsformular mit Status: Vorbelegung, Anheben, Vergleichstext,
 * Freigabe, derselbe Servicepfad wie das Menü (Heute: 15.10.2026).
 */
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

    private List<String> speichern(YearMonth monat, ArbeitStatus status, LocalDate fertig, LocalDate erhalten) {
        return service.monatsStatusMitDatenSetzen(gehaltId, monat, status, new StatusDaten(fertig, null, erhalten));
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
        var hinweise = speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 9, 20));
        assertThat(hinweise).contains("Erhalten am wurde auf Fertig am gesetzt.");
        assertThat(service.monatsDaten(gehaltId, SEPTEMBER)).isEqualTo(
                new StatusDaten(LocalDate.of(2026, 9, 30), null, LocalDate.of(2026, 9, 30)));
        // Fertig am vor dem Monatsanfang rückt auf den 01.09.
        var zweite = speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, LocalDate.of(2026, 8, 20), LocalDate.of(2026, 10, 5));
        assertThat(zweite).contains(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(service.monatsDaten(gehaltId, SEPTEMBER).fertigAm()).isEqualTo(LocalDate.of(2026, 9, 1));
        // Ein Datum in der Zukunft ist ein FEHLER
        assertThatThrownBy(() -> speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, null, HEUTE.plusDays(1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Zukunft");
    }

    @Test
    void vonErhaltenZurueckAufFertigBleibenDieEinsaetzeFertigUndFertigAmWirdGespeichert() {
        septemberFertig();
        speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 12));
        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);

        speichern(SEPTEMBER, ArbeitStatus.FERTIG, LocalDate.of(2026, 10, 2), null);

        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.monatsFormularDaten(gehaltId, SEPTEMBER)).isEqualTo(
                new StatusDaten(LocalDate.of(2026, 10, 2), null, null));
    }

    @Test
    void einMonatDerUeberDasMenuAufFertigGesetztWurdeLaesstSichImFormularWeiterBearbeiten() {
        // Ursache der gesperrten Felder: Das Menü speichert nur Einsätze, die Freigabe hing am gespeicherten Wert. Jetzt richtet
        // sie sich nach dem im Formular GEWÄHLTEN Status; die Daten kommen aus den Einsätzen.
        einsatz(LocalDate.of(2026, 9, 3));
        service.monatsStatusSetzen(gehaltId, SEPTEMBER, ArbeitStatus.FERTIG);
        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.FERTIG);
        assertThat(service.monatsFormularDaten(gehaltId, SEPTEMBER).fertigAm()).isEqualTo(HEUTE);
        // im Formular auf Erhalten wählen: beide Felder sind frei, "Erhalten am" ist mit heute vorbelegt
        var r = StatusRegeln.monatsDatenNachWechsel(service.monatsFormularDaten(gehaltId, SEPTEMBER), ArbeitStatus.ERHALTEN,
                SEPTEMBER, HEUTE);
        assertThat(r.daten()).isEqualTo(new StatusDaten(HEUTE, null, HEUTE));
        speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, r.daten().fertigAm(), r.daten().erhaltenAm());
        assertThat(service.monatsStatus(gehaltId, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);
    }

    @Test
    void beimWechselDesStatusBekommtDasDatumDasStandarddatum() {
        YearMonth november = YearMonth.of(2026, 11);
        // Geplant -> Fertig: heute; Erhalten bleibt leer
        assertThat(StatusRegeln.monatsDatenNachWechsel(StatusDaten.LEER, ArbeitStatus.FERTIG, SEPTEMBER, HEUTE).daten())
                .isEqualTo(new StatusDaten(HEUTE, null, null));
        // -> Erhalten: beide heute
        assertThat(StatusRegeln.monatsDatenNachWechsel(StatusDaten.LEER, ArbeitStatus.ERHALTEN, SEPTEMBER, HEUTE).daten())
                .isEqualTo(new StatusDaten(HEUTE, null, HEUTE));
        // zurück auf Geplant: alles leer
        assertThat(StatusRegeln.monatsDatenNachWechsel(new StatusDaten(HEUTE, null, HEUTE), ArbeitStatus.GEPLANT, SEPTEMBER,
                HEUTE).daten()).isEqualTo(StatusDaten.LEER);
        // von Erhalten auf Fertig: "Erhalten am" wird geleert, "Fertig am" bleibt
        assertThat(StatusRegeln.monatsDatenNachWechsel(new StatusDaten(LocalDate.of(2026, 9, 30), null, HEUTE),
                ArbeitStatus.FERTIG, SEPTEMBER, HEUTE).daten()).isEqualTo(new StatusDaten(LocalDate.of(2026, 9, 30), null, null));
        // ein Monat, der noch nicht begonnen hat: der Monatsanfang
        assertThat(StatusRegeln.monatsDatenNachWechsel(StatusDaten.LEER, ArbeitStatus.FERTIG, november, HEUTE).daten().fertigAm())
                .isEqualTo(LocalDate.of(2026, 11, 1));
        // "Erhalten am" nie vor "Fertig am": angehoben mit HINWEIS
        var angehoben = StatusRegeln.monatsDatenNachWechsel(new StatusDaten(HEUTE, null, LocalDate.of(2026, 10, 1)),
                ArbeitStatus.ERHALTEN, SEPTEMBER, HEUTE);
        assertThat(angehoben.daten().erhaltenAm()).isEqualTo(HEUTE);
        assertThat(angehoben.hinweis()).isEqualTo("Erhalten am wurde auf Fertig am gesetzt.");
    }

    @Test
    void formularUndMenuLiefernBeiGleichemStatusDasGleicheErgebnis() {
        septemberFertig();
        einsatz(LocalDate.of(2026, 9, 28)); // bleibt Geplant: die Sammelaktion setzt ihn auf Fertig
        for (ArbeitStatus status : new ArbeitStatus[] {ArbeitStatus.FERTIG, ArbeitStatus.ERHALTEN}) {
            var menue = service.monatsStatusSetzen(gehaltId, SEPTEMBER, status);
            String ausMenue = zustand();
            service.monatsStatusSetzen(gehaltId, SEPTEMBER, ArbeitStatus.GEPLANT);
            var formular = speichern(SEPTEMBER, status, HEUTE, status == ArbeitStatus.ERHALTEN ? HEUTE : null);
            assertThat(zustand()).as("Zustand nach " + status).isEqualTo(ausMenue);
            assertThat(formular).as("Hinweise nach " + status).isEqualTo(menue);
            service.monatsStatusSetzen(gehaltId, SEPTEMBER, ArbeitStatus.GEPLANT);
        }
    }

    private String zustand() {
        return service.monatsStatus(gehaltId, SEPTEMBER) + "|" + service.monatsFormularDaten(gehaltId, SEPTEMBER) + "|"
                + service.termineImMonat(profilId, SEPTEMBER, JobFilter.ALLE).stream()
                .filter(z -> !z.monatsZeile() && !z.istKopf()).map(z -> z.status().name()).toList();
    }

    @Test
    void imLaufendenMonatBleibenZukuenftigeEinsaetzeGeplantUndImKuenftigenMonatGiltDerMonatsanfang() {
        YearMonth oktober = YearMonth.of(2026, 10);
        einsatz(LocalDate.of(2026, 10, 5));
        einsatz(LocalDate.of(2026, 10, 28)); // in der Zukunft
        var hinweise = speichern(oktober, ArbeitStatus.FERTIG, HEUTE, null);
        assertThat(hinweise).contains("1 Einsatz liegt noch in der Zukunft.");
        assertThat(service.monatsStatus(gehaltId, oktober)).isEqualTo(ArbeitStatus.GEPLANT);
        // künftiger Monat: Erhalten geht, ein früheres Datum rückt auf den Monatsanfang (mit HINWEIS)
        YearMonth november = YearMonth.of(2026, 11);
        var kuenftig = speichern(november, ArbeitStatus.ERHALTEN, null, HEUTE);
        assertThat(kuenftig).contains(StatusRegeln.HINWEIS_KLAMMER_MONAT);
        assertThat(service.monatsStatus(gehaltId, november)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(service.monatsDaten(gehaltId, november).erhaltenAm()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void dieDatumSpalteZeigtErhaltenAmUndDieZeileTraegtBeideDatenFuerDenVergleich() {
        septemberFertig();
        speichern(SEPTEMBER, ArbeitStatus.ERHALTEN, LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 12));
        TerminZeile zeile = monatsZeile(SEPTEMBER);
        assertThat(zeile.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(StatusText.vergleich(zeile.daten().fertigAm(), zeile.daten().erhaltenAm(), HEUTE))
                .isEqualTo("Fertig am 30.09. · erhalten am 12.10. (12 Tage später)");
        // der Titel ist nur "Gehalt" (der Monat steht im Gruppenkopf), der volle Name (Tooltip) hat Monat und Jahr
        assertThat(zeile.titel()).isEqualTo("Gehalt");
        assertThat(zeile.monatsName()).isEqualTo("Gehalt September 2026");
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
    void dieFreigabeDerFelderFolgtDemGewaehltenStatus() {
        // Geplant: beide gesperrt; Fertig: nur Fertig am; Erhalten: beide
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.GEPLANT, StatusDatenFreigabe.Feld.FERTIG)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.GEPLANT, StatusDatenFreigabe.Feld.ERHALTEN)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.FERTIG, StatusDatenFreigabe.Feld.FERTIG)).isTrue();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.FERTIG, StatusDatenFreigabe.Feld.ERHALTEN)).isFalse();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.ERHALTEN, StatusDatenFreigabe.Feld.FERTIG)).isTrue();
        assertThat(StatusDatenFreigabe.frei(ArbeitStatus.ERHALTEN, StatusDatenFreigabe.Feld.ERHALTEN)).isTrue();
        // gesperrte Felder nennen den Grund
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.GEPLANT, StatusDatenFreigabe.Feld.FERTIG)).isNotBlank();
        assertThat(StatusDatenFreigabe.grund(ArbeitStatus.ERHALTEN, StatusDatenFreigabe.Feld.ERHALTEN)).isNull();
    }
}
