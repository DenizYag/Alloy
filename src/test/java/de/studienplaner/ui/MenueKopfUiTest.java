package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.MotivationText;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: Der Menü-Kopf kürzt nie (Studienzeile ganz lesbar); Level und Lern-Serie stehen als Badges oben rechts. Erfundene Daten. */
@Tag("ui")
class MenueKopfUiTest {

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

    private static void texte(Node n, List<Text> sammeln) {
        if (n instanceof Text t && n.isVisible()) {
            sammeln.add(t);
        }
        if (n instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> texte(k, sammeln));
        }
    }

    @Test
    void keinTextImKopfEndetAufAuslassungspunkte() throws Exception {
        Studiengang p = new Studiengang("Beispielstudium Informatik", 180, 6);
        p.setAbschluss(Abschluss.BACHELOR);
        p.setAktuellesSemester(4);
        p.setNutzerName("Beispielnutzer");
        fx(() -> {
            Region heute = new Region();
            heute.setMinSize(380, 900); // eine volle Box „Heute“ drückt den Kopf so weit wie möglich zusammen
            ProfilMenue menue = new ProfilMenue(p, 42, z -> () -> { }, new de.studienplaner.service.WeisheitText.Zitat("Ein Beispielsatz.", "Beispiel"),
                    heute, new ProfilMenue.Motivation(MotivationText.klausurOhnePlan("Beispielmodul Analysis", 3), () -> { },
                    MotivationText.serie(6), MotivationText.serieTooltip(9, true), "Level 3", "Beispiel", "level-aussehen-0"));
            BorderPane layout = new BorderPane(SeitenRahmen.umhuellen(menue));
            Scene szene = new Scene(layout, 1280, 820);
            szene.getStylesheets().add(MenueKopfUiTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                layout.applyCss();
                layout.layout();
            }
            Node kopf = menue.lookup(".menue-hallo").getParent().getParent();
            List<Text> alle = new ArrayList<>();
            texte(kopf, alle);
            assertThat(alle).isNotEmpty().allSatisfy(t -> assertThat(t.getText()).as("gekürzt").doesNotEndWith("…").doesNotEndWith("..."));
            String studienzeile = ((Label) menue.lookup(".menue-info")).getText();
            assertThat(studienzeile).endsWith("42 von 180");
            assertThat(alle).extracting(t -> t.getText().replaceAll("\\s+", " ")).as("Studienzeile ganz gezeichnet").contains(studienzeile);
            // Runde 15d (Anforderung geändert): das Level-Badge steht in der oberen Leiste neben dem Profil-Knopf, im Menü nur die Serie
            assertThat(menue.lookup(".menue-level")).isNull();
            Node serie = menue.lookup(".menue-serie");
            assertThat(serie).isNotNull();
            assertThat(((Label) serie).getText()).isEqualTo("🔥 6 Tage Lern-Serie");
            double hallo = menue.lookup(".menue-hallo").localToScene(0, 0).getX();
            assertThat(serie.localToScene(0, 0).getX()).as("Badge rechts").isGreaterThan(hallo + 600);
            return null;
        });
    }
}
