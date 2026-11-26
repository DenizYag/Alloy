package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Runde 10 (Teil 9): Lesbarkeit im dunklen Design. Baut die Seite wie die App (Weltraum hinten, Leiste, Seite) bei 1280 × 820 und rechnet für
 * jeden sichtbaren Text den Kontrast (WCAG) zur tatsächlichen Fläche darunter: die Flächen der Eltern werden von außen nach innen gemischt
 * (Glas über dem Weltraum). Mindestens 4,5 : 1, große Schrift (ab 18 px oder fett ab 14 px) 3 : 1.
 */
final class LesbarkeitPruefung {

    /** Der dunkelste und hellste Teil des Weltraums; geprüft wird gegen den ungünstigeren. */
    static final Color WELTRAUM = Color.web("#0B0920");

    private LesbarkeitPruefung() {
    }

    static List<String> pruefe(String name, Node seite) {
        BorderPane layout = new BorderPane(SeitenRahmen.umhuellen(seite));
        StackPane wurzel = new StackPane(new SternenHimmel(SeitenPruefung.BREITE, SeitenPruefung.HOEHE), layout);
        Scene szene = new Scene(wurzel, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LesbarkeitPruefung.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        List<String> probleme = new ArrayList<>();
        sammeln(seite, name, probleme, WELTRAUM);
        return probleme;
    }

    /** Ein eigenes Fenster (Dialog, Onboarding): ganz hinten liegt die Füllung der Szene, nicht der Weltraum. */
    static List<String> pruefeFenster(String name, Scene szene) {
        if (!szene.getStylesheets().contains(LesbarkeitPruefung.class.getResource("/studienplaner.css").toExternalForm())
                && szene.getRoot().getStylesheets().isEmpty()) {
            szene.getStylesheets().add(LesbarkeitPruefung.class.getResource("/studienplaner.css").toExternalForm());
        }
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
        Color hinten = szene.getFill() instanceof Color c && c.getOpacity() > 0.02 ? c : Color.WHITE;
        List<String> probleme = new ArrayList<>();
        sammeln(szene.getRoot(), name, probleme, hinten);
        return probleme;
    }

    private static void sammeln(Node n, String name, List<String> probleme, Color hinten) {
        if (!n.isVisible() || n.getOpacity() < 0.05) {
            return;
        }
        if (n instanceof Labeled l && l.getText() != null && !l.getText().isBlank() && !l.isDisabled()) {
            pruefeText(l, l.getTextFill(), l.getFont(), l.getText(), name, probleme, hinten);
        } else if (n instanceof Text t && t.getParent() instanceof javafx.scene.text.TextFlow && t.getText() != null && !t.getText().isBlank()) {
            pruefeText(t, t.getFill(), t.getFont(), t.getText(), name, probleme, hinten);
        }
        if (n instanceof Parent p) {
            for (Node k : p.getChildrenUnmodifiable()) {
                sammeln(k, name, probleme, hinten);
            }
        }
    }

    private static void pruefeText(Node knoten, Paint farbe, Font schrift, String text, String name, List<String> probleme, Color hinten) {
        if (!(farbe instanceof Color schriftFarbe) || schriftFarbe.getOpacity() < 0.05 || inVerdecktemTeil(knoten)) {
            return;
        }
        Color grund = grund(knoten, hinten);
        Color sichtbar = mischen(schriftFarbe, grund);
        double k = kontrast(sichtbar, grund);
        boolean gross = schrift.getSize() >= 18 || schrift.getSize() >= 14 && schrift.getStyle().toLowerCase().contains("bold");
        double minimum = gross ? 3.0 : 4.5;
        if (k < minimum - 0.05) {
            String klassen = String.join(".", knoten.getStyleClass());
            probleme.add(String.format(java.util.Locale.ROOT, "%s: „%s“ [%s] %.1f : 1 (Grund %s, Kette %s)", name, text.length() > 30 ? text.substring(0, 30) : text,
                    klassen, k, grund, kette(knoten)));
        }
    }

    private static String kette(Node knoten) {
        StringBuilder b = new StringBuilder();
        for (Node p = knoten.getParent(); p != null; p = p.getParent()) {
            if (p instanceof Region r && r.getBackground() != null && !r.getBackground().getFills().isEmpty()) {
                b.append(String.join(".", p.getStyleClass())).append('=').append(r.getBackground().getFills().get(r.getBackground().getFills().size() - 1).getFill()).append(' ');
            }
        }
        return b.toString().trim();
    }

    /** Texte in versteckten Popups oder in Zellen ohne Inhalt zählen nicht. */
    private static boolean inVerdecktemTeil(Node n) {
        for (Node p = n; p != null; p = p.getParent()) {
            if (!p.isVisible()) {
                return true;
            }
        }
        return false;
    }

    /** Die Fläche unter einem Knoten: Weltraum, darüber die Flächen aller Eltern von außen nach innen. */
    static Color grund(Node knoten) {
        return grund(knoten, WELTRAUM);
    }

    static Color grund(Node knoten, Color hinten) {
        // Schichten von außen nach innen: je Ebene die Fläche der Region, darüber Formen (z. B. die Kachel im Kalender), die vor dem Kind
        // liegen und seine Mitte abdecken.
        List<Color> schichten = new ArrayList<>();
        Node kind = null;
        for (Node p = knoten; p != null; kind = p, p = p.getParent()) {
            List<Color> ebene = new ArrayList<>();
            if (p instanceof Region r) {
                Background b = r.getBackground();
                if (b != null && !b.getFills().isEmpty()) {
                    BackgroundFill f = b.getFills().get(b.getFills().size() - 1);
                    if (f.getFill() instanceof Color c && c.getOpacity() > 0.02) {
                        ebene.add(c);
                    }
                }
            }
            if (kind != null && p instanceof Parent eltern) {
                javafx.geometry.Bounds k = kind.getBoundsInParent();
                double mx = (k.getMinX() + k.getMaxX()) / 2;
                double my = (k.getMinY() + k.getMaxY()) / 2;
                for (Node n : eltern.getChildrenUnmodifiable()) {
                    if (n == kind) {
                        break;
                    }
                    if (n instanceof javafx.scene.shape.Shape form && form.isVisible() && form.getFill() instanceof Color c
                            && c.getOpacity() * form.getOpacity() > 0.02 && form.getBoundsInParent().contains(mx, my)) {
                        ebene.add(Color.color(c.getRed(), c.getGreen(), c.getBlue(), c.getOpacity() * form.getOpacity()));
                    }
                }
            }
            schichten.addAll(0, ebene);
        }
        Color g = hinten;
        for (Color c : schichten) {
            g = mischen(c, g);
        }
        return g;
    }

    static Color mischen(Color oben, Color unten) {
        double a = oben.getOpacity();
        return Color.color(oben.getRed() * a + unten.getRed() * (1 - a), oben.getGreen() * a + unten.getGreen() * (1 - a),
                oben.getBlue() * a + unten.getBlue() * (1 - a));
    }

    static double kontrast(Color a, Color b) {
        double la = leuchtdichte(a);
        double lb = leuchtdichte(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double leuchtdichte(Color c) {
        return 0.2126 * kanal(c.getRed()) + 0.7152 * kanal(c.getGreen()) + 0.0722 * kanal(c.getBlue());
    }

    private static double kanal(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    static boolean fett(Font f) {
        return f.getStyle().toLowerCase().contains("bold") || FontWeight.findByName(f.getStyle()) == FontWeight.BOLD;
    }
}
