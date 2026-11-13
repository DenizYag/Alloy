package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 6, Fehler E im Fenster "Überfälliges nachholen" (Beispielprofil, angelegt Mi 11.11.2026, geprüft Fr 13.11.2026 12:00): je Wahl ein Grund in der
 * Zeile, vollständig lesbar (kein "…", Tooltip mit Volltext), unten höchstens eine Sammelzeile. Nur erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class,
        Nachbesserung6NachholenUiTest.Uhr.class})
@Tag("ui")
class Nachbesserung6NachholenUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    static final class StellUhr extends Clock {
        volatile Instant jetzt = Instant.parse("2026-11-11T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return jetzt;
        }
    }

    static final StellUhr UHR = new StellUhr();

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock stellUhr() {
            return UHR;
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private NachholenService nachholen;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static void layout(NachholenDialog dialog) {
        for (int i = 0; i < 3; i++) {
            dialog.wurzelFuerTest().applyCss();
            dialog.wurzelFuerTest().layout();
        }
    }

    /** Die sichtbaren orangen Zeilen unter der Tabelle. */
    private static List<String> sammelzeilen(NachholenDialog dialog) {
        return dialog.wurzelFuerTest().lookupAll(".lern-ueberfaellig").stream().filter(Node::isVisible).filter(n -> n instanceof Label)
                .map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void jedeWahlEinGrundVollstaendigLesbarUndHoechstensEineSammelzeile() throws Exception {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
        UHR.jetzt = Instant.parse("2026-11-11T10:00:00Z");
        Long profil = beispiel.anlegen().profilId();
        UHR.jetzt = Instant.parse("2026-11-13T12:00:00Z");

        fx(() -> {
            NachholenDialog dialog = NachholenDialog.zeigen(null, nachholen, profil, () -> { });
            try {
                for (NachholenService.Ab ab : NachholenService.Ab.values()) {
                    dialog.abWahlFuerTest().setValue(ab);
                    layout(dialog);
                    NachholenService.Vorschlag folien = dialog.zeilenFuerTest().stream()
                            .filter(v -> v.einheit().modul().equals("Beispieldatenbanken") && v.einheit().titel().startsWith("Folien 4")).findFirst().orElseThrow();
                    String grund = ab == NachholenService.Ab.IN_1_WOCHE ? LernHeuteText.grundAbgabeVorbei(LocalDate.of(2026, 11, 19))
                            : LernHeuteText.grundBisAbgabe(LocalDate.of(2026, 11, 19));
                    assertThat(folien.grund()).as(ab.name()).isEqualTo(grund);
                    assertThat(sammelzeilen(dialog)).as(ab + ": höchstens eine Sammelzeile").hasSizeLessThanOrEqualTo(1);
                    assertThat(SeitenPruefung.gekuerzt(dialog.wurzelFuerTest())).as(ab + ": kein … im Fenster").isEmpty();
                    TableCell<?, ?> zelle = dialog.wurzelFuerTest().lookupAll(".table-cell").stream().filter(n -> n instanceof TableCell<?, ?> c
                            && ("⚠ " + grund).equals(c.getText())).map(n -> (TableCell<?, ?>) n).findFirst().orElseThrow();
                    assertThat(zelle.getTooltip()).as("Tooltip mit Volltext").isNotNull();
                    assertThat(zelle.getTooltip().getText()).isEqualTo("⚠ " + grund);
                }
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }
}
