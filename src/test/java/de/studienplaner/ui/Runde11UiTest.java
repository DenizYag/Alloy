package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.XYChart;
import javafx.scene.layout.StackPane;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 11 in der Oberfläche: die Diagramme mit den Trainingsdaten des Beispielprofils (erfunden; heute 21.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class, de.studienplaner.service.NachholenService.class,
        de.studienplaner.service.EntwurfService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, Runde11UiTest.Uhr.class})
@Tag("ui")
class Runde11UiTest {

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
    @Autowired
    private LifestyleService lifestyle;

    /** Runde 10 offen: Diagramme mit Trainingsdaten. Gym, Laufen und Gewicht zeigen Verläufe mit Punkten, lesbar, als Bild in target/bilder. */
    @Test
    void trainingsDiagrammeZeigenDieBeispieldatenUndSindLesbar() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        List<String> probleme = new ArrayList<>();
        Map<String, Integer> punkte = new LinkedHashMap<>();
        imFx(() -> {
            Map<String, Supplier<Parent>> seiten = new LinkedHashMap<>();
            seiten.put("gym", () -> new FitnessAnsicht(leben, p, () -> null));
            seiten.put("laufen", () -> new LaufAnsicht(leben, p));
            seiten.put("gewicht", () -> new GewichtAnsicht(leben, lifestyle, p));
            seiten.forEach((name, bau) -> {
                Parent seite = bau.get();
                StackPane huelle = new StackPane(seite);
                TabellenBild.szene(huelle, 1280, 820);
                punkte.put(name, punkte(seite));
                TabellenBild.speichern(huelle, "runde11-" + name);
                probleme.addAll(LesbarkeitPruefung.pruefe(name, bau.get()));
            });
        });
        assertThat(punkte).allSatisfy((name, anzahl) -> assertThat(anzahl).as(name).isGreaterThanOrEqualTo(8));
        assertThat(probleme).isEmpty();
    }

    /** Alle Datenpunkte aller Diagramme unter dem Knoten. */
    private static int punkte(Node knoten) {
        int summe = 0;
        if (knoten instanceof XYChart<?, ?> diagramm) {
            for (XYChart.Series<?, ?> reihe : diagramm.getData()) {
                summe += reihe.getData().size();
            }
        }
        if (knoten instanceof Parent eltern) {
            for (Node kind : eltern.getChildrenUnmodifiable()) {
                summe += punkte(kind);
            }
        }
        return summe;
    }

    /** Runde 11 (Prüfung 26.11.): die Startkarte mit Prozent und Status, lesbar auf dunklem Desktop; Bild target/bilder/startkarte.png. */
    @Test
    void startkarteZeigtProzentUndIstLesbar() throws Exception {
        java.util.List<String> probleme = new java.util.ArrayList<>();
        ImportAblaufTest.imFx(() -> {
            StartAnimation.Karte k = new StartAnimation.Karte();
            k.stand(0.46, 0.8, false);
            javafx.scene.Scene szene = new javafx.scene.Scene(k, StartAnimation.Karte.BREITE, StartAnimation.Karte.HOEHE,
                    javafx.scene.paint.Color.web("#2B2B30"));
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            k.applyCss();
            k.layout();
            assertThat(k.prozent.getText()).isEqualTo("46 %");
            // Runde 15: das Original-Icon mit runden Ecken
            assertThat(k.logo.getImage().getUrl()).endsWith(StartAnimation.Karte.BILD);
            assertThat(k.logo.getImage().isError()).isFalse();
            assertThat(k.logo.getClip()).isInstanceOf(javafx.scene.shape.Rectangle.class);
            assertThat(k.status.getText()).isEqualTo(de.studienplaner.service.FensterText.START_OBERFLAECHE);
            probleme.addAll(LesbarkeitPruefung.pruefeFenster("Startkarte", szene));
            TabellenBild.speichern(k, "startkarte");
        });
        assertThat(probleme).isEmpty();
    }
}
