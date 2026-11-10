package de.studienplaner.ui;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Supplier;

/**
 * Der Textlink mit Popover (zum Beispiel "So wird gerechnet ›" und "Welche Wertung gilt für meinen Studiengang? ›"): EIN Baustein
 * für die ganze App. Ein Klick (oder Enter bzw. Leertaste bei Fokus) öffnet das Popover; es schließt bei Klick daneben und mit Esc.
 * Es öffnet unter dem Link, bei Platzmangel darüber, und bleibt immer im Fenster. Der Inhalt wird bei jedem Öffnen frisch gebaut.
 * Linkstil, Rahmen bei Fokus und Popover-Optik stehen in studienplaner.css (text-link, rechnen-popover).
 */
final class HilfeLink {

    private HilfeLink() {
    }

    /**
     * @param text   Beschriftung des Links
     * @param breite Breite des Popovers in px
     * @param inhalt baut die Zeilen des Popovers (bei jedem Öffnen neu)
     */
    static Hyperlink erstellen(String text, double breite, Supplier<List<Node>> inhalt) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("text-link");
        link.setOnAction(event -> zeigen(link, breite, inhalt.get()));
        return link;
    }

    /**
     * Derselbe Textlink ohne Popover: Ein Klick (oder Enter bzw. Leertaste bei Fokus) führt die Aktion aus, zum Beispiel
     * "Versuch für dieses Modul einplanen ›". Gleiche Optik (text-link, Fokusrahmen) wie die Links mit Popover.
     */
    static Hyperlink aktion(String text, Runnable aktion) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().add("text-link");
        link.setOnAction(event -> aktion.run());
        return link;
    }

    /**
     * Der Link, der gerade nichts öffnet: grau, aber klickbar. Der Klick zeigt {@code grund} als Sprechblase am Link
     * ({@link FehlerKonzept#amKnopf}); die Aktion läuft nicht.
     */
    static Hyperlink gesperrt(String text, String grund) {
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().addAll("text-link", "text-link-gesperrt");
        link.setOnAction(event -> FehlerKonzept.amKnopf(grund, link));
        return link;
    }

    /** Wie {@link #gesperrt(String, String)}; unter dem Grund steht ein Link ({@code linkText}), der {@code linkAktion} ausführt. */
    static Hyperlink gesperrt(String text, String grund, String linkText, Runnable linkAktion) {
        if (linkAktion == null) {
            return gesperrt(text, grund);
        }
        Hyperlink link = new Hyperlink(text);
        link.getStyleClass().addAll("text-link", "text-link-gesperrt");
        link.setOnAction(event -> FehlerKonzept.amKnopfMitLink(grund, linkText, linkAktion, link));
        return link;
    }

    /** Ein umbrechender Satz für das Popover (Klasse {@code klasse}); nichts wird abgeschnitten. */
    static Label satz(String text, String klasse) {
        Label label = new Label(text);
        label.getStyleClass().add(klasse);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static void zeigen(Hyperlink link, double breite, List<Node> zeilen) {
        Popup fenster = new Popup();
        fenster.setAutoHide(true);
        VBox inhalt = new VBox(6);
        inhalt.getStyleClass().add("rechnen-popover");
        inhalt.setPrefWidth(breite);
        inhalt.setMaxWidth(breite);
        inhalt.getChildren().addAll(zeilen);
        fenster.getContent().add(inhalt);
        fenster.getScene().getStylesheets().setAll(link.getScene().getStylesheets());
        // Unter dem Link, sonst darüber; nie aus dem Fenster heraus.
        Bounds rand = link.localToScreen(link.getBoundsInLocal());
        Window rahmen = link.getScene().getWindow();
        double x = Math.max(rahmen.getX() + 8, Math.min(rand.getMinX(), rahmen.getX() + rahmen.getWidth() - breite - 8));
        double y = rand.getMaxY() + 4;
        fenster.show(link, x, y);
        double hoehe = fenster.getHeight();
        double unten = rahmen.getY() + rahmen.getHeight() - 8;
        if (y + hoehe > unten) {
            y = Math.max(rahmen.getY() + 8, rand.getMinY() - 4 - hoehe);
        }
        fenster.setY(y);
    }
}
