package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Shape;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Optik von Sprechblase und grauem Knopf, gerendert im Fenster 1280 x 820 (Profil bearbeiten, erfundene Daten, Speicher-Datenbank):
 * Die Blase hat hellroten Grund, 1 px roten Rand, Rundung, Schatten und einen Pfeil in Blasenfarbe mit Rand; der graue Knopf hat denselben
 * Aufbau, dieselben Maße und denselben Rand wie der normale Knopf (kein Sprung beim Wechsel); alle Knopf-Basisklassen sind gleich gebaut;
 * Kontraste sind gerechnet. Ursache des alten Fehlers: Tokens, die nirgends definiert waren (JavaFX lässt dann die ganze Zeile weg).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, StatistikService.class, ModulService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class})
@Tag("ui")
class KnopfBlasenOptikTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private StatistikService statistikService;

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

    private static String css() {
        try (InputStream in = KnopfBlasenOptikTest.class.getResourceAsStream("/studienplaner.css")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Der Hex-Wert eines Tokens aus dem :root-Block von studienplaner.css. */
    private static String token(String name) {
        Matcher m = Pattern.compile("\\s" + Pattern.quote(name) + ":\\s*(#[0-9A-Fa-f]{6});").matcher(css());
        assertThat(m.find()).as("Token " + name + " ist definiert").isTrue();
        return m.group(1);
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    private static String fuellung(Region r, int index) {
        assertThat(r.getBackground()).as(r.getStyleClass() + " hat einen Hintergrund").isNotNull();
        return hex((Color) r.getBackground().getFills().get(index).getFill());
    }

    private static void gleicherAufbau(Region a, Region b) {
        assertThat(a.getBackground()).isNotNull();
        assertThat(b.getBackground()).isNotNull();
        List<BackgroundFill> fa = a.getBackground().getFills();
        List<BackgroundFill> fb = b.getBackground().getFills();
        assertThat(fa).as("gleich viele Ebenen (Rand + Fläche)").hasSize(2).hasSameSizeAs(fb);
        for (int i = 0; i < fa.size(); i++) {
            assertThat(fa.get(i).getInsets()).as("Abstand Ebene " + i).isEqualTo(fb.get(i).getInsets());
            assertThat(fa.get(i).getRadii()).as("Rundung Ebene " + i).isEqualTo(fb.get(i).getRadii());
        }
        assertThat(a.getPadding()).isEqualTo(b.getPadding());
        assertThat(a.getWidth()).as("Breite").isEqualTo(b.getWidth());
        assertThat(a.getHeight()).as("Höhe").isEqualTo(b.getHeight());
    }

    private record Fenster(ProfilFormular formular, StackPane wurzel) {
        Button speichern() {
            return formular.lookupAll(".button").stream().filter(n -> n instanceof Button b && "Speichern".equals(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow();
        }

        void layout() {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    private Fenster neuesFenster() {
        ProfilFormular formular = new ProfilFormular(service, statistikService, p -> { }, () -> { }, p -> true, () -> { }, true);
        StackPane wurzel = new StackPane(formular, Sprechblase.installieren());
        wurzel.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        new Scene(wurzel, 1280, 820);
        formular.neu();
        Fenster f = new Fenster(formular, wurzel);
        f.layout();
        return f;
    }

    @SuppressWarnings("unchecked")
    private static void fertigAusfuellen(Fenster f) {
        ((TextField) f.formular().lookup("#nutzer-name")).setText("Beispielname");
        ((TextField) f.formular().lookup("#studiengang-name")).setText("Beispiel");
        ((ComboBox<Abschluss>) f.formular().lookup("#abschluss")).setValue(Abschluss.BACHELOR);
        f.layout();
    }

    @Test
    void grauerKnopfHatRandUndGleicheMasseWieDerNormaleKnopfUndSpringtBeimWechselNicht() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            Button knopf = f.speichern();
            assertThat(knopf.getStyleClass()).contains("knopf-unvollstaendig");
            assertThat(knopf.isDisabled()).as("klickbar").isFalse();
            assertThat(knopf.getCursor()).as("Cursor normal").isNull();
            assertThat(fuellung(knopf, 0)).as("Rand grau").isEqualToIgnoringCase(token("-knopf-grau-rand"));
            assertThat(fuellung(knopf, 1)).as("Grund grau").isEqualToIgnoringCase(token("-knopf-grau-grund"));
            assertThat(hex((Color) knopf.getTextFill())).isEqualToIgnoringCase(token("-knopf-grau-text"));
            double breite = knopf.getWidth();
            double hoehe = knopf.getHeight();
            var insets = knopf.getBackground().getFills().stream().map(BackgroundFill::getInsets).toList();
            var radien = knopf.getBackground().getFills().stream().map(BackgroundFill::getRadii).toList();

            fertigAusfuellen(f);
            assertThat(knopf.getStyleClass()).contains("hauptknopf").doesNotContain("knopf-unvollstaendig");
            assertThat(fuellung(knopf, 0)).as("Rand normal vorhanden").isNotNull();
            assertThat(knopf.getWidth()).as("Breite grau = normal").isEqualTo(breite);
            assertThat(knopf.getHeight()).as("Höhe grau = normal").isEqualTo(hoehe);
            assertThat(knopf.getBackground().getFills().stream().map(BackgroundFill::getInsets).toList()).isEqualTo(insets);
            assertThat(knopf.getBackground().getFills().stream().map(BackgroundFill::getRadii).toList()).isEqualTo(radien);
            return null;
        });
    }

    @Test
    void alleKnopfBasisklassenHabenDenGleichenAufbau() throws Exception {
        fx(() -> {
            Button normal = new Button("Abbrechen");
            Button haupt = new Button("Abbrechen");
            haupt.getStyleClass().add("hauptknopf");
            Button grau = new Button("Abbrechen");
            grau.getStyleClass().add("knopf-unvollstaendig");
            StackPane wurzel = new StackPane(new VBox(8, normal, haupt, grau));
            wurzel.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
            new Scene(wurzel, 1280, 820);
            wurzel.applyCss();
            wurzel.layout();
            gleicherAufbau(normal, haupt);
            gleicherAufbau(normal, grau);
            // Speichern, Weiter, Übernehmen, Abbrechen, Löschen sind einfache Knöpfe oder Hauptknöpfe: dieselbe Höhe wie die gemessene Reihe
            assertThat(normal.getHeight()).isEqualTo(25);
            assertThat(fuellung(normal, 0)).isEqualToIgnoringCase(token("-token-feld-rand"));
            return null;
        });
    }

    @Test
    void dieBlaseHatHellenRotenGrundRoterRandRundungSchattenUndEinenPfeilMitRand() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            f.speichern().fire();
            List<Node> blasen = List.copyOf(f.wurzel().lookupAll(".sprechblase"));
            assertThat(blasen).as("eine Blase je fehlerhaftem Feld").hasSize(3);
            for (Node n : blasen) {
                Label blase = (Label) n;
                assertThat(blase.getBackground()).as("Hintergrund").isNotNull();
                assertThat(fuellung(blase, 0)).isEqualToIgnoringCase(token("-sprechblase-grund"));
                assertThat(blase.getBackground().getFills().get(0).getRadii().getTopLeftHorizontalRadius()).isEqualTo(8);
                assertThat(blase.getBorder()).as("Rand").isNotNull();
                var rand = blase.getBorder().getStrokes().get(0);
                assertThat(hex((Color) rand.getTopStroke())).isEqualToIgnoringCase(token("-sprechblase-rand"));
                assertThat(rand.getWidths().getTop()).isEqualTo(1);
                assertThat(rand.getRadii().getTopLeftHorizontalRadius()).isEqualTo(8);
                assertThat(blase.getEffect()).as("leichter Schatten").isInstanceOf(DropShadow.class);
                assertThat(blase.getPadding().getLeft()).as("Text klebt nicht").isGreaterThanOrEqualTo(12);
                assertThat(blase.getPadding().getTop()).isGreaterThanOrEqualTo(8);
                assertThat(hex((Color) blase.getTextFill())).as("dunkler Text").isEqualToIgnoringCase(token("-token-text"));
            }
            for (Node n : f.wurzel().lookupAll(".sprechblase-pfeil")) {
                Shape pfeil = (Shape) n;
                assertThat(hex((Color) pfeil.getFill())).as("Pfeil in Blasenfarbe").isEqualToIgnoringCase(token("-sprechblase-grund"));
                assertThat(hex((Color) pfeil.getStroke())).as("Pfeil mit Rand").isEqualToIgnoringCase(token("-sprechblase-rand"));
                assertThat(pfeil.getStrokeWidth()).isEqualTo(1);
            }
            return null;
        });
    }

    @Test
    void dieBlasenLageBleibtUeberOderUnterDemFeldUndImFenster() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            f.speichern().fire();
            Node name = f.formular().lookup("#nutzer-name");
            Bounds nameBox = name.localToScene(name.getBoundsInLocal());
            Node erste = f.wurzel().lookupAll(".sprechblase").iterator().next();
            Bounds blase = erste.getParent().localToScene(erste.getParent().getBoundsInLocal());
            assertThat(blase.getMaxY() <= nameBox.getMinY() + 1 || blase.getMinY() >= nameBox.getMaxY() - 1)
                    .as("Blase mit Pfeil steht über oder unter dem Feld, nicht darauf").isTrue();
            assertThat(blase.getMinX()).isGreaterThanOrEqualTo(0);
            assertThat(blase.getMaxX()).isLessThanOrEqualTo(1280);
            assertThat(blase.getMinY()).isGreaterThanOrEqualTo(0);
            assertThat(blase.getMaxY()).isLessThanOrEqualTo(820);
            return null;
        });
    }

    @Test
    void kontrasteSindGerechnetMindestensVierKommaFuenf() {
        assertThat(KontrastHilfe.kontrast(token("-knopf-grau-text"), token("-knopf-grau-grund"))).as("Text auf grauem Knopf")
                .isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast(token("-token-text"), token("-sprechblase-grund"))).as("Text in der Blase")
                .isGreaterThanOrEqualTo(4.5);
        assertThat(KontrastHilfe.kontrast(token("-sprechblase-rand"), token("-sprechblase-grund"))).as("Rand der Blase sichtbar")
                .isGreaterThanOrEqualTo(3.0);
    }

    @Test
    void jedesTokenDerFehlerkonzeptRegelnIstDefiniert() {
        String css = css();
        Matcher benutzt = Pattern.compile("(-(?:knopf-grau|sprechblase)-[a-z]+)").matcher(css);
        while (benutzt.find()) {
            token(benutzt.group(1));
        }
    }
}
