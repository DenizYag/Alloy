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
import de.studienplaner.service.KalenderZiehen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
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
 * Lauf Kalender-Bilanz, Teil A: Ziehen im Kalender (Wochen- und Tagesansicht) mit simulierten Maus- und Tastenereignissen bei 1280 x 820 über den Weg der
 * Oberfläche (Zeitansicht, Dienst-Methoden). Erfundene Daten, feste Uhr (Do 12.11.2026).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, ModulbereichService.class, EinstellungService.class, LernplanService.class, KalenderZiehenTest.FesteUhr.class})
@Tag("ui")
class KalenderZiehenTest {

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
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate MO = LocalDate.of(2026, 11, 16);
    private static final LocalDate DI = MO.plusDays(1);
    private static final LocalDate DO = MO.plusDays(3);
    private static final LocalTime ZEHN = LocalTime.of(10, 0);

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
    @Autowired
    private EinstellungService einstellung;

    private Long profil;
    private Long modul;

    @BeforeEach
    void vorbereiten() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
        profil = studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER).getId();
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

    private Long einheit(String titel, LocalDate tag, LocalTime von, LocalTime bis) {
        return kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), von, bis, tag, tag,
                null, null, null, null, null, null), true).id();
    }

    private List<KalenderTermin> termine(LocalDate tag) {
        return kalender.termineImZeitraum(profil, tag, tag);
    }

    private KalenderZeitansicht ansicht(int tage, LocalDate tag, int[] aufrufe) {
        KalenderZeitansicht a = new KalenderZeitansicht(tage, kalender, profil, d -> { }, d -> { }, id -> { }, new VorkommenAuswahl(), new KachelSymbole(kalender, jobService));
        a.verschiebenSetzen((termin, datum, beginn) -> {
            aufrufe[0]++;
            return lernplan.kalenderVerschieben(profil, termin, datum, beginn);
        });
        Scene szene = new Scene(new javafx.scene.layout.BorderPane(a), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(KalenderZiehenTest.class.getResource("/studienplaner.css").toExternalForm());
        a.zeigen(tag);
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
        return a;
    }

    private static Node block(KalenderZeitansicht a, LocalDate tag) {
        List<Node> liste = new ArrayList<>();
        sammeln(a.spaltenFuerTest().get(tag), liste);
        return liste.stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten).findFirst().orElseThrow();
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

    private static double[] mitte(Node block) {
        Bounds b = block.localToScene(block.getBoundsInLocal());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + 4};
    }

    private static double[] ziel(KalenderZeitansicht a, LocalDate tag, int minute) {
        Node spalte = a.spaltenFuerTest().get(tag);
        Bounds b = spalte.localToScene(spalte.getLayoutBounds());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + minute / 1440.0 * b.getHeight()};
    }

    /** Zieht den Block des Tages {@code von} so, dass er am Tag {@code nach} um {@code minute} beginnt. */
    private static void ziehen(KalenderZeitansicht a, LocalDate von, LocalDate nach, int minute) {
        Node block = block(a, von);
        double[] start = mitte(block);
        Node spalte = a.spaltenFuerTest().get(von);
        Bounds sb = spalte.localToScene(spalte.getLayoutBounds());
        int griff = (int) Math.round((start[1] - sb.getMinY()) / sb.getHeight() * 1440) - (int) (block.getBoundsInParent().getMinY() / sb.getHeight() * 1440);
        maus(block, MouseEvent.MOUSE_PRESSED, start[0], start[1]);
        double[] hin = ziel(a, nach, minute + griff);
        maus(block, MouseEvent.MOUSE_DRAGGED, hin[0], hin[1]);
        maus(block, MouseEvent.MOUSE_RELEASED, hin[0], hin[1]);
    }

    @Test
    void wochenansichtLerneinheitAufAnderenTagUndAndereZeitZiehenSpeichertSofort() throws Exception {
        einheit("Lerneinheit Zug", MO, LocalTime.of(20, 0), LocalTime.of(21, 30));
        int[] aufrufe = {0};
        fx(() -> {
            KalenderZeitansicht a = ansicht(7, MO, aufrufe);
            ziehen(a, MO, DO, 19 * 60);
            return null;
        });
        assertThat(aufrufe[0]).isEqualTo(1);
        assertThat(termine(MO)).as("am alten Tag nichts mehr").noneMatch(t -> t.art() == KalenderArt.LERNEINHEIT);
        List<KalenderTermin> neu = termine(DO).stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT).toList();
        assertThat(neu).hasSize(1);
        assertThat(neu.get(0).start().toLocalTime()).isBetween(LocalTime.of(18, 45), LocalTime.of(19, 15));
        assertThat(java.time.Duration.between(neu.get(0).start(), neu.get(0).ende()).toMinutes()).as("Dauer bleibt").isEqualTo(90);
    }

    @Test
    void tagesansichtZiehtNurAufAndereZeiten() throws Exception {
        einheit("Lerneinheit Zug", MO, LocalTime.of(20, 0), LocalTime.of(21, 0));
        int[] aufrufe = {0};
        fx(() -> {
            KalenderZeitansicht a = ansicht(1, MO, aufrufe);
            ziehen(a, MO, MO, 15 * 60);
            return null;
        });
        List<KalenderTermin> neu = termine(MO).stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT).toList();
        assertThat(neu).hasSize(1);
        assertThat(neu.get(0).start().toLocalTime()).isBetween(LocalTime.of(14, 45), LocalTime.of(15, 15));
    }

    @Test
    void escapeBrichtDasZiehenAbUndKlickOhneZiehenAendertNichts() throws Exception {
        einheit("Lerneinheit Zug", MO, LocalTime.of(20, 0), LocalTime.of(21, 0));
        int[] aufrufe = {0};
        fx(() -> {
            KalenderZeitansicht a = ansicht(7, MO, aufrufe);
            Scene szene = a.getScene();
            Node block = block(a, MO);
            double[] von = mitte(block);
            double[] hin = ziel(a, DO, 15 * 60);
            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            maus(block, MouseEvent.MOUSE_DRAGGED, hin[0], hin[1]);
            assertThat(a.zugLaeuftFuerTest()).isTrue();
            javafx.event.Event.fireEvent(szene.getRoot(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
            assertThat(a.zugLaeuftFuerTest()).isFalse();
            assertThat(block.getTranslateX()).isZero();
            maus(block, MouseEvent.MOUSE_RELEASED, hin[0], hin[1]);
            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]); // Klick ohne Ziehen
            maus(block, MouseEvent.MOUSE_RELEASED, von[0], von[1]);
            return null;
        });
        assertThat(aufrufe[0]).isZero();
        assertThat(termine(MO)).anyMatch(t -> t.art() == KalenderArt.LERNEINHEIT && t.start().toLocalTime().equals(LocalTime.of(20, 0)));
    }

    @Test
    void ueberlappungVonLerneinheitenIstNieErlaubt() throws Exception {
        einheit("Lerneinheit A", MO, LocalTime.of(20, 0), LocalTime.of(21, 0));
        einheit("Lerneinheit B", DI, LocalTime.of(18, 0), LocalTime.of(19, 0));
        int[] aufrufe = {0};
        fx(() -> {
            KalenderZeitansicht a = ansicht(7, MO, aufrufe);
            ziehen(a, DI, MO, 20 * 60 + 30); // läge mitten in A
            return null;
        });
        assertThat(termine(DI)).as("B bleibt am alten Platz").anyMatch(t -> "Lerneinheit B".equals(t.titel()) && t.start().toLocalTime().equals(LocalTime.of(18, 0)));
        // Lauf Regeln-Anzeigen: die Prüfung kommt aus Verteilerregeln.abstandsverstoss (eine Funktion für alle Wege), nicht mehr aus KalenderZiehen
        KalenderTermin b = termine(DI).get(0);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> lernplan.kalenderVerschieben(profil, b, MO, LocalTime.of(20, 30)))
                // Nachbesserung 6: dieselbe Sperre, der Satz nennt jetzt die Lerneinheit (Kürzel und Beginn)
                .hasMessage(de.studienplaner.service.VerteilerText.ueberschneidetEinheit(modulService.anzeigeNamen(profil).get(modul), LocalTime.of(20, 0)));
    }

    @Test
    void materialEinheitAusserhalbDesFenstersIstBlockiertImFensterErlaubt() throws Exception {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt 7", modul, null, null, null, null, null, null, null, null, ZEHN, null, null,
                DI, ZEHN, MO));
        Long id = einheit("Blatt 7 bearbeiten", MO, LocalTime.of(14, 0), LocalTime.of(16, 0));
        int[] aufrufe = {0};
        fx(() -> {
            KalenderZeitansicht a = ansicht(7, MO, aufrufe);
            ziehen(a, MO, DO, 14 * 60); // nach der Abgabe (Di 10:00)
            return null;
        });
        assertThat(termine(MO)).as("blockiert: bleibt am alten Platz").anyMatch(t -> "Blatt 7 bearbeiten".equals(t.titel()));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> kalender.zeitVerschieben(id, MO, DO, LocalTime.of(14, 0), 120))
                .hasMessage(MaterialplanText.sperreNachAbgabe("Blatt 7", DI, ZEHN));
        kalender.zeitVerschieben(id, MO, DI, LocalTime.of(7, 0), 120); // im Fenster (endet 9:00, vor 10:00)
        assertThat(termine(DI)).anyMatch(t -> "Blatt 7 bearbeiten".equals(t.titel()) && t.start().toLocalTime().equals(LocalTime.of(7, 0)));
    }

    @Test
    void nichtVerschiebbareArtenHabenEinenGrund() {
        assertThat(KalenderZiehen.grundNichtVerschiebbar(KalenderArt.KLAUSUR)).contains(KalenderZiehen.GRUND_KLAUSUR);
        assertThat(KalenderZiehen.grundNichtVerschiebbar(KalenderArt.ARBEIT)).isPresent();
        assertThat(KalenderZiehen.grundNichtVerschiebbar(KalenderArt.UEBUNGSBLATT)).isPresent();
        for (KalenderArt art : List.of(KalenderArt.LERNEINHEIT, KalenderArt.VORLESUNG, KalenderArt.UEBUNG, KalenderArt.SONSTIGES_TERMIN)) {
            assertThat(KalenderZiehen.grundNichtVerschiebbar(art)).isEmpty();
        }
    }

    /** Lauf Regeln-Anzeigen: Pausen sperren jetzt hart (eine Prüfung für alle Wege); weich bleibt das Tageslimit. */
    @Test
    void pauseOhneAbstandIstGesperrtTageslimitWarntNur() {
        einstellung.setzen(profil, de.studienplaner.service.Option.LERN_TAGESLIMIT, 2);
        einheit("Lerneinheit A", MO, LocalTime.of(20, 0), LocalTime.of(21, 30));
        Long b = einheit("Lerneinheit B", DI, LocalTime.of(15, 0), LocalTime.of(16, 30));
        KalenderTermin t = termine(DI).stream().filter(x -> x.eintragId().equals(b)).findFirst().orElseThrow();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> lernplan.kalenderVerschieben(profil, t, MO, LocalTime.of(21, 30))) // direkt nach A, ohne Pause
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Pause");
        assertThat(termine(DI)).as("gesperrt: nichts gespeichert").anyMatch(x -> x.eintragId().equals(b));

        List<String> warnungen = lernplan.kalenderVerschieben(profil, t, MO, LocalTime.of(17, 0)); // mit Pause, aber über dem Tageslimit von 2 Stunden

        assertThat(warnungen).as("orange Warnung, gespeichert wird trotzdem").contains(de.studienplaner.service.VerteilerText.tageslimit(2));
        assertThat(termine(MO)).anyMatch(x -> x.eintragId().equals(b) && x.start().toLocalTime().equals(LocalTime.of(17, 0)));
    }
}
