package de.studienplaner.ui;

import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VertragText;
import de.studienplaner.service.VertragsFrist;
import javafx.application.Platform;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 17: das Vertragsfenster mit dem Beispielprofil (heute 21.11.2026): anlegen, Frist sehen, bearbeiten, eine Buchung in den Finanzen. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class, de.studienplaner.service.NachholenService.class,
        de.studienplaner.service.EntwurfService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, VertragDialogTest.Uhr.class})
@Tag("ui")
class VertragDialogTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService leben;

    private LebenRechnung.Buchung buchung(Long p, Long id) {
        return leben.buchungen(p).stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void neuerVertragImFensterIstEineBuchungUndBearbeitenAendertSie() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        int vorher = leben.buchungen(p).size();
        boolean[] fertig = {false};
        imFx(() -> {
            VertragDialog d = VertragDialog.fuerTest(leben, p, null, () -> fertig[0] = true);
            assertThat(d.hatAenderungen()).isFalse();
            assertThat(d.fehlerFuerTest()).isEqualTo(VertragText.NAME_FEHLT);
            d.name.setText("Beispiel-Fitness");
            d.betrag.setText("120");
            d.rhythmus.setValue(FinanzMuster.Rhythmus.JAEHRLICH);
            d.kategorie.setValue("Freizeit");
            KalenderFormular.datumSetzen(d.beginn, LocalDate.of(2026, 1, 1));
            KalenderFormular.datumSetzen(d.mindestBis, LocalDate.of(2025, 12, 1));
            assertThat(d.fehlerFuerTest()).isEqualTo(VertragText.MINDEST_VOR_BEGINN);
            KalenderFormular.datumSetzen(d.mindestBis, LocalDate.of(2026, 12, 31));
            d.kuendigung.setValue(VertragKuendigung.EIN_MONAT);
            d.danach.setValue(VertragDanach.ZWOELF_MONATE);
            assertThat(d.kuendigenBis.getText()).isEqualTo("30.11.2026");
            assertThat(d.verlaengerung.getText()).isEqualTo("01.01.2027");
            assertThat(d.fehlerFuerTest()).isNull();
            assertThat(d.hatAenderungen()).isTrue();
            assertThat(d.speichern()).isTrue();
        });
        assertThat(fertig[0]).isTrue();
        assertThat(leben.buchungen(p)).hasSize(vorher + 1);
        Long id = leben.vertraege(p).stream().filter(v -> v.name().contains("Fitness")).findFirst().orElseThrow().id();
        assertThat(buchung(p, id).betrag()).isEqualByComparingTo("10.00");

        imFx(() -> {
            VertragDialog d = VertragDialog.fuerTest(leben, p, id, () -> { });
            assertThat(d.betrag.getText()).isEqualTo("120,00");
            assertThat(d.rhythmus.getValue()).isEqualTo(FinanzMuster.Rhythmus.JAEHRLICH);
            assertThat(d.hatAenderungen()).isFalse();
            d.kuendigung.setValue(VertragKuendigung.JEDERZEIT);
            assertThat(d.speichern()).isTrue();
        });
        assertThat(leben.buchungen(p)).as("kein Duplikat").hasSize(vorher + 1);
        VertragsFrist.Vertrag v = leben.vertraege(p).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
        assertThat(v.frist()).isEqualTo(Period.ZERO);
    }

    @Test
    void altVertragOeffnetMitUmgerechnetenWerten() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        VertragsFrist.Vertrag cloud = leben.vertraege(p).stream().filter(v -> v.frist().equals(Period.ofMonths(3))).findFirst().orElseThrow();
        imFx(() -> {
            VertragDialog d = VertragDialog.fuerTest(leben, p, cloud.id(), () -> { });
            assertThat(d.mindestBis.getValue()).isEqualTo(cloud.mindestBis());
            assertThat(d.kuendigung.getValue()).isEqualTo(VertragKuendigung.DREI_MONATE);
            assertThat(d.danach.getValue()).isEqualTo(VertragDanach.ZWOELF_MONATE);
            assertThat(d.fehlerFuerTest()).isNull();
            assertThat(d.kuendigenBis.getText()).isNotEqualTo(VertragText.NOCH_OFFEN);
        });
    }
}
