package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der Fehlerrand rundet an ALLEN vier Ecken wie das Feld (gemessen am gerenderten Bild): An jeder Ecke liegt auf dem Bogen ein rosé Pixel, die
 * Ecke selbst ist nicht mehr gefüllt, und die Mitte jeder Seite trägt den Rand. Textfeld, Dropdown und Datumsfeld.
 */
@Tag("ui")
class FehlerRandEckenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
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
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    /** Rosé: deutlich mehr Rot als Grün (der Rand #D96666 hat 0,45 Unterschied, der rosa Grund nur 0,04, Weiß 0). */
    private static boolean rand(Color c) {
        return c.getRed() - c.getGreen() > 0.10;
    }

    private static Color pixel(PixelReader leser, double x, double y) {
        return leser.getColor((int) Math.floor(x), (int) Math.floor(y));
    }

    /** Alle Messpunkte, die nicht stimmen (leer = alles in Ordnung). */
    static List<String> fehlstellen(Region feld, PixelReader bild, Bounds b) {
        List<String> fehler = new ArrayList<>();
        double r = 8;
        double bogen = 0.5 + (r - 0.5) * (1 - Math.sqrt(0.5)); // Abstand des Bogenpunkts bei 45 Grad von Kante und Oberkante
        double[][] ecken = {
                {b.getMinX() + bogen, b.getMinY() + bogen, 0}, {b.getMaxX() - bogen, b.getMinY() + bogen, 1},
                {b.getMinX() + bogen, b.getMaxY() - bogen, 2}, {b.getMaxX() - bogen, b.getMaxY() - bogen, 3}};
        String[] namen = {"links oben", "rechts oben", "links unten", "rechts unten"};
        for (double[] e : ecken) {
            // Bogenpunkt trägt den Rand (ein Pixel Spielraum für die Glättung in alle Richtungen)
            // unten darf der Rand wegen des weißen Lichtstreifens der Modena-Felder um eine Pixelzeile höher liegen
            boolean gefunden = rand(pixel(bild, e[0], e[1])) || (e[2] >= 2 && rand(pixel(bild, e[0], e[1] - 1)));
            if (!gefunden) {
                fehler.add(namen[(int) e[2]] + ": kein Rand auf dem Bogen");
            }
        }
        // die äußerste Ecke ist abgerundet: kein Rand-Pixel mehr (sonst wäre die Ecke eckig)
        double[][] spitzen = {{b.getMinX() + 0.5, b.getMinY() + 0.5}, {b.getMaxX() - 0.5, b.getMinY() + 0.5},
                {b.getMinX() + 0.5, b.getMaxY() - 0.5}, {b.getMaxX() - 0.5, b.getMaxY() - 0.5}};
        for (int i = 0; i < 4; i++) {
            if (rand(pixel(bild, spitzen[i][0], spitzen[i][1])) && pixel(bild, spitzen[i][0], spitzen[i][1]).getRed()
                    - pixel(bild, spitzen[i][0], spitzen[i][1]).getGreen() > 0.4) {
                fehler.add(namen[i] + ": Ecke ist eckig statt rund");
            }
        }
        // Mitte jeder Seite trägt den Rand
        double mx = (b.getMinX() + b.getMaxX()) / 2;
        double my = (b.getMinY() + b.getMaxY()) / 2;
        double[][] mitten = {{b.getMinX() + 0.5, my}, {b.getMaxX() - 0.5, my}, {mx, b.getMinY() + 0.5}, {mx, b.getMaxY() - 0.5}};
        String[] seiten = {"links", "rechts", "oben", "unten"};
        for (int i = 0; i < 4; i++) {
            if (!rand(pixel(bild, mitten[i][0], mitten[i][1])) && !(i == 3 && rand(pixel(bild, mitten[i][0], mitten[i][1] - 1)))) {
                fehler.add("Mitte " + seiten[i] + ": kein Rand");
            }
        }
        return fehler;
    }

    @Test
    void textfeldDropdownUndDatumsfeldRundenAnAllenVierEckenWieDasFeld() throws Exception {
        fx(() -> {
            TextField text = new TextField();
            ComboBox<String> auswahl = new ComboBox<>();
            auswahl.setPrefWidth(200);
            ComboBox<String> platzhalter = new ComboBox<>(); // "Bitte wählen": Die Knopfzelle hat einen eigenen Grund (.auswahl-platzhalter)
            platzhalter.setPrefWidth(200);
            Formularbausteine.platzhalterAuswahl(platzhalter, "Bitte wählen");
            DatePicker datum = new DatePicker();
            datum.setPrefWidth(200);
            text.setPrefWidth(200);
            for (Region feld : new Region[] {text, auswahl, platzhalter, datum}) {
                FehlerZelle.setzen(feld, true);
            }
            VBox box = new VBox(20, text, auswahl, platzhalter, datum);
            box.setStyle("-fx-background-color: white; -fx-padding: 20;"); // nur für den Test: weißer Grund, damit Ecken messbar sind
            Scene szene = new Scene(box, 400, 300);
            szene.getStylesheets().add(FehlerRandEckenTest.class.getResource("/studienplaner.css").toExternalForm());
            box.applyCss();
            box.layout();
            WritableImage bild = szene.snapshot(null);
            PixelReader leser = bild.getPixelReader();
            List<String> alle = new ArrayList<>();
            String[] namen = {"Textfeld", "Dropdown", "Dropdown mit Platzhalter", "Datumsfeld"};
            Region[] felder = {text, auswahl, platzhalter, datum};
            for (int i = 0; i < felder.length; i++) {
                Bounds b = felder[i].localToScene(felder[i].getBoundsInLocal());
                String name = namen[i];
                fehlstellen(felder[i], leser, b).forEach(f -> alle.add(name + ": " + f));
            }
            assertThat(alle).as("Fehlstellen des Fehlerrands").isEmpty();
            return null;
        });
    }
}
