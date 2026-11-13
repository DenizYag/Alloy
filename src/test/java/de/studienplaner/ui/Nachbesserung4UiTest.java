package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 4 (Oberfläche mit Datenbank): Q1 der Klausur-Planer öffnet im Bearbeiten-Zustand und "Abbrechen" führt mit einem Klick zurück, Q2 Platzhalter im
 * Feld der Frist, Q7 "Jedes Semester" in der Tabelle Module, Q9 Bereich in der Tabelle des Klausur-Planers ohne "…". Erfundene Daten, feste Uhr (15.10.2026).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, PlanerService.class, StatistikService.class, ModulbereichService.class, EinstellungService.class,
        de.studienplaner.service.LernplanService.class, de.studienplaner.service.EntwurfService.class, de.studienplaner.service.NachholenService.class,
        Nachbesserung4UiTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung4UiTest {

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
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private MaterialplanService material;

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

    private static List<Node> alle(Node wurzel) {
        List<Node> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    private static Scene szene(Parent wurzel) {
        Scene szene = new Scene(wurzel, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(Nachbesserung4UiTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        return szene;
    }

    private static TableView<?> tabelleMit(Node wurzel, String spalte) {
        return alle(wurzel).stream().filter(n -> n instanceof TableView<?> t && t.getColumns().stream().anyMatch(c -> spalte.equals(c.getText()))
                && !(n instanceof javafx.scene.control.TreeTableView)).map(n -> (TableView<?>) n).findFirst().orElseThrow();
    }

    // ---------------------------------------------------------------- Q1

    @Test
    void q1_derPlanerOeffnetImBearbeitenZustandDesGeplantenVersuchsUndEinKlickAufAbbrechenFuehrtZurueck() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Nu", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Q1", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3, 1, null, null, null); // geplant ohne Termin
        Long versuchId = modulService.versuche(modul).get(0).id();
        AtomicInteger zurueck = new AtomicInteger();

        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            planer.abbrechenRueckwegSetzen(zurueck::incrementAndGet);
            szene(planer);

            planer.versuchBearbeiten(versuchId);

            assertThat(planer.formularFuerTest().bearbeiteterVersuchId()).as("der Versuch steht im Formular").isEqualTo(versuchId);
            assertThat(texte(planer)).contains("Versuch bearbeiten · Beispielmodul Q1");
            TableView<?> tabelle = tabelleMit(planer, "Datum");
            assertThat(tabelle.getSelectionModel().getSelectedItem()).as("die Zeile ist gewählt, als hätte man sie angeklickt").isNotNull();
            assertThat(planer.gewaehltesSemesterFuerTest()).isEqualTo(3);

            Button abbrechen = alle(planer.formularFuerTest()).stream().filter(n -> n instanceof Button b && "Abbrechen".equals(b.getText())).map(n -> (Button) n)
                    .findFirst().orElseThrow();
            abbrechen.fire();
            assertThat(zurueck.get()).as("ein Klick: Bearbeitung beendet UND zurück zum Ausgangsort").isEqualTo(1);
            assertThat(planer.formularFuerTest().bearbeiteterVersuchId()).isNull();
            planer.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }

    @Test
    void q1_einVersuchDenEsImSemesterNichtGibtLaesstDasFormularLeer() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Xi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            szene(planer);
            planer.versuchBearbeiten(987654L);
            assertThat(planer.formularFuerTest().bearbeiteterVersuchId()).isNull();
            planer.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }

    // ---------------------------------------------------------------- Q2

    @Test
    void q2_dasLeereFeldDerFristZeigtGrauTageNullBis90() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Omikron", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Frist", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Frist", LocalDate.of(2027, 2, 15));
            try {
                javafx.scene.control.TextField feld = dialog.fristFeldFuerTest();
                feld.setText("");
                assertThat(feld.getPromptText()).isEqualTo("Tage, 0–90").doesNotContain("…");
                feld.getScene().getRoot().applyCss();
                feld.getScene().getRoot().layout();
                javafx.scene.text.Text probe = new javafx.scene.text.Text(feld.getPromptText());
                probe.setFont(feld.getFont());
                assertThat(probe.getLayoutBounds().getWidth()).as("der Platzhalter passt ganz ins Feld").isLessThan(feld.getWidth() - 10);
                feld.setText("7");
                assertThat(feld.getText()).isEqualTo("7"); // mit Wert ist der Platzhalter weg, Ziffern gehen weiter
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    // ---------------------------------------------------------------- Q7

    @Test
    void q7_inJedemSemesterGeplantZeigtJedesSemesterSonstBleibtDieListe() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Pi", Abschluss.BACHELOR, 2, 60, 2, 0, 4, Semesterlage.WINTER);
        Long alle = modulService.modulAnlegen(p.getId(), "Beispielmodul In Allen", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        Long einzeln = modulService.modulAnlegen(p.getId(), "Beispielmodul Einzeln", 6, 1, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(alle, 1, 1, null, null, null, GeplantRegel.Wahl.BEIDE_LASSEN);
        modulService.einplanen(alle, 2, 1, null, null, null, GeplantRegel.Wahl.BEIDE_LASSEN);
        modulService.einplanen(einzeln, 2, 1, null, null, null);

        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            szene(ansicht);
            TableView<?> tabelle = ansicht.tabelleFuerTest();
            List<String> zellen = new ArrayList<>();
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() != null && z.getTableColumn().getGraphic() != null && texte(z.getTableColumn().getGraphic()).contains("Semester")
                        && z.getText() != null && !z.isEmpty()) {
                    zellen.add(z.getText());
                }
            }
            assertThat(zellen).as("Zellen: " + zellen).contains("Alle Semester");
            assertThat(zellen).anySatisfy(t -> assertThat(t).startsWith("S2").doesNotContain(","));
            assertThat(zellen).allSatisfy(t -> assertThat(t).doesNotContain("…"));
            return null;
        });
    }

    // ---------------------------------------------------------------- Q9

    @Test
    void q9_dieTabelleImKlausurPlanerZeigtDenBereichGanzNurModulWaechst() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Rho", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        String lang = "Mathematische Grundlagen der Beispielwissenschaft";
        Long bereich = modulbereichService.modulbereichAnlegen(p.getId(), lang, 30, true, null, null, 0).getId();
        Long kurz = modulbereichService.modulbereichAnlegen(p.getId(), "Wahl", 12, true, null, null, 0).getId();
        for (int i = 0; i < 4; i++) {
            Long id = modulService.modulAnlegen(p.getId(), "Beispielmodul Kopf " + i, 6, 3, i % 2 == 0 ? bereich : kurz, Semesterlage.BEIDE, false, null).id();
            modulService.einplanen(id, 3, 1, null, null, null);
        }

        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            szene(planer);
            TableView<?> tabelle = tabelleMit(planer, "Datum");

            List<String> chips = new ArrayList<>();
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() != null && "Bereich".equals(z.getTableColumn().getText()) && z.getGraphic() instanceof Label chip) {
                    chips.add(chip.getText());
                    assertThat(chip.getWidth()).as("der Chip ist nicht beschnitten").isLessThanOrEqualTo(z.getWidth() + 0.5);
                    for (Node t : chip.lookupAll(".text")) {
                        if (t instanceof javafx.scene.text.Text text && !text.getText().isEmpty()) {
                            assertThat(text.getText()).doesNotContain("…"); // Nachbesserung 6: ein langer Name bricht um
                        }
                    }
                }
            }
            assertThat(chips).contains(lang, "Wahl");
            List<String> beweglich = new ArrayList<>();
            for (TableColumn<?, ?> c : tabelle.getColumns()) {
                if (c.getMaxWidth() > c.getMinWidth() + 0.5) {
                    beweglich.add(c.getText());
                }
            }
            assertThat(beweglich).as("nur eine Spalte wächst (Nachbesserung 6: nicht Modul)").containsExactly("Bereich");
            assertThat(tabelle.lookupAll(".scroll-bar").stream()
                    .filter(n -> n instanceof ScrollBar b && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && b.isVisible()).count())
                    .as("kein Querscroller").isZero();
            planer.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }
}
