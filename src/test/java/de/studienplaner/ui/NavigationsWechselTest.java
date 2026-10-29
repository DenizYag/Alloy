package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Misst mit echtem CSS (Szene 1280 x 820), was bei offener Liste unter der Maus liegt: Die Liste (samt Schatten) darf über der
 * Leiste nie etwas abfangen, sonst erreicht die Maus den Nachbarknopf nicht und der Wechsel zwischen den Listen hakt.
 * Der Treffer wird wie in JavaFX bestimmt: sichtbar, nicht mausdurchlässig, dann Bounds (pickOnBounds, die Bounds enthalten den
 * Schatten) bzw. die Form.
 */
@org.junit.jupiter.api.Tag("ui")
class NavigationsWechselTest {

    private static boolean toolkit = toolkitStarten();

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

    private static void imFxThread(Runnable aktion) throws InterruptedException {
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

    /** Fängt der Knoten einen Mausklick an dieser Szenenposition ab? (Regel von JavaFX nachgebildet) */
    private static boolean faengtAb(Node knoten, double x, double y) {
        if (!knoten.isVisible() || knoten.isMouseTransparent()) {
            return false;
        }
        Point2D lokal = knoten.sceneToLocal(x, y);
        return lokal != null && (knoten.isPickOnBounds() ? knoten.getBoundsInLocal().contains(lokal) : knoten.contains(lokal));
    }

    @Test
    void offeneListeFaengtUeberDerLeisteNichtsAb() throws Exception {
        assumeTrue(toolkit);
        List<String> probleme = new ArrayList<>();
        imFxThread(() -> {
            Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            BorderPane wurzel = new BorderPane();
            wurzel.setTop(leiste);
            StackPane stapel = new StackPane(wurzel, leiste.overlay());
            Scene szene = new Scene(stapel, 1280, 820);
            szene.getStylesheets().add(NavigationsWechselTest.class.getResource("/studienplaner.css").toExternalForm());
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            stapel.applyCss();
            stapel.layout();
            double leistenUnten = leiste.localToScene(leiste.getBoundsInLocal()).getMaxY();
            for (LeistenListe offen : LeistenListe.values()) {
                leiste.umschalten(offen);
                stapel.applyCss();
                stapel.layout();
                leiste.listeFuerTest().setTranslateY(0); // Endzustand der Einblend-Animation
                // 1. Jeder andere Knopf wird an Mitte und Rändern vom Knopf getroffen, nicht von der Liste.
                for (LeistenListe nachbar : LeistenListe.values()) {
                    if (nachbar == offen) {
                        continue;
                    }
                    Bounds b = leiste.knopf(nachbar).localToScene(leiste.knopf(nachbar).getBoundsInLocal());
                    double[][] punkte = {{b.getCenterX(), b.getCenterY()}, {b.getMinX() + 1, b.getCenterY()},
                            {b.getMaxX() - 1, b.getCenterY()}, {b.getCenterX(), b.getMinY() + 1}, {b.getCenterX(), b.getMaxY() - 1}};
                    for (double[] p : punkte) {
                        if (faengtAb(leiste.listeFuerTest(), p[0], p[1])) {
                            probleme.add("Liste " + offen + " fängt am Knopf " + nachbar + " ab bei " + (int) p[0] + "/" + (int) p[1]);
                        }
                    }
                }
                // 2. In der ganzen Leiste (auch in den Lücken) fängt die Liste nichts ab.
                int treffer = 0;
                for (double x = 0; x < 1280; x += 2) {
                    for (double y = 0; y < leistenUnten - 0.5; y += 2) {
                        if (faengtAb(leiste.listeFuerTest(), x, y)) {
                            treffer++;
                        }
                    }
                }
                if (treffer > 0) {
                    probleme.add("Liste " + offen + " fängt " + treffer + " Punkte (2 px Raster) innerhalb der Leiste ab");
                }
            }
        });
        assertThat(probleme).isEmpty();
    }
}
