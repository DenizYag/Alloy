package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.IcsVorschau.Quelle;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "Anwesenheitspflicht" (Kalender-Import): Ein importierter Termin blockiert den Lern-Planer nur, wenn der Schalter an ist; dann zählt er über dieselbe Prüffunktion wie
 * jeder Termin ({@link Verteilerregeln#abstandsverstoss}), nur als Überlappung. Erfundene Daten, feste Uhr (Fr 13.11.2026).
 */
@DataJpaTest
@Import({LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        EinstellungService.class, ModulbereichService.class, JobService.class, IcsImportService.class, KlausurTerminImportService.class, IcsVerteilerTest.Uhr.class})
class IcsVerteilerTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private IcsImportService dienst;
    @Autowired
    private StudiengangService studiengangService;

    private static final LocalDate DI = LocalDate.of(2026, 11, 17);

    private Long profilMitTermin(String text) {
        Long profil = studiengangService.profilAnlegen("Ics", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        var gelesen = IcsParser.lesen("BEGIN:VCALENDAR\r\n" + text + "END:VCALENDAR\r\n", LocalDate.of(2026, 11, 13));
        dienst.uebernehmen(profil, dienst.vorschau(profil, Quelle.STINE, gelesen, false), Set.of());
        return profil;
    }

    private static final String LV = "BEGIN:VEVENT\r\nUID:lv1\r\nSUMMARY:Vorlesung\r\nDTSTART;TZID=Europe/Berlin:20261117T090000\r\nDTEND;TZID=Europe/Berlin:20261117T120000\r\nEND:VEVENT\r\n";
    private static final String GANZ = "BEGIN:VEVENT\r\nUID:lv2\r\nSUMMARY:Blockseminar\r\nDTSTART;VALUE=DATE:20261117\r\nEND:VEVENT\r\n";

    @Test
    void ohneBlockiertBelegtEinImportierterTerminNichts() {
        Long profil = profilMitTermin(LV);
        var kontext = lernplan.platzkontext(profil, DI, DI);
        assertThat(kontext.belegt()).isEmpty();
        var einheit = new LernplanAnalyse.Einheit(1L, DI, 10 * 60, 60);
        assertThat(Verteilerregeln.abstandsverstoss(kontext.belegt(), List.of(), einheit)).isEmpty();
        assertThat(lernplan.belegteTermine(profil, DI, DI)).isEmpty();
    }

    @Test
    void mitBlockiertZaehltDerTerminAlsBelegtNurAlsUeberlappung() {
        Long profil = profilMitTermin(LV);
        Long id = kalender.importBestand(profil).get(0).id();
        kalender.importZuordnen(id, null, true);
        var kontext = lernplan.platzkontext(profil, DI, DI);
        assertThat(kontext.belegt()).hasSize(1);
        assertThat(Verteilerregeln.abstandsverstoss(kontext.belegt(), List.of(), new LernplanAnalyse.Einheit(1L, DI, 10 * 60, 60))).isPresent();
        assertThat(Verteilerregeln.abstandsverstoss(kontext.belegt(), List.of(), new LernplanAnalyse.Einheit(1L, DI, 12 * 60, 60)))
                .as("kein Zusatzabstand direkt danach").isEmpty();
        assertThat(Verteilerregeln.abstandsverstoss(kontext.belegt(), List.of(), new LernplanAnalyse.Einheit(1L, DI, 8 * 60, 60)))
                .as("kein Zusatzabstand direkt davor").isEmpty();
        assertThat(lernplan.belegteTermine(profil, DI, DI)).hasSize(1);
        kalender.importZuordnen(id, null, false);
        assertThat(lernplan.platzkontext(profil, DI, DI).belegt()).isEmpty();
    }

    @Test
    void einGanztaegigerBlockierenderTerminLaesstKeinenPlatzZuAusSchaltetEsAlles() {
        Long profil = profilMitTermin(GANZ);
        var optionen = lernplan.platzkontext(profil, DI, DI).optionen();
        assertThat(Verteilerregeln.ersterPlatz(optionen, lernplan.platzkontext(profil, DI, DI).belegt(), List.of(), 1L, 60, DI, DI, false))
                .as("Schalter aus: verteilt hinein").isPresent();
        kalender.importZuordnen(kalender.importBestand(profil).get(0).id(), null, true);
        var kontext = lernplan.platzkontext(profil, DI, DI);
        assertThat(Verteilerregeln.ersterPlatz(optionen, kontext.belegt(), List.of(), 1L, 60, DI, DI, false)).as("Schalter an: nicht in den Termin").isEmpty();
    }
}
