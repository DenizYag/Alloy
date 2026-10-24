package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.TippAuswahl;
import de.studienplaner.service.TippText;
import de.studienplaner.service.TippText.Tipp;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Der Tipp in der Leiste, gerendert mit echtem CSS: sichtbar, nie abgeschnitten, ausschaltbar, klickbar und nicht im Tab-Weg. */
class TippLeisteTest {

    private static final boolean TOOLKIT = toolkitStarten();

    private static boolean toolkitStarten() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
            return true;
        } catch (IllegalStateException schonGestartet) {
            return true;
        } catch (Throwable keinToolkit) {
            return false;
        }
    }

    private static void imFx(Runnable aktion) throws InterruptedException {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Throwable[] fehler = {null};
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } catch (Throwable t) {
                fehler[0] = t;
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }

    private static final Tipp MIT_ZIEL = new Tipp("Ein kurzer Tipp mit Ziel.", null, Navigationsziel.PROGNOSE);
    private static final Tipp OHNE_ZIEL = new Tipp("Ein Tipp ohne Link.", null, null);

    private static TippAuswahl nur(Tipp tipp) {
        return new TippAuswahl(List.of(tipp), new Random(1), () -> 0);
    }

    private static Scene aufbauen(Navigationsleiste leiste, double breite) {
        BorderPane wurzel = new BorderPane();
        wurzel.setTop(leiste);
        Scene szene = new Scene(new StackPane(wurzel, leiste.overlay()), breite, 400);
        szene.getStylesheets().add(TippLeisteTest.class.getResource("/studienplaner.css").toExternalForm());
        return szene;
    }

    private static void layout(Scene szene) {
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
    }

    private static Navigationsleiste leiste(List<Navigationsziel> gewaehlt, Tipp tipp, BooleanSupplier an) {
        Navigationsleiste leiste = new Navigationsleiste(gewaehlt::add, () -> { }, () -> { }, () -> { });
        leiste.tippAuswahlSetzen(nur(tipp));
        leiste.tippsAnSetzen(an);
        return leiste;
    }

    @Test
    void derTippStehtInDerFreienFlaecheMitVorsatzUndTooltipUndWirdNieAbgeschnitten() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = leiste(new ArrayList<>(), MIT_ZIEL, () -> true);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);

            javafx.scene.control.Label text = leiste.tippFuerTest().textFuerTest();
            assertThat(text.getText()).isEqualTo("Tipp: Ein kurzer Tipp mit Ziel.");
            assertThat(text.isVisible()).isTrue();
            assertThat(text.getStyleClass()).contains("nav-tipp", "nav-tipp-link");
            // der angezeigte Text ist ganz da: die Fläche ist breit genug, der Tipp liegt rechts von den Gruppen und links vom Profil
            String angezeigt = text.lookupAll(".text").stream().map(n -> ((javafx.scene.text.Text) n).getText()).findFirst().orElseThrow();
            assertThat(angezeigt).isEqualTo(text.getText()).doesNotContain("…");
            assertThat(text.getWidth()).isGreaterThanOrEqualTo(text.prefWidth(-1) - 1);
            double rechtsVonGruppen = leiste.knopf(de.studienplaner.service.LeistenListe.ARBEIT).localToScene(
                    leiste.knopf(de.studienplaner.service.LeistenListe.ARBEIT).getBoundsInLocal()).getMaxX();
            double linksVomProfil = leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL).localToScene(
                    leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL).getBoundsInLocal()).getMinX();
            double x = text.localToScene(text.getBoundsInLocal()).getMinX();
            double maxX = text.localToScene(text.getBoundsInLocal()).getMaxX();
            assertThat(x).isGreaterThanOrEqualTo(rechtsVonGruppen);
            assertThat(maxX).isLessThanOrEqualTo(linksVomProfil);
            // der volle Text steht auch im Tooltip (über die Tooltip-Fabrik)
            assertThat(tooltipVon(text)).isEqualTo(text.getText());
        });
    }

    private static String tooltipVon(Node knoten) {
        Tooltip tipp = null;
        Object eigenschaften = knoten.getProperties().get("javafx.scene.control.Tooltip");
        if (eigenschaften instanceof Tooltip t) {
            tipp = t;
        }
        return tipp == null ? null : tipp.getText();
    }

    @Test
    void reichtDerPlatzNichtWirdDerTippAusgeblendetStattGekuerzt() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = leiste(new ArrayList<>(), MIT_ZIEL, () -> true);
            Scene szene = aufbauen(leiste, 420);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);

            javafx.scene.control.Label text = leiste.tippFuerTest().textFuerTest();
            assertThat(text.getText()).isEqualTo("Tipp: Ein kurzer Tipp mit Ziel.");
            assertThat(text.isVisible()).as("zu schmal: ausgeblendet, nie mit Auslassungspunkten").isFalse();
        });
    }

    @Test
    void aufDemMenueStehtNurDasProfilUndDerTippLinksDaneben() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = leiste(new ArrayList<>(), OHNE_ZIEL, () -> true);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MENUE);
            layout(szene);

            javafx.scene.control.Label text = leiste.tippFuerTest().textFuerTest();
            assertThat(text.isVisible()).isTrue();
            double linksVomProfil = leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL).localToScene(
                    leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL).getBoundsInLocal()).getMinX();
            assertThat(text.localToScene(text.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(linksVomProfil);
            // ohne Ziel ist der Tipp reine Anzeige: kein Link, fängt keine Mausereignisse ab
            assertThat(text.getStyleClass()).doesNotContain("nav-tipp-link");
            assertThat(text.isMouseTransparent()).isTrue();
        });
    }

    @Test
    void ausgeschaltetGibtEsKeinenTippUndEinschaltenBringtIhnZurueck() throws Exception {
        imFx(() -> {
            AtomicBoolean an = new AtomicBoolean(false);
            Navigationsleiste leiste = leiste(new ArrayList<>(), MIT_ZIEL, an::get);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);
            assertThat(leiste.tippFuerTest().textFuerTest().getText()).isEmpty();
            assertThat(leiste.tippFuerTest().textFuerTest().isVisible()).isFalse();

            an.set(true);
            leiste.tippsAktualisieren();
            layout(szene);
            assertThat(leiste.tippFuerTest().textFuerTest().getText()).startsWith("Tipp: ");
            assertThat(leiste.tippFuerTest().textFuerTest().isVisible()).isTrue();

            an.set(false);
            leiste.tippsAktualisieren();
            layout(szene);
            assertThat(leiste.tippFuerTest().textFuerTest().isVisible()).isFalse();
        });
    }

    @Test
    void einKlickAufDenTippGehtUeberDenWechselwegZumZiel() throws Exception {
        imFx(() -> {
            List<Navigationsziel> gewaehlt = new ArrayList<>();
            Navigationsleiste leiste = leiste(gewaehlt, MIT_ZIEL, () -> true);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);

            javafx.scene.control.Label text = leiste.tippFuerTest().textFuerTest();
            javafx.event.Event.fireEvent(text, new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false,
                    false, false, false, true, false, false, true, false, false, null));
            assertThat(gewaehlt).containsExactly(Navigationsziel.PROGNOSE);
        });
    }

    @Test
    void derTippIstNichtInDerTabReihenfolgeUndDieLeistenknoepfeBleiben() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = leiste(new ArrayList<>(), MIT_ZIEL, () -> true);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);

            assertThat(leiste.tippFuerTest().textFuerTest().isFocusTraversable()).isFalse();
            List<String> fokussierbar = leiste.lookupAll(".button").stream().filter(Node::isFocusTraversable)
                    .map(n -> ((Button) n).getText()).toList();
            assertThat(fokussierbar).containsExactly("Menü", "Studium", "Planung", "Arbeit", fokussierbar.get(fokussierbar.size() - 1));
            assertThat(leiste.lookupAll(".nav-tipp").stream().filter(Node::isFocusTraversable)).isEmpty();
        });
    }

    @Test
    void dieEchtenTippsPassenZuDerLeiste() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            leiste.tippAuswahlSetzen(new TippAuswahl(TippText.ALLE, new Random(7), () -> 0));
            Scene szene = aufbauen(leiste, 1280);
            for (Navigationsziel ziel : Navigationsziel.values()) {
                if (ziel.istGebaut()) {
                    leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), ziel);
                    layout(szene);
                    assertThat(leiste.tippFuerTest().textFuerTest().getText()).startsWith("Tipp: ").doesNotContain("…");
                }
            }
        });
    }
}
