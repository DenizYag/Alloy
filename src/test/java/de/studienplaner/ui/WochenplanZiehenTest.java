package de.studienplaner.ui;

import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/** B5: Ziehen von Lerneinheiten im Wochenplan mit simulierten Maus- und Tastenereignissen bei 1280 x 820 (erfundene Einheiten, ohne Datenbank). */
@org.junit.jupiter.api.Tag("ui")
class WochenplanZiehenTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25); // Montag
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 17);
    private static final LocalDate DIENSTAG = LocalDate.of(2027, 1, 26);
    private static final LocalDate DONNERSTAG = LocalDate.of(2027, 1, 28);

    private static LernplanAnalyse.Ergebnis ergebnis(List<Einheit> einheiten) {
        ModulErgebnis m = new ModulErgebnis(1, "Mathematik", 6, PRUEFUNG, 3, 150 * 60L, 0, 0, einheiten.stream().mapToInt(Einheit::dauerMinuten).sum(),
                0, Stufe.LUECKE, Zustand.LUECKE, List.of(), new TreeMap<>());
        return new LernplanAnalyse.Ergebnis(List.of(m), new LernplanAnalyse.Bericht(150 * 60L, m.planbarMin(), 0, 0, 0, List.of()), einheiten);
    }

    private static List<Einheit> einheiten() {
        return List.of(new Einheit(1, DIENSTAG, 9 * 60, 120));
    }

    private static Scene rendern(LernplanWochenplanAnsicht a) {
        Scene szene = new Scene(new javafx.scene.layout.BorderPane(a), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(WochenplanZiehenTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
        return szene;
    }

    private static List<Node> alle(Node wurzel) {
        List<Node> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    /** Der Lernblock des Dienstags (der einzige Block der Klasse BlockKnoten in dieser Spalte). */
    private static Node block(LernplanWochenplanAnsicht a, LocalDate tag) {
        return alle(a.spaltenFuerTest().get(tag)).stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten).findFirst().orElseThrow();
    }

    private static void maus(Node ziel, javafx.event.EventType<MouseEvent> art, double sceneX, double sceneY) {
        MouseEvent e = new MouseEvent(art, sceneX, sceneY, sceneX, sceneY, MouseButton.PRIMARY, 1, false, false, false, false,
                art != MouseEvent.MOUSE_RELEASED, false, false, false, false, false, new PickResult(ziel, sceneX, sceneY));
        javafx.event.Event.fireEvent(ziel, e);
    }

    /** Die Szenenposition: Mitte des Blocks, und die Position eines Tages und einer Uhrzeit im Raster. */
    private static double[] mitte(Node block) {
        Bounds b = block.localToScene(block.getBoundsInLocal());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + 4};
    }

    private static double[] ziel(LernplanWochenplanAnsicht a, LocalDate tag, int minute) {
        Node spalte = a.spaltenFuerTest().get(tag);
        Bounds b = spalte.localToScene(spalte.getLayoutBounds());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + minute / 1440.0 * b.getHeight()};
    }

    @Test
    void ziehenAufEinenAnderenTagUndEineAndereUhrzeitMeldetDenNeuenPlatz() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object[]> aufrufe = new ArrayList<>();
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(einheiten()), Map.of(1L, "MA"), List.of(), List.of(), HEUTE, HEUTE, () -> { });
            a.verschiebenSetzen((gezeigt, datum, start) -> {
                aufrufe.add(new Object[] {gezeigt, datum, start});
                return List.of();
            });
            rendern(a);
            Node block = block(a, DIENSTAG);
            double[] von = mitte(block); // Griff: 4 px unter dem Blockbeginn
            Bounds spalteB = a.spaltenFuerTest().get(DIENSTAG).localToScene(a.spaltenFuerTest().get(DIENSTAG).getLayoutBounds());
            int griff = (int) Math.round((von[1] - spalteB.getMinY()) / spalteB.getHeight() * 1440) - 9 * 60;

            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            double[] hin = ziel(a, DONNERSTAG, 15 * 60 + griff); // Maus dort, wo der Block um 15:00 beginnen soll
            maus(block, MouseEvent.MOUSE_DRAGGED, hin[0], hin[1]);
            assertThat(a.zugLaeuftFuerTest()).isTrue();
            assertThat(block.getStyleClass()).contains("wochenplan-zieht");
            assertThat(block.getTranslateY()).as("der Block folgt der Maus").isNotZero();
            maus(block, MouseEvent.MOUSE_RELEASED, hin[0], hin[1]);

            assertThat(aufrufe).hasSize(1);
            assertThat(aufrufe.get(0)[0]).isEqualTo(einheiten().get(0));
            assertThat(aufrufe.get(0)[1]).isEqualTo(DONNERSTAG);
            assertThat((int) aufrufe.get(0)[2]).isBetween(15 * 60 - 15, 15 * 60 + 15);
            assertThat(a.zugLaeuftFuerTest()).isFalse();
            assertThat(block.getTranslateX()).isZero();
            assertThat(block.getTranslateY()).isZero();
            assertThat(block.getStyleClass()).doesNotContain("wochenplan-zieht");
        });
    }

    @Test
    void escapeBeimZiehenBrichtAbOhneWirkung() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object> aufrufe = new ArrayList<>();
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(einheiten()), Map.of(1L, "MA"), List.of(), List.of(), HEUTE, HEUTE, () -> { });
            a.verschiebenSetzen((gezeigt, datum, start) -> {
                aufrufe.add(datum);
                return List.of();
            });
            Scene szene = rendern(a);
            Node block = block(a, DIENSTAG);
            double[] von = mitte(block);
            double[] hin = ziel(a, DONNERSTAG, 15 * 60);

            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            maus(block, MouseEvent.MOUSE_DRAGGED, hin[0], hin[1]);
            assertThat(a.zugLaeuftFuerTest()).isTrue();
            javafx.event.Event.fireEvent(szene.getRoot(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));

            assertThat(a.zugLaeuftFuerTest()).as("Esc beendet den Zug").isFalse();
            assertThat(block.getTranslateX()).isZero();
            assertThat(block.getTranslateY()).isZero();
            maus(block, MouseEvent.MOUSE_RELEASED, hin[0], hin[1]);
            assertThat(aufrufe).as("nach Esc ändert das Loslassen nichts").isEmpty();
        });
    }

    @Test
    void nurLoslassenOhneZiehenUndLoslassenAmselbenPlatzAendertNichts() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object> aufrufe = new ArrayList<>();
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(einheiten()), Map.of(1L, "MA"), List.of(), List.of(), HEUTE, HEUTE, () -> { });
            a.verschiebenSetzen((gezeigt, datum, start) -> {
                aufrufe.add(datum);
                return List.of();
            });
            rendern(a);
            Node block = block(a, DIENSTAG);
            double[] von = mitte(block);

            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            maus(block, MouseEvent.MOUSE_RELEASED, von[0], von[1]); // ein Klick, kein Ziehen
            assertThat(aufrufe).isEmpty();

            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            maus(block, MouseEvent.MOUSE_DRAGGED, von[0] + 3, von[1] + 2);
            maus(block, MouseEvent.MOUSE_RELEASED, von[0], von[1]); // zurück am selben Platz
            assertThat(aufrufe).isEmpty();
            // über keiner Tagesspalte (links im Fenster) loslassen
            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            maus(block, MouseEvent.MOUSE_DRAGGED, 5, 5);
            maus(block, MouseEvent.MOUSE_RELEASED, 5, 5);
            assertThat(aufrufe).isEmpty();
            assertThat(a.zugLaeuftFuerTest()).isFalse();
        });
    }

    @Test
    void ohneVerschieberIstNichtsZiehbar() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(einheiten()), Map.of(1L, "MA"), List.of(), List.of(), HEUTE, HEUTE, () -> { });
            rendern(a);
            Node block = block(a, DIENSTAG);
            double[] von = mitte(block);
            maus(block, MouseEvent.MOUSE_PRESSED, von[0], von[1]);
            assertThat(a.zugLaeuftFuerTest()).isFalse();
        });
    }
}
