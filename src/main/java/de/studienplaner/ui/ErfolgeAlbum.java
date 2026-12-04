package de.studienplaner.ui;

import de.studienplaner.service.Erfolge;
import de.studienplaner.service.MotivationText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Runde 15: die Erfolge als Sammelalbum auf der Profilseite. Oben der Filter (Alle, Erreicht, Offen) und die Zahl der erreichten, darunter
 * je Seite ein Raster aus 4 × 2 gleich großen Karten, unten ‹ Seite x von y ›. Jede Karte zeigt einen Pokal in der Farbe der Stufe (offen:
 * grau), darin die Zahl, wie oft der Erfolg erreicht ist (einmalige: ✓), dazu Titel, Stufe und Datum oder was noch fehlt.
 */
final class ErfolgeAlbum extends VBox {

    static final int SPALTEN = 4;
    static final int ZEILEN = 2;
    static final double KARTE_BREITE = 164;
    static final double KARTE_HOEHE = 148;
    private static final double LUECKE = 8;
    /** Ein Pokal (24 × 24, Material Icons „emoji_events“, Apache 2.0). */
    private static final String POKAL = "M19 5h-2V3H7v2H5c-1.1 0-2 .9-2 2v1c0 2.55 1.92 4.63 4.39 4.94.63 1.5 1.98 2.63 3.61 2.96V19H7v2h10v-2h-4v-3.1"
            + "c1.63-.33 2.98-1.46 3.61-2.96C19.08 12.63 21 10.55 21 8V7c0-1.1-.9-2-2-2zM5 8V7h2v3.82C5.84 10.4 5 9.3 5 8zm14 0c0 1.3-.84 2.4-2 2.82V7h2v1z";

    private final List<Erfolge.Abzeichen> alle;
    private final TilePane raster = new TilePane(LUECKE, LUECKE);
    private final Label seitenText = new Label();
    private final Button zurueck = new Button(MotivationText.ZURUECK);
    private final Button weiter = new Button(MotivationText.WEITER);
    private Predicate<Erfolge.Abzeichen> filter = a -> true;
    private String filterName = MotivationText.FILTER_ALLE;
    private int seite;

    ErfolgeAlbum(List<Erfolge.Abzeichen> alle) {
        super(8);
        this.alle = alle;
        getStyleClass().add("erfolge-album");
        ToggleGroup gruppe = new ToggleGroup();
        HBox filterLeiste = new HBox(4);
        filterLeiste.setAlignment(Pos.CENTER_LEFT);
        for (String name : List.of(MotivationText.FILTER_ALLE, MotivationText.FILTER_ERREICHT, MotivationText.FILTER_OFFEN)) {
            ToggleButton knopf = new ToggleButton(name);
            knopf.getStyleClass().add("reiter-knopf");
            knopf.setToggleGroup(gruppe);
            knopf.setUserData(name);
            filterLeiste.getChildren().add(knopf);
        }
        gruppe.selectedToggleProperty().addListener((o, a, n) -> {
            if (n == null) {
                a.setSelected(true); // ein Filter ist immer gewählt
                return;
            }
            filterName = (String) n.getUserData();
            // kein switch: die Filtertexte sind je Sprache verschieden und keine Konstanten mehr
            filter = filterName.equals(MotivationText.FILTER_ERREICHT) ? Erfolge.Abzeichen::erreicht
                    : filterName.equals(MotivationText.FILTER_OFFEN) ? a2 -> !a2.erreicht() : a2 -> true;
            seite = 0;
            zeigen();
        });
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Label summe = Formularbausteine.grauerText(MotivationText.erreichtVon((int) alle.stream().filter(Erfolge.Abzeichen::erreicht).count(), alle.size()));
        HBox kopf = new HBox(8, filterLeiste, luecke, summe);
        kopf.setAlignment(Pos.CENTER_LEFT);

        raster.setPrefColumns(SPALTEN);
        raster.setPrefTileWidth(KARTE_BREITE);
        raster.setPrefTileHeight(KARTE_HOEHE);
        raster.setTileAlignment(Pos.TOP_LEFT);
        double breite = SPALTEN * KARTE_BREITE + (SPALTEN - 1) * LUECKE;
        double hoehe = ZEILEN * KARTE_HOEHE + (ZEILEN - 1) * LUECKE;
        raster.setMinSize(breite, hoehe); // gleich groß auf jeder Seite: Blättern verschiebt nichts
        raster.setPrefSize(breite, hoehe);
        raster.setMaxSize(breite, hoehe);

        for (Button b : new Button[]{zurueck, weiter}) {
            b.getStyleClass().add("symbol-knopf");
        }
        zurueck.setAccessibleText(MotivationText.ZURUECK_NAME);
        weiter.setAccessibleText(MotivationText.WEITER_NAME);
        zurueck.setOnAction(e -> blaettern(-1));
        weiter.setOnAction(e -> blaettern(1));
        seitenText.getStyleClass().add("album-seite");
        seitenText.setMinWidth(Region.USE_PREF_SIZE);
        HBox blaettern = new HBox(8, zurueck, seitenText, weiter);
        blaettern.setAlignment(Pos.CENTER);
        blaettern.setMaxWidth(breite);
        kopf.setMaxWidth(breite);
        getChildren().addAll(kopf, raster, blaettern);
        gruppe.selectToggle(gruppe.getToggles().get(0));
    }

    private List<Erfolge.Abzeichen> gefiltert() {
        return alle.stream().filter(filter).toList();
    }

    private int seiten() {
        return Math.max(1, (gefiltert().size() + SPALTEN * ZEILEN - 1) / (SPALTEN * ZEILEN));
    }

    private void blaettern(int richtung) {
        seite = Math.max(0, Math.min(seiten() - 1, seite + richtung));
        zeigen();
    }

    private void zeigen() {
        List<Erfolge.Abzeichen> liste = gefiltert();
        int proSeite = SPALTEN * ZEILEN;
        raster.getChildren().clear();
        if (liste.isEmpty()) {
            Label leer = Formularbausteine.grauerText(MotivationText.FILTER_OFFEN.equals(filterName) ? MotivationText.LEER_OFFEN : MotivationText.LEER_ERREICHT);
            leer.setMinWidth(Region.USE_PREF_SIZE);
            raster.getChildren().add(leer);
        }
        liste.subList(seite * proSeite, Math.min(liste.size(), (seite + 1) * proSeite)).forEach(a -> raster.getChildren().add(karte(a)));
        seitenText.setText(MotivationText.seite(seite + 1, seiten()));
        zurueck.setDisable(seite == 0);
        weiter.setDisable(seite >= seiten() - 1);
    }

    /** Eine Karte: Pokal mit Zahl, Titel (höchstens zwei Zeilen), Stufe und Bereich, Datum oder Rest. */
    static VBox karte(Erfolge.Abzeichen a) {
        String stufe = a.erfolg().stufe.name().toLowerCase(Locale.ROOT);
        SVGPath pokal = new SVGPath();
        pokal.setContent(POKAL);
        pokal.getStyleClass().addAll("pokal", a.erreicht() ? "pokal-" + stufe : "pokal-offen");
        pokal.setScaleX(1.75);
        pokal.setScaleY(1.75);
        StackPane pokalPlatz = new StackPane(pokal);
        pokalPlatz.setMinSize(44, 44);
        pokalPlatz.setPrefSize(44, 44);
        pokalPlatz.setMaxSize(44, 44);
        if (a.erreicht()) {
            Label zahl = new Label(a.erfolg().wiederholbar ? String.valueOf(a.anzahl()) : Symbole.ERLEDIGT);
            zahl.getStyleClass().add("pokal-zahl");
            zahl.setTranslateY(-7); // Mitte des Bechers
            pokalPlatz.getChildren().add(zahl);
        }
        Label titel = new Label(a.titel());
        titel.getStyleClass().add("erfolg-titel");
        titel.setWrapText(true);
        titel.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        titel.setMinHeight(Region.USE_PREF_SIZE);
        Label art = new Label(MotivationText.stufe(a.erfolg().stufe) + " · " + MotivationText.bereich(a.erfolg().groesse.bereich));
        art.getStyleClass().addAll("erfolg-stufe", a.erreicht() ? "stufe-text-" + stufe : "stufe-text-offen");
        Label zusatz = new Label(!a.erreicht() ? a.rest() : a.erfolg().wiederholbar ? MotivationText.zuerstAm(a.datum()) : MotivationText.erreichtAm(a.datum()));
        zusatz.getStyleClass().add("erfolg-zusatz");
        zusatz.setWrapText(true);
        zusatz.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        zusatz.setMinHeight(Region.USE_PREF_SIZE);
        VBox karte = new VBox(4, pokalPlatz, titel, art, zusatz);
        karte.setAlignment(Pos.TOP_CENTER);
        karte.getStyleClass().addAll("erfolg-karte", a.erreicht() ? "erfolg-erreicht" : "erfolg-offen");
        if (a.erreicht()) {
            karte.getStyleClass().add("rand-" + stufe);
        }
        karte.setMinSize(KARTE_BREITE, KARTE_HOEHE);
        karte.setPrefSize(KARTE_BREITE, KARTE_HOEHE);
        karte.setMaxSize(KARTE_BREITE, KARTE_HOEHE);
        javafx.scene.control.Tooltip.install(karte, TooltipFabrik.neu(MotivationText.erfolgTooltip(a.erfolg())));
        return karte;
    }

    TilePane rasterFuerTest() {
        return raster;
    }

    Button weiterFuerTest() {
        return weiter;
    }

    Label seitenTextFuerTest() {
        return seitenText;
    }
}
