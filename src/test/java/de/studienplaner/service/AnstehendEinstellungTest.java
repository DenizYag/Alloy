package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "Anstehend" im Kalender liest Zeitraum und Anzahl aus den Allgemeinen Optionen des Profils. Mit den Standardwerten
 * (30 Tage, 20 Einträge) ändert sich nichts gegenüber dem bisherigen festen Verhalten; mit anderen Werten ändert sich die Liste.
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        EinstellungService.class, AnstehendEinstellungTest.Uhr.class})
class AnstehendEinstellungTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @Autowired
    private KalenderService kalender;
    @Autowired
    private EinstellungService einstellungen;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        // Fünf Termine in 1 bis 5 Tagen, einer in 45 Tagen und einer in 80 Tagen.
        for (int i = 1; i <= 5; i++) {
            termin("T" + i, HEUTE.plusDays(i));
        }
        termin("Fern45", HEUTE.plusDays(45));
        termin("Fern80", HEUTE.plusDays(80));
    }

    private void termin(String titel, LocalDate tag) {
        kalender.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNG, titel, null, null, null,
                Set.of(tag.getDayOfWeek()), LocalTime.of(10, 0), LocalTime.of(11, 0), tag, tag,
                null, null, null, null, null, null));
    }

    private List<String> anstehend() {
        return kalender.anstehend(profilId, kalender.jetzt(), einstellungen.wert(profilId, Option.ANSTEHEND_TAGE),
                einstellungen.wert(profilId, Option.ANSTEHEND_ANZAHL)).stream().map(TagesZeilen.TagesZeile::titel).toList();
    }

    @Test
    void mitDenStandardwertenIstDieListeWieBisher() {
        List<String> bisher = kalender.anstehend(profilId, kalender.jetzt(), 30, 20).stream()
                .map(TagesZeilen.TagesZeile::titel).toList();
        assertThat(bisher).containsExactly("T1", "T2", "T3", "T4", "T5");
        assertThat(anstehend()).isEqualTo(bisher);
    }

    @Test
    void einAnderesZeitfensterAendertDieListe() {
        einstellungen.setzen(profilId, Option.ANSTEHEND_TAGE, 14);
        assertThat(anstehend()).containsExactly("T1", "T2", "T3", "T4", "T5");
        einstellungen.setzen(profilId, Option.ANSTEHEND_TAGE, 60);
        assertThat(anstehend()).containsExactly("T1", "T2", "T3", "T4", "T5", "Fern45");
        einstellungen.setzen(profilId, Option.ANSTEHEND_TAGE, 90);
        assertThat(anstehend()).hasSize(7).endsWith("Fern45", "Fern80");
    }

    @Test
    void eineKleinereAnzahlBegrenztDieListe() {
        einstellungen.setzen(profilId, Option.ANSTEHEND_ANZAHL, 10);
        assertThat(anstehend()).hasSize(5);
        einstellungen.setzen(profilId, Option.ANSTEHEND_TAGE, 90);
        assertThat(anstehend()).hasSize(7);
    }
}
