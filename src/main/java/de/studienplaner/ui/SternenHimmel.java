package de.studienplaner.ui;

import de.studienplaner.service.Sternenfeld;
import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.stage.Stage;

import java.util.List;

/**
 * Runde 10 (Teil 9): der ruhige Weltraum hinter allen Seiten (Canvas, feste Fenstergröße). Höchstens 30 Bilder je Sekunde; pausiert, solange
 * das Fenster minimiert oder versteckt ist; mit „Animationen“ aus und in Tests ({@code -Dtestruhe=an}) ein ruhendes Bild. Die Farben sind die
 * des Logos; ein Canvas kann keine CSS-Tokens lesen, deshalb stehen sie hier (nur dieser Hintergrund).
 */
final class SternenHimmel extends Pane {

    private static final Color OBEN = Color.web("#0B0920");
    private static final Color UNTEN = Color.web("#05040F");
    private static final Color NEBEL_VIOLETT = Color.web("#6B44C8", 0.20);
    private static final Color NEBEL_CYAN = Color.web("#5EE6F2", 0.07);
    private static final long BILD_NS = 1_000_000_000L / 30;

    private final Canvas canvas;
    private final List<Sternenfeld.Stern> sterne;
    private final AnimationTimer takt;
    private long anfang = -1;
    private long letztes;

    /** Runde 10: mit „Animationen“ aus nur der ruhige Verlauf, ohne Sterne und Nebel. */
    private boolean mitSternen = true;

    SternenHimmel(double breite, double hoehe) {
        canvas = new Canvas(breite, hoehe);
        sterne = Sternenfeld.erzeugen(2026, 260, breite, hoehe);
        getChildren().add(canvas);
        setMouseTransparent(true);
        zeichnen(0);
        takt = new AnimationTimer() {
            @Override
            public void handle(long jetzt) {
                if (anfang < 0) {
                    anfang = jetzt;
                }
                if (jetzt - letztes >= BILD_NS) {
                    letztes = jetzt;
                    zeichnen((jetzt - anfang) / 1e9);
                }
            }
        };
        sceneProperty().addListener((o, alt, szene) -> {
            if (szene != null) {
                szene.windowProperty().addListener((o2, a2, fenster) -> fensterBeobachten(fenster));
                fensterBeobachten(szene.getWindow());
            }
        });
    }

    private void fensterBeobachten(javafx.stage.Window fenster) {
        if (fenster == null) {
            return;
        }
        fenster.showingProperty().addListener((o, a, n) -> laufen());
        if (fenster instanceof Stage s) {
            s.iconifiedProperty().addListener((o, a, n) -> laufen());
        }
        laufen();
    }

    /** Läuft nur sichtbar, nicht minimiert, mit Animationen und außerhalb der Testruhe. */
    void laufen() {
        javafx.stage.Window f = getScene() == null ? null : getScene().getWindow();
        boolean animation = Bewegung.an.getAsBoolean();
        if (mitSternen != animation) {
            mitSternen = animation;
            zeichnen(0);
        }
        boolean an = f != null && f.isShowing() && !(f instanceof Stage s && s.isIconified()) && animation
                && !"an".equalsIgnoreCase(System.getProperty("testruhe"));
        if (an) {
            takt.start();
        } else {
            takt.stop();
        }
    }

    void zeichnen(double sekunden) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double b = canvas.getWidth();
        double h = canvas.getHeight();
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, OBEN), new Stop(1, UNTEN)));
        g.fillRect(0, 0, b, h);
        if (!mitSternen) {
            return;
        }
        // zwei sehr dezente Nebel in den Farben des Logos, die langsam wandern
        double w = sekunden * 0.02;
        g.setFill(new RadialGradient(0, 0, b * (0.72 + 0.03 * Math.sin(w)), h * 0.28, b * 0.45, false, CycleMethod.NO_CYCLE,
                new Stop(0, NEBEL_VIOLETT), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(0, 0, b, h);
        g.setFill(new RadialGradient(0, 0, b * (0.18 + 0.03 * Math.cos(w)), h * 0.82, b * 0.4, false, CycleMethod.NO_CYCLE,
                new Stop(0, NEBEL_CYAN), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(0, 0, b, h);
        for (Sternenfeld.Stern s : sterne) {
            g.setFill(Color.gray(1, Sternenfeld.helligkeit(s, sekunden)));
            double x = Sternenfeld.x(s, sekunden, b);
            g.fillOval(x - s.radius(), s.y() - s.radius(), 2 * s.radius(), 2 * s.radius());
        }
    }

    boolean sterneSichtbarFuerTest() {
        return mitSternen;
    }

    boolean laeuftFuerTest() {
        return letztes > 0;
    }
}
