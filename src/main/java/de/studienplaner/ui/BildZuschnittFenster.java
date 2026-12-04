package de.studienplaner.ui;

import de.studienplaner.service.Sprache;
import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.BildZuschnitt;
import de.studienplaner.service.ProfilBild;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.util.function.Consumer;

/**
 * Runde 10 (4.2): „Bild anpassen“ (modal): großes Vorschaufeld mit runder Maske, Bild per Ziehen verschieben, Zoom per Regler und Mausrad,
 * 90° drehen, Zurücksetzen, Abbrechen, Übernehmen. Gerechnet wird nur in {@link BildZuschnitt}, geschnitten in {@link ProfilBild}.
 */
final class BildZuschnittFenster {

    /** Seite des Vorschaufelds und Durchmesser des Kreises in Pixeln. */
    static final double FELD = 320;
    static final double KREIS = 280;

    private final Stage fenster = new Stage();
    private final byte[] datei;
    private final Consumer<byte[]> uebernehmen;
    private final ImageView bild;
    private final Slider zoom = new Slider(BildZuschnitt.ZOOM_MIN, BildZuschnitt.ZOOM_MAX, BildZuschnitt.ZOOM_MIN);
    private final BildZuschnitt anfang;
    private BildZuschnitt wahl;
    private double zugX;
    private double zugY;

    private BildZuschnittFenster(byte[] datei, Consumer<byte[]> uebernehmen) {
        this.datei = datei;
        this.uebernehmen = uebernehmen;
        Image b = new Image(new ByteArrayInputStream(datei));
        if (b.isError() || b.getWidth() <= 0) {
            throw new IllegalArgumentException(Sprache.t("Das ist kein Bild, das die App lesen kann (PNG oder JPEG).", "This is not an image the app can read (PNG or JPEG)."));
        }
        bild = new ImageView(b);
        bild.setSmooth(true);
        anfang = BildZuschnitt.start(b.getWidth(), b.getHeight());
        wahl = anfang;
    }

    /** Öffnet das Fenster; {@code uebernehmen} bekommt das fertige PNG (nie bei Abbrechen). @throws IllegalArgumentException kein Bild */
    static void zeigen(Window besitzer, byte[] datei, Consumer<byte[]> uebernehmen) {
        BildZuschnittFenster f = new BildZuschnittFenster(datei, uebernehmen);
        f.aufbauen(besitzer);
        f.fenster.show();
    }

    static BildZuschnittFenster fuerTest(byte[] datei, Consumer<byte[]> uebernehmen) {
        BildZuschnittFenster f = new BildZuschnittFenster(datei, uebernehmen);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        Pane feld = new Pane(bild);
        feld.setMinSize(FELD, FELD);
        feld.setPrefSize(FELD, FELD);
        feld.setMaxSize(FELD, FELD);
        feld.setClip(new Rectangle(FELD, FELD));
        feld.getStyleClass().add("zuschnitt-feld");
        Shape maske = Shape.subtract(new Rectangle(FELD, FELD), new Circle(FELD / 2, FELD / 2, KREIS / 2));
        maske.getStyleClass().add("zuschnitt-maske");
        maske.setMouseTransparent(true);
        Circle rand = new Circle(FELD / 2, FELD / 2, KREIS / 2);
        rand.getStyleClass().add("zuschnitt-rand");
        rand.setMouseTransparent(true);
        feld.getChildren().addAll(maske, rand);
        feld.setOnMousePressed(e -> {
            zugX = e.getX();
            zugY = e.getY();
        });
        feld.setOnMouseDragged(e -> {
            wahl = wahl.verschoben(e.getX() - zugX, e.getY() - zugY, KREIS);
            zugX = e.getX();
            zugY = e.getY();
            zeichnen();
        });
        feld.setOnScroll(e -> zoom.setValue(zoom.getValue() * (e.getDeltaY() > 0 ? 1.1 : 1 / 1.1)));
        zoom.valueProperty().addListener((o, a, n) -> {
            wahl = wahl.gezoomt(n.doubleValue(), KREIS);
            zeichnen();
        });
        zoom.setPrefWidth(200);
        Region klein = new Region();
        klein.getStyleClass().addAll("zuschnitt-symbol", "zuschnitt-symbol-klein");
        Region gross = new Region();
        gross.getStyleClass().addAll("zuschnitt-symbol", "zuschnitt-symbol-gross");
        HBox zoomZeile = new HBox(8, klein, zoom, gross);
        zoomZeile.setAlignment(Pos.CENTER);
        zoom.setTooltip(TooltipFabrik.neu(Sprache.t("Vergrößern; geht auch mit dem Mausrad im Bild", "Zoom in; also works with the mouse wheel over the image")));

        Button drehen = new Button(AnsichtText.DREHEN_90_GRAD);
        drehen.setOnAction(e -> {
            wahl = wahl.gedreht(KREIS);
            zeichnen();
        });
        Button zurueck = new Button(FensterText.ZURUECKSETZEN);
        zurueck.setOnAction(e -> {
            wahl = anfang;
            zoom.setValue(BildZuschnitt.ZOOM_MIN);
            zeichnen();
        });
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> fenster.close());
        Button nehmen = new Button(FensterText.UEBERNEHMEN);
        nehmen.getStyleClass().add("hauptknopf");
        nehmen.setOnAction(e -> uebernehmen());
        Formularbausteine.GrundKnopf uebernehmenKnopf = new Formularbausteine.GrundKnopf(nehmen);
        Region luecke = new Region();
        HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        HBox knoepfe = new HBox(8, drehen, zurueck, luecke, abbrechen, uebernehmenKnopf);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(16, Formularbausteine.ueberschrift(Sprache.t("Bild anpassen", "Adjust image")),
                Formularbausteine.grauerText(Sprache.t("Zieh das Bild an die richtige Stelle.", "Drag the image into place.")), feld, zoomZeile, knoepfe);
        inhalt.setAlignment(Pos.TOP_CENTER);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(FELD + 2 * 48);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(Sprache.t("Bild anpassen", "Adjust image"));
        fenster.setResizable(false);
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        zeichnen();
    }

    /** Stellt das Bild nach {@link #wahl} dar: Mitte im Feld plus Versatz, gedreht um die eigene Mitte. */
    private void zeichnen() {
        double s = wahl.massstab(KREIS);
        double b = wahl.breite() * s;
        double h = wahl.hoehe() * s;
        bild.setFitWidth(b);
        bild.setFitHeight(h);
        bild.setLayoutX(FELD / 2 + wahl.dx() - b / 2);
        bild.setLayoutY(FELD / 2 + wahl.dy() - h / 2);
        bild.setRotate(wahl.drehung());
    }

    void uebernehmen() {
        uebernehmen.accept(ProfilBild.zuschneiden(datei, wahl, KREIS));
        fenster.close();
    }

    BildZuschnitt wahlFuerTest() {
        return wahl;
    }

    Slider zoomFuerTest() {
        return zoom;
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
