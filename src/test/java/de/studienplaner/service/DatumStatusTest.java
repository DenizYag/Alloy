package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Verguetung;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Das Datum eines Einsatzes ist unabhängig vom Status immer änderbar; der Status passt sich an (Heute: 15.10.2026). */
@DataJpaTest
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KalenderServiceTest.Uhr.class})
class DatumStatusTest {

    private static final LocalDate SEIT = LocalDate.of(2026, 8, 1);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private JobService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private Long lohn() {
        return service.jobAnlegen(profilId, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("12.50"), null,
                SEIT, null, Set.of(), null, null, null, null)).id();
    }

    private TerminEingabe eingabe(Long job, LocalDate tag) {
        return new TerminEingabe(job, null, tag, LocalTime.of(8, 0), LocalTime.of(12, 0), null, false, null, null, null, null);
    }

    private Long einsatz(Long job, LocalDate tag) {
        return service.terminAnlegen(profilId, eingabe(job, tag));
    }

    private List<String> verschieben(Long id, Long job, LocalDate alt, LocalDate neu) {
        return service.einsatzAendern(id, alt, JobService.Umfang.SERIE, eingabe(job, neu), null);
    }

    @Test
    void einFertigerEinzelEinsatzLaesstSichInDieZukunftLegen() {
        Long job = lohn();
        LocalDate alt = LocalDate.of(2026, 10, 5);
        LocalDate neu = LocalDate.of(2026, 10, 20);
        Long id = einsatz(job, alt);
        service.statusSetzen(id, alt, ArbeitStatus.FERTIG);

        List<String> hinweise = verschieben(id, job, alt, neu);

        assertThat(hinweise).containsExactly(StatusRegeln.HINWEIS_ZUKUNFT);
        assertThat(service.einsatzDetail(id, neu).datum()).isEqualTo(neu);
        assertThat(service.statusAm(id, neu)).isEqualTo(ArbeitStatus.GEPLANT);
        assertThat(service.statusDatenAm(id, neu)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void einErhaltenerEinzelEinsatzBehaeltStatusUndDatenBeiVergangenemDatum() {
        Long job = lohn();
        LocalDate alt = LocalDate.of(2026, 10, 2);
        LocalDate neu = LocalDate.of(2026, 10, 10);
        Long id = einsatz(job, alt);
        service.statusSetzen(id, alt, ArbeitStatus.ERHALTEN);
        StatusDaten vorher = service.statusDatenAm(id, alt);
        assertThat(vorher.erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 15)); // das Statusmenü setzt heute

        List<String> hinweise = verschieben(id, job, alt, neu);

        assertThat(hinweise).isEmpty();
        assertThat(service.statusAm(id, neu)).isEqualTo(ArbeitStatus.ERHALTEN);
        // Fertig am (heute) liegt nicht vor dem neuen Einsatz: nichts wird angepasst, nichts geht verloren
        assertThat(service.statusDatenAm(id, neu)).isEqualTo(new StatusDaten(vorher.fertigAm(), vorher.abgeschicktAm(),
                vorher.erhaltenAm()));
    }

    @Test
    void krankInDerZukunftWirdGeplant() {
        Long gehalt = service.jobAnlegen(profilId, new JobEingabe("Hilfskraft", "Uni", Verguetung.GEHALT, null,
                new BigDecimal("20"), SEIT, null, Set.of(), null, null, null, null, null, Gehaltsart.NACH_SOLL_STUNDEN,
                new BigDecimal("16"), null, null)).id();
        LocalDate alt = LocalDate.of(2026, 10, 6);
        LocalDate neu = LocalDate.of(2026, 10, 22);
        Long id = einsatz(gehalt, alt);
        service.statusSetzen(id, alt, ArbeitStatus.KRANK);

        assertThat(verschieben(id, gehalt, alt, neu)).containsExactly(StatusRegeln.HINWEIS_ZUKUNFT);
        assertThat(service.statusAm(id, neu)).isEqualTo(ArbeitStatus.GEPLANT);
    }

    @Test
    void einAusgefallenerEinsatzBleibtInDerZukunftAusgefallenOhneHinweis() {
        Long job = lohn();
        LocalDate alt = LocalDate.of(2026, 10, 6);
        LocalDate neu = LocalDate.of(2026, 10, 22);
        Long id = einsatz(job, alt);
        service.statusSetzen(id, alt, ArbeitStatus.AUSGEFALLEN);

        assertThat(verschieben(id, job, alt, neu)).isEmpty();
        assertThat(service.statusAm(id, neu)).isEqualTo(ArbeitStatus.AUSGEFALLEN);
    }

    @Test
    void einsatzSpeichernAendertDatumUndStatusZusammen() {
        Long job = lohn();
        LocalDate alt = LocalDate.of(2026, 10, 5);
        LocalDate neu = LocalDate.of(2026, 10, 8);
        Long id = einsatz(job, alt);

        List<String> hinweise = service.einsatzSpeichern(id, alt, JobService.Umfang.SERIE, eingabe(job, neu), null, neu,
                ArbeitStatus.ABGESCHICKT, new StatusDaten(neu, neu, null));

        assertThat(hinweise).isEmpty();
        assertThat(service.statusAm(id, neu)).isEqualTo(ArbeitStatus.ABGESCHICKT);
        assertThat(service.einsatzDetail(id, neu).datum()).isEqualTo(neu);
    }
}
