package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.DoppelteVersucheText;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Doppelte Versuche in der Klausurübersicht bei 1280 x 820: Der Knopf im Kopf erscheint nur bei Doppelten, das Fenster zeigt die Vorschau, ohne
 * etwas zu löschen; nichts wird mit "…" gekürzt. Fester Tag 10.02.2027 (Semester 3), erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class,
        de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.EinstellungService.class,
        DoppelteVersucheUiTest.FesteUhr.class})
@Tag("ui")
class DoppelteVersucheUiTest {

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
    private KlausurService klausurService;
    @Autowired
    private JdbcTemplate jdbc;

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

    private Studiengang profilMitDoppeltem(boolean doppelt) {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Zeta", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Doppelt", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3, 1);
        modulService.einplanen(modul, 4, 1);
        // direkt in der Datenbank: so entstanden die echten Doppelten (Termin außerhalb der Prüfungsphase des zweiten Semesters)
        jdbc.update("UPDATE VERSUCH SET PRUEFUNGSDATUM = ?, PRUEFUNGSUHRZEIT = ? WHERE MODUL_ID = ?",
                java.sql.Date.valueOf("2027-03-01"), java.sql.Time.valueOf("09:00:00"), modul);
        if (!doppelt) {
            jdbc.update("UPDATE VERSUCH SET PRUEFUNGSDATUM = ? WHERE MODUL_ID = ? AND SEMESTER = 4", java.sql.Date.valueOf("2027-03-02"), modul);
        }
        return p;
    }

    private static Button knopf(Node wurzel) {
        return wurzel.lookupAll(".button").stream().filter(n -> n instanceof Button b && b.getText() != null
                && b.getText().startsWith(DoppelteVersucheText.KNOPF)).map(n -> (Button) n).findFirst().orElse(null);
    }

    @Test
    void derKnopfErscheintNurBeiDoppeltenUndDasFensterZeigtDieVorschauOhneZuLoeschen() throws Exception {
        Studiengang p = profilMitDoppeltem(true);
        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.doppelteOeffnerSetzen(() -> Optional.of("vor-loeschen-test.sql"));
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Klausurübersicht mit Doppelte-Versuche-Knopf", ansicht);
            assertThat(mass.gekuerzt()).as("nichts mit … gekürzt").isEmpty();
            Button knopf = knopf(ansicht);
            assertThat(knopf).isNotNull();
            assertThat(knopf.isVisible()).isTrue();
            assertThat(knopf.getText()).isEqualTo(DoppelteVersucheText.knopf(1));
            return null;
        });
        fx(() -> {
            var dialog = DoppelteVersucheDialog.zeigen(null, modulService, p.getId(), () -> Optional.of("vor-loeschen-test.sql"), () -> { });
            try {
                dialog.fensterFuerTest().getScene().getRoot().applyCss();
                dialog.fensterFuerTest().getScene().getRoot().layout();
                assertThat(dialog.zeilenFuerTest()).hasSize(1);
                assertThat(dialog.zeilenFuerTest().get(0).modul()).isEqualTo("Beispielmodul Doppelt");
                assertThat(dialog.zeilenFuerTest().get(0).tag()).isEqualTo("01.03.2027");
                assertThat(dialog.loeschenGesperrtFuerTest()).as("es gibt löschbare Doppelte").isFalse();
                assertThat(SeitenPruefung.gekuerzt(dialog.fensterFuerTest().getScene().getRoot())).as("nichts gekürzt").isEmpty();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
        assertThat(modulService.doppelteVersuche(p.getId())).as("die Vorschau löscht nichts").hasSize(1);
        assertThat(modulService.versuche(modulService.alleModule(p.getId()).get(0).id())).hasSize(2);
    }

    @Test
    void ohneDoppelteIstDerKnopfVerborgen() throws Exception {
        Studiengang p = profilMitDoppeltem(false);
        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.doppelteOeffnerSetzen(() -> Optional.of("x"));
            SeitenPruefung.pruefe("Klausurübersicht ohne Doppelte", ansicht);
            Button knopf = knopf(ansicht);
            assertThat(knopf == null || !knopf.isVisible() || !knopf.isManaged()).isTrue();
            return null;
        });
    }
}
