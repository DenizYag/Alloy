package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurZeile;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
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
 * Lauf Regeln-Anzeigen: Render-Proben bei 1280 x 820 mit dem Beispielprofil (erfundene Daten, Heute Fr 13.11.2026): Modul-Tabelle (Spalte Kommentar ganz sichtbar,
 * Semester im vollen Text, nichts mit „…“), Fenster „Überfälliges nachholen“ (Schalter für jede Wahl) und das Lernbilanz-Panel im Klausur-Planer.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, PlanerService.class,
        StatistikService.class, RegelnAnzeigenUiTest.Uhr.class})
@Tag("ui")
class RegelnAnzeigenUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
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
    @Autowired
    private NachholenService nachholenService;
    @Autowired
    private LernplanService lernplanService;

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

    private Studiengang profil() {
        Long id = beispiel.anlegen().profilId();
        return studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void modulTabelleZeigtKommentarGanzUndSemesterImVollenText() throws Exception {
        Studiengang p = profil();
        fx(() -> {
            ModulAnsicht seite = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Module", seite);
            assertThat(mass.gekuerzt()).as("nichts mit … gekürzt").isEmpty();
            @SuppressWarnings("unchecked")
            TableView<Object> tabelle = (TableView<Object>) alle(seite).stream().filter(n -> n instanceof TableView).findFirst().orElseThrow();
            TableColumn<Object, ?> kommentar = tabelle.getColumns().stream().filter(c -> "Kommentar".equals(c.getText())).findFirst().orElseThrow();
            double summe = tabelle.getVisibleLeafColumns().stream().mapToDouble(TableColumn::getWidth).sum();
            assertThat(summe).as("alle Spalten passen in die Tabelle, Kommentar eingeschlossen").isLessThanOrEqualTo(tabelle.getWidth() + 0.5);
            assertThat(kommentar.getWidth()).isGreaterThanOrEqualTo(kommentar.getMinWidth());
            List<String> semester = alle(tabelle).stream().filter(n -> n instanceof Labeled l && l.getText() != null && l.getText().matches("S\\d+ (WiSe|SoSe) .*"))
                    .map(n -> ((Labeled) n).getText()).toList();
            assertThat(semester).as("die Spalte Semester zeigt den vollen Text").isNotEmpty();
            assertThat(alle(tabelle)).noneMatch(n -> n instanceof Labeled l && l.getText() != null && l.getText().matches("S\\d+, S\\d+.*"));
            return null;
        });
    }

    @Test
    void nachholenFensterSchalterFuerJedeWahlOhneRoteMeldung() throws Exception {
        Studiengang p = profil();
        fx(() -> {
            NachholenDialog dialog = NachholenDialog.zeigen(null, nachholenService, p.getId(), () -> { });
            Parent wurzel = dialog.wurzelFuerTest();
            Scene szene = wurzel.getScene();
            szene.getRoot().applyCss();
            szene.getRoot().layout();
            assertThat(SeitenPruefung.gekuerzt(wurzel)).isEmpty();
            assertThat(alle(wurzel)).anyMatch(n -> n instanceof Labeled l && LernHeuteText.LIMIT_SCHALTER.equals(l.getText()));
            assertThat(alle(wurzel)).noneMatch(n -> n instanceof Labeled l && l.getText() != null && l.getText().contains("Nur bei"));
            Bounds b = wurzel.getLayoutBounds();
            assertThat(b.getWidth()).isLessThanOrEqualTo(SeitenPruefung.BREITE);
            assertThat(b.getHeight()).isLessThanOrEqualTo(SeitenPruefung.HOEHE);
            return null;
        });
    }

    @Test
    void lernbilanzPanelImKlausurPlanerRendertOhneKuerzung() throws Exception {
        Studiengang p = profil();
        List<KlausurZeile> zeilen = klausurService.klausurUebersicht(p.getId(), true);
        fx(() -> {
            for (KlausurZeile z : zeilen) {
                KlausurStatistikFeld feld = new KlausurStatistikFeld(() -> { });
                feld.lernbilanzSetzen(lernplanService::lernbilanzPanel, () -> { }, b -> { });
                feld.zeigen(klausurService.klausurStatistik(z.versuchId()), z.versuchId());
                BorderPane rahmen = new BorderPane();
                feld.setPrefWidth(RechtesFeld.BREITE);
                rahmen.setRight(feld);
                Scene szene = new Scene(rahmen, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
                szene.getStylesheets().add(RegelnAnzeigenUiTest.class.getResource("/studienplaner.css").toExternalForm());
                for (int i = 0; i < 3; i++) {
                    rahmen.applyCss();
                    rahmen.layout();
                }
                assertThat(SeitenPruefung.gekuerzt(rahmen)).as(z.modulName()).isEmpty();
                assertThat(feld.localToScene(feld.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(SeitenPruefung.BREITE + 0.5);
            }
            return null;
        });
    }
}
