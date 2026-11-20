package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 8: Eine lange Meldung (etwa die Start-Warnung mit Profil und Modulen) ist in der Blase ganz lesbar, nie abgeschnitten. */
@Tag("ui")
class StatusbandLangTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Test
    void eineLangeMeldungStehtGanzInDerBlase() throws Exception {
        String lang = "Profil „Beispielprofil Wirtschaft“: Im falschen Semester geplant: „Beispielfach Alpha mit langem Titel“ (nur WiSe), "
                + "„Beispielfach Beta mit noch längerem Titel“ (nur SoSe) und 3 weitere. Ändern unter Studium › Module (Versuch ✎). "
                + "Profil „Zweites Beispiel“: Im falschen Semester geplant: „Beispielfach Gamma“ (nur SoSe). Ändern unter Studium › Module (Versuch ✎).";
        CompletableFuture<Void> fertig = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Node ebene = Statusband.installieren();
                StackPane wurzel = new StackPane(new Region(), ebene);
                Scene szene = new Scene(wurzel, 1280, 820);
                szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
                Statusband.zeigen(MeldungBox.Typ.WARNUNG, lang);
                wurzel.resize(1280, 820);
                wurzel.applyCss();
                wurzel.layout();
                Node karte = ebene.lookup(".meldung-karte");
                assertThat(karte.getLayoutBounds().getWidth()).as("die Blase ist breit wie im Fenster").isGreaterThan(400);
                Label text = (Label) ebene.lookup(".meldung-text");
                Text gezeigt = (Text) text.lookup(".text");
                assertThat(gezeigt.getText()).as("nicht abgeschnitten").isEqualTo(lang);
                assertThat(text.getHeight()).as("so hoch wie der umbrochene Text").isGreaterThanOrEqualTo(gezeigt.getLayoutBounds().getHeight() - 1);
                fertig.complete(null);
            } catch (Throwable fehler) {
                fertig.completeExceptionally(fehler);
            }
        });
        fertig.get(30, TimeUnit.SECONDS);
    }
}
