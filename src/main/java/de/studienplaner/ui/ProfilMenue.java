package de.studienplaner.ui;

import de.studienplaner.service.AppBereich;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.ErsteSchritte;
import de.studienplaner.service.ErsteSchritteText;
import de.studienplaner.service.KachelRaster;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ProfilText;
import de.studienplaner.service.WeisheitText;
import de.studienplaner.model.Studiengang;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

import static de.studienplaner.ui.Formularbausteine.semesterMitLage;

/**
 * Menü eines geöffneten Profils als Dashboard (Fenster 1280 x 820): Seitenhintergrund #F4F6F8 mit 32 px Rand, oben
 * der Kopf (Begrüßung, Studiengang · Semester · CP, dünner Fortschrittsbalken, mittig das Zitat des Tages), darunter
 * zwei Spalten gleicher Höhe: links die Kacheln (alle an: 3 x 3), rechts die Info-Box "Heute" (380 px).
 * Die Karten benutzen die CSS-Klasse "karte" aus studienplaner.css.
 * <p>
 * Welche Kacheln es gibt und in welcher Reihenfolge, sagt das Bereich-Register ({@link AppBereiche#kacheln()}): nur die der
 * eingeschalteten Bereiche, ohne Lücke ({@link KachelRaster}).
 * <p>
 * Das Menü weiß nicht, wie die Unterseiten aussehen: Es bekommt für jede Kachel eine Aktion.
 */
public class ProfilMenue extends StackPane {

    /** Höchstbreite des Zitat-Blocks (oder 45 % des Fensters, was kleiner ist); er sitzt in der Mitte des Fensters. */
    private static final double ZITAT_BREITE = 560;
    /** Der Kopf ist mit Zitat immer so hoch, dass Überschrift, drei Zeilen, Autorzeile und ⓘ nie in die Karten ragen. */
    private static final double KOPF_MIN_HOEHE = 136;
    private static final double RAND = 32;

    /** Die Spalte mit Kopf und Raster; die Checkliste „Erste Schritte“ kommt per Setter dazwischen. */
    private VBox inhalt;
    private Node ersteSchritte;
    private javafx.scene.layout.HBox schrittKarte;
    private static final double KARTE_BREITE = 720;

    /**
     * @param erreichteCp erreichte CP laut StatistikService (Startwert + alle bestandenen Module);
     *                    das Menü rechnet nicht selbst
     * @param weisheit    die Weisheit des Tages (ein Zitat mit dem Namen seines Philosophen); null = der Bereich bleibt leer
     * @param infoBox     die Info-Box rechts (Heute)
     */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable klausuren, Runnable kalender, Runnable planer, Runnable jobTracker, Runnable prognose, WeisheitText.Zitat weisheit,
                       Node infoBox) {
        this(studiengang, erreichteCp, modulbereiche, module, klausuren, kalender, planer, null, jobTracker, prognose, weisheit, infoBox);
    }

    /** Wie oben mit der Aktion der Kachel "Lernplaner" (null = grau mit "Bald verfügbar"). */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, Runnable modulbereiche, Runnable module,
                       Runnable klausuren, Runnable kalender, Runnable planer, Runnable lernplaner, Runnable jobTracker,
                       Runnable prognose, WeisheitText.Zitat weisheit, Node infoBox) {
        this(studiengang, erreichteCp, aktionen(modulbereiche, module, klausuren, kalender, planer, lernplaner, jobTracker, prognose)::get,
                weisheit, infoBox);
    }

    private static java.util.Map<Navigationsziel, Runnable> aktionen(Runnable modulbereiche, Runnable module, Runnable klausuren,
                                                                    Runnable kalender, Runnable planer, Runnable lernplaner,
                                                                    Runnable jobTracker, Runnable prognose) {
        java.util.Map<Navigationsziel, Runnable> karte = new java.util.EnumMap<>(Navigationsziel.class);
        karte.put(Navigationsziel.MODULBEREICHE, modulbereiche);
        karte.put(Navigationsziel.MODULE, module);
        karte.put(Navigationsziel.KLAUSUREN, klausuren);
        karte.put(Navigationsziel.KALENDER, kalender);
        karte.put(Navigationsziel.PLANER, planer);
        karte.put(Navigationsziel.ARBEIT_EINSAETZE, jobTracker);
        karte.put(Navigationsziel.PROGNOSE, prognose);
        if (lernplaner != null) {
            karte.put(Navigationsziel.LERNPLANER, lernplaner);
        }
        return karte;
    }

    /**
     * Das Menü mit den Kacheln der eingeschalteten Bereiche (Bereich-Register): höchstens drei je Zeile, jede Zeile füllt die Breite
     * ({@link KachelRaster}), so bleibt kein leerer Platz.
     *
     * @param aktion was ein Klick auf die Kachel einer Seite tut; null = die Kachel ist gesperrt ("Bald verfügbar")
     */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, java.util.function.Function<Navigationsziel, Runnable> aktion,
                       WeisheitText.Zitat weisheit, Node infoBox) {
        this(studiengang, erreichteCp, aktion, weisheit, infoBox, null);
    }

    /**
     * Phase 2 (A1, A4): die Zeile „Nächster Schritt“ unter der Begrüßung. Runde 15: Level und Lern-Serie stehen als eigene Badges oben
     * rechts im Kopf (früher stand die Serie neben dem Balken und drückte die Studienzeile zusammen).
     *
     * @param hin        was ein Klick auf den Schritt tut; null = nichts zu tun (nur Text)
     * @param serie      Text der Lern-Serie; null = keine Anzeige
     * @param level      Text des Level-Badges; null = keine Anzeige
     * @param levelStil  CSS-Klasse für das Aussehen des Levels (wechselt alle 5 Level)
     */
    public record Motivation(String schritt, Runnable hin, String serie, String serieTooltip, String level, String levelTooltip, String levelStil) {
        public Motivation(String schritt, Runnable hin, String serie, String serieTooltip) {
            this(schritt, hin, serie, serieTooltip, null, null, null);
        }
    }

    /** Wie oben mit nächstem Schritt und Lern-Serie (null = ohne). */
    public ProfilMenue(Studiengang studiengang, int erreichteCp, java.util.function.Function<Navigationsziel, Runnable> aktion,
                       WeisheitText.Zitat weisheit, Node infoBox, Motivation motivation) {
        getStyleClass().add("menue-seite"); // Runde 10: Farben nur in der CSS
        // Unten die Inhalte (Kopf und Raster), darüber eine eigene Schicht nur für das Zitat: So liegt seine Mitte
        // in der Mitte des ganzen Fensters, unabhängig von Begrüßung und Box, und nichts verschiebt sich.
        VBox inhalt = new VBox(24);
        this.inhalt = inhalt;
        inhalt.setPadding(new Insets(RAND));

        // Kopf: "Hallo x!" (26 px fett), Zeile mit Studiengang, Semester und CP (13 px grau), Fortschrittsbalken.
        String nutzerName = studiengang.getNutzerName();
        Label begruessung = new Label(nutzerName == null ? "Willkommen!" : "Hallo " + nutzerName + "!");
        begruessung.getStyleClass().add("menue-hallo");
        // Runde 9: ohne Studium kein LP-Fortschritt, sondern der Zustand in Klartext
        // Runde 10 (Prüfung 26.11.): Ist der Bereich Studium aus (nur Lifestyle), sagt das Menü nichts über ein fehlendes Studium.
        Label info = new Label(!studiengang.isStudiumAngelegt() ? (AppBereiche.an(AppBereiche.STUDIUM) ? ProfilText.STUDIUM_FEHLT : "")
                : studiengang.getAbschluss().getKuerzel() + " " + studiengang.getName() + " · "
                + semesterMitLage(studiengang) + " · " + Leistungseinheit.name() + " " + erreichteCp + " von " + studiengang.getGesamtCp());
        info.getStyleClass().add("menue-info");
        begruessung.setWrapText(true);
        info.setWrapText(true);
        // Runde 15: Texte im Kopf brechen um, statt mit „…“ gekürzt zu werden (die Höhe folgt dem Text)
        begruessung.setMinHeight(Region.USE_PREF_SIZE);
        info.setMinHeight(Region.USE_PREF_SIZE);
        VBox kopfLinks = new VBox(6, begruessung);
        // Runde 15b: ein offener Schritt (Frist, Überfälliges, Offenes) steht als auffällige Karte unter dem Kopf; „Alles erledigt“ bleibt ein ruhiger Satz
        boolean mitKarte = motivation != null && motivation.hin() != null;
        Region schritt = motivation == null || mitKarte ? null : schrittZeile(motivation);
        schrittKarte = mitKarte ? BereichsUebersicht.schrittKarte(motivation.schritt(), motivation.hin()) : null;
        if (schrittKarte != null) {
            schrittKarte.setMaxWidth(KARTE_BREITE);
            schrittKarte.getStyleClass().add("menue-schritt"); // Markierung des nächsten Schritts im Menü, ohne eigene Regel
        }
        if (schritt != null) {
            kopfLinks.getChildren().add(schritt);
        }
        if (studiengang.isStudiumAngelegt()) {
            kopfLinks.getChildren().addAll(info, fortschrittsbalken(erreichteCp, studiengang.getGesamtCp(), BALKEN_BREITE));
        } else if (!info.getText().isEmpty()) {
            kopfLinks.getChildren().add(info);
        }
        // Runde 15: Level und Lern-Serie als Badges oben rechts (über der Box „Heute“), nie gekürzt
        HBox abzeichen = new HBox(8);
        abzeichen.setAlignment(Pos.TOP_RIGHT);
        abzeichen.setMinWidth(Region.USE_PREF_SIZE);
        if (motivation != null && motivation.level() != null) {
            abzeichen.getChildren().add(badge(motivation.level(), motivation.levelTooltip(), "menue-level", motivation.levelStil()));
        }
        if (motivation != null && motivation.serie() != null) {
            abzeichen.getChildren().add(badge(motivation.serie(), motivation.serieTooltip(), "menue-serie", null));
        }
        Region kopfLuecke = new Region();
        HBox.setHgrow(kopfLuecke, Priority.ALWAYS);
        HBox kopf = new HBox(24, kopfLinks, kopfLuecke, abzeichen);
        kopf.setAlignment(Pos.TOP_LEFT);
        VBox zitatBox = weisheit == null ? null : zitatBox(weisheit);
        if (zitatBox != null) {
            // Immer gleich hoch, egal wie lang das Zitat ist: Begrüßung und Karten verschieben sich nicht.
            kopf.setMinHeight(KOPF_MIN_HOEHE);
        }

        // Kacheln der eingeschalteten Bereiche, Zeile für Zeile; Zeilen gleich hoch, Kacheln einer Zeile gleich breit (Grundgröße 0, alle wachsen gleich).
        VBox kacheln = new VBox(14);
        java.util.List<AppBereich.Kachel> alle = AppBereiche.kacheln();
        int naechste = 0;
        for (int anzahl : KachelRaster.zeilen(alle.size())) {
            HBox reihe = new HBox(14);
            reihe.setPrefHeight(0);
            VBox.setVgrow(reihe, Priority.ALWAYS);
            for (AppBereich.Kachel k : alle.subList(naechste, naechste + anzahl)) {
                // Ohne Aktion (ungebaute Seite): "Bald verfügbar", nicht klickbar, ohne Hover-Effekt.
                Kachel kachel = new Kachel(k.titel(), Leistungseinheit.text(k.zeile()), k.symbol().pfad(),
                        k.ziel().istGebaut() ? aktion.apply(k.ziel()) : null);
                kachel.setMinWidth(0); // Mindest- und Grundbreite 0: alle Kacheln einer Zeile wachsen gleich, ohne Lücke
                kachel.setPrefWidth(0);
                HBox.setHgrow(kachel, Priority.ALWAYS);
                reihe.getChildren().add(kachel);
            }
            naechste += anzahl;
            kacheln.getChildren().add(reihe);
        }
        HBox.setHgrow(kacheln, Priority.ALWAYS);

        // Beide Spalten oben bündig und gleich hoch.
        HBox spalten = new HBox(24, kacheln, infoBox);
        spalten.setFillHeight(true);
        VBox.setVgrow(spalten, Priority.ALWAYS);
        inhalt.getChildren().add(kopf);
        if (schrittKarte != null) {
            // Die Karte nutzt die freie Fläche unter dem Kopf (er ist wegen des Zitats mindestens 136 px hoch): Abstand oben 0, unten 8 px
            VBox.setMargin(schrittKarte, new Insets(-24, 0, -16, 0));
            inhalt.getChildren().add(schrittKarte);
        }
        inhalt.getChildren().add(spalten);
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
                ((Label) zitatBox.getProperties().get("autor")).setMaxWidth(zitatBreite);
                // Der linke Block (Begrüßung, Studiengang) nimmt höchstens den Platz links vom Zitat und bricht sonst um: Ein langer
                // Name oder Nutzername versteckt die Weisheit des Tages nie (Ursache früher: "Willkommen im Studienplaner" ohne Nutzername).
                double maxLinks = Math.max(120, breite / 2 - zitatBreite / 2 - RAND - 24);
                for (Region r : new Region[]{kopfLinks, begruessung, info, schritt}) {
                    if (r != null) {
                        r.setMaxWidth(maxLinks);
                    }
                }
                double linksEnde = RAND + Math.min(kopfLinks.getWidth(), maxLinks) + 24;
                double rechtsAnfang = breite - RAND - (abzeichen.getChildren().isEmpty() ? 0 : abzeichen.getWidth() + 24);
                boolean passt = breite / 2 - zitatBreite / 2 >= linksEnde
                        && breite / 2 + zitatBreite / 2 <= rechtsAnfang;
                Formularbausteine.sichtbar(zitatBox, passt);
            };
            widthProperty().addListener((o, alt, neu) -> pruefen.run());
            kopfLinks.widthProperty().addListener((o, alt, neu) -> pruefen.run());
            abzeichen.widthProperty().addListener((o, alt, neu) -> pruefen.run());
        }
    }

    /**
     * Der Block "Weisheit des Tages": große Überschrift, darunter das Zitat (größere Schrift, kursiv, zentriert, umbricht bei Bedarf) und
     * darunter der Name des Philosophen (klein und dezent), ohne Erklärzeile. Der ganze Block wird zusammen ein- und ausgeblendet, nie nur ein
     * Teil. Er steht mittig im freien Bereich auf Höhe der Begrüßung und reagiert nicht auf die Maus. Schrift und Farben nur über die
     * CSS-Klassen {@code weisheit-titel}, {@code weisheit-zitat} und {@code weisheit-autor} (kein setStyle).
     */
    private static VBox zitatBox(WeisheitText.Zitat weisheit) {
        Label text = new Label(weisheit.text());
        text.getStyleClass().add("weisheit-zitat");
        text.setWrapText(true);
        text.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        text.setAlignment(Pos.CENTER);
        // Das Zitat steht immer ganz da (bis zu drei Zeilen), nichts wird mit "…" abgeschnitten.
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxWidth(ZITAT_BREITE);
        text.setMouseTransparent(true);
        Label autor = new Label(weisheit.autor());
        autor.getStyleClass().add("weisheit-autor");
        autor.setWrapText(true);
        autor.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        autor.setAlignment(Pos.CENTER);
        autor.setMinHeight(Region.USE_PREF_SIZE);
        autor.setMaxWidth(ZITAT_BREITE);
        autor.setMouseTransparent(true);
        Label ueberschrift = new Label("Weisheit des Tages");
        ueberschrift.getStyleClass().add("weisheit-titel");
        ueberschrift.setMouseTransparent(true);
        VBox box = new VBox(3, ueberschrift, text, autor);
        box.getProperties().put("text", text);
        box.getProperties().put("autor", autor);
        box.setAlignment(Pos.TOP_CENTER);
        box.setPickOnBounds(false);
        box.setPadding(new Insets(2, 0, 0, 0));
        return box;
    }

    /**
     * Die Checkliste „Erste Schritte“ unter dem Kopf (Runde 15). Ist nichts zu tun (alles erledigt oder leer), steht keine da; ein
     * zweiter Aufruf ersetzt die erste.
     *
     * @param aktion was ein Klick auf einen offenen Punkt tut (die Seite öffnen), wie bei den Kacheln
     */
    public void setErsteSchritte(java.util.List<ErsteSchritte.Zeile> zeilen, java.util.function.Function<Navigationsziel, Runnable> aktion) {
        if (ersteSchritte != null) {
            inhalt.getChildren().remove(ersteSchritte);
            ersteSchritte = null;
        }
        if (zeilen.isEmpty() || zeilen.stream().allMatch(ErsteSchritte.Zeile::erledigt)) {
            return;
        }
        // Runde 15b: Titel, Fortschritt als Badge und nur die nächsten offenen Schritte als klickbare Chips (Erledigtes bleibt weg)
        int erledigt = (int) zeilen.stream().filter(ErsteSchritte.Zeile::erledigt).count();
        javafx.scene.layout.FlowPane reihe = new javafx.scene.layout.FlowPane(12, 6);
        reihe.setAlignment(Pos.CENTER_LEFT);
        Label titel = new Label(ErsteSchritteText.TITEL);
        titel.getStyleClass().add("menue-info");
        Label fortschritt = new Label(ErsteSchritteText.fortschritt(erledigt, zeilen.size()));
        fortschritt.getStyleClass().addAll("badge", "badge-akzent");
        reihe.getChildren().addAll(titel, fortschritt);
        for (ErsteSchritte.Zeile z : ErsteSchritte.naechste(zeilen, ErsteSchritte.ANGEZEIGT)) {
            Runnable ziel = aktion.apply(z.punkt().ziel());
            javafx.scene.control.Labeled chip = ziel == null ? new Label(ErsteSchritteText.titel(z.punkt()))
                    : HilfeLink.aktion(ErsteSchritteText.titel(z.punkt()), ziel);
            chip.getStyleClass().add("badge");
            chip.setTooltip(TooltipFabrik.neu(ErsteSchritteText.tooltip(z.punkt())));
            reihe.getChildren().add(chip);
        }
        ersteSchritte = reihe;
        inhalt.getChildren().add(schrittKarte == null ? 1 : 2, reihe); // nach Kopf und Karte, vor den Kacheln
    }

    /** Phase 2 (A4): der nächste Schritt als Link (mit Ziel) oder als ruhiger Text („Alles erledigt“). */
    private static Region schrittZeile(Motivation m) {
        Label zeile = new Label(m.schritt());
        zeile.getStyleClass().add("menue-schritt");
        zeile.setWrapText(true);
        zeile.setMinHeight(Region.USE_PREF_SIZE); // Runde 15: umbrechen statt kürzen
        zeile.setTooltip(TooltipFabrik.neu(de.studienplaner.service.MotivationText.SCHRITT_TOOLTIP));
        return zeile;
    }

    /** Runde 15: die CSS-Klasse des Level-Aussehens (wechselt alle 5 Level). */
    static String levelStil(de.studienplaner.service.AccountLevel.Stand s) {
        return "level-aussehen-" + s.aussehen();
    }

    /** Runde 15: eine kompakte Pille (Level oder Lern-Serie) mit Erklärung im Tooltip; volle Breite, nie gekürzt. */
    static Label badge(String text, String tooltip, String klasse, String stil) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge-pille", klasse);
        if (stil != null) {
            badge.getStyleClass().add(stil);
        }
        badge.setMinWidth(Region.USE_PREF_SIZE);
        if (tooltip != null) {
            badge.setTooltip(TooltipFabrik.neu(tooltip));
        }
        return badge;
    }

    private static final double BALKEN_BREITE = 280;

    /** Dünner Balken (6 px hoch, 280 px breit) für die erreichten CP. */
    private static Node fortschrittsbalken(int erreicht, int gesamt, double breite) {
        double anteil = Math.max(0, de.studienplaner.service.StatistikService.fortschritt(erreicht, gesamt) / 100);
        Region fuellung = new Region();
        fuellung.setMinHeight(6);
        fuellung.setPrefHeight(6);
        fuellung.setMaxHeight(6);
        fuellung.setMaxWidth(breite * anteil);
        fuellung.setPrefWidth(breite * anteil);
        fuellung.setMinWidth(breite * anteil);
        fuellung.getStyleClass().add("menue-balken-fuellung");
        StackPane balken = new StackPane(fuellung);
        StackPane.setAlignment(fuellung, Pos.CENTER_LEFT);
        balken.setMinSize(breite, 6);
        balken.setPrefSize(breite, 6);
        balken.setMaxSize(breite, 6);
        balken.getStyleClass().add("menue-balken");
        return balken;
    }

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
            piktogramm.setStroke(Tokenfarbe.von("-token-aktiv-text")); // Runde 10: Akzent auf dunkel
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
            name.getStyleClass().add("kachel-name");
            name.setMinWidth(Region.USE_PREF_SIZE);
            // Symbol neben dem Titel: so sind die Kacheln niedrig genug für fünf Zeilen (Runde 15: 14 Kacheln) und das Menü scrollt nicht doppelt
            HBox titelZeile = new HBox(10, symbolPlatz, name);
            titelZeile.setAlignment(Pos.CENTER_LEFT);
            Label text = new Label(beschreibung);
            text.getStyleClass().add("kachel-text");
            text.setWrapText(true);
            text.setMaxHeight(34); // höchstens zwei Zeilen
            getChildren().addAll(titelZeile, text);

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
                etikett.getStyleClass().add("kachel-etikett");
                getChildren().remove(text); // Platz: das Etikett steht statt der Beschreibung unter dem Titel
                getChildren().add(etikett);
            }
        }
    }
}
