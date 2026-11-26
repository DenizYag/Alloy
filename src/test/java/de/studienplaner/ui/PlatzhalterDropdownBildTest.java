package de.studienplaner.ui;

import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import de.studienplaner.service.KlausurTerminText;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Render-Test: Das GEÖFFNETE Dropdown mit dem nicht angelegten Modul (gewählt, also "selected") wird gezeichnet. Der Platzhalter ist grau
 * hinterlegt, nie blau (auch nicht unter der Maus), und der Text hat mindestens 4,5 : 1 Kontrast. Bild: target/bilder/platzhalter-dropdown.png.
 */
@org.junit.jupiter.api.Tag("ui")
class PlatzhalterDropdownBildTest {

    private static final boolean TOOLKIT = toolkitStarten();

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

    private static void imFx(Runnable aktion) throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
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
        assertThat(fertig.await(30, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }

    private static double leuchtdichte(Color c) {
        double[] k = {c.getRed(), c.getGreen(), c.getBlue()};
        for (int i = 0; i < 3; i++) {
            k[i] = k[i] <= 0.03928 ? k[i] / 12.92 : Math.pow((k[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * k[0] + 0.7152 * k[1] + 0.0722 * k[2];
    }

    private static double kontrast(Color a, Color b) {
        double la = leuchtdichte(a);
        double lb = leuchtdichte(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    @Test
    void derNichtAngelegteEintragImGeoeffnetenDropdownIstGrauUndLesbarNieBlau() throws Exception {
        ComboBox<ModulWahl> box = new ComboBox<>();
        Stage[] fenster = new Stage[1];
        imFx(() -> {
            ModulWahl platzhalter = new ModulWahl(null, "99-001", null, null);
            box.getItems().setAll(platzhalter, new ModulWahl(1L, "Ein Modul", "EM", null), new ModulWahl(-1L, "Neues Modul anlegen", null, null));
            box.setCellFactory(l -> Formularbausteine.platzhalterZelle(m -> m.id() == null ? KlausurTerminText.nichtAngelegt(m.kurz()) : m.kurz(),
                    m -> m.id() == null, false));
            box.setButtonCell(Formularbausteine.platzhalterZelle(m -> m.id() == null ? KlausurTerminText.nichtAngelegt(m.kurz()) : m.kurz(),
                    m -> m.id() == null, true));
            box.setValue(platzhalter);
            Scene szene = new Scene(new StackPane(box), 400, 300);
            szene.getStylesheets().add(PlatzhalterDropdownBildTest.class.getResource("/studienplaner.css").toExternalForm());
            fenster[0] = new Stage();
            fenster[0].setScene(szene);
            fenster[0].show();
            box.show();
        });
        // Bedingung statt festem Warten: bis das Popup im Fenster steht und die erste Zelle ihren Text hat (höchstens 15 s).
        java.util.concurrent.atomic.AtomicBoolean bereit = new java.util.concurrent.atomic.AtomicBoolean();
        long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!bereit.get() && System.nanoTime() < ende) {
            imFx(() -> bereit.set(box.getSkin() instanceof ComboBoxListViewSkin<?> skin && skin.getPopupContent() != null
                    && skin.getPopupContent().getScene() != null
                    && skin.getPopupContent().lookupAll(".list-cell").stream()
                            .anyMatch(n -> n instanceof ListCell<?> c && c.getIndex() == 0 && c.getText() != null)));
            if (!bereit.get()) {
                Thread.sleep(20);
            }
        }
        assertThat(bereit.get()).as("Popup mit erster Zelle erschienen").isTrue();
        try {
            imFx(() -> {
                Node inhalt = ((ComboBoxListViewSkin<?>) box.getSkin()).getPopupContent();
                inhalt.applyCss();
                inhalt.getScene().getRoot().layout();
                ListCell<?> zelle = (ListCell<?>) inhalt.lookupAll(".list-cell").stream().filter(n -> n instanceof ListCell<?> c && c.getIndex() == 0)
                        .findFirst().orElseThrow();
                assertThat(zelle.getText()).isEqualTo("99-001 (nicht angelegt)");
                assertThat(zelle.isSelected()).as("gewählter Eintrag").isTrue();
                for (boolean maus : new boolean[] {false, true}) {
                    zelle.pseudoClassStateChanged(PseudoClass.getPseudoClass("hover"), maus);
                    inhalt.applyCss();
                    WritableImage bild = inhalt.snapshot(new SnapshotParameters(), null);
                    if (!maus) {
                        TabellenBild.speichern(inhalt, "platzhalter-dropdown");
                    }
                    var rand = inhalt.sceneToLocal(zelle.localToScene(zelle.getBoundsInLocal()));
                    PixelReader px = bild.getPixelReader();
                    Color grund = px.getColor((int) rand.getMaxX() - 6, (int) (rand.getMinY() + rand.getHeight() / 2));
                    // Runde 10 (Anforderung geändert): alle dunklen Flächen sind violett getönt (Blau > Rot); Blau/Cyan der Auswahl
                    // erkennt man an Grün über Rot (-zeile-auswahl, -token-aktiv-grund), das Violett der Flächen nicht.
                    assertThat(grund.getGreen() - grund.getRed()).as("kein Blau (Maus: " + maus + ")").isLessThan(0.05);
                    Color auswahl = Tokenfarbe.von("-zeile-auswahl");
                    assertThat(auswahl.getGreen() - auswahl.getRed()).as("die Prüfung erkennt das Auswahl-Blau").isGreaterThanOrEqualTo(0.05);
                    // Runde 10 (Anforderung geändert): "grau" ist die neutrale dunkle Fläche -token-hover statt Hellgrau #EEEEEE
                    Color grau = Tokenfarbe.von("-token-hover");
                    assertThat(Math.abs(grund.getRed() - grau.getRed()) + Math.abs(grund.getGreen() - grau.getGreen())
                            + Math.abs(grund.getBlue() - grau.getBlue())).as("graue Fläche").isLessThan(0.06);
                    Color text = (Color) zelle.getTextFill();
                    assertThat(kontrast(text, grund)).as("Kontrast").isGreaterThanOrEqualTo(4.5);
                    // wirklich gezeichnet: im Zellbereich liegen dunkle Textpixel
                    boolean dunkel = false;
                    for (int y = (int) rand.getMinY(); y < rand.getMaxY(); y++) {
                        for (int x = (int) rand.getMinX(); x < Math.min(rand.getMaxX(), bild.getWidth()); x++) {
                            dunkel |= kontrast(px.getColor(x, y), grund) >= 4.5;
                        }
                    }
                    assertThat(dunkel).as("Text sichtbar").isTrue();
                }
            });
        } finally {
            imFx(() -> fenster[0].close());
        }
    }
}
