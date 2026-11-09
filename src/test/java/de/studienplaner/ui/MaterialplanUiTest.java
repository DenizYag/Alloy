package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.Hyperlink;
import org.junit.jupiter.api.AfterEach;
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
import java.time.ZoneId;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/** B6: Fenster "Materialplan" und der Link im Modul-Panel; nichts wird gekürzt, Speichern legt die Einträge an. Fester Tag 10.02.2027, erfundene Daten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, LernplanService.class, de.studienplaner.service.KalenderService.class, ModulService.class,
        de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class, de.studienplaner.service.PlanerService.class,
        de.studienplaner.service.StatistikService.class, de.studienplaner.service.ModulbereichService.class,
        de.studienplaner.service.EinstellungService.class, MaterialplanUiTest.FesteUhr.class})
@Tag("ui")
class MaterialplanUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private KalendereintragRepository kalenderRepository;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    @Test
    void dasFensterZeigtAlleFelderUngekuerztUndSpeichernLegtEintraegeAn() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Iota", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Material", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Material", LocalDate.of(2027, 2, 15));
            try {
                dialog.wurzelFuerTest().applyCss();
                ((javafx.scene.layout.Region) dialog.wurzelFuerTest()).layout();
                assertThat(SeitenPruefung.gekuerzt(dialog.wurzelFuerTest())).as("nichts mit … gekürzt").isEmpty();
                dialog.felderSetzenFuerTest(3, 2);
                assertThat(dialog.speichernFuerTest()).isTrue();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });

        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 0 von 3, Blätter 0 von 2");
        assertThat(kalenderRepository.findAll().stream().filter(e -> e.getArt() == KalenderArt.FOLIEN).count()).isEqualTo(3);
        assertThat(kalenderRepository.findAll().stream().filter(e -> e.getArt() == KalenderArt.UEBUNGSBLATT).count()).isEqualTo(2);
    }

    @Test
    void dasModulPanelZeigtDenLinkMaterialplanUndRuftDenOeffnerAuf() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul", 6, null, null, Semesterlage.BEIDE, false, null).id();
        AtomicBoolean geoeffnet = new AtomicBoolean();

        fx(() -> {
            var zeile = modulService.alleModule(p.getId()).stream().filter(z -> z.id().equals(modul)).findFirst().orElseThrow();
            var box = PanelInhalte.modul(zeile, modulService.detail(modul), p, () -> { }, () -> { }, () -> geoeffnet.set(true));
            Hyperlink link = box.lookupAll(".hyperlink").stream().filter(n -> n instanceof Hyperlink h && MaterialplanText.LINK.equals(h.getText()))
                    .map(n -> (Hyperlink) n).findFirst().orElseThrow();
            link.fire();
            return null;
        });
        assertThat(geoeffnet).isTrue();
    }
}
