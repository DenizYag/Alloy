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
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.MaterialPlatzierung;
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
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 7 (1280 x 820, simulierte Ereignisse, Heute = Fr 13.11.2026, erfundene Daten): B kurze Blocktitel in Wochenplan und Kalender-Woche mit vollem
 * Titel im Tooltip, Tagesansicht voll; C "Überfälliges nachholen" steht in der Zeile von "Im Kalender öffnen".
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, Nachbesserung7AnsichtTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung7AnsichtTest {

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

    private static final LocalDate MO = LocalDate.of(2026, 11, 16);
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 24);

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;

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
        Scene szene = wurzel.getScene() != null ? wurzel.getScene() : new Scene(wurzel, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        if (szene.getStylesheets().isEmpty()) {
            szene.getStylesheets().add(Nachbesserung7AnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
        }
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    private static String tooltip(Node knoten) {
        return ((Tooltip) knoten.getProperties().get("javafx.scene.control.Tooltip")).getText();
    }

    /** Titelzeilen der Blöcke: der Text der ersten Beschriftung jedes Blocks. */
    private static Map<String, KalenderZeitansicht.BlockKnoten> bloecke(Node wurzel) {
        Map<String, KalenderZeitansicht.BlockKnoten> karte = new TreeMap<>();
        for (Node n : alle(wurzel)) {
            if (n instanceof KalenderZeitansicht.BlockKnoten b) {
                Label titel = (Label) alle(b).stream().filter(k -> k instanceof Label l && l.getText() != null && !l.getText().isBlank()).findFirst().orElseThrow();
                karte.put(titel.getText(), b);
            }
        }
        return karte;
    }

    // ---------------------------------------------------------------- B

    @Test
    void b_wochenplanZeigtKurzeTitelMitVollemTooltip() throws Exception {
        fx(() -> {
            Einheit plain = new Einheit(1, MO, 9 * 60, 90);
            Einheit blatt = new Einheit(1, MO.plusDays(1), 10 * 60, 90);
            ModulErgebnis m = new ModulErgebnis(1, "Beispielmodul Alpha", 6, PRUEFUNG, 15, 150 * 60L, 0, 0, 180, 0, Stufe.LUECKE, Zustand.LUECKE, List.of(), new TreeMap<>());
            var ergebnis = new LernplanAnalyse.Ergebnis(List.of(m), new LernplanAnalyse.Bericht(150 * 60L, m.planbarMin(), 0, 0, 0, List.of()), List.of(plain, blatt));
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis, Map.of(1L, "BeA"), List.of(), List.of(), MO, MO, () -> { });
            a.materialSetzen(Map.of(blatt, new MaterialPlatzierung.Stueck(1, "Beispielmodul Alpha", "Blatt 4", true, MO, MO.plusDays(2), PRUEFUNG,
                    LocalTime.of(10, 0), LocalTime.of(10, 0))), (gezeigt, datum, start) -> java.util.Optional.empty(), List.of());
            rendern(new StackPane(a));

            Map<String, KalenderZeitansicht.BlockKnoten> bloecke = bloecke(a);
            assertThat(bloecke.keySet()).as("kurze Titel, nie \"…\"").containsExactlyInAnyOrder("LE BeA", "B4");
            assertThat(tooltip(bloecke.get("LE BeA"))).startsWith("Lerneinheit BeA");
            assertThat(tooltip(bloecke.get("B4"))).startsWith("Blatt 4");
            assertThat(SeitenPruefung.gekuerzt(a)).isEmpty();
            return null;
        });
    }

    @Test
    void b_kalenderWocheKurzTagVoll() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Kappa", 6, null, null, Semesterlage.BEIDE, false, null).id();
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.LERNEINHEIT, "Lerneinheit Kap", modul, null, null, Set.of(MO.getDayOfWeek()),
                LocalTime.of(9, 0), LocalTime.of(10, 30), MO, MO, null, null, null, null, null, null), true);
        fx(() -> {
            for (int tage : new int[] {7, 1}) {
                KalenderZeitansicht a = new KalenderZeitansicht(tage, kalender, p.getId(), d -> { }, d -> { }, id -> { }, new VorkommenAuswahl(),
                        new KachelSymbole(kalender, jobService));
                StackPane huelle = new StackPane(a);
                Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
                szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
                a.zeigen(MO);
                rendern(huelle);
                Map<String, KalenderZeitansicht.BlockKnoten> bloecke = bloecke(a);
                if (tage == 7) {
                    assertThat(bloecke.keySet()).as("Woche: kurzer Titel").containsExactly("LE Kap");
                    assertThat(tooltip(bloecke.get("LE Kap"))).as("voller Titel im Tooltip").startsWith("Lerneinheit Kap");
                } else {
                    assertThat(bloecke.keySet()).as("Tag: voller Titel").containsExactly("Lerneinheit Kap");
                }
            }
            return null;
        });
    }

    // ---------------------------------------------------------------- C

    @Test
    void c_nachholenKnopfStehtInDerZeileVonImKalenderOeffnen() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Lambda", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        fx(() -> {
            TagesBox karte = new TagesBox(kalender, p.getId(), tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            karte.nachholenSetzen(() -> 2, () -> { });
            StackPane huelle = new StackPane(karte);
            Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            rendern(huelle);

            Button nachholen = karte.nachholenKnopfFuerTest();
            Button oeffnen = alle(karte).stream().filter(n -> n instanceof Button b && "Im Kalender öffnen ›".equals(b.getText())).map(n -> (Button) n).findFirst().orElseThrow();
            assertThat(nachholen.isVisible()).isTrue();
            assertThat(nachholen.getParent()).as("dieselbe Zeile").isSameAs(oeffnen.getParent());
            var a = nachholen.localToScene(nachholen.getBoundsInLocal());
            var b = oeffnen.localToScene(oeffnen.getBoundsInLocal());
            assertThat(a.getMinX()).as("Knopf links, Link rechts").isLessThan(b.getMinX());
            assertThat(a.getHeight()).as("gleiche Höhe").isEqualTo(b.getHeight(), org.assertj.core.data.Offset.offset(1.0));
            assertThat(a.getMinY()).as("gleiche Zeile").isEqualTo(b.getMinY(), org.assertj.core.data.Offset.offset(1.0));
            assertThat(nachholen.getBaselineOffset()).as("gleiche Grundlinie").isEqualTo(oeffnen.getBaselineOffset(), org.assertj.core.data.Offset.offset(1.0));
            return null;
        });
    }
}
