package de.studienplaner.ui;

import de.studienplaner.ui.Sprechblase.Ziel;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Sprechblasen im Fenster 1280 x 820: erst nach dem Aufruf da, an jedem Feld, Fokus ins erste, nie außerhalb der Szene, weg bei
 * Korrektur, Klick woanders und Escape; eine Blase ohne Feld steht am Knopf. Erfundene Felder, kein Dienst.
 */
@Tag("ui")
class SprechblaseTest {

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

    @AfterEach
    void aufraeumen() throws Exception {
        fx(() -> {
            Sprechblase.schliessen();
            return null;
        });
    }

    private record Aufbau(Scene szene, StackPane wurzel, TextField oben, TextField mitte, TextField unten, Button knopf) {
    }

    /** Drei Felder untereinander (das erste ganz oben, das letzte ganz unten), ein Knopf; darüber die Ebene der Blasen. */
    private static Aufbau aufbauen() {
        TextField oben = new TextField();
        TextField mitte = new TextField();
        TextField unten = new TextField();
        Button knopf = new Button("Speichern");
        VBox inhalt = new VBox(230, oben, mitte, unten, knopf);
        inhalt.setPadding(new javafx.geometry.Insets(0, 0, 0, 600));
        StackPane wurzel = new StackPane(inhalt, Sprechblase.installieren());
        wurzel.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        Scene szene = new Scene(wurzel, 1280, 820);
        wurzel.applyCss();
        wurzel.layout();
        return new Aufbau(szene, wurzel, oben, mitte, unten, knopf);
    }

    private static List<Node> blasen(Aufbau a) {
        return List.copyOf(a.wurzel().lookupAll(".sprechblase"));
    }

    private static void mausDruecken(Node ziel) {
        Event.fireEvent(ziel, new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.PRIMARY, 1, false, false, false, false,
                true, false, false, true, false, false, null));
    }

    @Test
    void ohneAufrufStehtKeineBlase() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            assertThat(blasen(a)).isEmpty();
            assertThat(Sprechblase.anzahl()).isZero();
            return null;
        });
    }

    @Test
    void anJedemFehlerhaftenFeldStehtEineBlaseMitSeinemSatzUndDerFokusGehtInsErsteFeld() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            Sprechblase.zeigen(List.of(new Ziel(a.mitte(), "Trage den Wert ein."), new Ziel(a.unten(), "Wähle etwas aus.")), a.knopf());
            assertThat(Sprechblase.anzahl()).isEqualTo(2);
            assertThat(blasen(a)).extracting(n -> ((Label) n).getText()).containsExactlyInAnyOrder("Trage den Wert ein.", "Wähle etwas aus.");
            assertThat(a.szene().getFocusOwner()).as("Fokus ins erste fehlerhafte Feld").isSameAs(a.mitte());
            return null;
        });
    }

    @Test
    void jedeBlaseStehtInnerhalbDerSzeneAuchAmOberenUndUnterenRand() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            Sprechblase.zeigen(List.of(new Ziel(a.oben(), "Satz oben."), new Ziel(a.unten(), "Satz unten."), new Ziel(null, "Satz am Knopf.")),
                    a.knopf());
            assertThat(blasen(a)).hasSize(3);
            for (Node blase : blasen(a)) {
                Bounds b = blase.localToScene(blase.getBoundsInLocal());
                assertThat(b.getMinX()).as(((Label) blase).getText()).isGreaterThanOrEqualTo(0);
                assertThat(b.getMinY()).isGreaterThanOrEqualTo(0);
                assertThat(b.getMaxX()).isLessThanOrEqualTo(1280);
                assertThat(b.getMaxY()).isLessThanOrEqualTo(820);
            }
            return null;
        });
    }

    @Test
    void dieBlaseStehtUeberDemFeldUndUnterDemFeldGanzOben() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            Sprechblase.zeigen(List.of(new Ziel(a.mitte(), "Mitte."), new Ziel(a.oben(), "Oben.")), a.knopf());
            Bounds mitte = a.mitte().localToScene(a.mitte().getBoundsInLocal());
            Bounds oben = a.oben().localToScene(a.oben().getBoundsInLocal());
            Node blaseMitte = blasen(a).stream().filter(n -> "Mitte.".equals(((Label) n).getText())).findFirst().orElseThrow();
            Node blaseOben = blasen(a).stream().filter(n -> "Oben.".equals(((Label) n).getText())).findFirst().orElseThrow();
            assertThat(blaseMitte.localToScene(blaseMitte.getBoundsInLocal()).getMaxY()).as("über dem Feld").isLessThanOrEqualTo(mitte.getMinY());
            assertThat(blaseOben.localToScene(blaseOben.getBoundsInLocal()).getMinY()).as("oben kein Platz: unter dem Feld")
                    .isGreaterThanOrEqualTo(oben.getMaxY());
            return null;
        });
    }

    @Test
    void eineBlaseOhneFeldStehtAmKnopfUndDerFokusBleibt() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            a.mitte().requestFocus();
            Sprechblase.zeigen(List.of(new Ziel(null, "Wähle zuerst eine Zeile.")), a.knopf());
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(a.szene().getFocusOwner()).isSameAs(a.mitte());
            return null;
        });
    }

    @Test
    void beiDerKorrekturVerschwindetNurDieBlaseDesBehobenenFeldes() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            List<Ziel> beide = List.of(new Ziel(a.oben(), "Eins."), new Ziel(a.mitte(), "Zwei."));
            Sprechblase.zeigen(beide, a.knopf());
            Sprechblase.abgleichen(List.of(new Ziel(a.mitte(), "Zwei.")));
            assertThat(blasen(a)).extracting(n -> ((Label) n).getText()).containsExactly("Zwei.");
            Sprechblase.abgleichen(List.of());
            assertThat(blasen(a)).isEmpty();
            assertThat(Sprechblase.anzahl()).isZero();
            return null;
        });
    }

    @Test
    void einKlickWoandersUndEscapeSchliessenAlleBlasen() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            Sprechblase.zeigen(List.of(new Ziel(a.mitte(), "Zwei.")), a.knopf());
            mausDruecken(a.unten());
            assertThat(Sprechblase.anzahl()).as("Klick woanders").isZero();
            assertThat(blasen(a)).isEmpty();

            Sprechblase.zeigen(List.of(new Ziel(a.mitte(), "Zwei.")), a.knopf());
            Event.fireEvent(a.mitte(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
            assertThat(Sprechblase.anzahl()).as("Escape").isZero();
            return null;
        });
    }

    @Test
    void einNeuerAufrufErsetztDieAlteBlasen() throws Exception {
        fx(() -> {
            Aufbau a = aufbauen();
            Sprechblase.zeigen(List.of(new Ziel(a.oben(), "Alt.")), a.knopf());
            Sprechblase.zeigen(List.of(new Ziel(a.mitte(), "Neu.")), a.knopf());
            assertThat(blasen(a)).extracting(n -> ((Label) n).getText()).containsExactly("Neu.");
            return null;
        });
    }
}
