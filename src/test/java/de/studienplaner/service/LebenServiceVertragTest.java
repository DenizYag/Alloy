package de.studienplaner.service;

import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 17: das Vertragsfenster über die Dienst-Methoden, mit den Verträgen des Beispielprofils (alte Form, heute 13.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, WunschService.class, KlausurService.class, FehlversuchService.class, NachholenService.class,
        EntwurfService.class, StatistikService.class, SemesterplanService.class, LebenServiceVertragTest.Uhr.class})
class LebenServiceVertragTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService leben;

    /** Der Cloud-Vertrag des Beispielprofils: 24 Monate ab heute − 6 Monate, 3 Monate Frist, 12 Monate Verlängerung (alte Form). */
    private VertragsFrist.Vertrag cloud(Long p) {
        return leben.vertraege(p).stream().filter(v -> v.frist().equals(Period.ofMonths(3))).findFirst().orElseThrow();
    }

    private LebenRechnung.Buchung buchung(Long p, Long id) {
        return leben.buchungen(p).stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void altdatenErscheinenImFensterAlsDatumUndAuswahl() {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        VertragsFrist.Daten d = leben.vertragDaten(p, cloud(p).id());
        assertThat(d.beginn()).isEqualTo(HEUTE.minusMonths(6));
        assertThat(d.mindestBis()).isEqualTo(LocalDate.of(2028, 5, 12));
        assertThat(d.kuendigung()).isEqualTo(VertragKuendigung.DREI_MONATE);
        assertThat(d.danach()).isEqualTo(VertragDanach.ZWOELF_MONATE);
        assertThat(d.rhythmus()).isEqualTo(FinanzMuster.Rhythmus.MONATLICH);
        assertThat(d.betrag()).isEqualByComparingTo("4.99");
        // gleich gerechnet wie vor der Umstellung
        assertThat(cloud(p).mindestBis()).isEqualTo(d.mindestBis());
    }

    @Test
    void speichernAendertDieEineBuchung() {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long id = cloud(p).id();
        int vorher = leben.buchungen(p).size();
        VertragsFrist.Daten alt = leben.vertragDaten(p, id);
        VertragsFrist.Daten neu = new VertragsFrist.Daten(alt.name(), new BigDecimal("60"), FinanzMuster.Rhythmus.JAEHRLICH, alt.kategorie(),
                alt.beginn(), LocalDate.of(2027, 6, 30), VertragKuendigung.ZWEI_WOCHEN, VertragDanach.ZWOELF_MONATE);

        assertThat(leben.vertragSpeichern(p, id, neu)).isEqualTo(id);

        assertThat(leben.buchungen(p)).hasSize(vorher);
        assertThat(buchung(p, id).betrag()).as("Finanzen rechnen mit dem Monatsanteil").isEqualByComparingTo("5.00");
        assertThat(buchung(p, id).monatlich()).isTrue();
        VertragsFrist.Daten gelesen = leben.vertragDaten(p, id);
        assertThat(gelesen.betrag()).isEqualByComparingTo("60");
        assertThat(gelesen.rhythmus()).isEqualTo(FinanzMuster.Rhythmus.JAEHRLICH);
        assertThat(gelesen.mindestBis()).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(gelesen.kuendigung()).isEqualTo(VertragKuendigung.ZWEI_WOCHEN);
        VertragsFrist.Vertrag v = leben.vertraege(p).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        assertThat(VertragsFrist.stand(v, HEUTE).kuendbarBis()).isEqualTo(LocalDate.of(2027, 6, 16));
    }

    @Test
    void neuerVertragIstEineMonatlicheBuchungUndEntfernenLaesstSieStehen() {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        int vorher = leben.buchungen(p).size();
        VertragsFrist.Daten d = new VertragsFrist.Daten("Beispiel-Fitness", new BigDecimal("29.90"), FinanzMuster.Rhythmus.MONATLICH, "Freizeit",
                LocalDate.of(2026, 11, 1), null, VertragKuendigung.JEDERZEIT, VertragDanach.MONATLICH);
        Long id = leben.vertragSpeichern(p, null, d);

        assertThat(leben.buchungen(p)).hasSize(vorher + 1);
        LebenRechnung.Buchung b = buchung(p, id);
        assertThat(b.betrag()).isEqualByComparingTo("29.90");
        assertThat(b.monatlich()).isTrue();
        assertThat(b.notiz()).isEqualTo("Beispiel-Fitness");
        assertThat(b.datum()).isEqualTo(LocalDate.of(2026, 11, 1));
        VertragsFrist.Vertrag v = leben.vertraege(p).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        assertThat(VertragsFrist.stand(v, HEUTE).kuendbarBis()).isEqualTo(LocalDate.of(2026, 11, 30));

        leben.vertragEntfernen(p, id);
        assertThat(leben.vertraege(p)).noneMatch(x -> x.id().equals(id));
        assertThat(leben.buchungen(p)).hasSize(vorher + 1);
    }

    @Test
    void unmoeglicheWerteSpeichernNichts() {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        int vorher = leben.buchungen(p).size();
        VertragsFrist.Daten falsch = new VertragsFrist.Daten("Beispiel-Fitness", new BigDecimal("29.90"), FinanzMuster.Rhythmus.MONATLICH,
                "Freizeit", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1), VertragKuendigung.JEDERZEIT, VertragDanach.MONATLICH);
        assertThatThrownBy(() -> leben.vertragSpeichern(p, null, falsch)).hasMessage(VertragText.MINDEST_VOR_BEGINN);
        assertThat(leben.buchungen(p)).hasSize(vorher);
    }
}
