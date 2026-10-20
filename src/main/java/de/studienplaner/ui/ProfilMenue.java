package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

import static de.studienplaner.ui.Formularbausteine.semesterMitLage;

/**
 * Menü eines geöffneten Profils als Dashboard (Fenster 1280 x 820): Seitenhintergrund #F4F6F8 mit 32 px Rand, oben
 * der Kopf (Begrüßung, Studiengang · Semester · CP, dünner Fortschrittsbalken), darunter zwei Spalten gleicher Höhe:
 * links die Kacheln (3 x 2, gleich groß), rechts die Info-Box "Mein Tag" (380 px). Die Karten benutzen die
 * CSS-Klasse "karte" aus studienplaner.css.
 * <p>
 * Das Menü weiß nicht, wie die Unterseiten aussehen: Es bekommt für jede Kachel ein Runnable.
 */
public class ProfilMenue extends VBox {

    /**
     * @param erreichteCp erreichte CP laut StatistikService (Startwert + alle bestandenen Module);
     *                    das Menü rechnet nicht selbst
     * @param infoBox     die Info-Box rechts (Mein Tag)
     */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable planer, Runnable klausuren, Runnable kalender, Node infoBox) {
        setStyle("-fx-background-color: #F4F6F8;");
        setPadding(new Insets(32));
        setSpacing(24);

        // Kopf: "Hallo x!" (26 px fett), Zeile mit Studiengang, Semester und CP (13 px grau), Fortschrittsbalken.
        String nutzerName = studiengang.getNutzerName();
        Label begruessung = new Label(nutzerName == null ? "Willkommen im Studienplaner" : "Hallo " + nutzerName + "!");
        begruessung.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #212121;");
        Label info = new Label(studiengang.getAbschluss().getKuerzel() + " " + studiengang.getName() + " · "
                + semesterMitLage(studiengang) + " · CP " + erreichteCp + " von " + studiengang.getGesamtCp());
        info.setStyle("-fx-font-size: 13px; -fx-text-fill: #757575;");
        VBox kopf = new VBox(6, begruessung, info, fortschrittsbalken(erreichteCp, studiengang.getGesamtCp()));

        // Kacheln 3 x 2, gleich groß, füllen die Höhe der Spalte.
        GridPane kacheln = new GridPane();
        kacheln.setHgap(16);
        kacheln.setVgap(16);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / 3);
            spalte.setFillWidth(true);
            kacheln.getColumnConstraints().add(spalte);
        }
        for (int i = 0; i < 2; i++) {
            RowConstraints zeile = new RowConstraints();
            zeile.setPercentHeight(50);
            zeile.setFillHeight(true);
            kacheln.getRowConstraints().add(zeile);
        }
        kacheln.add(new Kachel("Modulbereiche", "Bereiche und Pflicht-CP", ICON_BEREICHE, modulbereiche), 0, 0);
        kacheln.add(new Kachel("Module", "Alle Module und ihre Versuche", ICON_MODULE, module), 1, 0);
        kacheln.add(new Kachel("Planer", "Semester planen", ICON_PLANER, planer), 2, 0);
        kacheln.add(new Kachel("Klausurübersicht", "Termine, Ergebnisse, Statistik", ICON_KLAUSUR, klausuren), 0, 1);
        kacheln.add(new Kachel("Kalender", "Termine, Aufgaben, Fristen", ICON_KALENDER, kalender), 1, 1);
        // Ohne Aktion: "Bald verfügbar", nicht klickbar, ohne Hover-Effekt.
        kacheln.add(new Kachel("Lernplaner", "Lernzeit planen", ICON_LERNEN, null), 2, 1);
        HBox.setHgrow(kacheln, Priority.ALWAYS);

        // Beide Spalten oben bündig und gleich hoch.
        HBox spalten = new HBox(24, kacheln, infoBox);
        spalten.setFillHeight(true);
        VBox.setVgrow(spalten, Priority.ALWAYS);
        getChildren().addAll(kopf, spalten);
    }

    /** Dünner Balken (6 px hoch, 280 px breit) für die erreichten CP. */
    private static Node fortschrittsbalken(int erreicht, int gesamt) {
        double anteil = gesamt <= 0 ? 0 : Math.max(0, Math.min(1, erreicht / (double) gesamt));
        Region fuellung = new Region();
        fuellung.setMinHeight(6);
        fuellung.setPrefHeight(6);
        fuellung.setMaxHeight(6);
        fuellung.setMaxWidth(280 * anteil);
        fuellung.setPrefWidth(280 * anteil);
        fuellung.setMinWidth(280 * anteil);
        fuellung.setStyle("-fx-background-color: #1976D2; -fx-background-radius: 3;");
        StackPane balken = new StackPane(fuellung);
        StackPane.setAlignment(fuellung, Pos.CENTER_LEFT);
        balken.setMinSize(280, 6);
        balken.setPrefSize(280, 6);
        balken.setMaxSize(280, 6);
        balken.setStyle("-fx-background-color: #E0E0E0; -fx-background-radius: 3;");
        return balken;
    }

    // Piktogramme als einfache Linienzeichnungen (24 x 24), keine Emojis.
    private static final String ICON_BEREICHE = "M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M13 13h8v8h-8z";
    private static final String ICON_MODULE = "M5 3h13v15H7a2 2 0 0 0-2 2z M5 20a2 2 0 0 0 2 1h11 M9 7h6 M9 11h6";
    private static final String ICON_PLANER = "M3 21h4v-7H3z M10 21h4V9h-4z M17 21h4V3h-4z";
    private static final String ICON_KLAUSUR = "M6 2h9l5 5v15H6z M14 2v6h6 M9 13h8 M9 17h8";
    private static final String ICON_KALENDER = "M4 5h16v16H4z M4 10h16 M8 3v4 M16 3v4";
    private static final String ICON_LERNEN = "M12 3a9 9 0 1 0 0.01 0z M12 7v5l3 2";

    /**
     * Eine Kachel: weiße Karte mit Piktogramm (#1976D2, ca. 28 px), Titel (16 px fett) und Beschreibung (12 px grau,
     * höchstens 2 Zeilen). Hover: stärkerer Schatten und blauer Rand; gedrückt etwas dunkler; Tastatur: Fokusring,
     * Enter oder Leertaste. Ohne Aktion ist sie gesperrt ("Bald verfügbar").
     */
    private static final class Kachel extends VBox {

        Kachel(String titel, String beschreibung, String icon, Runnable aktion) {
            super(8);
            boolean aktiv = aktion != null;
            getStyleClass().add("karte");
            setPadding(new Insets(18));
            setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

            SVGPath piktogramm = new SVGPath();
            piktogramm.setContent(icon);
            piktogramm.setFill(Color.TRANSPARENT);
            piktogramm.setStroke(Color.web("#1976D2"));
            piktogramm.setStrokeWidth(1.8);
            // 24 x 24 -> ca. 28 px
            piktogramm.setScaleX(28.0 / 24);
            piktogramm.setScaleY(28.0 / 24);
            StackPane symbolPlatz = new StackPane(piktogramm);
            symbolPlatz.setMinSize(28, 28);
            symbolPlatz.setPrefSize(28, 28);
            symbolPlatz.setMaxSize(28, 28);
            symbolPlatz.setAlignment(Pos.TOP_LEFT);

            Label name = new Label(titel);
            name.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #212121;");
            Label text = new Label(beschreibung);
            text.setStyle("-fx-font-size: 12px; -fx-text-fill: #757575;");
            text.setWrapText(true);
            text.setMaxHeight(34); // höchstens zwei Zeilen
            getChildren().addAll(symbolPlatz, name, text);

            if (aktiv) {
                getStyleClass().add("kachel");
                setFocusTraversable(true);
                setOnMouseClicked(event -> aktion.run());
                setOnKeyPressed(event -> {
                    if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                        aktion.run();
                        event.consume();
                    }
                });
            } else {
                getStyleClass().add("kachel-gesperrt");
                Label etikett = new Label("Bald verfügbar");
                etikett.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: #616161;"
                        + " -fx-background-color: #F5F5F5; -fx-border-color: #BDBDBD; -fx-border-radius: 8;"
                        + " -fx-background-radius: 8; -fx-padding: 0 6 0 6;");
                getChildren().add(etikett);
            }
        }
    }
}
