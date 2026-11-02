package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.Zitat;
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
 * der Kopf (Begrüßung, Studiengang · Semester · CP, dünner Fortschrittsbalken, mittig das Zitat des Tages), darunter
 * zwei Spalten gleicher Höhe: links die Kacheln (3 x 3, gleich groß), rechts die Info-Box "Heute" (380 px).
 * Die Karten benutzen die CSS-Klasse "karte" aus studienplaner.css.
 * <p>
 * Reihenfolge der Kacheln (Zeile für Zeile): Modulbereiche, Module, Klausurübersicht / Kalender, Planer, Lernplaner /
 * Prognose, Semesterplaner, Arbeit.
 * <p>
 * Das Menü weiß nicht, wie die Unterseiten aussehen: Es bekommt für jede Kachel ein Runnable.
 */
public class ProfilMenue extends StackPane {

    /** Höchstbreite des Zitat-Blocks (oder 45 % des Fensters, was kleiner ist); er sitzt in der Mitte des Fensters. */
    private static final double ZITAT_BREITE = 560;
    /** Der Kopf ist mit Zitat immer so hoch, dass Überschrift, drei Zeilen, Autorzeile und ⓘ nie in die Karten ragen. */
    private static final double KOPF_MIN_HOEHE = 136;
    private static final double RAND = 32;

    /**
     * @param erreichteCp erreichte CP laut StatistikService (Startwert + alle bestandenen Module);
     *                    das Menü rechnet nicht selbst
     * @param zitat       das Zitat des Tages; null = der Bereich bleibt leer
     * @param infoBox     die Info-Box rechts (Heute)
     */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable klausuren, Runnable kalender, Runnable planer, Runnable jobTracker, Runnable prognose, Zitat zitat,
                       Node infoBox) {
        this(studiengang, erreichteCp, modulbereiche, module, klausuren, kalender, planer, null, jobTracker, prognose, zitat, infoBox);
    }

    /** Wie oben mit der Aktion der Kachel "Lernplaner" (null = grau mit "Bald verfügbar"). */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable klausuren, Runnable kalender, Runnable planer, Runnable lernplaner, Runnable jobTracker,
                       Runnable prognose, Zitat zitat, Node infoBox) {
        setStyle("-fx-background-color: #F4F6F8;");
        // Unten die Inhalte (Kopf und Raster), darüber eine eigene Schicht nur für das Zitat: So liegt seine Mitte
        // in der Mitte des ganzen Fensters, unabhängig von Begrüßung und Box, und nichts verschiebt sich.
        VBox inhalt = new VBox(24);
        inhalt.setPadding(new Insets(RAND));

        // Kopf: "Hallo x!" (26 px fett), Zeile mit Studiengang, Semester und CP (13 px grau), Fortschrittsbalken.
        String nutzerName = studiengang.getNutzerName();
        Label begruessung = new Label(nutzerName == null ? "Willkommen!" : "Hallo " + nutzerName + "!");
        begruessung.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #212121;");
        Label info = new Label(studiengang.getAbschluss().getKuerzel() + " " + studiengang.getName() + " · "
                + semesterMitLage(studiengang) + " · " + Leistungseinheit.name() + " " + erreichteCp + " von " + studiengang.getGesamtCp());
        info.setStyle("-fx-font-size: 13px; -fx-text-fill: #757575;");
        begruessung.setWrapText(true);
        info.setWrapText(true);
        VBox kopfLinks = new VBox(6, begruessung, info, fortschrittsbalken(erreichteCp, studiengang.getGesamtCp()));
        HBox kopf = new HBox(24, kopfLinks);
        kopf.setAlignment(Pos.TOP_LEFT);
        VBox zitatBox = zitat == null ? null : zitatBox(zitat);
        if (zitatBox != null) {
            // Immer gleich hoch, egal wie lang das Zitat ist: Begrüßung und Karten verschieben sich nicht.
            kopf.setMinHeight(KOPF_MIN_HOEHE);
        }

        // Kacheln 3 x 3, gleich groß, füllen die Höhe der Spalte.
        GridPane kacheln = new GridPane();
        kacheln.setHgap(14);
        kacheln.setVgap(14);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints spalte = new ColumnConstraints();
            spalte.setPercentWidth(100.0 / 3);
            spalte.setFillWidth(true);
            kacheln.getColumnConstraints().add(spalte);
            RowConstraints zeile = new RowConstraints();
            zeile.setPercentHeight(100.0 / 3);
            zeile.setFillHeight(true);
            kacheln.getRowConstraints().add(zeile);
        }
        kacheln.add(new Kachel("Modulbereiche", Leistungseinheit.text("Bereiche und Pflicht-{LP}"), ICON_BEREICHE, modulbereiche), 0, 0);
        kacheln.add(new Kachel("Module", "Alle Module und ihre Versuche", ICON_MODULE, module), 1, 0);
        kacheln.add(new Kachel("Klausurübersicht", "Termine, Ergebnisse, Statistik", ICON_KLAUSUR, klausuren), 2, 0);
        kacheln.add(new Kachel("Kalender", "Termine, Aufgaben, Fristen", ICON_KALENDER, kalender), 0, 1);
        kacheln.add(new Kachel("Klausur-Planer", "Semester planen", ICON_PLANER, planer), 1, 1);
        // Ohne Aktion: "Bald verfügbar", nicht klickbar, ohne Hover-Effekt.
        kacheln.add(new Kachel("Lern-Planer", "Lernzeit planen", ICON_LERNEN, lernplaner), 2, 1);
        kacheln.add(new Kachel("Prognose", "Fortschritt und Ausblick", ICON_PROGNOSE, prognose), 0, 2);
        kacheln.add(new Kachel("Arbeit", "Arbeitszeiten und Honorar", ICON_JOB, jobTracker), 1, 2);
        kacheln.add(new Kachel("Semester-Planer", "Semester im Voraus planen", ICON_SEMESTERPLANER, null), 2, 2);
        HBox.setHgrow(kacheln, Priority.ALWAYS);

        // Beide Spalten oben bündig und gleich hoch.
        HBox spalten = new HBox(24, kacheln, infoBox);
        spalten.setFillHeight(true);
        VBox.setVgrow(spalten, Priority.ALWAYS);
        inhalt.getChildren().addAll(kopf, spalten);
        getChildren().add(inhalt);

        if (zitatBox != null) {
            // Eigene Schicht: oben mittig auf Höhe der Begrüßung, für die Maus durchsichtig.
            StackPane schicht = new StackPane(zitatBox);
            schicht.setAlignment(Pos.TOP_CENTER);
            schicht.setPadding(new Insets(RAND, 0, 0, 0));
            schicht.setPickOnBounds(false);
            StackPane.setAlignment(zitatBox, Pos.TOP_CENTER);
            getChildren().add(schicht);
            // Breite: höchstens 560 px oder 45 % des Fensters. Ausblenden, wenn das Zitat mit der Begrüßung (linker
            // Block) oder dem Fensterrand überlappen würde.
            Runnable pruefen = () -> {
                double breite = getWidth();
                double zitatBreite = Math.min(ZITAT_BREITE, breite * 0.45);
                zitatBox.setMaxWidth(zitatBreite);
                zitatBox.setPrefWidth(zitatBreite);
                ((Label) zitatBox.getProperties().get("text")).setMaxWidth(zitatBreite);
                // Der linke Block (Begrüßung, Studiengang) nimmt höchstens den Platz links vom Zitat und bricht sonst um: Ein langer
                // Name oder Nutzername versteckt die Weisheit des Tages nie (Ursache früher: "Willkommen im Studienplaner" ohne Nutzername).
                double maxLinks = Math.max(120, breite / 2 - zitatBreite / 2 - RAND - 24);
                for (Region r : new Region[]{kopfLinks, begruessung, info}) {
                    r.setMaxWidth(maxLinks);
                }
                double linksEnde = RAND + Math.min(kopfLinks.getWidth(), maxLinks) + 24;
                boolean passt = breite / 2 - zitatBreite / 2 >= linksEnde
                        && breite / 2 + zitatBreite / 2 <= breite - RAND;
                Formularbausteine.sichtbar(zitatBox, passt);
            };
            widthProperty().addListener((o, alt, neu) -> pruefen.run());
            kopfLinks.widthProperty().addListener((o, alt, neu) -> pruefen.run());
        }
    }

    /**
     * Der Block "Weisheit des Tages": große Überschrift (20 px fett, dunkel, zentriert), darunter das Zitat. Der ganze Block
     * wird zusammen ein- und ausgeblendet, nie nur ein Teil. Das Zitat: Text kursiv (14 px, gedämpftes Dunkelgrau, zentriert, umbricht in bis zu drei Zeilen), darunter
     * Autor und Werk klein, danach das ⓘ mit der einfachen Erklärung (nur wenn es eine gibt). Es steht mittig im freien
     * Bereich auf Höhe der Begrüßung. Nur das ⓘ reagiert auf die Maus.
     */
    private static VBox zitatBox(Zitat zitat) {
        Label text = new Label("„" + zitat.text() + "“");
        text.setStyle("-fx-font-size: 14px; -fx-font-style: italic; -fx-text-fill: #616161;");
        text.setWrapText(true);
        text.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        text.setAlignment(Pos.CENTER);
        // Bis zu drei Zeilen (14 px kursiv ≈ 19 px je Zeile); nichts wird mit "…" abgeschnitten, solange es passt.
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxHeight(60);
        text.setMaxWidth(ZITAT_BREITE);
        text.setMouseTransparent(true);
        Label quelle = new Label(zitat.quelle());
        quelle.setStyle("-fx-font-size: 11px; -fx-text-fill: #757575;");
        quelle.setMouseTransparent(true);
        Label ueberschrift = new Label("Weisheit des Tages");
        ueberschrift.getStyleClass().add("ueberschrift");
        ueberschrift.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #212121;");
        ueberschrift.setMouseTransparent(true);
        VBox box = new VBox(3, ueberschrift, text, quelle);
        box.getProperties().put("text", text);
        if (zitat.hatErklaerung()) {
            box.getChildren().add(InfoHinweis.symbol(zitat.erklaerung()));
        }
        box.setAlignment(Pos.TOP_CENTER);
        box.setPickOnBounds(false);
        box.setPadding(new Insets(2, 0, 0, 0));
        return box;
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
    // Achsen, Linie mit Knicken und Pfeilspitze nach oben rechts.
    private static final String ICON_PROGNOSE = "M3 3v18h18 M6 17l4-5 3 3 6-8 M15 7h4v4";
    // Kalender mit Wochenraster (Kästchen in Spalten).
    private static final String ICON_SEMESTERPLANER = "M3 4h18v17H3z M3 9h18 M9 9v12 M15 9v12 M7 2v4 M17 2v4";
    // Aktentasche mit Griff und Verschluss.
    private static final String ICON_JOB = "M3 8h18v12H3z M8 8V5a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v3 M3 13h18 M10 12v3h4v-3";

    /**
     * Eine Kachel: weiße Karte mit Piktogramm (#1976D2, ca. 28 px), Titel (16 px fett) und Beschreibung (12 px grau,
     * höchstens 2 Zeilen), alles vertikal zentriert. Hover: stärkerer Schatten und blauer Rand; gedrückt etwas
     * dunkler; Tastatur: Fokusring, Enter oder Leertaste. Ohne Aktion ist sie gesperrt ("Bald verfügbar").
     */
    private static final class Kachel extends VBox {

        Kachel(String titel, String beschreibung, String icon, Runnable aktion) {
            super(6);
            boolean aktiv = aktion != null;
            getStyleClass().add("karte");
            setPadding(new Insets(12, 16, 12, 16));
            setAlignment(Pos.CENTER_LEFT);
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
            name.setMinWidth(Region.USE_PREF_SIZE);
            HBox titelZeile = new HBox(8, name);
            titelZeile.setAlignment(Pos.CENTER_LEFT);
            Label text = new Label(beschreibung);
            text.setStyle("-fx-font-size: 12px; -fx-text-fill: #757575;");
            text.setWrapText(true);
            text.setMaxHeight(34); // höchstens zwei Zeilen
            getChildren().addAll(symbolPlatz, titelZeile, text);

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
                titelZeile.getChildren().add(etikett);
            }
        }
    }
}
