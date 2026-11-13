package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.CheckBox;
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
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2-B4 Punkt 1: Die Spalte "Lernplan" der Klausurübersicht (gleicher Baustein wie im Klausur-Planer: {@link HakenSpalte#anzeige}),
 * der Plan wird je Semester der Zeile abgefragt; "Modul" ist die einzige wachsende Spalte, bei 1280 x 820 scrollt nichts.
 * Fester Tag: 10.02.2027 (Wintersemester 2026/27, heutiges Semester 3). Erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class,
        de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.EinstellungService.class,
        KlausurLernplanSpalteTest.FesteUhr.class})
@Tag("ui")
class KlausurLernplanSpalteTest {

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

    private Long einplanen(Long modulId, int semester) {
        modulService.einplanen(modulId, semester, 1);
        return modulService.versuche(modulId).stream().filter(v -> v.semester() != null && v.semester() == semester).findFirst().orElseThrow().id();
    }

    @Test
    void hakenJeSemesterDerZeileTooltipNennenDenPlanUndNurModulWaechst() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Epsilon", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long mathe = modulService.modulAnlegen(p.getId(), "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        Long info = modulService.modulAnlegen(p.getId(), "Info", 6, null, null, Semesterlage.BEIDE, false, null).id();
        Long mathe2 = einplanen(mathe, 2);
        modulService.ergebnisAendern(mathe2, Versuchsergebnis.NICHT_BESTANDEN, null);
        einplanen(mathe, 3);
        einplanen(info, 3);

        List<String> abgefragt = new ArrayList<>();
        List<String> breiten = new ArrayList<>();
        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            // Plan "Mein Plan" nur im Semester 3, dort nur mit Mathe: im Semester 2 ist Mathe in keinem Plan
            ansicht.lernplanNamenSetzen(nr -> {
                abgefragt.add("S" + nr);
                return nr == 3 ? Map.of(mathe, "Mein Plan") : Map.of();
            });
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Klausurübersicht mit Lernplan-Spalte", ansicht);
            assertThat(mass.gekuerzt()).as("nichts mit … gekürzt").isEmpty();

            TableView<?> tabelle = ansicht.tabelleFuerTest();
            TableColumn<?, ?> haken = tabelle.getColumns().stream().filter(s -> LernplanText.PLANER_SPALTE.equals(s.getText())).findFirst()
                    .orElseThrow();
            List<String> zeilen = new ArrayList<>();
            for (var n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == haken && !z.isEmpty()
                        && z.getTableRow().getItem() instanceof de.studienplaner.service.KlausurGruppen.Eintrag e && !e.istKopf()) {
                    boolean an = z.getGraphic() instanceof CheckBox box && box.isSelected() && box.isMouseTransparent();
                    zeilen.add("S" + e.zeile().semester() + " " + e.zeile().modulName() + ": " + (an ? "Haken " + z.getTooltip().getText() : "kein Haken"));
                }
            }
            assertThat(zeilen).containsExactlyInAnyOrder(
                    "S3 Mathe: Haken " + LernplanText.imPlanTipp("Mein Plan"),
                    "S3 Info: kein Haken",
                    "S2 Mathe: kein Haken");
            assertThat(abgefragt).as("der Plan wird je Semester der Zeile gefragt, je Semester einmal").containsExactlyInAnyOrder("S2", "S3");

            // Breiten: nur eine Spalte wächst, die Summe passt in die Tabelle, keine waagerechte Leiste
            for (TableColumn<?, ?> s : tabelle.getColumns()) {
                breiten.add(Formularbausteine.spaltenTitel(s) + " " + Math.round(s.getWidth()));
            }
            List<String> wachsend = tabelle.getColumns().stream().filter(s -> s.getMinWidth() != s.getMaxWidth())
                    .map(Formularbausteine::spaltenTitel).toList();
            assertThat(wachsend).as("nur eine Spalte wächst").containsExactly("Ort");
            double summe = tabelle.getColumns().stream().mapToDouble(TableColumn::getWidth).sum();
            assertThat(summe).as("Spalten passen in die Tabelle (" + breiten + ")").isLessThanOrEqualTo(tabelle.getWidth());
            boolean waagerecht = tabelle.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar b
                    && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && b.isVisible());
            assertThat(waagerecht).as("kein Scrollen nach rechts").isFalse();
            double modul = tabelle.getColumns().stream().filter(s -> "Modul".equals(Formularbausteine.spaltenTitel(s))).findFirst().orElseThrow()
                    .getWidth();
            // Nachbesserung 6: Modul fest nach Kürzel-Länge, höchstens MODUL_BREITE (vorher genau 140)
            assertThat(modul).as("Modul fest nach Kürzel, höchstens 140").isLessThanOrEqualTo(KlausurAnsicht.MODUL_BREITE);
            double ort = tabelle.getColumns().stream().filter(s -> "Ort".equals(Formularbausteine.spaltenTitel(s))).findFirst().orElseThrow()
                    .getWidth();
            assertThat(ort).as("Ort bekommt den freien Platz").isGreaterThan(KlausurAnsicht.ORT_MIN);
            System.out.println("MESSUNG Klausurübersicht 1280x820: Tabelle " + Math.round(tabelle.getWidth()) + " px; " + breiten);
            return null;
        });
    }
}
