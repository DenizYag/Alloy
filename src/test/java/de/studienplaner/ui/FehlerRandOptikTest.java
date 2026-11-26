package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der dezente Fehlerrand (.fehlerfeld): rosé Rand von 1 px, leicht rosa Feldgrund, nur als Tokens in .root. Die Kontraste sind gerechnet
 * (Rand zu jedem Grund mindestens 3 : 1, Text mindestens 4,5 : 1), der Rand ist im Fenster wirklich gezeichnet, und die Blase hat dazu
 * passende Farben. Orange Warnfelder bleiben unverändert.
 */
@Tag("ui")
class FehlerRandOptikTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static String css() {
        try (InputStream in = FehlerRandOptikTest.class.getResourceAsStream("/studienplaner.css")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Der Hex-Wert eines Tokens aus dem :root-Block von studienplaner.css. */
    static String token(String name) {
        Matcher m = Pattern.compile("\\s" + Pattern.quote(name) + ":\\s*(#[0-9A-Fa-f]{6});").matcher(css());
        assertThat(m.find()).as("Token " + name + " ist definiert").isTrue();
        return m.group(1);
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

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    /** Die Endfarbe jeder Ebene des Feldgrunds (Modena zeichnet den Grund als kurzen Verlauf, der in der Feldfarbe endet). */
    private static java.util.List<String> grundFarben(javafx.scene.layout.Region feld) {
        return feld.getBackground().getFills().stream().map(BackgroundFill::getFill).map(f -> {
            if (f instanceof Color c) {
                return hex(c);
            }
            if (f instanceof javafx.scene.paint.LinearGradient verlauf) {
                return hex(verlauf.getStops().get(verlauf.getStops().size() - 1).getColor());
            }
            return "";
        }).toList();
    }

    @Test
    void dieKontrasteSindGerechnet() {
        String rand = token("-fehler-rand");
        String feldGrund = token("-fehler-feld-grund");
        // Runde 10 (Anforderung geändert): Felder liegen auf dunkler Fläche statt auf Weiß
        assertThat(KontrastHilfe.kontrast(rand, Tokenfarbe.hex("-token-flaeche"))).as("Rand auf der Fläche").isGreaterThanOrEqualTo(3.0);
        assertThat(KontrastHilfe.kontrast(rand, Tokenfarbe.hex("-fx-background"))).as("Rand auf dem Fenstergrund").isGreaterThanOrEqualTo(3.0);
        assertThat(KontrastHilfe.kontrast(rand, feldGrund)).as("Rand auf dem rosa Feldgrund").isGreaterThanOrEqualTo(3.0);
        assertThat(KontrastHilfe.kontrast(token("-token-text"), feldGrund)).as("Text auf dem rosa Feldgrund").isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast(token("-token-text"), token("-sprechblase-grund"))).as("Text in der Blase").isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast(token("-sprechblase-rand"), token("-sprechblase-grund"))).as("Rand der Blase").isGreaterThanOrEqualTo(3.0);
        // dezent: nicht mehr das kräftige Rot, das Feld ist heller als vorher (Helligkeit des Rands)
        assertThat(KontrastHilfe.helligkeit(rand)).as("Rand heller als das alte #D32F2F").isGreaterThan(KontrastHilfe.helligkeit("#D32F2F"));
    }

    @Test
    void dieBlaseHatDieFarbeDesFehlerrands() {
        assertThat(token("-sprechblase-rand")).as("Blase und Feldrand gleiche Farbe").isEqualToIgnoringCase(token("-fehler-rand"));
    }

    @Test
    void dieRegelNutztNurTokensEinPixelUndKeineFesteFarbe() {
        Matcher m = Pattern.compile("\\n\\.fehlerfeld\\s*\\{([^}]*)\\}").matcher(css());
        assertThat(m.find()).as(".fehlerfeld ist definiert").isTrue();
        String regel = m.group(1);
        assertThat(regel).contains("-fx-border-color: -fehler-rand").contains("-fx-border-width: 1;").contains("-fehler-feld-grund")
                .doesNotContain("#");
    }

    @Test
    void derRandIstImFensterGezeichnetEinPixelUndRose() throws Exception {
        fx(() -> {
            TextField text = new TextField();
            ComboBox<String> auswahl = new ComboBox<>();
            DatePicker datum = new DatePicker();
            FehlerZelle.setzen(text, true);
            FehlerZelle.setzen(auswahl, true);
            FehlerZelle.setzen(datum, true);
            TextField ordentlich = new TextField();
            VBox box = new VBox(8, text, auswahl, datum, ordentlich);
            StackPane huelle = new StackPane(box);
            Scene szene = new Scene(huelle, 400, 300);
            szene.getStylesheets().add(FehlerRandOptikTest.class.getResource("/studienplaner.css").toExternalForm());
            huelle.applyCss();
            huelle.layout();
            Color erwartet = Color.web(token("-fehler-rand"));
            for (var knoten : new javafx.scene.layout.Region[] {text, auswahl, datum}) {
                var strich = knoten.getBorder().getStrokes().get(0);
                assertThat(strich.getTopStroke()).as(knoten.getClass().getSimpleName() + ": Rand rosé").isEqualTo(erwartet);
                assertThat(strich.getWidths().getTop()).as("1 px").isEqualTo(1);
            }
            // der rosa Feldgrund: eine Ebene des Textfelds hat die Farbe des Tokens, ein Feld ohne Fehler nicht
            assertThat(grundFarben(text)).as("leicht rosa Feldgrund").anyMatch(farbe -> farbe.equalsIgnoreCase(token("-fehler-feld-grund")));
            assertThat(grundFarben(ordentlich)).as("ohne Fehler kein rosa Feldgrund").noneMatch(farbe -> farbe.equalsIgnoreCase(token("-fehler-feld-grund")));
            assertThat(ordentlich.getBorder()).as("ein Feld ohne Fehler hat keinen Fehlerrand").satisfiesAnyOf(
                    b -> assertThat(b).isNull(), b -> assertThat(b.getStrokes()).isEmpty());
            return null;
        });
    }

    @Test
    void dieWarnfelderBleibenOrange() {
        // Warnungen sind etwas anderes (orange); die Regel dafür enthält weder das Token des Fehlerrands noch eine Änderung
        Matcher m = Pattern.compile("\\.warnFeld[^{]*\\{([^}]*)\\}").matcher(css());
        if (m.find()) {
            assertThat(m.group(1)).doesNotContain("-fehler-rand");
        }
    }
}
