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

/** Runde 12 (Prüfung 26.11.2026) in der Oberfläche mit dem Beispielprofil und erfundenen Werten (heute 21.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class, de.studienplaner.service.NachholenService.class,
        de.studienplaner.service.EntwurfService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, Runde12DatenUiTest.Uhr.class})
@Tag("ui")
class Runde12DatenUiTest {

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

    /**
     * R10-8: Der IBAN-Teil des eigenen Kontos kommt aus dem Kontoauszug (Vorspann der CSV, nur 8 Zeichen); das Konten-Fenster zeigt ihn.
     * Ein Konto ohne Teil zeigt keinen Beispielwert „DE12…3456“ mehr, der wie eine Eingabe aussah.
     */
    @Test
    void kontoauszugBringtDenIbanTeilMitUndKontenZeigenIhn(@org.junit.jupiter.api.io.TempDir java.nio.file.Path ordner) throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        java.nio.file.Path mitIban = ordner.resolve("auszug-zweitkonto.csv");
        java.nio.file.Files.writeString(mitIban, String.join("\n", "Kontoinhaber;Max Muster", "IBAN;DE00 1234 5678 9000 0007",
                "Buchungstag;Verwendungszweck;Betrag", "03.11.2026;Beispiel Mensa;-4,50"));
        java.nio.file.Path ohneIban = ordner.resolve("auszug-drittkonto.csv");
        java.nio.file.Files.writeString(ohneIban, String.join("\n", "Buchungstag;Verwendungszweck;Betrag", "04.11.2026;Beispiel Kino;-9,00"));
        assertThat(LifestyleImporte.kontoauszug(leben, p, List.of(mitIban.toFile()), frage -> java.util.Optional.of("Zweitkonto"))).isPresent();
        assertThat(LifestyleImporte.kontoauszug(leben, p, List.of(ohneIban.toFile()), frage -> java.util.Optional.of("Drittkonto"))).isPresent();
        assertThat(leben.kontoIbanTeile(p)).containsEntry("Zweitkonto", "DE000007").doesNotContainKey("Drittkonto");
        imFx(() -> {
            KontenFenster k = KontenFenster.fuerTest(leben, p, () -> { });
            assertThat(k.feldFuerTest("Zweitkonto").getText()).isEqualTo("DE00…0007");
            assertThat(k.feldFuerTest("Drittkonto").getText()).isEmpty();
            assertThat(k.feldFuerTest("Drittkonto").getPromptText()).doesNotContain("DE12");
            assertThat(k.hatAenderungen()).isFalse();
        });
    }

    /**
     * R11-6: Gewicht zeigt standardmäßig die letzte Woche (Wahl bis 1 Jahr), beim Hover das Mittel des Abschnitts; die Ziel-Linie ist
     * kräftig, „Gewicht“ liegt breiter unter dem schmalen „Mittel 7 Tage“ (vorher verschwand sie darunter). Bild target/bilder/runde12-gewicht.png.
     */
    @Test
    void gewichtZeigtDieWocheMitMittelUndSichtbarenLinien() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        leben.zielgewichtSetzen(p, 74.0);
        List<String> probleme = new ArrayList<>();
        imFx(() -> {
            GewichtAnsicht seite = new GewichtAnsicht(leben, lifestyle, p);
            StackPane huelle = new StackPane(seite);
            TabellenBild.szene(huelle, 1280, 820);
            assertThat(seite.zeitraumFuerTest().getItems()).hasSize(5);
            assertThat(seite.zeitraumFuerTest().getValue()).isEqualTo(de.studienplaner.service.GewichtZeitraum.WOCHE);
            javafx.scene.chart.LineChart<?, ?> d = (javafx.scene.chart.LineChart<?, ?>) seite.lookup(".leben-diagramm");
            DiagrammSkala.Zeitachse achse = LebenBausteine.zeitachse(d);
            assertThat(achse.monate()).isFalse();
            assertThat(achse.bereich().oben() - achse.bereich().unten()).as("eine Woche plus je ein Tag Luft").isLessThanOrEqualTo(10);
            assertThat(punkte(seite)).as("Punkte der Woche").isGreaterThanOrEqualTo(8);
            double gewicht = ((javafx.scene.shape.Path) d.lookup(".default-color0.chart-series-line")).getStrokeWidth();
            double mittel = ((javafx.scene.shape.Path) d.lookup(".default-color1.chart-series-line")).getStrokeWidth();
            double ziel = ((javafx.scene.shape.Path) d.lookup(".default-color2.chart-series-line")).getStrokeWidth();
            assertThat(gewicht).isGreaterThan(mittel + 1);
            assertThat(ziel).isGreaterThanOrEqualTo(3);
            XYChart.Data<?, ?> letzter = ((javafx.scene.chart.XYChart<?, ?>) d).getData().get(0).getData().getLast();
            Object text = ((Supplier<?>) letzter.getNode().getProperties().get(DiagrammZeiger.TEXT)).get();
            assertThat(String.valueOf(text)).contains("Mittel (Woche): ");
            seite.zeitraumFuerTest().setValue(de.studienplaner.service.GewichtZeitraum.DREI_MONATE);
            javafx.scene.chart.LineChart<?, ?> d3 = (javafx.scene.chart.LineChart<?, ?>) seite.lookup(".leben-diagramm");
            assertThat(LebenBausteine.zeitachse(d3).monate()).as("3 Monate: Achse in Monaten").isTrue();
            TabellenBild.speichern(huelle, "runde12-gewicht");
            probleme.addAll(LesbarkeitPruefung.pruefe("gewicht", new GewichtAnsicht(leben, lifestyle, p)));
        });
        assertThat(probleme).isEmpty();
    }

    /** Sichtbare Punkte (Messungen) in einer Seite. */
    private static int punkte(Parent seite) {
        int summe = 0;
        for (Node n : seite.lookupAll(".leben-diagramm")) {
            for (XYChart.Series<?, ?> reihe : ((XYChart<?, ?>) n).getData()) {
                if (reihe.getName().equals("Gewicht")) {
                    summe += reihe.getData().size();
                }
            }
        }
        return summe;
    }
}
