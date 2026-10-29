package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Navigationsziel;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Pixeltest auf dem GEZEICHNETEN Bild der Leiste (nicht auf Layoutmaßen): Die Szene wird mit dem echten CSS gerendert, ein
 * Schnappschuss gemacht und geprüft, dass bei "Menü", den drei Gruppen und dem Profil (1) der Text mit seinen Unterlängen ganz
 * zu sehen ist (die unterste Textzeile liegt mindestens 3 px über dem Knopfrand, die Höhe der Textpixel entspricht einem frei
 * gezeichneten Text derselben Schrift) und (2) der Fokusring rundum vorhanden ist (je Kante ein Pixel der Ringfarbe).
 */
@org.junit.jupiter.api.Tag("ui")
class NavigationsleistePixelTest {

    private static final boolean TOOLKIT = toolkitStarten();
    private static final Color RING = Color.web("#90CAF9");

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
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).isTrue();
    }

    private static double hell(Color c) {
        return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
    }

    /** Die Zeilen- und Spaltenbereiche, in denen sich Pixel vom Hintergrund unterscheiden: {oben, unten, links, rechts}; null = keine. */
    private static int[] textPixel(PixelReader pixel, int x0, int y0, int x1, int y1, Color grund) {
        int oben = Integer.MAX_VALUE;
        int unten = -1;
        int links = Integer.MAX_VALUE;
        int rechts = -1;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (Math.abs(hell(pixel.getColor(x, y)) - hell(grund)) > 0.25) {
                    oben = Math.min(oben, y);
                    unten = Math.max(unten, y);
                    links = Math.min(links, x);
                    rechts = Math.max(rechts, x);
                }
            }
        }
        return unten < 0 ? null : new int[] {oben, unten, links, rechts};
    }

    private static boolean nah(Color a, Color b) {
        return Math.abs(a.getRed() - b.getRed()) < 0.12 && Math.abs(a.getGreen() - b.getGreen()) < 0.12
                && Math.abs(a.getBlue() - b.getBlue()) < 0.12;
    }

    @Test
    void textUndRingAllerLeistenknoepfeSindImBildVollstaendig() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        List<String> probleme = new ArrayList<>();
        imFxThread(() -> {
            String css = NavigationsleistePixelTest.class.getResource("/studienplaner.css").toExternalForm();
            Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            BorderPane wurzel = new BorderPane();
            wurzel.setTop(leiste);
            Scene szene = new Scene(wurzel, 900, 120, Color.WHITE);
            szene.getStylesheets().add(css);
            // "B.Sc. y": der Name aus der Meldung, Unterlänge am Ende
            leiste.anzeigen(new Studiengang("y", 180, 6), Navigationsziel.MODULE);
            wurzel.applyCss();
            wurzel.layout();

            List<Node> knoepfe = new ArrayList<>();
            leiste.lookupAll(".nav-knopf").forEach(knoepfe::add);
            assertThat(knoepfe).as("Menü, drei Gruppen, Profil").hasSize(5);

            // (1) Text ohne Ring
            SnapshotParameters parameter = new SnapshotParameters();
            parameter.setFill(Color.WHITE);
            WritableImage bild = wurzel.snapshot(parameter, null);
            PixelReader pixel = bild.getPixelReader();
            for (Node knopf : knoepfe) {
                Bounds b = knopf.localToScene(knopf.getBoundsInLocal());
                Text text = (Text) knopf.lookup(".text");
                String name = ((javafx.scene.control.Labeled) knopf).getText();
                Color grund = pixel.getColor((int) b.getMinX() + 8, (int) (b.getMinY() + b.getHeight() / 2));
                int[] ist = textPixel(pixel, (int) b.getMinX() + 3, (int) b.getMinY() + 3, (int) b.getMaxX() - 4,
                        (int) b.getMaxY() - 4, grund);
                if (ist == null) {
                    probleme.add(name + ": kein Textpixel im Knopf");
                    continue;
                }
                // Vergleichstext: derselbe Text in derselben Schrift frei gezeichnet, schwarz auf weiß
                Label vergleich = new Label(text.getText());
                vergleich.setFont(text.getFont());
                vergleich.setTextFill(Color.BLACK);
                StackPane huelle = new StackPane(vergleich);
                huelle.setStyle("-fx-padding: 10;");
                new Scene(huelle, 300, 60, Color.WHITE);
                huelle.applyCss();
                huelle.layout();
                WritableImage refBild = huelle.snapshot(parameter, null);
                int[] soll = textPixel(refBild.getPixelReader(), 0, 0, (int) refBild.getWidth() - 1,
                        (int) refBild.getHeight() - 1, Color.WHITE);
                int sollHoehe = soll[1] - soll[0] + 1;
                int istHoehe = ist[1] - ist[0] + 1;
                if (istHoehe < sollHoehe - 1) {
                    probleme.add(name + ": Textpixel nur " + istHoehe + " px hoch statt " + sollHoehe
                            + " px (Text oben oder unten abgeschnitten)");
                }
                int luftUnten = (int) b.getMaxY() - 1 - ist[1];
                int luftOben = ist[0] - (int) b.getMinY();
                if (luftUnten < 3 || luftOben < 3) {
                    probleme.add(name + ": Luft zwischen Text und Knopfrand oben " + luftOben + " px, unten " + luftUnten
                            + " px (mindestens 3)");
                }
                int sollBreite = soll[3] - soll[2] + 1;
                if (ist[3] - ist[2] + 1 < sollBreite - 1) {
                    probleme.add(name + ": Text seitlich abgeschnitten");
                }
            }

            // Mausfokus (nur :focused, ohne nav-fokus): kein Ring, kein Doppelrand, kein heller Grund wie bei normalen Knöpfen.
            PseudoClass mausFokus = PseudoClass.getPseudoClass("focused");
            knoepfe.forEach(k -> k.pseudoClassStateChanged(mausFokus, true));
            wurzel.applyCss();
            wurzel.layout();
            PixelReader ohneRing = wurzel.snapshot(parameter, null).getPixelReader();
            for (Node knopf : knoepfe) {
                Bounds b = knopf.localToScene(knopf.getBoundsInLocal());
                int mx = (int) (b.getMinX() + b.getWidth() / 2);
                for (int dy : new int[] {0, 1, 2, 3}) {
                    if (nah(ohneRing.getColor(mx, (int) b.getMinY() + dy), RING)) {
                        probleme.add(((javafx.scene.control.Labeled) knopf).getText() + ": Ring trotz Mausfokus");
                    }
                }
            }
            knoepfe.forEach(k -> k.pseudoClassStateChanged(mausFokus, false));
            wurzel.applyCss();
            // (2) Der Tastaturfokus-Rand (Klasse nav-fokus, nur bei Tastaturfokus): Wenn er sichtbar ist, liegt er ganz innerhalb der
            // Leiste (kein Ringpixel unterhalb) und ist an jeder Kante da.
            knoepfe.forEach(k -> k.getStyleClass().add("nav-fokus"));
            wurzel.applyCss();
            wurzel.layout();
            PixelReader ring = wurzel.snapshot(parameter, null).getPixelReader();
            for (Node knopf : knoepfe) {
                Bounds b = knopf.localToScene(knopf.getBoundsInLocal());
                String name = ((javafx.scene.control.Labeled) knopf).getText();
                int mx = (int) (b.getMinX() + b.getWidth() / 2);
                int my = (int) (b.getMinY() + b.getHeight() / 2);
                int[][] kanten = {{mx, (int) b.getMinY()}, {mx, (int) b.getMaxY() - 1}, {(int) b.getMinX(), my},
                        {(int) b.getMaxX() - 1, my}};
                String[] namen = {"oben", "unten", "links", "rechts"};
                for (int i = 0; i < 4; i++) {
                    if (!nah(ring.getColor(kanten[i][0], kanten[i][1]), RING)) {
                        probleme.add(name + ": Ring " + namen[i] + " fehlt (Pixel " + ring.getColor(kanten[i][0], kanten[i][1])
                                + ")");
                    }
                }
            }
            // innerhalb der Leiste: unterhalb (ab der Leistenhöhe) und rechts davon kein Pixel der Ringfarbe
            for (int y = (int) leiste.getHeight(); y < 120; y++) {
                for (int x = 0; x < 900; x++) {
                    if (nah(ring.getColor(x, y), RING)) {
                        probleme.add("Ringpixel außerhalb der Leiste bei " + x + "," + y);
                        y = 120;
                        break;
                    }
                }
            }
        });
        assertThat(probleme).as("Leistenknöpfe im gezeichneten Bild").isEmpty();
    }
}
