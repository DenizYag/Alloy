package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Tabelle der Seite Module bei 1280 x 820 mit 55 erfundenen Modulen mit langen Namen und langen Bereichsnamen: kein "…" in einer
 * Zelle oder einem Spaltenkopf, kein Querscroller, nur die Spalte "Modul" wächst, das Kürzel steht statt des Namens (Tooltip: voller Name),
 * der Bereich zeigt seinen vollen Text.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, de.studienplaner.service.PlanerService.class,
        de.studienplaner.service.KalenderService.class, ModulTabelleBreitenTest.FesteUhr.class})
@Tag("ui")
class ModulTabelleBreitenTest {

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
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private StatistikService statistikService;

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
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static final String[] LANG = {"Einführung in die Beispieltheorie der angewandten Rechenkunst", "Grundlagen der erfundenen Systemarchitektur und Netzwerke",
            "Stochastik 1 für Beispielwissenschaften", "Beispielkunde II", "Physik", "Fortgeschrittene Methoden der Beispielstatistik und Datenanalyse"};

    /** 55 Module: lange Namen, drei Bereiche (zwei mit langem Namen), geplant, bestanden und nicht bestanden. */
    private Studiengang profilMit55Modulen() {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Breite", Abschluss.BACHELOR, 6, 180, 6, 0, 4, Semesterlage.WINTER);
        Long id = p.getId();
        Long b1 = modulbereichService.modulbereichAnlegen(id, "Freier Wahlbereich Beispielstudium", 12, true, null, null, 0).getId();
        Long b2 = modulbereichService.modulbereichAnlegen(id, "Informatik und Beispielmathematik", 60, true, null, null, 0).getId();
        Long b3 = modulbereichService.modulbereichAnlegen(id, "Pflicht", 30, true, null, null, 0).getId();
        Long[] bereiche = {b1, b2, b3};
        for (int i = 0; i < 55; i++) {
            String zusatz = i / LANG.length == 0 ? "" : " Teil " + (char) ('A' + i / LANG.length);
            ModulZeile z = modulService.modulAnlegen(id, LANG[i % LANG.length] + zusatz, 6, 1, bereiche[(i % LANG.length + i / LANG.length) % 3],
                    i % 4 == 0 || i % 7 == 0 || i % 3 == 0 || i == 10 ? Semesterlage.BEIDE : Semesterlage.WINTER, false, null);
            if (i % 4 == 0 || i % 7 == 0 || i == 10) {
                modulService.einplanen(z.id(), 1 + i % 5);
            }
            if (i % 7 == 0) {
                modulService.ergebnisAendern(modulService.versuche(z.id()).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
            } else if (i == 10) {
                modulService.ergebnisAendern(modulService.versuche(z.id()).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);
            }
        }
        return p;
    }

    @Test
    void dieTabelleZeigtKeinGekuerztesKeinenQuerscrollerUndNurDieSpalteModulWaechst() throws Exception {
        Studiengang p = profilMit55Modulen();

        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Module", ansicht); // 1280 x 820, drei Layoutläufe
            TableView<?> tabelle = (TableView<?>) ansicht.lookup(".table-view");

            assertThat(mass.gekuerzt()).as("kein … in einer Zelle oder einem Spaltenkopf").isEmpty();
            assertThat(tabelle.lookupAll(".scroll-bar").stream()
                    .filter(n -> n instanceof ScrollBar b && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && b.isVisible()).count())
                    .as("kein Querscroller").isZero();

            // nur "Modul" ist beweglich: Alle anderen Spalten sind fest (kleinste = größte Breite) und stehen genau auf ihrer Breite
            List<String> beweglich = new ArrayList<>();
            double summe = 0;
            for (TableColumn<?, ?> c : tabelle.getColumns()) {
                summe += c.getWidth();
                if (c.getMaxWidth() > c.getMinWidth() + 0.5) {
                    beweglich.add(c.getText());
                } else {
                    assertThat(c.getWidth()).as("feste Spalte '" + c.getText() + "'").isEqualTo(c.getMinWidth(), org.assertj.core.data.Offset.offset(0.6));
                }
            }
            assertThat(beweglich).as("nur eine Spalte wächst").containsExactly("Modul");
            assertThat(summe).as("alle Spalten passen in die Tabelle").isLessThanOrEqualTo(tabelle.getWidth());

            // Modul: das Kürzel statt des Namens (Tooltip: voller Name); Bereich: der volle Text
            List<String> kuerzel = new ArrayList<>();
            List<String> bereichTexte = new ArrayList<>();
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> zelle && zelle.getTableColumn() != null && !zelle.isEmpty()) {
                    if ("Modul".equals(zelle.getTableColumn().getText())) {
                        kuerzel.add(zelle.getText());
                        assertThat(zelle.getTooltip()).as("Tooltip mit dem vollen Namen bei " + zelle.getText()).isNotNull();
                        assertThat(zelle.getTooltip().getText()).isNotEqualTo(zelle.getText()).hasSizeGreaterThan(zelle.getText().length());
                    } else if ("Bereich".equals(zelle.getTableColumn().getText()) && zelle.getGraphic() instanceof Label chip) {
                        bereichTexte.add(chip.getText());
                    }
                }
            }
            assertThat(kuerzel).isNotEmpty().allSatisfy(text -> assertThat(text).hasSizeLessThanOrEqualTo(10).matches(".+-\\d+[b-z]?"));
            assertThat(bereichTexte).contains("Freier Wahlbereich Beispielstudium", "Informatik und Beispielmathematik");

            return null;
        });
    }

    @Test
    void auchBeiAnderenFensterbreitenOhneAuslassungspunkteSolangeDieSummeDerFestenSpaltenPasst() throws Exception {
        Studiengang p = profilMit55Modulen();

        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            SeitenPruefung.pruefe("Module", ansicht);
            TableView<?> tabelle = (TableView<?>) ansicht.lookup(".table-view");
            TableColumn<?, ?> modul = tabelle.getColumns().get(0);
            double fest = tabelle.getColumns().stream().skip(1).mapToDouble(TableColumn::getWidth).sum();
            assertThat(modul.getWidth()).as("für das Kürzel bleibt Platz (Spalte Modul)").isGreaterThanOrEqualTo(modul.getMinWidth());
            assertThat(fest + modul.getMinWidth()).as("die festen Spalten plus die Mindestbreite von Modul passen in die Tabelle")
                    .isLessThanOrEqualTo(tabelle.getWidth());
            return null;
        });
    }
}
