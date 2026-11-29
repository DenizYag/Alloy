package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.StartAblauf;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.application.Preloader;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.shape.Rectangle;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.util.prefs.Preferences;

/**
 * Die Startanimation (Preloader): JavaFX zeigt sie, während {@code StudienplanerFx.init} Spring startet, in einer durchsichtigen, rahmenlosen
 * Stage. Runde 11 (Prüfung 26.11.): eine ruhige Startkarte statt der Video-Bildfolge: das Logo (Runde 15: das Original-Icon mit runden Ecken) blendet mit dezentem violett-blauem Schein ein, darunter
 * „Alloy“, ein schmaler Ladebalken mit Prozent und was gerade passiert. Der Balken schätzt aus der Dauer des letzten Starts
 * ({@link StartAblauf#fortschritt}); ist das Fenster da, springt er auf 100 % und die Karte blendet aus. Ein Klick überspringt. Ob sie läuft,
 * steht vor dem Start noch nicht in der Datenbank: die App merkt sich die Option „Animationen“ beim Beenden ({@link #merken}).
 */
public final class StartAnimation extends Preloader {

    private static final String MERKER = "startanimation";
    private static final String DAUER = "startdauer";
    private Stage stage;
    private Karte karte;
    private AnimationTimer balkenTakt;
    private long anfangMs;
    private volatile double meilenstein;

    /** Beim Beenden: die Option „Animationen“ für den nächsten Start (nur dieser eine Merker, keine Daten). */
    static void merken(boolean an) {
        try {
            Preferences.userNodeForPackage(StartAnimation.class).putBoolean(MERKER, an);
        } catch (RuntimeException ohneSpeicher) {
            // dann gilt beim nächsten Start der Standard (an)
        }
    }

    /** Dauer des letzten Starts in ms (0 = noch keine); nur dieser Wert, keine Daten. */
    static long letzteDauer() {
        try {
            return Preferences.userNodeForPackage(StartAnimation.class).getLong(DAUER, 0);
        } catch (RuntimeException ohneSpeicher) {
            return 0;
        }
    }

    private static void dauerMerken(long ms) {
        try {
            Preferences.userNodeForPackage(StartAnimation.class).putLong(DAUER, ms);
        } catch (RuntimeException ohneSpeicher) {
            // dann schätzt der nächste Start mit dem Standard
        }
    }

    static boolean gemerkt() {
        try {
            return Preferences.userNodeForPackage(StartAnimation.class).getBoolean(MERKER, true);
        } catch (RuntimeException ohneSpeicher) {
            return true;
        }
    }

    /** Die Startkarte: Logo, Name, Untertitel, Status und Prozent, Ladebalken. Farben und Maße nur aus studienplaner.css. */
    static final class Karte extends StackPane {

        static final double BREITE = 440;
        static final double HOEHE = 340;
        /** Runde 15: das Original-Icon (Pixel-Space-Stil); nur das innere Quadrat ohne den dunklen Außenrand des Bildes. */
        static final String BILD = "/icons/alloy-start.png";
        private static final Rectangle2D INNEN = new Rectangle2D(46, 46, 292, 292);
        static final double LOGO = 112;
        // Rundung wie im Bild (rund 40 von 292 px), auf die Anzeigegröße umgerechnet
        private static final double RUNDUNG = LOGO * 80 / 292;
        final ImageView logo = new ImageView(StartAnimation.class.getResource(BILD).toExternalForm());
        private final StackPane logoHuelle = new StackPane(logo);
        final ProgressBar balken = new ProgressBar(0);
        final Label status = new Label(FensterText.START_DATEN);
        final Label prozent = new Label(FensterText.prozent(0));
        private final VBox texte;
        private Timeline atmen;

        Karte() {
            logo.setViewport(INNEN);
            logo.setFitWidth(LOGO);
            logo.setFitHeight(LOGO);
            logo.setSmooth(true);
            Rectangle ecken = new Rectangle(LOGO, LOGO);
            ecken.setArcWidth(RUNDUNG);
            ecken.setArcHeight(RUNDUNG);
            logo.setClip(ecken);
            // Der Schein sitzt auf der Hülle: ein Clip am Bild schnitte ihn sonst ab.
            logoHuelle.getStyleClass().add("start-logo");
            logoHuelle.setMaxSize(LOGO, LOGO);
            Label name = new Label(FensterText.NAME);
            name.getStyleClass().add("start-name");
            Label untertitel = new Label(FensterText.UNTERTITEL);
            untertitel.getStyleClass().add("start-untertitel");
            status.getStyleClass().add("start-status");
            prozent.getStyleClass().add("start-prozent");
            Region luecke = new Region();
            HBox.setHgrow(luecke, Priority.ALWAYS);
            HBox zeile = new HBox(8, status, luecke, prozent);
            zeile.setAlignment(Pos.CENTER_LEFT);
            balken.getStyleClass().add("start-balken");
            balken.setMaxWidth(Double.MAX_VALUE);
            balken.setMouseTransparent(true);
            VBox unten = new VBox(8, zeile, balken);
            unten.setMaxWidth(320);
            texte = new VBox(2, name, untertitel);
            texte.setAlignment(Pos.CENTER);
            VBox inhalt = new VBox(14, logoHuelle, texte, unten);
            inhalt.setAlignment(Pos.CENTER);
            inhalt.getStyleClass().add("start-karte");
            inhalt.setMaxSize(BREITE - 48, HOEHE - 48);
            getChildren().add(inhalt);
            getStyleClass().add("start-wurzel");
        }

        /** Stand des Balkens (0 bis 1) mit Prozent und Status. */
        void stand(double anteil, double meilenstein, boolean fertig) {
            balken.setProgress(anteil);
            prozent.setText(FensterText.prozent(anteil));
            status.setText(FensterText.startStatus(meilenstein, fertig));
        }

        /** Auftritt: Logo wächst weich heran und blendet ein, danach die Texte; das Leuchten atmet ruhig. */
        void auftreten() {
            logo.setOpacity(0);
            texte.setOpacity(0);
            ScaleTransition gross = new ScaleTransition(Duration.millis(600), logo);
            gross.setFromX(0.86);
            gross.setFromY(0.86);
            gross.setToX(1);
            gross.setToY(1);
            gross.setInterpolator(Interpolator.EASE_OUT);
            FadeTransition logoEin = new FadeTransition(Duration.millis(500), logo);
            logoEin.setToValue(1);
            FadeTransition texteEin = new FadeTransition(Duration.millis(400), texte);
            texteEin.setToValue(1);
            new SequentialTransition(new ParallelTransition(gross, logoEin), texteEin).play();
            if (logoHuelle.getEffect() instanceof DropShadow schein) {
                atmen = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(schein.radiusProperty(), 20, Interpolator.EASE_BOTH)),
                        new KeyFrame(Duration.millis(1600), new KeyValue(schein.radiusProperty(), 32, Interpolator.EASE_BOTH)));
                atmen.setAutoReverse(true);
                atmen.setCycleCount(Timeline.INDEFINITE);
                atmen.play();
            }
        }

        void anhalten() {
            if (atmen != null) {
                atmen.stop();
            }
        }
    }

    @Override
    public void start(Stage primary) {
        if (!StartAblauf.zeigen(gemerkt(), System.getProperty("testruhe"))) {
            return;
        }
        stage = primary;
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.getIcons().setAll(AppSymbol.fenster());
        stage.setTitle(FensterText.NAME); // Taskleiste schon während des Starts „Alloy“
        karte = new Karte();
        anfangMs = System.currentTimeMillis();
        long erwartet = letzteDauer();
        balkenTakt = new AnimationTimer() {
            @Override
            public void handle(long jetzt) {
                karte.stand(StartAblauf.fortschritt(System.currentTimeMillis() - anfangMs, erwartet, meilenstein), meilenstein, false);
            }
        };
        balkenTakt.start();
        Scene szene = new Scene(karte, Karte.BREITE, Karte.HOEHE, Color.TRANSPARENT);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        stage.setScene(szene);
        szene.setOnMouseClicked(e -> {
            karte.anhalten();
            stage.hide(); // ein Klick überspringt
        });
        karte.auftreten();
        stage.centerOnScreen();
        stage.show();
    }

    /** Runde 10 (Prüfung 22.11.): das Hauptfenster ist sichtbar; erst jetzt blendet die Animation aus (vorher entstand eine Lücke). */
    static final class Fertig implements PreloaderNotification {
    }

    @Override
    public void handleApplicationNotification(PreloaderNotification info) {
        if (info instanceof ProgressNotification p) {
            meilenstein = p.getProgress();
        } else if (info instanceof Fertig) {
            if (stage != null) {
                dauerMerken(System.currentTimeMillis() - anfangMs);
                if (balkenTakt != null) {
                    balkenTakt.stop();
                }
                karte.stand(1, meilenstein, true);
            }
            ausblenden();
        }
    }

    @Override
    public void handleStateChangeNotification(StateChangeNotification info) {
        if (info.getType() == StateChangeNotification.Type.BEFORE_START && stage != null) {
            // Sicherheit: meldet sich das Fenster nicht (Fehler beim Aufbau), endet die Animation trotzdem
            javafx.animation.PauseTransition spaetestens = new javafx.animation.PauseTransition(Duration.seconds(15));
            spaetestens.setOnFinished(e -> ausblenden());
            spaetestens.play();
        }
    }

    private void ausblenden() {
        if (stage == null || !stage.isShowing()) {
            return;
        }
        FadeTransition aus = new FadeTransition(Duration.millis(StartAblauf.AUSBLENDEN_MS), stage.getScene().getRoot());
        aus.setToValue(0);
        aus.setOnFinished(e -> {
            if (balkenTakt != null) {
                balkenTakt.stop();
            }
            karte.anhalten();
            stage.hide();
        });
        aus.play();
    }
}
