package de.studienplaner.ui;

import de.studienplaner.service.StartAblauf;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Preloader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Runde 10 (Teil 8): die Startanimation. Ein Preloader: JavaFX zeigt ihn, während {@code StudienplanerFx.init} Spring startet, in einer
 * durchsichtigen, rahmenlosen Stage. Mit einer Bildfolge unter {@code /start/bild-000.png …} spielt sie diese ab (Regeln in
 * {@link StartAblauf}); ohne Bildfolge zeigt sie das App-Symbol, das weich heranwächst. Ein Klick überspringt; ist die App fertig, blendet
 * sie aus. Ob sie läuft, steht vor dem Start noch nicht in der Datenbank: die App merkt sich die Option „Animationen“ beim Beenden
 * ({@link #merken}). Aus heißt: gar keine Startanimation.
 */
public final class StartAnimation extends Preloader {

    private static final String MERKER = "startanimation";
    private static final String DAUER = "startdauer";
    private Stage stage;
    private AnimationTimer takt;
    // Runde 10: Ladebalken; geschätzt aus der Dauer des letzten Starts, Zwischenstände der App ziehen ihn nach vorn
    private final javafx.scene.control.ProgressBar balken = new javafx.scene.control.ProgressBar(0);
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

    /** Die Bildfolge aus den Ressourcen (JPEG, aus Alloy_Start_Animation.mp4 gekürzt); leer, wenn es keine gibt. */
    static List<Image> bildfolge() {
        List<Image> bilder = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            InputStream in = StartAnimation.class.getResourceAsStream(String.format("/start/bild-%03d.jpg", i));
            if (in == null) {
                break;
            }
            bilder.add(new Image(in));
        }
        return bilder;
    }

    /** Die Kachel-Maske je Bild (x, y, Seite, Radius in Pixeln des Bildes): außerhalb der Kachel ist die Startanimation durchsichtig. */
    static List<double[]> masken() {
        List<double[]> m = new ArrayList<>();
        try (InputStream in = StartAnimation.class.getResourceAsStream("/start/masken.txt")) {
            if (in == null) {
                return m;
            }
            for (String zeile : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                if (zeile.isBlank() || zeile.startsWith("#")) {
                    continue;
                }
                String[] t = zeile.trim().split("\\s+");
                m.add(new double[] {Double.parseDouble(t[0]), Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3])});
            }
        } catch (java.io.IOException | RuntimeException unlesbar) {
            m.clear();
        }
        return m;
    }

    @Override
    public void start(Stage primary) {
        if (!StartAblauf.zeigen(gemerkt(), System.getProperty("testruhe"))) {
            return;
        }
        stage = primary;
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.getIcons().setAll(AppSymbol.fenster());
        stage.setTitle(de.studienplaner.service.FensterText.NAME); // Taskleiste schon während des Starts „Alloy“
        ImageView bild = new ImageView();
        bild.setPreserveRatio(true);
        balken.getStyleClass().add("start-balken");
        balken.setPrefWidth(220);
        balken.setMouseTransparent(true);
        StackPane.setAlignment(balken, javafx.geometry.Pos.BOTTOM_CENTER);
        StackPane.setMargin(balken, new javafx.geometry.Insets(0, 0, 28, 0));
        StackPane wurzel = new StackPane(bild, balken);
        wurzel.getStyleClass().add("start-wurzel");
        anfangMs = System.currentTimeMillis();
        long erwartet = letzteDauer();
        balkenTakt = new AnimationTimer() {
            @Override
            public void handle(long jetzt) {
                balken.setProgress(StartAblauf.fortschritt(System.currentTimeMillis() - anfangMs, erwartet, meilenstein));
            }
        };
        balkenTakt.start();
        Scene szene = new Scene(wurzel, 420, 420, Color.TRANSPARENT);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        stage.setScene(szene);
        szene.setOnMouseClicked(e -> stage.hide()); // ein Klick überspringt
        List<Image> bilder = bildfolge();
        if (bilder.isEmpty()) {
            bild.setImage(AppSymbol.fx(256));
            bild.getStyleClass().add("start-logo");
            bild.setOpacity(0);
            ScaleTransition gross = new ScaleTransition(Duration.millis(900), bild);
            gross.setFromX(0.6);
            gross.setFromY(0.6);
            gross.setToX(1);
            gross.setToY(1);
            FadeTransition sichtbar = new FadeTransition(Duration.millis(700), bild);
            sichtbar.setToValue(1);
            new ParallelTransition(gross, sichtbar).play();
        } else {
            List<double[]> masken = masken();
            javafx.scene.shape.Rectangle form = new javafx.scene.shape.Rectangle();
            bild.setClip(form);
            long anfang = System.nanoTime();
            takt = new AnimationTimer() {
                @Override
                public void handle(long jetzt) {
                    int i = StartAblauf.bild((jetzt - anfang) / 1_000_000, bilder.size(), StartAblauf.SCHLEIFE_AB);
                    bild.setImage(bilder.get(i));
                    if (i < masken.size()) {
                        double[] m = masken.get(i);
                        form.setX(m[0]);
                        form.setY(m[1]);
                        form.setWidth(m[2]);
                        form.setHeight(m[2]);
                        form.setArcWidth(2 * m[3]);
                        form.setArcHeight(2 * m[3]);
                    }
                }
            };
            takt.start();
        }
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
                balken.setProgress(1);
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
            if (takt != null) {
                takt.stop();
            }
            if (balkenTakt != null) {
                balkenTakt.stop();
            }
            stage.hide();
        });
        aus.play();
    }
}
