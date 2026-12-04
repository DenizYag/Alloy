package de.studienplaner.ui;

import javafx.scene.Cursor;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.util.Duration;

/**
 * Das Zeichen für "erledigt", überall im Kalender gleich: offen ist ein leerer Kreis ○ mit dünnem Rand, erledigt ein
 * gefüllter grüner Kreis mit weißem Haken ✔ (ERFOLG-Farbe #2E7D32, mit dünnem weißem Rand, damit er auch auf grünen
 * Kacheln sichtbar bleibt). Der Tooltip sagt "Als erledigt markieren" bzw. "Wieder öffnen". Ein Klick schaltet um und
 * wird verbraucht: Er wählt den Eintrag nicht aus und öffnet ihn nicht (auch kein Doppelklick-Öffnen).
 * <p>
 * Die Größe ändert sich nie mit dem Zustand; das Symbol macht Kacheln nicht größer, weil die Seiten ihm einen festen
 * Platz geben.
 */
final class ErledigtSymbol extends StackPane {

    static final String GRUEN = "#2E7D32";
    static final String TIPP_OFFEN = de.studienplaner.service.Sprache.t("Als erledigt markieren", "Mark as done");
    static final String TIPP_ERLEDIGT = de.studienplaner.service.Sprache.t("Wieder öffnen", "Reopen");

    /**
     * @param erledigt  der Zustand, der gezeigt wird
     * @param randFarbe Farbe des Rands im offenen Zustand (weiß auf dunklen Kacheln, sonst dunkelgrau)
     * @param groesse   Kantenlänge in Pixeln (12 bis 16)
     * @param umschalten läuft bei einem Klick
     */
    ErledigtSymbol(boolean erledigt, String randFarbe, double groesse, Runnable umschalten) {
        setMinSize(groesse, groesse);
        setPrefSize(groesse, groesse);
        setMaxSize(groesse, groesse);
        setCursor(Cursor.HAND);

        double radius = groesse / 2 - 1;
        Circle kreis = new Circle(radius);
        if (erledigt) {
            kreis.setFill(Color.web(GRUEN));
            kreis.setStroke(Color.WHITE);
            kreis.setStrokeWidth(1.2);
            // Haken in einem 16 x 16 Feld, passend zur Größe skaliert.
            SVGPath haken = new SVGPath();
            haken.setContent("M4.2 8.4l2.6 2.6 5-5.6");
            haken.setFill(null);
            haken.setStroke(Color.WHITE);
            haken.setStrokeWidth(1.7);
            haken.setStrokeLineCap(StrokeLineCap.ROUND);
            haken.setStrokeLineJoin(StrokeLineJoin.ROUND);
            haken.setScaleX(groesse / 16);
            haken.setScaleY(groesse / 16);
            haken.setMouseTransparent(true);
            getChildren().addAll(kreis, new javafx.scene.Group(haken));
        } else {
            kreis.setFill(Color.web("#FFFFFF", 0.15));
            kreis.setStroke(Tokenfarbe.farbe(randFarbe));
            kreis.setStrokeWidth(1.3);
            getChildren().add(kreis);
        }
        kreis.setMouseTransparent(true);

        Tooltip tipp = TooltipFabrik.geteilt(erledigt ? TIPP_ERLEDIGT : TIPP_OFFEN);
        Tooltip.install(this, tipp);

        // Klicks verbrauchen: Das Symbol wählt den Eintrag nicht aus und öffnet ihn nicht.
        addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
        addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                umschalten.run();
            }
            event.consume();
        });
    }
}
