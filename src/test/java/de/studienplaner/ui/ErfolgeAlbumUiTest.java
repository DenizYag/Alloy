package de.studienplaner.ui;

import de.studienplaner.service.Erfolge;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: das Erfolge-Album blättert in Seiten mit gleich großen Karten, filtert und kürzt keinen Text. Erfundene Zahlen. */
@Tag("ui")
class ErfolgeAlbumUiTest {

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

    private static void keinGekuerzterText(Node n) {
        if (n instanceof Text t) {
            assertThat(t.getText()).as("gekürzt").doesNotEndWith("…");
        }
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(ErfolgeAlbumUiTest::keinGekuerzterText);
        }
    }

    @Test
    void blaettertFiltertUndHaeltDieKartenGleichGross() throws Exception {
        var k = new Erfolge.Kennzahlen(EnumSet.allOf(Erfolge.Bereich.class),
                Map.of(Erfolge.Groesse.KLAUSUREN, 12, Erfolge.Groesse.BUDGET_MONATE, 4, Erfolge.Groesse.LERN_MINUTEN, 700), 180);
        List<Erfolge.Abzeichen> alle = Erfolge.auswerten(k, Map.of(), LocalDate.of(2026, 11, 25));
        int erreicht = (int) alle.stream().filter(Erfolge.Abzeichen::erreicht).count();
        fx(() -> {
            ErfolgeAlbum album = new ErfolgeAlbum(alle);
            Scene szene = new Scene(new StackPane(album), 900, 600);
            szene.getStylesheets().add(ErfolgeAlbumUiTest.class.getResource("/studienplaner.css").toExternalForm());
            int seiten = (alle.size() + 7) / 8;
            for (int s = 1; s <= seiten; s++) {
                album.applyCss();
                album.layout();
                assertThat(album.seitenTextFuerTest().getText()).isEqualTo("Seite " + s + " von " + seiten);
                assertThat(album.rasterFuerTest().getChildren()).hasSizeLessThanOrEqualTo(8)
                        .allSatisfy(karte -> assertThat(((Region) karte).getWidth()).isEqualTo(ErfolgeAlbum.KARTE_BREITE))
                        .allSatisfy(karte -> assertThat(((Region) karte).getHeight()).isEqualTo(ErfolgeAlbum.KARTE_HOEHE));
                keinGekuerzterText(album);
                album.weiterFuerTest().fire();
            }
            assertThat(album.weiterFuerTest().isDisabled()).as("letzte Seite").isTrue();
            ToggleButton nurErreicht = (ToggleButton) album.lookupAll(".reiter-knopf").stream()
                    .filter(n -> "Erreicht".equals(((ToggleButton) n).getText())).findFirst().orElseThrow();
            nurErreicht.fire();
            assertThat(album.rasterFuerTest().getChildren()).hasSize(Math.min(8, erreicht));
            assertThat(album.lookup(".pokal-zahl")).as("Zahl im Pokal").isNotNull();
            assertThat(album.lookupAll(".pokal-zahl").stream().map(n -> ((javafx.scene.control.Label) n).getText())).contains("4");
            return null;
        });
    }
}
