package de.studienplaner.ui;

import de.studienplaner.service.LernTimer;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.WidgetRegeln;
import de.studienplaner.service.WidgetService;
import javafx.animation.PauseTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Supplier;

/**
 * Die Teile des Widgets (für das Widget selbst und die Vorschau in den Einstellungen): je Inhalt ein Schild mit einem Wort und einer Zahl,
 * darunter höchstens zwei Einträge (lange Texte brechen um). Fährt man über „Heute“ oder „To-dos“, zeigt ein kleines Fenster alle Einträge; To-dos lassen sich dort
 * abhaken. „Lernfortschritt“ zeigt das Modul, das man gerade lernt, mit Balken.
 */
final class WidgetInhalt {

    static final double BREITE = 220;
    private static final int ZEILEN = 2;

    private WidgetInhalt() {
    }

    /**
     * @param timerModul das Modul des laufenden Timers (null = keins)
     * @param geaendert  läuft nach einer Änderung (To-do abgehakt), damit das Widget neu lädt
     */
    static Node teil(WidgetRegeln.Inhalt i, Long p, WidgetService daten, ProduktivService produktiv, Supplier<Node> timer, String timerModul,
                     Runnable geaendert) {
        return switch (i) {
            case TIMER -> timer.get();
            case HEUTE -> {
                List<WidgetService.Zeile> zeilen = daten.heute(p);
                VBox box = new VBox(4, schild("Heute", zeilen.size()));
                zeilen.stream().limit(ZEILEN).forEach(z -> box.getChildren().add(eintrag(z.zeit(), z.text())));
                if (zeilen.size() > ZEILEN) {
                    box.getChildren().add(leer("+ " + (zeilen.size() - ZEILEN) + " weitere, Maus darüber"));
                }
                if (zeilen.isEmpty()) {
                    box.getChildren().add(leer("Nichts geplant"));
                }
                Node k = karte(box);
                hover(k, () -> {
                    VBox alle = new VBox(6, schild("Heute", zeilen.size()));
                    zeilen.forEach(z -> alle.getChildren().add(eintrag(z.zeit(), z.text())));
                    return alle;
                });
                yield k;
            }
            case TODOS -> {
                List<ProduktivService.ToDoZeile> todos = produktiv.faellige(p);
                VBox box = new VBox(4, schild("To-dos", todos.size()));
                todos.stream().limit(ZEILEN).forEach(t -> box.getChildren().add(eintrag(t.ueberfaellig() ? "!" : "•", t.text())));
                if (todos.size() > ZEILEN) {
                    box.getChildren().add(leer("+ " + (todos.size() - ZEILEN) + " weitere, Maus darüber"));
                }
                if (todos.isEmpty()) {
                    box.getChildren().add(leer("Nichts fällig"));
                }
                Node k = karte(box);
                hover(k, () -> {
                    VBox alle = new VBox(6, schild("To-dos", todos.size()));
                    for (ProduktivService.ToDoZeile t : todos) {
                        // derselbe Kreis wie in der To-do-Liste: anklicken = erledigt
                        javafx.scene.control.Button kreis = new javafx.scene.control.Button("");
                        kreis.getStyleClass().addAll("todo-kreis", "todo-kreis-aus");
                        kreis.setTooltip(TooltipFabrik.geteilt("Erledigt"));
                        Label text = new Label(t.text());
                        text.getStyleClass().add("widget-text");
                        text.setWrapText(true);
                        text.setMaxWidth(BREITE - 20);
                        kreis.setOnAction(e -> {
                            produktiv.todoErledigt(t.id(), true);
                            kreis.setText("✓");
                            kreis.getStyleClass().setAll("button", "todo-kreis", "todo-kreis-an");
                            geaendert.run();
                        });
                        HBox zeile = new HBox(8, kreis, text);
                        zeile.setAlignment(Pos.CENTER_LEFT);
                        alle.getChildren().add(zeile);
                    }
                    if (todos.isEmpty()) {
                        alle.getChildren().add(leer("Nichts fällig"));
                    }
                    return alle;
                });
                yield k;
            }
            case FORTSCHRITT -> {
                VBox box = new VBox(4, schild("Lernplan", -1));
                daten.lernstand(p, timerModul).ifPresentOrElse(s -> {
                    Label modul = new Label(s.modul());
                    modul.getStyleClass().add("widget-text");
                    modul.setWrapText(true);
                    modul.setMaxWidth(BREITE - 16);
                    modul.setTooltip(TooltipFabrik.geteilt(s.modul()));
                    ProgressBar balken = new ProgressBar(s.prozent() / 100.0);
                    balken.getStyleClass().add("widget-balken");
                    balken.setMaxWidth(Double.MAX_VALUE);
                    Label zahl = new Label(s.prozent() + " %  ·  " + LernTimer.stundenMinuten(s.erledigtMin()) + " von "
                            + LernTimer.stundenMinuten(s.geplantMin()) + " h");
                    zahl.getStyleClass().add("widget-leer");
                    box.getChildren().addAll(modul, balken, zahl);
                }, () -> box.getChildren().add(leer("Kein aktiver Lernplan")));
                yield karte(box);
            }
        };
    }

    /** Erst wenn die Maus so lange auf dem Teil bleibt, öffnet sich das Fenster (kurz darüber streifen öffnet nichts). */
    static final Duration OEFFNEN_NACH = Duration.millis(450);
    static final Duration EINBLENDEN = Duration.millis(180);

    /**
     * Beim Verweilen ein kleines Fenster links neben dem Teil mit allem: erst nach {@link #OEFFNEN_NACH}, dann weich eingeblendet; es bleibt, solange die Maus auf Teil oder Fenster ist, und blendet beim Verlassen weich aus.
     */
    private static void hover(Node teil, Supplier<Node> inhalt) {
        Popup fenster = new Popup();
        fenster.setAutoHide(true);
        PauseTransition schliessen = new PauseTransition(Duration.millis(250));
        PauseTransition oeffnen = new PauseTransition(OEFFNEN_NACH);
        javafx.animation.FadeTransition[] ausblenden = {null};
        schliessen.setOnFinished(e -> {
            if (!fenster.isShowing() || fenster.getContent().isEmpty()) {
                fenster.hide();
                return;
            }
            javafx.animation.FadeTransition aus = new javafx.animation.FadeTransition(EINBLENDEN, fenster.getContent().get(0));
            aus.setToValue(0);
            aus.setOnFinished(x -> fenster.hide());
            ausblenden[0] = aus;
            aus.play();
        });
        oeffnen.setOnFinished(e -> {
            if (fenster.isShowing() || teil.getScene() == null || teil.getScene().getWindow() == null || !teil.isHover()) {
                return;
            }
            VBox wurzel = new VBox(inhalt.get());
            wurzel.getStyleClass().addAll("widget", "widget-popup");
            wurzel.setPrefWidth(BREITE + 40);
            wurzel.setOnMouseEntered(x -> {
                schliessen.stop();
                if (ausblenden[0] != null) {
                    ausblenden[0].stop();
                    wurzel.setOpacity(1);
                }
            });
            wurzel.setOnMouseExited(x -> schliessen.playFromStart());
            wurzel.setOpacity(0);
            fenster.getContent().setAll(wurzel);
            fenster.getScene().getStylesheets().setAll(teil.getScene().getStylesheets());
            Bounds b = teil.localToScreen(teil.getBoundsInLocal());
            fenster.show(teil, b.getMinX() - BREITE - 56, b.getMinY());
            javafx.animation.FadeTransition ein = new javafx.animation.FadeTransition(EINBLENDEN, wurzel);
            ein.setToValue(1);
            ein.play();
        });
        teil.setOnMouseEntered(e -> {
            schliessen.stop();
            if (!fenster.isShowing()) {
                oeffnen.playFromStart();
            } else if (ausblenden[0] != null) {
                ausblenden[0].stop(); // war gerade beim Ausblenden: bleibt offen
                fenster.getContent().get(0).setOpacity(1);
            }
        });
        teil.setOnMouseExited(e -> {
            oeffnen.stop();
            schliessen.playFromStart();
        });
    }

    /** Ein Schild: ein Wort, rechts die Zahl (−1 = keine). */
    private static Node schild(String wort, int zahl) {
        Label w = new Label(wort.toUpperCase(java.util.Locale.GERMAN));
        w.getStyleClass().add("widget-schild");
        HBox h = new HBox(6, w);
        h.setAlignment(Pos.CENTER_LEFT);
        if (zahl >= 0) {
            Region luecke = new Region();
            HBox.setHgrow(luecke, Priority.ALWAYS);
            Label z = new Label(String.valueOf(zahl));
            z.getStyleClass().add("widget-zahl");
            h.getChildren().addAll(luecke, z);
        }
        return h;
    }

    /** Eine Zeile: vorn ein kurzes Merkmal (Uhrzeit, •, !), dahinter der Text (eine Zeile, ganz im Tooltip). */
    private static Node eintrag(String merkmal, String text) {
        Label t = new Label(text);
        t.getStyleClass().add("widget-text");
        t.setWrapText(true); // nie abgeschnitten: lieber eine zweite Zeile
        t.setMaxWidth(BREITE - (merkmal.isEmpty() ? 16 : 64));
        t.setTooltip(TooltipFabrik.geteilt(text));
        if (merkmal.isEmpty()) {
            return t;
        }
        Label m = new Label(merkmal);
        m.getStyleClass().add("!".equals(merkmal) ? "widget-merkmal-alt" : "widget-merkmal");
        m.setMinWidth(Region.USE_PREF_SIZE);
        HBox h = new HBox(8, m, t);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Label leer(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("widget-leer");
        return l;
    }

    private static Node karte(Node inhalt) {
        VBox k = new VBox(inhalt);
        k.getStyleClass().add("widget-teil");
        return k;
    }
}
