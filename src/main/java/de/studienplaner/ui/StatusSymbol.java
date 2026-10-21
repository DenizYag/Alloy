package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import de.studienplaner.service.AbgeschicktStufe;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StatusText;
import java.time.LocalDate;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;

/**
 * Die vier Statussymbole der Arbeitstermine als Linien-Icons im App-Stil (Form UND Farbe unterscheiden sich, nie nur
 * Farbe): Geplant = Uhr (grau), Fertig = Haken im Kreis (blau), Abgeschickt = Papierflieger (orange, gedämpft),
 * Erhalten = Euro im Kreis (grün). Die Farben stehen in studienplaner.css (Klassen status-geplant, status-fertig,
 * status-abgeschickt, status-erhalten). Ein Klick auf das Symbol öffnet ein kleines Menü mit den vier Werten (der
 * aktuelle ist markiert); die Wahl setzt sofort den Status. Dasselbe Menü gilt überall, wo das Symbol vorkommt.
 */
final class StatusSymbol {

    private StatusSymbol() {
    }

    /** Pfade im 24 x 24 Feld (Linienzeichnungen wie die Menü-Icons). */
    private static String pfad(ArbeitStatus status) {
        return switch (status) {
            case GEPLANT -> "M12 3a9 9 0 1 0 0.01 0z M12 7v5l3 2";
            case FERTIG -> "M12 3a9 9 0 1 0 0.01 0z M7.5 12.5l3 3 6-7";
            case ABGESCHICKT -> "M21 3L3 10.5l7 2.5 2.5 7z M10 13l11-10";
            // Euro: offene Rundung und zwei Querstriche, im Kreis
            case ERHALTEN -> "M12 3a9 9 0 1 0 0.01 0z M15.5 9a4 4 0 0 0-7 2.5v1a4 4 0 0 0 7 2.5 M7 11h6 M7 13.5h6";
            // Ausgefallen: Kreis mit Schrägstrich
            case AUSGEFALLEN -> "M12 3a9 9 0 1 0 0.01 0z M5.6 5.6l12.8 12.8";
            // Krank: Kreuz im Kreis
            case KRANK -> "M12 3a9 9 0 1 0 0.01 0z M12 7.5v9 M7.5 12h9";
        };
    }

    private static String klasse(ArbeitStatus status) {
        return "status-" + status.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Nur das Icon (nicht klickbar), {@code groesse} Pixel hoch und breit. */
    static Node icon(ArbeitStatus status, double groesse) {
        SVGPath pfad = new SVGPath();
        pfad.setContent(pfad(status));
        pfad.setFill(Color.TRANSPARENT);
        pfad.setStrokeWidth(1.9);
        pfad.setStrokeLineCap(StrokeLineCap.ROUND);
        pfad.setStrokeLineJoin(StrokeLineJoin.ROUND);
        pfad.getStyleClass().addAll("status-icon", klasse(status));
        pfad.setScaleX(groesse / 24);
        pfad.setScaleY(groesse / 24);
        StackPane platz = new StackPane(new Group(pfad));
        platz.setMinSize(groesse, groesse);
        platz.setPrefSize(groesse, groesse);
        platz.setMaxSize(groesse, groesse);
        platz.setMouseTransparent(true);
        return platz;
    }

    /**
     * Das Icon mit Tooltip (StatusText.hinweis) für Stellen ohne Einsatz und ohne Beschriftung: Statistik und Statusmenü.
     * Anders als {@link #icon} nimmt es Mausereignisse an, sonst käme kein Tooltip.
     */
    static Node iconMitHinweis(ArbeitStatus status, double groesse) {
        Node icon = icon(status, groesse);
        icon.setMouseTransparent(false);
        hinweisAn(icon, StatusText.hinweis(status));
        return icon;
    }

    /** Tooltip nach 150 ms, 30 s sichtbar (wie die anderen Hinweise der App). */
    static void hinweisAn(Node knoten, String text) {
        Tooltip tipp = new Tooltip(text);
        tipp.setShowDelay(Duration.millis(150));
        tipp.setShowDuration(Duration.seconds(30));
        Tooltip.install(knoten, tipp);
    }

    /** Das Symbol ohne Menü (z. B. die Monatszeile bei Lohn): nicht klickbar, der Tooltip nennt den Grund. */
    static Node anzeige(ArbeitStatus status, double groesse, String hinweis) {
        StackPane huelle = new StackPane(icon(status, groesse));
        huelle.setMinSize(groesse, groesse);
        huelle.setPrefSize(groesse, groesse);
        huelle.setMaxSize(groesse, groesse);
        huelle.setAlignment(Pos.CENTER);
        Tooltip tipp = new Tooltip(status.getAnzeigename() + "\n" + hinweis);
        tipp.setShowDelay(Duration.millis(300));
        tipp.setWrapText(true);
        tipp.setMaxWidth(280);
        Tooltip.install(huelle, tipp);
        return huelle;
    }

    /**
     * Das klickbare Symbol für Tabellen, Listen und Kacheln.
     *
     * @param mitGrund auf farbigen Kacheln: ein weißer Kreis hinter dem Icon, damit es auf jeder Farbe lesbar bleibt
     * @param wahl     läuft mit dem gewählten Status
     */
    static Node symbol(ArbeitStatus status, StatusDaten daten, LocalDate heute, double groesse, boolean mitGrund,
                       List<ArbeitStatus> werte, Consumer<ArbeitStatus> wahl) {
        return symbol(status, daten, heute, groesse, mitGrund, werte, wahl, null);
    }

    /** Wie oben; {@code erinnerung} (Warnung zum Status, z. B. "Noch nicht abgeschickt.") steht zusätzlich im Tooltip. */
    static Node symbol(ArbeitStatus status, StatusDaten daten, LocalDate heute, double groesse, boolean mitGrund,
                       List<ArbeitStatus> werte, Consumer<ArbeitStatus> wahl, String erinnerung) {
        double aussen = mitGrund ? groesse + 2 : groesse;
        StackPane huelle = new StackPane(icon(status, groesse - (mitGrund ? 2 : 0)));
        huelle.setMinSize(aussen, aussen);
        huelle.setPrefSize(aussen, aussen);
        huelle.setMaxSize(aussen, aussen);
        huelle.setAlignment(Pos.CENTER);
        if (mitGrund) {
            huelle.getStyleClass().add("status-grund");
        }
        // Abgeschickt: Der Hintergrund färbt sich mit den Tagen seit dem Abschicken (die Info steht auch im Tooltip).
        if (status == ArbeitStatus.ABGESCHICKT && daten != null) {
            String stufe = AbgeschicktStufe.von(daten.abgeschicktAm(), heute).cssKlasse();
            if (stufe != null) {
                huelle.getStyleClass().add(stufe);
            }
        }
        huelle.setCursor(Cursor.HAND);
        // Markierung für Tabellen: Klicks auf dieses Symbol dürfen nie von der Zeile verschluckt werden.
        huelle.getProperties().put("statusSymbol", true);
        Tooltip tipp = new Tooltip((erinnerung == null ? "" : "⚠ " + erinnerung + "\n") + StatusText.tooltip(status, daten, heute)
                + "\nKlick zum Ändern");
        tipp.setShowDelay(Duration.millis(300));
        Tooltip.install(huelle, tipp);
        // Klicks verbrauchen: Das Symbol wählt den Eintrag nicht aus und öffnet ihn nicht.
        huelle.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        huelle.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
        huelle.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                menue(huelle, status, werte, wahl);
            }
            event.consume();
        });
        return huelle;
    }

    /**
     * Das kleine Menü mit den Werten; der aktuelle ist mit ✓ und fett markiert. Es hat die eigene CSS-Klasse
     * "status-menue": Der Text ist immer dunkel (auch bei Hover und beim gewählten Eintrag), der Hover-Grund hellblau.
     *
     * @param werte die Werte des Menüs: Lohn Geplant, Fertig, Abgeschickt, Erhalten, Ausgefallen; Gehalt-Einsatz Geplant,
     *              Fertig, Krank, Ausgefallen; Gehalt-Monat Geplant, Fertig, Abgeschickt, Erhalten
     */
    static void menue(Node anker, ArbeitStatus aktuell, List<ArbeitStatus> werte, Consumer<ArbeitStatus> wahl) {
        ContextMenu menue = new ContextMenu();
        menue.getStyleClass().add("status-menue");
        for (ArbeitStatus status : werte) {
            Label haken = new Label(status == aktuell ? "✓" : "");
            haken.setMinWidth(14);
            Label text = new Label(status.getAnzeigename());
            if (status == aktuell) {
                text.setStyle("-fx-font-weight: bold;");
            }
            HBox inhalt = new HBox(8, haken, iconMitHinweis(status, 16), text);
            inhalt.setAlignment(Pos.CENTER_LEFT);
            // Symbol und Zeile zeigen denselben Hinweis (Name und Bedeutung).
            hinweisAn(inhalt, StatusText.hinweis(status));
            CustomMenuItem eintrag = new CustomMenuItem(inhalt, true);
            eintrag.setOnAction(event -> wahl.accept(status));
            menue.getItems().add(eintrag);
        }
        menue.show(anker, Side.BOTTOM, 0, 2);
    }
}
