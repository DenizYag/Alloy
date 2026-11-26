package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 12 (Prüfung 26.11.2026) in der Oberfläche: Knöpfe, Titelleiste. Nur erfundene Daten. */
@Tag("ui")
class Runde12UiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static Scene szene(javafx.scene.Parent wurzel) {
        Scene s = new Scene(wurzel, 400, 80, Color.web("#0B0920"));
        s.getStylesheets().add(Runde12UiTest.class.getResource("/studienplaner.css").toExternalForm());
        return s;
    }

    /** R10-2: „Profil erstellen“ (Hauptknopf) war im Fokus und beim Hover dunkle Schrift auf dunklem Türkis: unlesbar. */
    @Test
    void hauptknopfBleibtImFokusUndBeimHoverLesbar() throws Exception {
        List<String> probleme = new ArrayList<>();
        imFx(() -> {
            for (String zustand : List.of("focused", "hover", "armed")) {
                Button knopf = new Button("Profil erstellen");
                knopf.getStyleClass().add("hauptknopf");
                knopf.pseudoClassStateChanged(PseudoClass.getPseudoClass(zustand), true);
                probleme.addAll(LesbarkeitPruefung.pruefeFenster("Hauptknopf " + zustand, szene(new HBox(knopf))));
            }
        });
        assertThat(probleme).isEmpty();
    }

    /**
     * R10-7: die violette Nebula hinter den Seiten. Auch an ihrer hellsten Stelle (99 % der Bildpunkte sind dunkler, die Sterne zählen nicht)
     * bleibt graue Schrift lesbar (≥ 4,5 : 1). Bilder target/bilder/runde12-nebula-*.png.
     */
    @Test
    void nebulaBleibtDunkelGenugFuerGraueSchrift() throws Exception {
        List<Double> kontraste = new ArrayList<>();
        imFx(() -> {
            for (int t : new int[] {0, 40, 200}) {
                SternenHimmel himmel = new SternenHimmel(1280, 820);
                himmel.zeichnen(t);
                TabellenBild.szene(new javafx.scene.layout.StackPane(himmel), 1280, 820);
                TabellenBild.speichern(himmel, "runde12-nebula-" + t);
                javafx.scene.image.Image bild = himmel.snapshot(null, null);
                List<Double> hell = new ArrayList<>();
                for (int y = 0; y < bild.getHeight(); y += 4) {
                    for (int x = 0; x < bild.getWidth(); x += 4) {
                        Color c = bild.getPixelReader().getColor(x, y);
                        hell.add(0.2126 * lin(c.getRed()) + 0.7152 * lin(c.getGreen()) + 0.0722 * lin(c.getBlue()));
                    }
                }
                hell.sort(null);
                double grund = hell.get((int) (hell.size() * 0.99));
                kontraste.add((KontrastHilfe.helligkeit("#B3ACCB") + 0.05) / (grund + 0.05));
            }
        });
        assertThat(kontraste).allSatisfy(k -> assertThat(k).isGreaterThanOrEqualTo(4.5));
    }

    private static double lin(double kanal) {
        return kanal <= 0.03928 ? kanal / 12.92 : Math.pow((kanal + 0.055) / 1.055, 2.4);
    }

    /** R11-1: − und ✕ der eigenen Titelleiste im Cyan-Ton der App (Token -token-akzent). */
    @Test
    void fensterKnoepfeSindCyan() throws Exception {
        List<Object> farben = new ArrayList<>();
        imFx(() -> {
            Button minus = new Button(Symbole.MINIMIEREN);
            minus.getStyleClass().add("fenster-knopf");
            Button x = new Button("✕");
            x.getStyleClass().addAll("fenster-knopf", "fenster-schliessen");
            Scene s = szene(new HBox(minus, x));
            s.getRoot().applyCss();
            farben.add(minus.getTextFill());
            farben.add(x.getTextFill());
            farben.addAll(LesbarkeitPruefung.pruefeFenster("Titelleiste", s));
        });
        assertThat(farben).containsExactly(Color.web("#5EE6F2"), Color.web("#5EE6F2"));
    }
}
