package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KlausurService;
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
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 3, P9 (Oberfläche): Die Kalender-Suche findet beim Tippen, springt zum Tag, ✕ und Esc leeren sie; Render-Proben der Karte "Heute", der Box und des
 * Kalenders mit Suche bei 1280 x 820. Erfundene Daten, feste Uhr (09.11.2026, 12:00).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class, ModulbereichService.class, EinstellungService.class,
        LernplanService.class, EntwurfService.class, KalenderSucheUiTest.FesteUhr.class})
@Tag("ui")
class KalenderSucheUiTest {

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
            return Clock.fixed(Instant.parse("2026-11-09T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);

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
    private MaterialplanService material;
    @Autowired
    private NachholenService nachholen;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private EinstellungService einstellungService;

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
        szene.getStylesheets().add(KalenderSucheUiTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        return szene;
    }

    private Studiengang profil() {
        return studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private Long modulMitPruefung(Studiengang p, String name) {
        Long modul = modulService.modulAnlegen(p.getId(), name, 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
        return modul;
    }

    private void blatt(Studiengang p, Long modul, String titel, int fristVorTagen) {
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, modul, null, null, null, null, null, null, null, null,
                LocalTime.of(10, 0), null, null, HEUTE.minusDays(fristVorTagen), LocalTime.of(10, 0), HEUTE.minusDays(fristVorTagen + 7)));
    }

    private void einheit(Studiengang p, Long modul, String titel, int vorTagen) {
        LocalDate tag = HEUTE.minusDays(vorTagen);
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), LocalTime.of(9, 0),
                LocalTime.of(10, 30), tag, tag, null, null, null, null, null, null), true);
    }

    /** Hängt die Seite aus ihrer Szene aus: Ein sichtbares, unvollständiges Formular würde sonst spätere Tests zu einer echten Rückfrage zwingen (FehlerKonzept.zuletzt). */
    private static void loesen(Node seite) {
        if (seite.getScene() != null) {
            seite.getScene().setRoot(new javafx.scene.layout.Pane());
        }
    }

    // ---------------------------------------------------------------- P9

    @Test
    void dieKalenderSucheFindetBeimTippenSpringtZumTagUndXUndEscLeerenSieWieder() throws Exception {
        Studiengang p = profil();
        Long modul = modulMitPruefung(p, "Beispielmodul Suche");
        blatt(p, modul, "Zebrastreifen Blatt", 3);
        blatt(p, modul, "Anderes Zeug", 20);

        fx(() -> {
            KalenderAnsicht ansicht = new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { });
            szene(ansicht);
            KalenderSuchliste liste = ansicht.suchlisteFuerTest();
            assertThat(liste.isVisible()).as("ohne Suche keine Trefferliste").isFalse();

            ansicht.sucheFeldFuerTest().setText("ZEBRA");
            assertThat(liste.isVisible()).isTrue();
            assertThat(liste.texteFuerTest()).as("Datum als Überschrift, ein Treffer").hasSize(2);
            assertThat(liste.texteFuerTest().get(1)).contains("Zebrastreifen Blatt");
            assertThat(liste.texteFuerTest().get(0)).matches("[A-Z][a-z] \\d\\d\\.\\d\\d\\.\\d{4}");
            liste.trefferKlickenFuerTest(0);
            LocalDate freigabe = HEUTE.minusDays(10);
            assertThat(ansicht.gewaehlterTagFuerTest()).as("der Kalender springt zum Tag des Treffers").isEqualTo(freigabe);

            Button x = alle(ansicht).stream().filter(n -> n instanceof Button b && "✕".equals(b.getText())).map(n -> (Button) n).findFirst().orElseThrow();
            assertThat(x.isVisible()).isTrue();
            x.fire();
            assertThat(ansicht.sucheFeldFuerTest().getText()).isEmpty();
            assertThat(liste.isVisible()).as("Trefferliste weg, die Tagesliste kommt zurück").isFalse();

            ansicht.sucheFeldFuerTest().setText("qqqqq");
            assertThat(liste.texteFuerTest()).containsExactly("Keine Einträge gefunden.");
            Event.fireEvent(ansicht.sucheFeldFuerTest(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
            assertThat(ansicht.sucheFeldFuerTest().getText()).as("Esc leert das Feld").isEmpty();
            loesen(ansicht);
            return null;
        });
    }

    // ---------------------------------------------------------------- Render-Proben 1280 x 820

    @Test
    void dieKarteHeuteDieBoxUndDerKalenderMitSucheRendernBei1280x820OhneAbgeschnittenesUndOhneGesamtScroll() throws Exception {
        Studiengang p = profil();
        Long modul = modulMitPruefung(p, "Beispielmodul Render");
        blatt(p, modul, "Blatt Render", 3);
        einheit(p, modul, "Einheit Render", 2);

        fx(() -> {
            TagesBox karte = new TagesBox(kalender, p.getId(), tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            karte.ueberfaelligSetzen(() -> nachholen.ueberfaelligeZeilen(p.getId()));
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { }); // Runde 13 (P4): neue Box
            VBox menue = new VBox(12, karte, box);
            SeitenPruefung.pruefe("Karte Heute und Box mit Überfälligem", menue);
            assertThat(SeitenPruefung.gekuerzt(menue)).as("nichts abgeschnitten").isEmpty();

            KalenderAnsicht ansicht = new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { });
            ansicht.sucheFeldFuerTest().setText("render");
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Kalender mit Suche", ansicht);
            assertThat(mass).isNotNull();
            assertThat(SeitenPruefung.gekuerzt(ansicht.suchlisteFuerTest())).as("in der Trefferliste ist nichts abgeschnitten").isEmpty();
            assertThat(ansicht.suchlisteFuerTest().isVisible()).isTrue();
            loesen(ansicht);
            loesen(menue);
            return null;
        });
    }
}
