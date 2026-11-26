package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der Schalter {@link SchalterZelle}: Zustand und Text, Klick und Leertaste, Knopf links = An und rechts = Aus, Gleit-Animation,
 * Sperre, Fokus, Maße und Kontrast aus der CSS-Datei. Erfundene Beschriftungen, kein Dienst.
 */
@Tag("ui")
class SchalterZelleTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @AfterEach
    void aufraeumen() {
        SchalterZelle.animation = true;
    }

    private static Scene szene(SchalterZelle zelle) {
        StackPane wurzel = new StackPane(zelle);
        Scene szene = new Scene(wurzel, 400, 100);
        szene.getStylesheets().add(SchalterZelleTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        return szene;
    }

    private static double luminanz(Color c) {
        double[] kanal = {c.getRed(), c.getGreen(), c.getBlue()};
        for (int i = 0; i < 3; i++) {
            kanal[i] = kanal[i] <= 0.03928 ? kanal[i] / 12.92 : Math.pow((kanal[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * kanal[0] + 0.7152 * kanal[1] + 0.0722 * kanal[2];
    }

    private static double kontrast(Color a, Color b) {
        double la = luminanz(a);
        double lb = luminanz(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static Color farbe(javafx.scene.layout.Region r) {
        Background hintergrund = r.getBackground();
        assertThat(hintergrund).isNotNull();
        BackgroundFill fill = hintergrund.getFills().get(0);
        return (Color) fill.getFill();
    }

    @Test
    void zustandUndTextFolgenDemWertUndDerStandardIstAus() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle();
            assertThat(zelle.isSelected()).isFalse();
            assertThat(zelle.zustandText()).isEqualTo("Aus");
            zelle.setSelected(true);
            assertThat(zelle.zustandText()).isEqualTo("An");
            assertThat(zelle.getStyleClass()).contains("schalter-zelle");
            assertThat(zelle.getPseudoClassStates().stream().map(Object::toString)).contains("an");
            zelle.setSelected(false);
            assertThat(zelle.getPseudoClassStates().stream().map(Object::toString)).doesNotContain("an");
        });
    }

    @Test
    void klickUndLeertasteSchaltenUm() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle("Beispiel");
            szene(zelle);
            zelle.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false, false, false, false, true,
                    false, false, true, false, false, null));
            assertThat(zelle.isSelected()).as("Klick").isTrue();
            zelle.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE, false, false, false, false));
            assertThat(zelle.isSelected()).as("Leertaste").isFalse();
            zelle.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "a", "a", KeyCode.A, false, false, false, false));
            assertThat(zelle.isSelected()).as("andere Taste tut nichts").isFalse();
            zelle.fire();
            assertThat(zelle.isSelected()).isTrue();
            assertThat(zelle.isFocusTraversable()).as("per Tab erreichbar").isTrue();
        });
    }

    @Test
    void einGesperrterSchalterSchaltetNichtUm() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle("Beispiel");
            zelle.setDisable(true);
            zelle.fire();
            assertThat(zelle.isSelected()).isFalse();
        });
    }

    @Test
    void derKnopfSitztBeiAnRechtsUndBeiAusLinksInnerhalbDerSpur() throws Exception {
        imFx(() -> {
            SchalterZelle.animation = false;
            SchalterZelle zelle = new SchalterZelle();
            zelle.setSelected(true);
            szene(zelle);
            double rechts = zelle.knopfFuerTest().localToScene(zelle.knopfFuerTest().getBoundsInLocal()).getMaxX();
            double spurLinks = zelle.spurFuerTest().localToScene(zelle.spurFuerTest().getBoundsInLocal()).getMinX();
            double spurRechts = zelle.spurFuerTest().localToScene(zelle.spurFuerTest().getBoundsInLocal()).getMaxX();
            assertThat(spurRechts - rechts).as("An: Knopf rechts, 4 px Rand").isEqualTo(4, org.assertj.core.data.Offset.offset(0.6));

            zelle.setSelected(false);
            double links = zelle.knopfFuerTest().localToScene(zelle.knopfFuerTest().getBoundsInLocal()).getMinX();
            assertThat(links - spurLinks).as("Aus: Knopf links, 4 px Rand").isEqualTo(4, org.assertj.core.data.Offset.offset(0.6));
            assertThat(zelle.spurFuerTest().getWidth()).isEqualTo(40);
            assertThat(zelle.spurFuerTest().getHeight()).isEqualTo(24);
            assertThat(zelle.knopfFuerTest().getWidth()).isEqualTo(16);
        });
    }

    @Test
    void dieGleitAnimationDauertEtwa150MillisekundenUndLaesstSichZentralAbschalten() throws Exception {
        SchalterZelle[] gleitend = new SchalterZelle[1];
        assertThat(SchalterZelle.ANIMATION_MS).isEqualTo(150);
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle();
            zelle.setSelected(true);
            szene(zelle);
            double strecke = zelle.spurFuerTest().getWidth() - zelle.spurFuerTest().getPadding().getLeft()
                    - zelle.spurFuerTest().getPadding().getRight() - zelle.knopfFuerTest().getWidth();
            assertThat(strecke).isEqualTo(16);

            SchalterZelle.animation = false;
            zelle.setSelected(false);
            assertThat(zelle.knopfFuerTest().getTranslateX()).as("ohne Animation springt der Knopf sofort").isZero();
            zelle.setSelected(true);
            assertThat(zelle.knopfFuerTest().getTranslateX()).isEqualTo(strecke);

            SchalterZelle.animation = true;
            zelle.setSelected(false);
            assertThat(zelle.knopfFuerTest().getTranslateX()).as("mit Animation startet er noch am alten Ort").isGreaterThan(0);
            gleitend[0] = zelle;
        });
        // statt fester 500 ms: warten, bis die Animation am Ziel ist (Zeitlimit 2 s)
        long ende = System.currentTimeMillis() + 2000;
        double[] x = {1};
        while (x[0] != 0 && System.currentTimeMillis() < ende) {
            Thread.sleep(20);
            imFx(() -> x[0] = gleitend[0].knopfFuerTest().getTranslateX());
        }
        assertThat(x[0]).as("die Animation endet am Ziel").isZero();
    }

    @Test
    void beschriftungWirdGezeigtUndLaesstSichAendernUndWegnehmen() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle("Mit Beispielfrist");
            assertThat(zelle.getText()).isEqualTo("Mit Beispielfrist");
            assertThat(zelle.getChildren()).hasSize(3);
            zelle.setText("Anders");
            assertThat(zelle.beschriftungFuerTest().getText()).isEqualTo("Anders");
            zelle.setText(null);
            assertThat(zelle.getChildren()).hasSize(2);
            assertThat(new SchalterZelle().getText()).isEmpty();
        });
    }

    @Test
    void masseUndKontrastStehenInDerCssDateiSchalter3ZuEinsTextVierEinhalb() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle("Beispiel");
            Scene szene = szene(zelle);
            // Runde 10 (Anforderung geändert): die Seite ist dunkel; -token-flaeche ist der hellste Grund, also der knappste Fall
            Color seite = Tokenfarbe.von("-token-flaeche");
            Color aus = farbe(zelle.spurFuerTest());
            Color knopf = farbe(zelle.knopfFuerTest());
            assertThat(kontrast(aus, seite)).as("Spur aus gegen Seite").isGreaterThanOrEqualTo(3.0);
            assertThat(kontrast(knopf, aus)).as("Knopf gegen Spur aus").isGreaterThanOrEqualTo(3.0);
            zelle.setSelected(true);
            szene.getRoot().applyCss();
            Color an = farbe(zelle.spurFuerTest());
            assertThat(an).isNotEqualTo(aus);
            assertThat(kontrast(an, seite)).as("Spur an gegen Seite").isGreaterThanOrEqualTo(3.0);
            assertThat(kontrast(knopf, an)).as("Knopf gegen Spur an").isGreaterThanOrEqualTo(3.0);
            javafx.scene.control.Label text = (javafx.scene.control.Label) zelle.lookup(".schalter-text");
            assertThat(kontrast((Color) text.getTextFill(), seite)).as("Text").isGreaterThanOrEqualTo(4.5);
            assertThat(kontrast((Color) zelle.beschriftungFuerTest().getTextFill(), seite)).as("Beschriftung").isGreaterThanOrEqualTo(4.5);
        });
    }

    @Test
    void derFokusIstSichtbarUndDerTooltipKommtAusDerFabrik() throws Exception {
        imFx(() -> {
            SchalterZelle zelle = new SchalterZelle("Beispiel");
            Scene szene = szene(zelle);
            zelle.requestFocus();
            szene.getRoot().applyCss();
            assertThat(szene.getFocusOwner()).as("der Schalter hat den Fokus").isSameAs(zelle);
            String css = cssText();
            assertThat(css).as("sichtbarer Fokusrand").contains(".schalter-zelle:focused .schalter-spur").contains("-fx-border-color: -schalter-fokus");
            zelle.setTooltip(TooltipFabrik.neu("Beispieltext"));
        });
    }

    private static String cssText() {
        try {
            return java.nio.file.Files.readString(java.nio.file.Path.of("src", "main", "resources", "studienplaner.css"));
        } catch (java.io.IOException fehler) {
            throw new IllegalStateException(fehler);
        }
    }
}
