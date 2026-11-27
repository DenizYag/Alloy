package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** B3: Reiter "Heute" (Fortschritt, Überfälliges, Nachholen) und Menü-Box "Lernfortschritt" bei 1280 x 820; nichts gekürzt, nichts verschoben ohne Bestätigung. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({NachholenService.class, LernplanService.class, de.studienplaner.service.KalenderService.class, de.studienplaner.service.KlausurService.class,
        ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class, de.studienplaner.service.EinstellungService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        LernHeuteUiTest.Uhr.class})
@Tag("ui")
class LernHeuteUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    static final class BeweglicheUhr extends Clock {
        static volatile Instant jetzt = Instant.parse("2027-01-25T12:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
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

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock bewegliche() {
            return new BeweglicheUhr();
        }
    }

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    @AfterEach
    void aufraeumen() {
        BeweglicheUhr.jetzt = Instant.parse("2027-01-25T12:00:00Z");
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

    private Studiengang profilMitPlan() {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Lambda", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        for (String name : new String[] {"Mathe", "Info"}) {
            Long id = modulService.modulAnlegen(p.getId(), name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
            modulService.einplanen(id, 1, 1, LocalDate.of(2027, 3, "Mathe".equals(name) ? 10 : 12), LocalTime.of(9, 0), "H1");
        }
        LernplanEntwurf e = lernplan.neuerEntwurf(p.getId());
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        lernplan.speichern(p.getId(), e, null);
        return p;
    }

    @Test
    void derReiterHeuteZeigtFortschrittUeberfaelligesUndDieVorschauOhneZuVerschieben() throws Exception {
        Studiengang p = profilMitPlan();
        BeweglicheUhr.jetzt = Instant.parse("2027-02-10T12:00:00Z");
        int ueberfaellig = nachholen.ueberfaellige(p.getId()).size();
        assertThat(ueberfaellig).isPositive();

        fx(() -> {
            LernplanHeuteAnsicht ansicht = new LernplanHeuteAnsicht(nachholen, p.getId(), () -> LocalDate.of(2027, 2, 10), () -> null);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Lern-Planer, Reiter Heute", ansicht);
            assertThat(mass.gekuerzt()).as("nichts mit … gekürzt").isEmpty();
            assertThat(ansicht.fortschrittFuerTest()).startsWith("Mein Plan: ").contains("% erledigt");
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(ueberfaellig);
            assertThat(ansicht.nachholenGesperrtFuerTest()).isFalse();

            NachholenDialog dialog = NachholenDialog.zeigen(null, nachholen, p.getId(), () -> { });
            try {
                dialog.fensterFuerTest().getScene().getRoot().applyCss();
                dialog.fensterFuerTest().getScene().getRoot().layout();
                assertThat(dialog.zeilenFuerTest()).hasSize(ueberfaellig);
                assertThat(dialog.verschiebenGesperrtFuerTest()).as("es gibt Vorschläge mit Platz").isFalse();
                assertThat(SeitenPruefung.gekuerzt(dialog.fensterFuerTest().getScene().getRoot())).as("nichts gekürzt").isEmpty();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
        assertThat(nachholen.ueberfaellige(p.getId())).as("das Öffnen der Vorschau verschiebt nichts").hasSize(ueberfaellig);
    }

    @Test
    void ohneUeberfaelligesOeffnetNeuVerteilenDieVorschauMitNichtsZuVerteilen() throws Exception {
        Studiengang p = profilMitPlan(); // heute 25.1.: noch nichts überfällig
        fx(() -> {
            LernplanHeuteAnsicht ansicht = new LernplanHeuteAnsicht(nachholen, p.getId(), () -> LocalDate.of(2027, 1, 25), () -> null);
            SeitenPruefung.pruefeOhneGesamtScroll("Lern-Planer, Reiter Heute ohne Überfälliges", ansicht);
            assertThat(ansicht.tabelleFuerTest().getItems()).isEmpty();
            assertThat(ansicht.nachholenGesperrtFuerTest()).as("Überfälliges nachholen bleibt klickbar").isFalse();

            NachholenDialog dialog = NachholenDialog.zeigen(null, nachholen, p.getId(), () -> { });
            try {
                dialog.fensterFuerTest().getScene().getRoot().applyCss();
                dialog.fensterFuerTest().getScene().getRoot().layout();
                assertThat(dialog.zeilenFuerTest()).isEmpty();
                assertThat(dialog.platzhalterFuerTest()).isEqualTo("Nichts zu verteilen.");
                assertThat(dialog.verschiebenGesperrtFuerTest()).as("nichts zu verschieben").isTrue();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    @Test
    void dieMenueBoxPasstUnterDieBoxHeuteBeiVollemFenster() throws Exception {
        Studiengang p = profilMitPlan();
        BeweglicheUhr.jetzt = Instant.parse("2027-02-10T12:00:00Z");
        fx(() -> {
            Region heute = new Region(); // Platzhalter für die Box "Heute" (sie füllt den Rest und scrollt in sich)
            VBox.setVgrow(heute, Priority.ALWAYS);
            // Runde 13 (P4): die Box heißt jetzt „Dieses Semester“ (Module des Semesters plus Lernfortschritt), daher höher als 170 px
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { });
            VBox leiste = new VBox(12, heute, box);
            leiste.setMinWidth(TagesBox.BREITE);
            leiste.setPrefWidth(TagesBox.BREITE);
            leiste.setPrefHeight(820 - 260); // so hoch ist die rechte Spalte im Menü etwa (Kopf, Ränder, Statusleiste)
            Scene szene = new Scene(leiste, 1280, 820);
            szene.getStylesheets().add(LernHeuteUiTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                leiste.applyCss();
                leiste.layout();
            }
            Bounds b = box.localToScene(box.getBoundsInLocal());
            assertThat(b.getMaxY()).as("Box im Fenster").isLessThanOrEqualTo(820);
            assertThat(b.getHeight()).as("Box höchstens 250 px hoch (Runde 13 (P4))").isLessThanOrEqualTo(250);
            assertThat(heute.getHeight()).as("die Box Heute behält Platz für mehrere Zeilen").isGreaterThanOrEqualTo(300);
            assertThat(SeitenPruefung.gekuerzt(box)).as("nichts gekürzt").isEmpty();
            java.util.List<String> texte = box.lookupAll(".label").stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
            assertThat(texte).contains(LernHeuteText.BOX_TITEL);
            // Runde 13 (P4): Überfälliges steht im Menü nur in der Box „Heute“, nicht mehr hier
            assertThat(texte.stream().anyMatch(t -> t != null && t.startsWith("⚠ ") && t.contains("überfällig"))).as("kein Rückstand in der Box").isFalse();
            leiste.getChildren().clear(); // Runde 13 (P4): die Box abmelden, sie liest ihr Profil bei jeder Meldung
            return null;
        });
    }
}
