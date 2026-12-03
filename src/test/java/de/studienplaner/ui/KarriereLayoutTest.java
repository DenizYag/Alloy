package de.studienplaner.ui;

import de.studienplaner.service.KarriereRegeln;
import de.studienplaner.service.KarriereService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Runde 16: leere Kanban-Spalten reichen nicht bis zum Fensterboden, die Formularkarte beginnt auf der Höhe der Spalten. */
@Tag("ui")
class KarriereLayoutTest {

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

    @Test
    void leereSpaltenSindKurzUndFormularBeginntObenBuendig() throws Exception {
        KarriereService service = mock(KarriereService.class);
        when(service.bewerbungen(1L)).thenReturn(List.of());
        when(service.stand(1L)).thenReturn(new KarriereRegeln.Stand(0, 0, 0, 0, null, null, null));
        when(service.ziel(1L)).thenReturn(Optional.empty());
        double[] werte = fx(() -> {
            KarriereAnsicht seite = new KarriereAnsicht(service, 1L);
            seite.aktualisieren();
            Scene szene = new Scene(seite, 1280, 820);
            szene.getStylesheets().add(KarriereAnsicht.class.getResource("/studienplaner.css").toExternalForm());
            seite.applyCss();
            seite.layout();
            Node spalte = seite.lookup(".kanban-spalte");
            Node formular = seite.lookupAll(".glas-karte").stream().reduce((a, b) -> b).orElseThrow();
            Bounds s = spalte.localToScene(spalte.getLayoutBounds());
            Bounds f = formular.localToScene(formular.getLayoutBounds());
            return new double[] {s.getMinY(), s.getHeight(), f.getMinY(), szene.getHeight()};
        });
        assertThat(werte[2]).isEqualTo(werte[0]);
        assertThat(werte[1]).isLessThan(werte[3] / 2);
    }
}
