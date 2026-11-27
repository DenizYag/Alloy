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
 * Nachbesserung 3 (Oberfläche): Frist nur Ziffern (P2), Klausur-Planer mit vorgewähltem Modul und "Abbrechen" zurück (P1), Karte "Heute" und Box mit
 * Überfälligem, sofort aktuell (P7). Erfundene Daten, feste Uhr (09.11.2026, 12:00).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class, ModulbereichService.class, EinstellungService.class,
        LernplanService.class, EntwurfService.class, Nachbesserung3UiTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung3UiTest {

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
        szene.getStylesheets().add(Nachbesserung3UiTest.class.getResource("/studienplaner.css").toExternalForm());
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

    // ---------------------------------------------------------------- P2

    @Test
    void dieFristNimmtNurZiffernAnUndEinWertUeber90BleibtEinFeldfehler() throws Exception {
        Studiengang p = profil();
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Frist", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Frist", LocalDate.of(2027, 2, 15));
            try {
                javafx.scene.control.TextField feld = dialog.fristFeldFuerTest();
                feld.setText("7");
                feld.selectAll();
                feld.replaceSelection("a");
                assertThat(feld.getText()).as("Buchstaben werden nicht eingetragen").isEqualTo("7");
                feld.selectAll();
                feld.replaceSelection("-5");
                assertThat(feld.getText()).as("Minus wird nicht eingetragen").isEqualTo("7");
                feld.selectAll();
                feld.replaceSelection("1,5");
                assertThat(feld.getText()).as("Komma wird nicht eingetragen").isEqualTo("7");
                feld.replaceText(0, feld.getLength(), "1234");
                assertThat(feld.getText()).as("höchstens drei Ziffern").isEqualTo("7");
                feld.selectAll();
                feld.replaceSelection("95");
                assertThat(feld.getText()).as("Ziffern gehen").isEqualTo("95");
                assertThat(dialog.speichernFuerTest()).as("über 90: Feldfehler, nichts gespeichert").isFalse();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    // ---------------------------------------------------------------- P1

    @Test
    void derKlausurPlanerOeffnetMitVorgewaehltemModulUndAbbrechenFuehrtEinmalZurueck() throws Exception {
        Studiengang p = profil();
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Planer", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        int semester = Math.max(1, p.getAktuellesSemester());
        AtomicInteger zurueck = new AtomicInteger();

        fx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, semester);
            planer.abbrechenRueckwegSetzen(zurueck::incrementAndGet);
            szene(planer);
            planer.modulVorwaehlen(modul);
            assertThat(planer.gewaehltesSemesterFuerTest()).as("passendes Semester").isEqualTo(semester);
            assertThat(planer.formularFuerTest().gewaehltesModulFuerTest()).as("Modul vorgewählt").isNotNull();
            assertThat(planer.formularFuerTest().gewaehltesModulFuerTest().id()).isEqualTo(modul);
            assertThat(planer.formularFuerTest().hatAenderungen()).as("die Vorwahl zählt nicht als Änderung").isFalse();

            Button abbrechen = alle(planer.formularFuerTest()).stream().filter(n -> n instanceof Button b && "Abbrechen".equals(b.getText())).map(n -> (Button) n)
                    .findFirst().orElseThrow();
            abbrechen.fire();
            assertThat(zurueck.get()).as("Abbrechen führt zurück").isEqualTo(1);
            planer.getScene().setRoot(new javafx.scene.layout.Pane()); // kein sichtbares Formular für spätere Tests hinterlassen
            return null;
        });
    }

    // ---------------------------------------------------------------- P7

    @Test
    void dieKarteHeuteZeigtUeberfaelligesDieBoxZaehltBeideUndEinHakenAktualisiertSofort() throws Exception {
        fx(() -> { Fortschrittsmelder.zuruecksetzenFuerTest(); return null; }); // Anzeigen früherer Tests (geschlossener Kontext) abmelden
        Studiengang p = profil();
        Long modul = modulMitPruefung(p, "Beispielmodul Heute");
        blatt(p, modul, "Blatt Eins", 3);
        einheit(p, modul, "Wiederholung Alpha", 2);
        KalenderTermin blatt = nachholen.ueberfaelligeZeilen(p.getId()).stream().filter(z -> "Blatt Eins".equals(z.titel())).findFirst().orElseThrow().termin();

        fx(() -> {
            TagesBox karte = new TagesBox(kalender, p.getId(), tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            karte.ueberfaelligSetzen(() -> nachholen.ueberfaelligeZeilen(p.getId()));
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { }); // Runde 13 (P4): neue Box
            VBox huelle = new VBox(karte, box);
            szene(huelle);

            List<String> kartenTexte = texte(karte.eintraegeFuerTest());
            assertThat(kartenTexte.get(0)).as("Abschnitt Überfällig steht oben").isEqualTo(LernHeuteText.UEBERFAELLIG_TITEL);
            assertThat(kartenTexte).contains("Blatt Eins", "Wiederholung Alpha");
            // Runde 13 (P4): Überfälliges steht im Menü nur in der Karte „Heute“, die Box zählt es nicht mehr
            assertThat(nachholen.ueberfaellige(p.getId())).hasSize(2);
            assertThat(box.texteFuerTest()).noneMatch(t -> t.startsWith("⚠"));

            kalender.erledigtSetzen(blatt.eintragId(), blatt.ursprungStart(), true); // abhaken, dann melden wie der Haken der Karte
            Fortschrittsmelder.melden();

            assertThat(texte(karte.eintraegeFuerTest())).as("das Blatt ist aus dem Abschnitt weg").doesNotContain("Blatt Eins").contains("Wiederholung Alpha");
            assertThat(nachholen.ueberfaellige(p.getId())).hasSize(1); // Runde 13 (P4): statt der Zahl in der Box
            huelle.getChildren().clear(); // Runde 13 (P4): Box und Karte abmelden, die Box liest ihr Profil bei jeder Meldung
            return null;
        });
    }
}
