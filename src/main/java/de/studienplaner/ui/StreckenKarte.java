package de.studienplaner.ui;

import de.studienplaner.service.KartenRechnung;
import de.studienplaner.service.KartenKacheln;
import de.studienplaner.service.KartenText;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Die Strecke eines Laufs auf einer echten Karte (OpenStreetMap). Nur, wenn der Nutzer es eingeschaltet hat: Dann lädt die App die wenigen
 * Kartenausschnitte (Kacheln) für diesen Ausschnitt und der Kartendienst sieht, welche Gegend gezeigt wird. Die Strecke selbst verlässt das
 * Gerät nie. Kacheln bleiben bis zum Beenden im Speicher (nicht auf der Platte); ohne Netz bleibt die graue Fläche mit der Linie.
 */
final class StreckenKarte extends Pane {

    private static final Map<String, Image> SPEICHER = new ConcurrentHashMap<>();

    StreckenKarte(List<double[]> punkte, double breite, double hoehe) {
        getStyleClass().add("strecke-flaeche");
        setMinSize(breite, hoehe);
        setPrefSize(breite, hoehe);
        setMaxSize(breite, hoehe);
        setClip(new Rectangle(breite, hoehe));
        KartenRechnung.Ausschnitt a = KartenRechnung.ausschnitt(punkte, breite, hoehe, 16);
        Label keinBild = new Label(KartenText.NICHT_GELADEN);
        keinBild.getStyleClass().add("karte-quelle");
        keinBild.relocate(6, 4);
        keinBild.setVisible(false);
        java.util.concurrent.atomic.AtomicInteger fehlt = new java.util.concurrent.atomic.AtomicInteger();
        Runnable fehlgeschlagen = () -> {
            if (fehlt.incrementAndGet() == a.kacheln().size()) { // keine einzige Kachel: Hinweis statt leerer Fläche
                Platform.runLater(() -> keinBild.setVisible(true));
            }
        };
        for (int[] k : a.kacheln()) {
            ImageView bild = new ImageView();
            bild.setLayoutX(k[2] * (double) KartenRechnung.KACHEL - a.links());
            bild.setLayoutY(k[1] * (double) KartenRechnung.KACHEL - a.oben());
            getChildren().add(bild);
            laden(a.zoom(), k[0], k[1], bild, fehlgeschlagen);
        }
        Polyline linie = new Polyline();
        linie.getStyleClass().add("strecke-linie-karte");
        for (double[] p : punkte) {
            double[] xy = KartenRechnung.pixel(p[0], p[1], a.zoom());
            linie.getPoints().addAll(xy[0] - a.links(), xy[1] - a.oben());
        }
        List<Double> xy = linie.getPoints();
        Circle start = new Circle(xy.get(0), xy.get(1), 5);
        start.getStyleClass().add("strecke-start");
        Circle ziel = new Circle(xy.get(xy.size() - 2), xy.get(xy.size() - 1), 5);
        ziel.getStyleClass().add("strecke-ziel");
        Label quelle = new Label(KartenText.QUELLE);
        quelle.getStyleClass().add("karte-quelle");
        quelle.layoutXProperty().bind(widthProperty().subtract(quelle.widthProperty()).subtract(4));
        quelle.layoutYProperty().bind(heightProperty().subtract(quelle.heightProperty()).subtract(2));
        getChildren().addAll(linie, start, ziel, quelle, keinBild);
    }

    private static void laden(int zoom, int x, int y, ImageView bild, Runnable fehlgeschlagen) {
        String schluessel = zoom + "/" + x + "/" + y;
        Image da = SPEICHER.get(schluessel);
        if (da != null) {
            bild.setImage(da);
            return;
        }
        KartenKacheln.laden(zoom, x, y).thenAccept(daten -> {
            Image kachel = daten.map(b -> new Image(new ByteArrayInputStream(b))).orElse(null);
            if (kachel == null || kachel.isError()) { // ohne Netz: Hinweis, die Linie steht trotzdem
                fehlgeschlagen.run();
                return;
            }
            SPEICHER.put(schluessel, kachel);
            Platform.runLater(() -> bild.setImage(kachel));
        });
    }
}
