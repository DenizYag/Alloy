package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.LernTimer;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.WidgetRegeln;
import de.studienplaner.service.WidgetService;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Das Widget (Block G): kleines Fenster ohne Rahmen, immer im Vordergrund, mit der Maus verschiebbar; die Position bleibt gespeichert und wird nach
 * einem Monitorwechsel zurückgeholt ({@link WidgetRegeln#zurueckholen}). Inhalte und Reihenfolge aus den Einstellungen (Timer, Heute, To-dos,
 * nächste Klausur, Lernfortschritt), nur für eingeschaltete Bereiche. Leistung: Die Inhalte werden einmal pro Minute neu geholt; nur der laufende
 * Timer zählt jede Sekunde ({@link TimerSteuerung}).
 */
final class WidgetFenster {

    static final double BREITE = 252;

    private final Stage stage = new Stage(StageStyle.TRANSPARENT);
    private final VBox inhalt = new VBox(8);
    private final WidgetService daten;
    private final ProduktivService produktiv;
    private final TimerSteuerung timer;
    private final Supplier<Long> profil;
    private final Runnable appOeffnen;
    private final Timeline minutentakt;
    private TimerKarte timerKarte;
    private double ziehX;
    private double ziehY;

    WidgetFenster(WidgetService daten, ProduktivService produktiv, TimerSteuerung timer, Supplier<Long> profil, Runnable appOeffnen) {
        this.daten = daten;
        this.produktiv = produktiv;
        this.timer = timer;
        this.profil = profil;
        this.appOeffnen = appOeffnen;
        stage.setAlwaysOnTop(true);
        stage.setTitle("Studienplaner Widget");
        stage.getIcons().setAll(AppSymbol.fenster());
        javafx.scene.image.ImageView symbol = new javafx.scene.image.ImageView(AppSymbol.fx(18));
        Label titel = new Label("Studienplaner");
        titel.getStyleClass().add("widget-titel");
        Button oeffnen = rund("M14 4h6v6 M20 4l-9 9 M18 14v6H4V6h6", "App öffnen");
        oeffnen.setOnAction(e -> appOeffnen.run());
        Button zu = rund("M6 6l12 12 M18 6L6 18", "Widget ausblenden");
        zu.setOnAction(e -> verstecken());
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox kopf = new HBox(6, symbol, titel, abstand, oeffnen, zu);
        kopf.setAlignment(Pos.CENTER_LEFT);
        // Runde 9 (7b): Stoppuhr im Barren-Look: Krone oben, runder Körper; Farben, Rand und Form nur in der CSS (.widget-stoppuhr)
        Region krone = new Region();
        krone.getStyleClass().add("widget-krone");
        kopf.getChildren().remove(titel);
        kopf.getChildren().remove(symbol);
        VBox wurzel = new VBox(6, krone, kopf, inhalt);
        wurzel.setAlignment(Pos.TOP_CENTER);
        wurzel.getStyleClass().addAll("widget", "widget-stoppuhr");
        wurzel.setPrefWidth(BREITE);
        wurzel.setMinWidth(BREITE);
        wurzel.setMaxWidth(BREITE);
        // Ziehen am Hintergrund (nicht an Knöpfen und Auswahlfeldern)
        wurzel.setOnMousePressed(e -> {
            ziehX = e.getScreenX() - stage.getX();
            ziehY = e.getScreenY() - stage.getY();
        });
        wurzel.setOnMouseDragged(e -> {
            stage.setX(e.getScreenX() - ziehX);
            stage.setY(e.getScreenY() - ziehY);
        });
        wurzel.setOnMouseReleased(e -> daten.positionSetzen(stage.getX(), stage.getY()));
        Scene szene = new Scene(new StackPane(wurzel), Color.TRANSPARENT);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        stage.setScene(szene);
        minutentakt = new Timeline(new KeyFrame(Duration.minutes(1), e -> aktualisieren()));
        minutentakt.setCycleCount(Timeline.INDEFINITE);
    }

    /** Das Widget zum Ansehen (Einstellungen › Widget): dieselben Teile mit echten Daten, ohne Fenster. */
    static Node vorschau(List<WidgetRegeln.Inhalt> inhalte, Long p, WidgetService daten, ProduktivService produktiv, TimerSteuerung timer,
                         Supplier<Long> profil) {
        javafx.scene.image.ImageView symbol = new javafx.scene.image.ImageView(AppSymbol.fx(18));
        Label titel = new Label("Studienplaner");
        titel.getStyleClass().add("widget-titel");
        VBox teile = new VBox(8);
        if (p == null) {
            teile.getChildren().add(new Label("Öffne ein Profil in der App."));
        }
        for (WidgetRegeln.Inhalt i : p == null ? List.<WidgetRegeln.Inhalt>of() : inhalte) {
            teile.getChildren().add(WidgetInhalt.teil(i, () -> new TimerKarte(timer, profil, true)));
        }
        if (teile.getChildren().isEmpty()) {
            teile.getChildren().add(new Label("Kein Inhalt eingeschaltet."));
        }
        HBox kopf = new HBox(6, symbol, titel);
        kopf.setAlignment(Pos.CENTER_LEFT);
        Region krone = new Region();
        krone.getStyleClass().add("widget-krone");
        VBox wurzel = new VBox(6, krone, teile);
        wurzel.setAlignment(Pos.TOP_CENTER);
        wurzel.getStyleClass().addAll("widget", "widget-stoppuhr");
        wurzel.setPrefWidth(BREITE);
        wurzel.setMinWidth(BREITE);
        wurzel.setMaxWidth(BREITE);
        return wurzel;
    }

    /** Ein kleiner runder Knopf mit Liniensymbol (Text nur im Tooltip). */
    private static Button rund(String pfad, String text) {
        javafx.scene.shape.SVGPath s = new javafx.scene.shape.SVGPath();
        s.setContent(pfad);
        s.getStyleClass().add("widget-symbol");
        s.setScaleX(0.6);
        s.setScaleY(0.6);
        Button b = new Button("", s);
        b.getStyleClass().add("widget-rund");
        b.setTooltip(TooltipFabrik.neu(text));
        b.setAccessibleText(text);
        return b;
    }

    boolean sichtbar() {
        return stage.isShowing();
    }

    void zeigen() {
        aktualisieren();
        stage.sizeToScene();
        double[] pos = daten.position();
        double hoehe = Math.max(120, stage.getHeight());
        WidgetRegeln.Rechteck gewuenscht = pos == null ? new WidgetRegeln.Rechteck(-10000, -10000, BREITE, hoehe)
                : new WidgetRegeln.Rechteck(pos[0], pos[1], BREITE, hoehe);
        List<WidgetRegeln.Rechteck> bildschirme = new ArrayList<>();
        Rectangle2D erster = Screen.getPrimary().getVisualBounds();
        bildschirme.add(new WidgetRegeln.Rechteck(erster.getMinX(), erster.getMinY(), erster.getWidth(), erster.getHeight()));
        for (Screen s : Screen.getScreens()) {
            Rectangle2D b = s.getVisualBounds();
            if (!b.equals(erster)) {
                bildschirme.add(new WidgetRegeln.Rechteck(b.getMinX(), b.getMinY(), b.getWidth(), b.getHeight()));
            }
        }
        WidgetRegeln.Rechteck platz = WidgetRegeln.zurueckholen(gewuenscht, bildschirme);
        stage.setX(platz.x());
        stage.setY(platz.y());
        stage.show();
        minutentakt.play();
    }

    void verstecken() {
        minutentakt.stop();
        stage.hide();
        if (timerKarte != null) {
            inhalt.getChildren().clear(); // die Karte verlässt die Szene: kein Beobachter bleibt
            timerKarte = null;
        }
    }

    void umschalten() {
        if (sichtbar()) {
            verstecken();
        } else {
            zeigen();
        }
    }

    /** Baut die Inhalte neu (einmal pro Minute und beim Zeigen); die Timer-Karte bleibt dieselbe. */
    void aktualisieren() {
        Long p = profil.get();
        List<Node> knoten = new ArrayList<>();
        List<WidgetRegeln.Inhalt> inhalte = WidgetRegeln.sichtbar(daten.inhalte(), AppBereiche::sichtbar);
        if (p == null) {
            knoten.add(new Label("Öffne ein Profil in der App."));
        } else {
            for (WidgetRegeln.Inhalt i : inhalte) {
                Node teil = teil(i, p);
                if (teil != null) {
                    knoten.add(teil);
                }
            }
            if (knoten.isEmpty()) {
                knoten.add(new Label("Wähle Inhalte in den Einstellungen unter Widget."));
            }
        }
        inhalt.getChildren().setAll(knoten);
        stage.sizeToScene();
    }

    /** Der Name des Moduls, für das der Timer gerade läuft (null = keiner). */
    private static String timerModul(TimerSteuerung timer) {
        return timer.timer().map(t -> timer.dienst().modulName(t.profilId(), t.modulId())).orElse(null);
    }

    private Node teil(WidgetRegeln.Inhalt i, Long p) {
        return WidgetInhalt.teil(i, () -> {
            if (timerKarte == null) {
                timerKarte = new TimerKarte(timer, profil, true);
            } else {
                timerKarte.listenLaden();
            }
            return timerKarte;
        });
    }

    // ---------- Tests und Messung

    Stage stageFuerTest() {
        return stage;
    }

    VBox inhaltFuerTest() {
        return inhalt;
    }

    boolean minutentaktLaeuftFuerTest() {
        return minutentakt.getStatus() == javafx.animation.Animation.Status.RUNNING;
    }
}
