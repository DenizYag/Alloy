package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.DiesesSemester;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.SemesterBoxText;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 13 (P4): die Menü-Box „Dieses Semester“ bei 1280 x 820 (heute 26.11.2026, WiSe), nur erfundene Daten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({NachholenService.class, de.studienplaner.service.LernplanService.class, de.studienplaner.service.KalenderService.class,
        de.studienplaner.service.KlausurService.class, ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class,
        de.studienplaner.service.EinstellungService.class, ModulbereichService.class, de.studienplaner.service.PlanerService.class,
        de.studienplaner.service.StatistikService.class, SemesterBoxUiTest.Uhr.class})
@Tag("ui")
class SemesterBoxUiTest {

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
            return Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private de.studienplaner.service.KlausurService klausurService;
    @Autowired
    private de.studienplaner.service.StatistikService statistikService;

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

    /** Aktuelles Semester 3, gespeichert „1. Fachsemester im Sommer“: der Hinweis „Ein neues Semester …“ erscheint. */
    private Studiengang volles() {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.SOMMER);
        Long bereich = modulbereichService.modulbereichAnlegen(p.getId(), "Wahlpflichtbereich Informatik und Gesellschaft", 12, false, null, null, 0,
                Wertung.NORMAL, null).getId();
        for (int i = 1; i <= 8; i++) {
            String name = i == 1 ? "Einführung in die theoretischen Grundlagen der Beispielwissenschaften" : "Beispielfach " + i;
            Long id = modulService.modulAnlegen(p.getId(), name, 6, 3, i <= 3 ? bereich : null, Semesterlage.BEIDE, false, null).id();
            if (i <= 4) {
                modulService.einplanen(id, 3, 1, LocalDate.of(2027, 2, 10 + i), LocalTime.of(9, 0), null);
            } else {
                modulService.einplanen(id, 3);
            }
        }
        return p;
    }

    /** Die rechte Spalte wie im Menü: oben ein Platzhalter für „Heute“ (füllt den Rest), darunter die Box. */
    private static VBox spalte(SemesterBox box, Region heute) {
        VBox.setVgrow(heute, Priority.ALWAYS);
        VBox leiste = new VBox(12, heute, box);
        leiste.setMinWidth(TagesBox.BREITE);
        leiste.setPrefWidth(TagesBox.BREITE);
        leiste.setPrefHeight(820 - 260); // so hoch ist die rechte Spalte im Menü etwa (Kopf, Ränder, Statusleiste)
        Scene szene = new Scene(leiste, 1280, 820);
        szene.getStylesheets().add(SemesterBoxUiTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            leiste.applyCss();
            leiste.layout();
        }
        return leiste;
    }

    @Test
    void dieVolleBoxPasstInsMenueUndKuerztNieOhneTooltip() throws Exception {
        Studiengang p = volles();
        AtomicInteger planer = new AtomicInteger();
        fx(() -> {
            Region heute = new Region();
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), planer::incrementAndGet, () -> { }, x -> { });
            VBox leiste = spalte(box, heute);

            Bounds b = box.localToScene(box.getBoundsInLocal());
            assertThat(b.getMaxY()).as("Box im Fenster").isLessThanOrEqualTo(820);
            assertThat(heute.getHeight()).as("die Box Heute behält Platz für einige Zeilen").isGreaterThanOrEqualTo(180);
            List<String> texte = box.texteFuerTest();
            assertThat(texte).contains(SemesterBoxText.TITEL, "S3 WiSe 26/27", LernHeuteText.BOX_TITEL)
                    .anyMatch(t -> t.startsWith("Ein neues Semester hat begonnen"))
                    .noneMatch(t -> t.startsWith("⚠"));
            assertThat(texte).contains("Beispielfach 2").doesNotContain("Beispielfach 8"); // sortiert nach Termin, dann Name; nur sechs
            assertThat(box.erhoehenFuerTest()).isNotNull();
            assertThat(box.linkFuerTest(SemesterBoxText.weitere(2))).as("+2 weitere").isNotNull().satisfies(l -> l.fire());
            assertThat(planer.get()).as("der Link führt zum Klausur-Planer").isEqualTo(1);

            // Gekürzt wird nur mit Tooltip, der den vollen Text zeigt
            for (Node n : box.lookupAll(".label")) {
                if (n instanceof Label l && !SeitenPruefung.gekuerzt(l).isEmpty()) {
                    assertThat(l.getTooltip()).as("Tooltip für " + l.getText()).isNotNull();
                    assertThat(l.getTooltip().getText()).isEqualTo(l.getText());
                }
            }
            assertThat(box.lookupAll(".label").stream().filter(n -> n instanceof Label l && l.getText().startsWith("Einführung")).findFirst())
                    .as("der lange Name steht da").isPresent();
            leiste.getChildren().clear(); // abmelden: die Box liest ihr Profil bei jeder Meldung (Fortschrittsmelder)
            return null;
        });
    }

    @Test
    void erhoehenSetztDasSemesterUndGibtDasProfilWeiter() throws Exception {
        Studiengang p = volles();
        AtomicReference<Studiengang> neu = new AtomicReference<>();
        fx(() -> {
            SemesterBox box = new SemesterBox(studiengangService, null, p.getId(), () -> { }, () -> { }, neu::set);
            VBox leiste = spalte(box, new Region());
            box.erhoehenFuerTest().fire();
            leiste.getChildren().clear();
            return null;
        });
        assertThat(neu.get().getAktuellesSemester()).isEqualTo(4);
        DiesesSemester danach = studiengangService.diesesSemester(p.getId());
        assertThat(danach.hinweis()).isEmpty();
        assertThat(danach.module()).as("im neuen Semester ist noch nichts eingeplant").isEmpty();
    }

    @Test
    void derFilterDerModulseiteZeigtNurDiesesSemesterUndPasstBei1280x820() throws Exception {
        Studiengang p = volles();
        modulService.modulAnlegen(p.getId(), "Beispielfach Nie", 6, 3, null, Semesterlage.BEIDE, false, null);
        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(9);
            ansicht.diesesSemesterFuerTest().setSelected(true);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(8).noneMatch(z -> z.name().equals("Beispielfach Nie"));
            SeitenPruefung.pruefe("Module, Filter dieses Semester", ansicht);
            assertThat(SeitenPruefung.gekuerzt(ansicht.diesesSemesterFuerTest())).isEmpty();
            ansicht.diesesSemesterFuerTest().setSelected(false);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(9);
            return null;
        });
    }

    @Test
    void ohneModuleEinSatzMitLinkUndOhnePlanerKeinModulteil() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        AtomicInteger planer = new AtomicInteger();
        fx(() -> {
            SemesterBox mit = new SemesterBox(studiengangService, null, p.getId(), planer::incrementAndGet, () -> { }, x -> { });
            VBox leisteMit = spalte(mit, new Region());
            assertThat(mit.texteFuerTest()).contains(SemesterBoxText.KEINE_MODULE).doesNotContain(LernHeuteText.BOX_TITEL);
            mit.linkFuerTest(SemesterBoxText.ZUM_PLANER).fire();
            assertThat(planer.get()).isEqualTo(1);
            assertThat(SeitenPruefung.gekuerzt(mit)).isEmpty();

            SemesterBox ohne = new SemesterBox(studiengangService, null, p.getId(), null, null, x -> { });
            VBox leisteOhne = spalte(ohne, new Region());
            assertThat(ohne.texteFuerTest()).doesNotContain(SemesterBoxText.KEINE_MODULE);
            assertThat(ohne.linkFuerTest(SemesterBoxText.ZUM_PLANER)).isNull();
            leisteMit.getChildren().clear();
            leisteOhne.getChildren().clear();
            return null;
        });
    }
}
