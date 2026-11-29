package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PlanerZeile;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lauf Nachbesserung 8 (1280 x 820, simulierte Ereignisse, Heute = Fr 13.11.2026, erfundene Daten): A Datum, Uhrzeit und Ort der Prüfungstermine werden nur im
 * Formular geändert (Doppelklick auf die Zelle öffnet es mit vorgewähltem Feld, kein Zell-Eingabefeld); B kein Stine-Hinweis in der Heute-Karte, Knopf und Link
 * stehen vollständig in einer Zeile.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, Nachbesserung8Test.FesteUhr.class})
@Tag("ui")
class Nachbesserung8Test {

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
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PlanerService planerService;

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

    private static void rendern(Parent wurzel) {
        Scene szene = wurzel.getScene();
        if (szene.getStylesheets().isEmpty()) {
            szene.getStylesheets().add(Nachbesserung8Test.class.getResource("/studienplaner.css").toExternalForm());
        }
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    private static void doppelklick(Node ziel) {
        javafx.event.Event.fireEvent(ziel, new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 2, false, false, false, false, true,
                false, false, false, false, true, null));
    }

    private static TableCell<?, ?> zelle(TableView<?> tabelle, String spalte) {
        return alle(tabelle).stream().filter(n -> n instanceof TableCell<?, ?> z && !z.isEmpty() && z.getTableRow() != null && z.getTableRow().getItem() != null
                && z.getText() != null && !z.getText().isBlank() && z.getTableColumn() != null && spalte.equals(Formularbausteine.spaltenTitel(z.getTableColumn()))).map(n -> (TableCell<?, ?>) n).findFirst().orElseThrow();
    }

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    /** Ein Modul mit Prüfungstermin (Datum, Uhrzeit, Ort) im aktuellen Semester. */
    private Studiengang profilMitTermin(String name) {
        Studiengang p = studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int semester = p.getAktuellesSemester();
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul " + name, 6, semester, null, Semesterlage.BEIDE, false, null).id();
        LocalDate tag = SemesterDatum.pruefungsphase(semester, semester, klausurService.heute()).von().plusDays(2);
        modulService.einplanen(modul, semester, 1, tag, LocalTime.of(10, 0), "Raum 1");
        return p;
    }

    private static Stage zeigen(Node wurzel) {
        Scene szene = new Scene(new StackPane(wurzel), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(Nachbesserung8Test.class.getResource("/studienplaner.css").toExternalForm());
        Stage stage = new Stage();
        stage.setScene(szene);
        stage.show();
        rendern((Parent) szene.getRoot());
        return stage;
    }

    /** Doppelklick auf Datum, Uhrzeit, Ort: das Formular ist offen und das angeklickte Feld hat den Fokus; in der Tabelle steht kein Eingabefeld. */
    private static void pruefeVorwahl(TableView<?> tabelle, Supplier<VersuchFormular> formular) {
        for (String spalte : List.of("Datum", "Uhrzeit", "Ort")) {
            doppelklick(zelle(tabelle, spalte));
            VersuchFormular f = formular.get();
            assertThat(f).as("Doppelklick auf " + spalte + " öffnet das Formular").isNotNull();
            assertThat(f.getScene().getFocusOwner()).as("das Feld " + spalte + " ist vorgewählt").isSameAs(f.vorwahlFeldFuerTest(spalte));
        }
        assertThat(alle(tabelle).stream().filter(n -> n instanceof DatePicker || n instanceof TextField)).as("kein Zell-Eingabefeld").isEmpty();
    }

    // ---------------------------------------------------------------- A

    @Test
    void a_klausurUebersichtDoppelklickAufDatumUhrzeitOrtOeffnetDasFormularMitVorwahl() throws Exception {
        Studiengang p = profilMitTermin("Alpha");
        fx(() -> {
            KlausurAnsicht a = new KlausurAnsicht(klausurService, modulService, p);
            Stage stage = zeigen(a);
            try {
                pruefeVorwahl(a.tabelleFuerTest(), a::formularFuerTest);
                assertThat(texte(a)).as("Tipp-Zeile").contains(KlausurTerminText.TABELLE_TIPP);
                assertThat(texte(a)).noneMatch(t -> t.contains("ändert den Wert direkt"));
                a.bereitschaftSetzen(java.util.Map::of); // Runde 15: mit Lern-Planer nennt die Tipp-Zeile die Bereitschaft rechts
                assertThat(texte(a)).as("Tipp-Zeile mit Bereitschaft").contains(KlausurTerminText.UEBERSICHT_TIPP);
            } finally {
                stage.hide();
            }
            return null;
        });
    }

    @Test
    void a_klausurPlanerDoppelklickAufDatumOeffnetDasFormularMitVorwahl() throws Exception {
        Studiengang p = profilMitTermin("Beta");
        fx(() -> {
            PlanerSeite a = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, p.getAktuellesSemester());
            Stage stage = zeigen(a);
            try {
                TableView<?> tabelle = alle(a).stream().filter(n -> n instanceof TableView<?> t && !t.getItems().isEmpty() && t.getItems().get(0) instanceof PlanerZeile
                        && t.getColumns().stream().anyMatch(c -> "Datum".equals(Formularbausteine.spaltenTitel(c)))).map(n -> (TableView<?>) n).findFirst().orElseThrow();
                doppelklick(zelle(tabelle, "Datum"));
                VersuchFormular f = a.formularFuerTest();
                assertThat(f.getScene().getFocusOwner()).as("das Feld Datum ist vorgewählt").isSameAs(f.vorwahlFeldFuerTest("Datum"));
                assertThat(alle(tabelle).stream().filter(n -> n instanceof DatePicker || n instanceof TextField)).as("kein Zell-Eingabefeld").isEmpty();
                assertThat(texte(a)).as("Tipp-Zeile").contains(KlausurTerminText.TABELLE_TIPP);
            } finally {
                stage.hide();
            }
            return null;
        });
    }

    // ---------------------------------------------------------------- B

    @Test
    void b_heuteKarteOhneStineHinweisKnopfUndLinkLesbarInEinerZeile() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Gamma", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        modulService.modulAnlegen(p.getId(), "Beispielmodul Gamma", 6, p.getAktuellesSemester(), null, Semesterlage.BEIDE, false, null); // Klausur ohne Datum
        fx(() -> {
            TagesBox karte = new TagesBox(kalender, p.getId(), tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            karte.nachholenSetzen(() -> 2, () -> { });
            Stage stage = zeigen(karte);
            try {
                assertThat(texte(karte)).as("kein Stine-Hinweis").noneMatch(t -> t.contains("Stine"));
                Button nachholen = karte.nachholenKnopfFuerTest();
                Button oeffnen = alle(karte).stream().filter(n -> n instanceof Button b && "Im Kalender öffnen ›".equals(b.getText())).map(n -> (Button) n)
                        .findFirst().orElseThrow();
                assertThat(nachholen.getParent()).as("eine Zeile").isSameAs(oeffnen.getParent());
                for (Button b : List.of(nachholen, oeffnen)) {
                    double text = new javafx.scene.text.Text(b.getText()) {{ setFont(b.getFont()); }}.getLayoutBounds().getWidth();
                    assertThat(b.getWidth()).as("\"" + b.getText() + "\" nicht abgeschnitten").isGreaterThanOrEqualTo(text);
                }
                assertThat(SeitenPruefung.gekuerzt(karte)).isEmpty();
            } finally {
                stage.hide();
            }
            return null;
        });
    }

    @Test
    void b_quellcodeDerKarteKenntDenStineHinweisNicht() throws Exception {
        String karte = Files.readString(Path.of("src/main/java/de/studienplaner/ui/TagesBox.java"), StandardCharsets.UTF_8);
        String fx = Files.readString(Path.of("src/main/java/de/studienplaner/ui/StudienplanerFx.java"), StandardCharsets.UTF_8);
        assertThat(karte).doesNotContain("HINWEIS_TERMINE").doesNotContain("importHinweis");
        assertThat(fx).doesNotContain("importHinweisSetzen");
    }
}
