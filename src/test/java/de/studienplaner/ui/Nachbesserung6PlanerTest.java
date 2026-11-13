package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollBar;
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
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 6, Fehler B (Klausur-Planer aus dem Lern-Planer: nach dem Speichern "Zurück zum Lern-Planer") und D (Tabellen "Versuch einplanen" und
 * Klausurübersicht bei 1280 × 820 mit dem Beispielprofil: alle Spalten sichtbar, kein Querscroller, nur eine Spalte wächst, nicht "Modul"). Feste Uhr
 * (Fr 13.11.2026), nur erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class,
        StatistikService.class, ModulbereichService.class, EinstellungService.class, Nachbesserung6PlanerTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung6PlanerTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private PlanerService planerService;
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

    private static Button knopf(Node wurzel, String text) {
        return alle(wurzel).stream().filter(n -> n instanceof Button b && text.equals(b.getText())).map(n -> (Button) n).findFirst().orElse(null);
    }

    private Studiengang profil(Long id) {
        return studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    // ---------------------------------------------------------------- B

    @Test
    void b_ausDemLernPlanerNachDemSpeichernZurueckZumLernPlaner() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Pi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Rueckweg", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3, 1, null, null, null); // geplant ohne Termin
        Long versuchId = modulService.versuche(modul).get(0).id();
        AtomicInteger zurueck = new AtomicInteger();

        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            // derselbe Einstieg wie StudienplanerFx beim PlanerEinstieg aus dem Lern-Planer (zurueckKnopf = true)
            planer.zurueckZumLernplanerSetzen(zurueck::incrementAndGet);
            planer.abbrechenRueckwegSetzen(zurueck::incrementAndGet);
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            planer.versuchBearbeiten(versuchId);
            String datum = de.studienplaner.service.SemesterDatum.pruefungsphase(3, p.getAktuellesSemester(), klausurService.heute()).von()
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            planer.formularFuerTest().datumSetzenFuerTest(datum);
            assertThat(planer.formularFuerTest().speichern()).as("gespeichert").isTrue();

            Button zurueckKnopf = knopf(planer.formularFuerTest(), de.studienplaner.service.LernplanText.ZURUECK_ZUM_LERNPLANER);
            assertThat(zurueckKnopf).as("nach dem Speichern heißt der Knopf 'Zurück zum Lern-Planer'").isNotNull();
            assertThat(knopf(planer.formularFuerTest(), "Abbrechen")).isNull();
            zurueckKnopf.fire();
            assertThat(zurueck.get()).as("der Knopf führt zurück").isEqualTo(1);
            planer.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }

    @Test
    void b_vonAnderswoBleibtNachDemSpeichernAbbrechen() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Sigma", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Anderswo", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3, 1, null, null, null);
        Long versuchId = modulService.versuche(modul).get(0).id();

        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            planer.abbrechenRueckwegSetzen(() -> { }); // vom Modul-Panel: kein Knopf "Zurück zum Lern-Planer"
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            planer.versuchBearbeiten(versuchId);
            String datum = de.studienplaner.service.SemesterDatum.pruefungsphase(3, p.getAktuellesSemester(), klausurService.heute()).von()
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            planer.formularFuerTest().datumSetzenFuerTest(datum);
            assertThat(planer.formularFuerTest().speichern()).isTrue();
            assertThat(knopf(planer.formularFuerTest(), "Abbrechen")).isNotNull();
            assertThat(knopf(planer.formularFuerTest(), de.studienplaner.service.LernplanText.ZURUECK_ZUM_LERNPLANER)).isNull();
            planer.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }

    // ---------------------------------------------------------------- D

    /** Alle Spalten sichtbar, kein Querscroller, genau eine wachsende Spalte (nicht Modul), Modul nicht breiter als 140. */
    private static void spaltenPruefen(String name, TableView<?> tabelle) {
        Node clip = tabelle.lookup(".clipped-container");
        double sichtbar = clip == null ? tabelle.getWidth() : clip.getLayoutBounds().getWidth();
        List<String> breiten = new ArrayList<>();
        double summe = 0;
        for (TableColumn<?, ?> s : tabelle.getColumns()) {
            breiten.add(Formularbausteine.spaltenTitel(s) + " " + Math.round(s.getWidth()));
            summe += s.getWidth();
        }
        assertThat(summe).as(name + ": alle Spalten sichtbar (sichtbar " + Math.round(sichtbar) + " px; " + breiten + ")").isLessThanOrEqualTo(sichtbar + 0.5);
        assertThat(tabelle.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar b
                && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && b.isVisible())).as(name + ": kein Querscroller").isFalse();
        List<String> wachsend = tabelle.getColumns().stream().filter(s -> s.getMaxWidth() > s.getMinWidth() + 0.5).map(Formularbausteine::spaltenTitel).toList();
        assertThat(wachsend).as(name + ": nur eine Spalte wächst").hasSize(1).doesNotContain("Modul");
        TableColumn<?, ?> modul = tabelle.getColumns().stream().filter(s -> "Modul".equals(Formularbausteine.spaltenTitel(s))).findFirst().orElseThrow();
        assertThat(modul.getWidth()).as(name + ": Modul fest nach Kürzel").isLessThanOrEqualTo(140);
        System.out.println("MESSUNG N6 " + name + ": sichtbar " + Math.round(sichtbar) + " px; " + breiten);
    }

    private static TableView<?> tabelleMit(Node wurzel, String spalte) {
        return alle(wurzel).stream().filter(n -> n instanceof TableView<?> t && !(n instanceof javafx.scene.control.TreeTableView)
                        && t.getColumns().stream().anyMatch(c -> spalte.equals(Formularbausteine.spaltenTitel(c))))
                .map(n -> (TableView<?>) n).findFirst().orElseThrow();
    }

    @Test
    void d_versuchEinplanenUndKlausuruebersichtZeigenAlleSpaltenBei1280x820() throws Exception {
        Long id = beispiel.anlegen().profilId();
        Studiengang p = profil(id);
        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { },
                    p.getAktuellesSemester());
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            spaltenPruefen("Versuch einplanen", tabelleMit(planer, "Datum"));
            planer.getScene().setRoot(new javafx.scene.layout.Pane());

            KlausurAnsicht klausuren = new KlausurAnsicht(klausurService, modulService, p);
            SeitenPruefung.pruefe("Klausurübersicht", klausuren);
            spaltenPruefen("Klausurübersicht", tabelleMit(klausuren, "Ort"));
            klausuren.getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }
}
