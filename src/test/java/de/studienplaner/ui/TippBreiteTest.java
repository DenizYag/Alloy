package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.TippText;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B7: Wie viele der Tipps passen bei 1280 px in die freie Fläche der Leiste (die Leiste blendet einen zu langen Tipp aus und wählt einen anderen)?
 * Mindestens drei Viertel sollen passen, sonst sähe man nur einen Teil der Liste.
 */
@Tag("ui")
class TippBreiteTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Test
    void mindestensDreiViertelDerTippsPassenBeiVollerBreite() throws Exception {
        CompletableFuture<List<String>> zuLang = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Navigationsleiste leiste = new Navigationsleiste(z -> { }, () -> { }, () -> { }, () -> { });
                BorderPane wurzel = new BorderPane();
                wurzel.setTop(leiste);
                Scene szene = new Scene(new StackPane(wurzel, leiste.overlay()), 1280, 400);
                szene.getStylesheets().add(TippBreiteTest.class.getResource("/studienplaner.css").toExternalForm());
                leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
                for (int i = 0; i < 3; i++) {
                    szene.getRoot().applyCss();
                    szene.getRoot().layout();
                }
                List<String> liste = new ArrayList<>();
                for (TippText.Tipp tipp : TippText.ALLE) {
                    if (!leiste.tippFuerTest().passt(TippText.anzeigeTeile(tipp))) {
                        liste.add(tipp.id() + " (" + tipp.text().length() + ")");
                    }
                }
                zuLang.complete(liste);
            } catch (Throwable t) {
                zuLang.completeExceptionally(t);
            }
        });
        List<String> nichtPassend = zuLang.get(60, TimeUnit.SECONDS);

        assertThat(TippText.ALLE.size() - nichtPassend.size()).as("passen: " + (TippText.ALLE.size() - nichtPassend.size()) + " von " + TippText.ALLE.size()
                + ", zu lang: " + nichtPassend).isGreaterThanOrEqualTo(TippText.ALLE.size() * 3 / 4);
    }
}
