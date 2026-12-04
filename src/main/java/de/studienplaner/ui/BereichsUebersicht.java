package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.ArbeitUebersichtText;
import de.studienplaner.service.BereichKennzahlen;
import de.studienplaner.service.BereichText;
import de.studienplaner.service.KachelRaster;
import de.studienplaner.service.LifestyleKennzahlen;
import de.studienplaner.service.MotivationText;
import de.studienplaner.service.NaechsterSchritt;
import de.studienplaner.service.NavigationsGruppe;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * Runde 15b: die Bereichs-Übersicht einer Gruppe der Leiste (Studium, Planung, Arbeit), eine Komponente für alle: oben der nächste
 * Schritt, wenn er zur Gruppe gehört (auffällige Karte), darunter je sichtbare Seite der Gruppe eine Kachel mit einem Satz. Lifestyle
 * hat mit {@link LifestyleUebersicht} seine eigene, weil dort Importe und Werte stehen. Die Seite zeigt nur an; was eine Seite ist
 * und was sichtbar ist, sagt das Bereich-Register.
 */
final class BereichsUebersicht extends VBox {

    private final List<Navigationsziel> seiten;
    private final Label karteText;

    /**
     * @param schritt der nächste Schritt (null = keiner); er erscheint nur, wenn sein Ziel in dieser Gruppe liegt
     * @param oeffnen was ein Klick auf eine Kachel oder die Karte tut (Seitenwechsel über die Navigationssteuerung)
     */
    BereichsUebersicht(NavigationsGruppe gruppe, NaechsterSchritt.Schritt schritt, Consumer<Navigationsziel> oeffnen) {
        this(gruppe, schritt, oeffnen, null, null);
    }

    /**
     * Runde 15d: Übersicht mit „Auf einen Blick“ (Hinweis-Karten) und „Deine Werte“ (Werte-Kacheln) wie die Lifestyle-Übersicht, statt
     * einer Kachel je Seite. Karten und Hinweise zu nicht sichtbaren Seiten fallen weg. Ohne Werte (null): eine Kachel je Seite.
     */
    BereichsUebersicht(NavigationsGruppe gruppe, NaechsterSchritt.Schritt schritt, Consumer<Navigationsziel> oeffnen,
                       List<LifestyleKennzahlen.Hinweis> blick, List<LifestyleKennzahlen.Karte> werte) {
        this(gruppe, schritt, oeffnen, blick, werte, List.of());
    }

    /** Runde 16: zusätzlich ein Verlauf (kleine Balken je Monat, schon gerechnet); leer = kein Abschnitt. */
    BereichsUebersicht(NavigationsGruppe gruppe, NaechsterSchritt.Schritt schritt, Consumer<Navigationsziel> oeffnen,
                       List<LifestyleKennzahlen.Hinweis> blick, List<LifestyleKennzahlen.Karte> werte,
                       List<BereichKennzahlen.VerlaufBalken> verlauf) {
        super(16);
        setPadding(new Insets(15));
        getChildren().add(Formularbausteine.ueberschrift(gruppe.getTitel()));
        Label text = null;
        if (schritt != null && schritt.gehoertZu(gruppe) && AppBereiche.sichtbar(schritt.ziel())) {
            javafx.scene.layout.HBox karte = schrittKarte(schritt.text(), () -> oeffnen.accept(schritt.ziel()));
            text = (Label) karte.getChildren().get(1);
            getChildren().add(karte);
        }
        karteText = text;
        seiten = gruppe.eintraege().stream().filter(z -> !z.istUebersicht() && AppBereiche.sichtbar(z)).toList();
        if (werte != null) {
            getChildren().add(Formularbausteine.abschnittskopf(ArbeitUebersichtText.BLICK));
            List<LifestyleKennzahlen.Hinweis> sichtbar = blick.stream().filter(h -> AppBereiche.sichtbar(h.ziel())).toList();
            if (sichtbar.isEmpty()) {
                getChildren().add(Formularbausteine.grauerText(ArbeitUebersichtText.BLICK_LEER));
            }
            getChildren().add(raster(sichtbar.stream().map(h -> LifestyleUebersicht.blickKarte(h, oeffnen)).toList(), BLICK_SPALTEN));
            getChildren().add(Formularbausteine.abschnittskopf(ArbeitUebersichtText.WERTE));
            getChildren().add(raster(werte.stream().filter(k -> AppBereiche.sichtbar(k.ziel()))
                    .map(k -> LifestyleUebersicht.karte(k, oeffnen)).toList(), WERTE_SPALTEN));
            if (!verlauf.isEmpty()) {
                getChildren().add(Formularbausteine.abschnittskopf(ArbeitUebersichtText.VERLAUF));
                getChildren().add(verlaufBox(verlauf));
            }
            return;
        }
        int naechste = 0;
        for (int anzahl : KachelRaster.zeilen(seiten.size())) {
            HBox reihe = new HBox(14);
            for (Navigationsziel ziel : seiten.subList(naechste, naechste + anzahl)) {
                VBox kachel = kachel(ziel, oeffnen);
                kachel.setPrefWidth(0); // alle Kacheln einer Zeile gleich breit
                HBox.setHgrow(kachel, Priority.ALWAYS);
                reihe.getChildren().add(kachel);
            }
            naechste += anzahl;
            getChildren().add(reihe);
        }
    }

    /** Runde 17: feste Raster, alle Spalten gleich breit (Prozent), jede Karte füllt die Höhe ihrer Zeile. */
    static final int BLICK_SPALTEN = 3;
    static final int WERTE_SPALTEN = 4;
    private static final double ABSTAND = 12;
    /** Säulendiagramm: höchste Säule, Säulenbreite und feste Höhe des Diagramms (Stunden darüber, Monat darunter). */
    private static final double SAEULE_MAX = 96;
    private static final double SAEULE_BREITE = 32;
    private static final double DIAGRAMM_HOEHE = 140;

    private static GridPane raster(List<VBox> karten, int spalten) {
        GridPane raster = new GridPane();
        raster.setHgap(ABSTAND);
        raster.setVgap(ABSTAND);
        for (int s = 0; s < spalten; s++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / spalten);
            c.setFillWidth(true);
            raster.getColumnConstraints().add(c);
        }
        for (int i = 0; i < karten.size(); i++) {
            VBox k = karten.get(i);
            k.setMinWidth(0); // die Spalte bestimmt die Breite, nicht der Inhalt
            raster.add(k, i % spalten, i / spalten);
        }
        return raster;
    }

    /** Senkrechte Säulen je Monat in gleich breiten Spalten: Höhe = Anteil des größten Monats, Stunden darüber, Monat darunter, Brutto im Tooltip. */
    private static HBox verlaufBox(List<BereichKennzahlen.VerlaufBalken> verlauf) {
        HBox box = new HBox(ABSTAND);
        box.getStyleClass().add("arbeit-verlauf");
        for (BereichKennzahlen.VerlaufBalken b : verlauf) {
            Label stunden = new Label(b.stunden());
            stunden.getStyleClass().add("arbeit-verlauf-wert");
            Region saeule = new Region();
            saeule.getStyleClass().addAll("arbeit-balken", b.aktuell() ? "arbeit-balken-aktuell" : "arbeit-balken-alt");
            double hoehe = Math.max(4, b.anteil() * SAEULE_MAX); // mindestens eine Linie, auch bei 0 Std.
            saeule.setMinSize(SAEULE_BREITE, hoehe);
            saeule.setPrefSize(SAEULE_BREITE, hoehe);
            saeule.setMaxSize(SAEULE_BREITE, hoehe);
            Region fuell = new Region();
            VBox.setVgrow(fuell, Priority.ALWAYS);
            Label monat = new Label(b.monat());
            monat.getStyleClass().add(b.aktuell() ? "arbeit-verlauf-aktuell" : "arbeit-verlauf-text"); // aktueller Monat fett, nicht nur Farbe
            VBox spalte = new VBox(4, fuell, stunden, saeule, monat);
            spalte.setAlignment(javafx.geometry.Pos.BOTTOM_CENTER);
            spalte.setMinHeight(DIAGRAMM_HOEHE);
            spalte.setPrefSize(0, DIAGRAMM_HOEHE);
            spalte.setMaxHeight(DIAGRAMM_HOEHE);
            HBox.setHgrow(spalte, Priority.ALWAYS);
            javafx.scene.control.Tooltip.install(spalte, TooltipFabrik.neu(ArbeitUebersichtText.verlaufTipp(b.monat(), b.stunden(), b.brutto())));
            box.getChildren().add(spalte);
        }
        return box;
    }

    /**
     * Die auffällige Karte „Nächster Schritt“ (Frist, Überfälliges, Offenes); dieselbe steht im Menü. Ein Klick führt zum Ziel.
     * Das zweite Kind ist der Satz (für die Tests).
     */
    static javafx.scene.layout.HBox schrittKarte(String satz, Runnable hin) {
        Label titel = new Label(MotivationText.SCHRITT_TITEL);
        titel.getStyleClass().add("hinweis-wichtig-titel");
        Label text = new Label(satz);
        text.getStyleClass().add("hinweis-wichtig-text");
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE); // umbrechen statt kürzen
        javafx.scene.layout.HBox karte = new javafx.scene.layout.HBox(12, titel, text); // einzeilig: Titel und Satz nebeneinander
        karte.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);
        karte.getStyleClass().add("hinweis-wichtig");
        karte.setFocusTraversable(true);
        karte.setCursor(Cursor.HAND);
        karte.setOnMouseClicked(e -> hin.run());
        karte.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                hin.run();
            }
        });
        javafx.scene.control.Tooltip.install(karte, TooltipFabrik.neu(MotivationText.SCHRITT_TOOLTIP));
        return karte;
    }

    private static VBox kachel(Navigationsziel ziel, Consumer<Navigationsziel> oeffnen) {
        Label titel = new Label(ziel.getTitel());
        titel.getStyleClass().add("uebersicht-kachel-titel");
        Label satz = new Label(BereichText.uebersichtSatz(ziel));
        satz.getStyleClass().add("uebersicht-kachel-text");
        satz.setWrapText(true);
        satz.setMinHeight(Region.USE_PREF_SIZE);
        VBox kachel = new VBox(4, titel, satz);
        kachel.getStyleClass().add("uebersicht-kachel");
        kachel.setMaxWidth(Double.MAX_VALUE);
        kachel.setFocusTraversable(true);
        kachel.setCursor(Cursor.HAND);
        kachel.setOnMouseClicked(e -> oeffnen.accept(ziel));
        kachel.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                oeffnen.accept(ziel);
            }
        });
        javafx.scene.control.Tooltip.install(kachel, TooltipFabrik.neu(ziel.getTitel() + " öffnen"));
        return kachel;
    }

    List<Navigationsziel> seitenFuerTest() {
        return seiten;
    }

    /** Der Satz der Frist-Karte; null, wenn keine da ist. */
    String karteFuerTest() {
        return karteText == null ? null : karteText.getText();
    }
}
