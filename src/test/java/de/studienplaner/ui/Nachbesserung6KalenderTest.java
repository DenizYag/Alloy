package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VerteilerText;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 6, Fehler C: Vorlesung im Kalender hin und zurück ziehen (simulierte Maus, Weg der Oberfläche), jede Sperre und jede Warnung unten im
 * Hinweisbalken mit konkretem Grund. Erfundene Daten, feste Uhr (Fr 13.11.2026).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, ModulbereichService.class, EinstellungService.class, LernplanService.class,
        Nachbesserung6KalenderTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung6KalenderTest {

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
    private static final LocalDate MI = MO.plusDays(2);
    private static final LocalDate DO = MO.plusDays(3);
    private static final String VORLESUNG = "Beispielvorlesung Zug";

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private LernplanService lernplan;

    private Long profil;
    private Long modul;

    @BeforeEach
    void vorbereiten() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
        profil = studiengangService.profilAnlegen("Beispielfach Omikron", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        modul = modulService.modulAnlegen(profil, "Beispielmodul Zug", 6, null, null, Semesterlage.BEIDE, false, null).id();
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

    private void vorlesungDonnerstags() {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.VORLESUNG, VORLESUNG, modul, null, null, Set.of(DayOfWeek.THURSDAY),
                LocalTime.of(8, 30), LocalTime.of(10, 0), MO.minusDays(14), MO.plusDays(60), null, null, null, null, null, null), true);
    }

    private void einheit(String titel, LocalDate tag, LocalTime von, LocalTime bis) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), von, bis, tag, tag,
                null, null, null, null, null, null), true);
    }

    private List<KalenderTermin> termine(LocalDate tag) {
        return kalender.termineImZeitraum(profil, tag, tag);
    }

    private KalenderZeitansicht ansicht() {
        KalenderZeitansicht a = new KalenderZeitansicht(7, kalender, profil, d -> { }, d -> { }, id -> { }, new VorkommenAuswahl(), new KachelSymbole(kalender, jobService));
        a.verschiebenSetzen((termin, datum, beginn) -> lernplan.kalenderVerschieben(profil, termin, datum, beginn));
        Scene szene = new Scene(new javafx.scene.layout.BorderPane(a), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        a.zeigen(MO);
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
        return a;
    }

    private static Node block(KalenderZeitansicht a, LocalDate tag, String titel) {
        List<Node> liste = new ArrayList<>();
        sammeln(a.spaltenFuerTest().get(tag), liste);
        Node titelLabel = liste.stream().filter(n -> n instanceof javafx.scene.control.Label l && titel.equals(l.getText())).findFirst().orElseThrow();
        Node knoten = titelLabel;
        while (!(knoten instanceof KalenderZeitansicht.BlockKnoten)) {
            knoten = knoten.getParent();
        }
        return knoten;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static void maus(Node ziel, javafx.event.EventType<MouseEvent> art, double x, double y) {
        javafx.event.Event.fireEvent(ziel, new MouseEvent(art, x, y, x, y, MouseButton.PRIMARY, 1, false, false, false, false, art != MouseEvent.MOUSE_RELEASED,
                false, false, false, false, false, new PickResult(ziel, x, y)));
    }

    /** Zieht den Block {@code titel} vom Tag {@code von} so, dass er am Tag {@code nach} um {@code minute} beginnt. */
    private static void ziehen(KalenderZeitansicht a, String titel, LocalDate von, LocalDate nach, int minute) {
        Node block = block(a, von, titel);
        Bounds bb = block.localToScene(block.getBoundsInLocal());
        double[] start = {(bb.getMinX() + bb.getMaxX()) / 2, bb.getMinY() + 4};
        Node spalte = a.spaltenFuerTest().get(von);
        Bounds sb = spalte.localToScene(spalte.getLayoutBounds());
        int griff = (int) Math.round((start[1] - sb.getMinY()) / sb.getHeight() * 1440) - (int) (block.getBoundsInParent().getMinY() / sb.getHeight() * 1440);
        maus(block, MouseEvent.MOUSE_PRESSED, start[0], start[1]);
        Node ziel = a.spaltenFuerTest().get(nach);
        Bounds zb = ziel.localToScene(ziel.getLayoutBounds());
        double x = (zb.getMinX() + zb.getMaxX()) / 2;
        double y = zb.getMinY() + (minute + griff) / 1440.0 * zb.getHeight();
        maus(block, MouseEvent.MOUSE_DRAGGED, x, y);
        maus(block, MouseEvent.MOUSE_RELEASED, x, y);
    }

    private boolean vorlesungUm(LocalDate tag, LocalTime beginn) {
        return termine(tag).stream().anyMatch(t -> VORLESUNG.equals(t.titel()) && t.start().toLocalTime().equals(beginn));
    }

    @Test
    void vorlesungHinUndZurueckAufDenUrsprungstagZiehen() throws Exception {
        vorlesungDonnerstags();
        fx(() -> {
            ziehen(ansicht(), VORLESUNG, DO, MI, 8 * 60 + 30);
            return null;
        });
        assertThat(vorlesungUm(MI, LocalTime.of(8, 30))).as("hin: am Mittwoch").isTrue();
        fx(() -> {
            ziehen(ansicht(), VORLESUNG, MI, DO, 8 * 60 + 30);
            return null;
        });
        assertThat(vorlesungUm(DO, LocalTime.of(8, 30))).as("zurück: wieder am Donnerstag").isTrue();
        assertThat(termine(MI)).as("am Mittwoch nichts mehr").noneMatch(t -> VORLESUNG.equals(t.titel()));
    }

    @Test
    void vorlesungAufEineLerneinheitWarntOrangeMitGrundUndSpeichert() throws Exception {
        vorlesungDonnerstags();
        einheit("Beispieleinheit Zehn", MI, LocalTime.of(10, 0), LocalTime.of(11, 30));
        String kuerzel = modulService.anzeigeNamen(profil).get(modul);
        fx(() -> {
            ziehen(ansicht(), VORLESUNG, DO, MI, 9 * 60 + 30);
            return null;
        });
        assertThat(vorlesungUm(MI, LocalTime.of(9, 30))).as("nur eine Warnung: gespeichert").isTrue();
        assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.WARNUNG);
        assertThat(Statusband.letzterText()).contains(VerteilerText.ueberschneidetEinheit(kuerzel, LocalTime.of(10, 0)));
    }

    @Test
    void lerneinheitAufLerneinheitBleibtGesperrtUndDerGrundStehtUnten() throws Exception {
        einheit("Beispieleinheit A", MI, LocalTime.of(10, 0), LocalTime.of(11, 30));
        einheit("Beispieleinheit B", DO, LocalTime.of(10, 0), LocalTime.of(11, 30));
        String kuerzel = modulService.anzeigeNamen(profil).get(modul);
        fx(() -> {
            ziehen(ansicht(), "Beispieleinheit B", DO, MI, 10 * 60 + 30);
            return null;
        });
        assertThat(termine(DO)).as("gesperrt: B bleibt").anyMatch(t -> "Beispieleinheit B".equals(t.titel()));
        assertThat(Statusband.letzterText()).isEqualTo(VerteilerText.nichtVerschoben(VerteilerText.ueberschneidetEinheit(kuerzel, LocalTime.of(10, 0))));
    }

    @Test
    void lerneinheitOhnePauseBleibtGesperrtMitNameDerNahenEinheit() throws Exception {
        einheit("Beispieleinheit A", MI, LocalTime.of(10, 0), LocalTime.of(11, 30));
        einheit("Beispieleinheit B", DO, LocalTime.of(14, 0), LocalTime.of(15, 0));
        String kuerzel = modulService.anzeigeNamen(profil).get(modul);
        fx(() -> {
            ziehen(ansicht(), "Beispieleinheit B", DO, MI, 11 * 60 + 30); // direkt nach A, ohne Pause
            return null;
        });
        assertThat(termine(DO)).as("gesperrt: B bleibt").anyMatch(t -> "Beispieleinheit B".equals(t.titel()));
        assertThat(Statusband.letzterText()).isEqualTo(VerteilerText.nichtVerschoben(VerteilerText.zuNahAnEinheit(kuerzel, LocalTime.of(10, 0))));
        assertThat(Statusband.letzterText()).contains(kuerzel + " um 10:00");
    }
}
