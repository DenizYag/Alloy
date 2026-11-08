package de.studienplaner.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Das feste rechte Feld (320 px) im Arbeit, wie das RechtesFeld der Klausurübersicht: Es zeigt entweder die
 * Statistik oder ein Formular und teilt sich den Platz mit ihnen. Es trägt die CSS-Klasse "inhaltsfeld": ein Klick
 * hinein löscht nie die Auswahl der Tabelle.
 */
final class TrackerRechts extends ScrollPane {

    static final double BREITE = 320;

    TrackerRechts() {
        getStyleClass().add(Leerklick.INHALTSFELD);
        setFitToWidth(true);
        // Der Inhalt füllt die Höhe: Im Stundenkonto nimmt die Liste den freien Platz, nur sie scrollt.
        setFitToHeight(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
    }

    /** Zeigt den Inhalt (Statistik oder Formular). */
    void zeige(Node inhalt) {
        // Hat das Panel eine Fußzeile (PanelFuss), steht sie fest unten und nur der Inhalt darüber scrollt.
        setContent(PanelFuss.einbauen(inhalt));
    }

    /** Eine Zeile "Name … Wert" der Statistik: der Name links, der Wert rechts. */
    static HBox zeile(String name, String wert) {
        return zeile(name, wert, null);
    }

    /**
     * Name links (bricht nie um, behält seine volle Breite), Wert rechts (bricht um, bei Bedarf mehrzeilig); der Tooltip
     * zeigt den ganzen Wert.
     */
    static HBox zeile(String name, String wert, String tooltip) {
        return zeile(name, wert, tooltip, null, false);
    }

    /**
     * Wie oben; {@code wertKlasse} ist eine CSS-Klasse des Werts (null = keine), {@code nameFett} macht den Namen fett.
     * Greife nie über Kinder-Indizes auf die Labels zu, sondern übergib solche Wünsche hier.
     */
    static HBox zeile(String name, String wert, String tooltip, String wertKlasse, boolean nameFett) {
        return zeile(name, wert, tooltip, wertKlasse, nameFett, null);
    }

    /** Wie oben; {@code nameTooltip} erklärt die Beschriftung links (null = keiner). */
    static HBox zeile(String name, String wert, String tooltip, String wertKlasse, boolean nameFett, String nameTooltip) {
        Label linksText = new Label(name);
        linksText.setMinWidth(Region.USE_PREF_SIZE);
        if (nameFett) {
            linksText.setStyle("-fx-font-weight: bold;");
        }
        javafx.scene.Node links = nameTooltip == null ? linksText : Formularbausteine.erklaert(linksText, nameTooltip);
        if (nameTooltip != null) {
            ((Region) links).setMinWidth(Region.USE_PREF_SIZE);
        }
        Label rechts = new Label(wert);
        rechts.setStyle("-fx-font-weight: bold;");
        if (wertKlasse != null) {
            rechts.getStyleClass().add(wertKlasse);
        }
        rechts.setWrapText(true);
        rechts.setMinHeight(Region.USE_PREF_SIZE);
        rechts.setMaxWidth(Double.MAX_VALUE);
        rechts.setAlignment(javafx.geometry.Pos.TOP_RIGHT);
        rechts.setTextAlignment(javafx.scene.text.TextAlignment.RIGHT);
        if (tooltip != null) {
            rechts.setTooltip(TooltipFabrik.geteilt(tooltip));
        }
        HBox.setHgrow(rechts, Priority.ALWAYS);
        HBox zeile = new HBox(6, links, rechts);
        zeile.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        return zeile;
    }

    /** Name links, rechts ein fertiger Knoten (z. B. der Bereichs-Chip) statt eines Textes. */
    static HBox zeileMitKnoten(String name, javafx.scene.Node wert) {
        Label links = new Label(name);
        links.setMinWidth(Region.USE_PREF_SIZE);
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox zeile = new HBox(6, links, abstand, wert);
        zeile.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        return zeile;
    }

    /** Wie {@link #zeile(String, String)} mit einer kleinen Marke hinter dem Wert (null = keine). */
    static HBox zeileMitMarke(String name, String wert, Label marke) {
        HBox zeile = zeile(name, wert);
        if (marke != null) {
            zeile.getChildren().add(marke);
        }
        return zeile;
    }

    /** Ein schmaler Fortschrittsbalken (Prozent 0 bis 100), Farben nur aus den Tokens (CSS-Klasse fortschritt-balken). */
    static javafx.scene.control.ProgressBar balken(double prozent) {
        javafx.scene.control.ProgressBar balken = new javafx.scene.control.ProgressBar(Math.max(0, Math.min(100, prozent)) / 100.0);
        balken.getStyleClass().add("fortschritt-balken");
        balken.setMaxWidth(Double.MAX_VALUE);
        return balken;
    }

    /** Ein grauer, umbrechender Hinweistext. */
    static Label hinweis(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE); // nie mit "…" abgeschnitten
        label.setStyle(Formularbausteine.GRAUER_TEXT);
        return label;
    }

    /** Ein Inhaltsrahmen mit dem Innenabstand aller Seitenfelder. */
    static VBox rahmen() {
        VBox box = new VBox(6);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-font-size: 12px;");
        box.getStyleClass().add(Leerklick.INHALTSFELD);
        return box;
    }
}
