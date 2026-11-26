package de.studienplaner.ui;

import de.studienplaner.service.AufgabenTeile.Teil;
import de.studienplaner.service.AufgabenTeile.Typ;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Ein Puzzle-Teil einer Aufgabe oder Frist. START hat ein spitzes rechtes Ende (Pfeil), ENDE ein eingekerbtes
 * linkes Ende (passt zum Pfeil), EINZEL ist ein abgerundeter Balken. Alle Teile haben die Farbe der Art.
 * Der Inhalt steht vertikal mittig, links und rechts 8 px Abstand (plus Spitze bzw. Kerbe). Die Klasse
 * zeichnet nur; welche Teile es gibt, entscheidet AufgabenTeile im Service.
 */
class AufgabenTeil extends Pane {

    /** Was unter dem Titel steht. */
    enum Zeile2 {
        /** Nichts: nur der Titel (Chips im Monat). */
        KEINE,
        /** Nur die Zeit, z. B. "ab 08:00" (Marker im Zeitraster). */
        ZEIT,
        /** Modulname und Zeit, z. B. "ZME · ab 08:00" (Aufgabenbereich und Karten). */
        MODUL_ZEIT
    }

    /** Tiefe der Spitze bzw. der Kerbe in Pixeln. */
    private static final double SPITZE = 8;
    private static final double RAND = 10;
    /** Innenabstand oben und unten bei Teilen mit zwei Zeilen (Aufgabenbereich). */
    private static final double RAND_OBEN = 6;
    private static final Color AUSWAHL = Color.web("#1976D2");

    private final Teil teil;
    private final Typ typ;
    private final Shape form;
    // Auswahl: 2 px blau außen mit 1 px weißem Abstand (zwei Konturen außerhalb der Form, die Füllung bleibt).
    private final Shape rahmen;
    private final Shape luecke;
    private final Color grundfarbe;
    // Chips im Monat sind schmal: kleinerer Rand links und rechts.
    private final double rand;
    private final VBox texte = new VBox(2);
    private final double randOben;
    private final Label zeile2;
    private Label titel;
    // Erledigt-Kreis ganz rechts und rote Marke "überfällig" (beide optional, nie am START).
    private Node symbol;
    private Node marke;
    private boolean hover;
    private boolean gewaehlt;

    AufgabenTeil(Teil teil, Zeile2 art, String modulName) {
        this.teil = teil;
        this.typ = teil.typ();
        this.rand = art == Zeile2.KEINE ? 4 : RAND;
        this.randOben = art == Zeile2.MODUL_ZEIT ? RAND_OBEN : 0;
        this.grundfarbe = Tokenfarbe.farbe(KalenderMonatsansicht.farbe(teil.termin().art()));
        form = typ == Typ.EINZEL ? new Rectangle() : new Polygon();
        form.setFill(grundfarbe);
        rahmen = typ == Typ.EINZEL ? new Rectangle() : new Polygon();
        luecke = typ == Typ.EINZEL ? new Rectangle() : new Polygon();
        for (Shape aussen : new Shape[] {rahmen, luecke}) {
            aussen.setFill(null);
            aussen.setMouseTransparent(true);
            aussen.setVisible(false);
            aussen.setStrokeType(javafx.scene.shape.StrokeType.OUTSIDE);
        }
        rahmen.setStroke(AUSWAHL);
        rahmen.setStrokeWidth(3); // 3 px außen, die inneren 1 px deckt die weiße Lücke ab
        luecke.setStroke(Color.WHITE);
        luecke.setStrokeWidth(1);
        for (Shape s : new Shape[] {form, rahmen, luecke}) {
            if (s instanceof Rectangle rechteck) {
                rechteck.setArcWidth(8);
                rechteck.setArcHeight(8);
            }
        }

        String textFarbe = KalenderMonatsansicht.textFarbe(teil.termin().art());
        titel = new Label(teil.termin().titel());
        titel.setFont(Font.font(null, FontWeight.BOLD, 11));
        // Runde 10: als Inline-Stil (setTextFill überstimmt das Stylesheet), dunkle Schrift auf der Pastellfläche
        titel.setStyle("-fx-text-fill: " + textFarbe + ";");
        titel.setEllipsisString("…");
        titel.setMinWidth(0);
        titel.setMaxWidth(Double.MAX_VALUE);
        // Symbol der Art links vom Titel (in schmalen Chips 11 px).
        titel.setGraphic(KalenderSymbole.symbol(teil.termin().art(), textFarbe,
                art == Zeile2.KEINE ? KalenderSymbole.GROESSE_CHIP : KalenderSymbole.GROESSE));
        titel.setGraphicTextGap(3);
        texte.getChildren().add(titel);
        if (art == Zeile2.KEINE) {
            zeile2 = null;
        } else {
            String text = art == Zeile2.MODUL_ZEIT && modulName != null && !modulName.isBlank()
                    ? modulName + " · " + teil.zeit() : teil.zeit();
            zeile2 = new Label(text);
            zeile2.setStyle("-fx-font-size: 10px; -fx-text-fill: " + textFarbe + ";");
            zeile2.setEllipsisString("…");
            zeile2.setMinWidth(0);
            zeile2.setMaxWidth(Double.MAX_VALUE);
            texte.getChildren().add(zeile2);
        }
        texte.setAlignment(Pos.CENTER_LEFT);
        // Die Texte sind durchsichtig für die Maus, damit Klicks und Hover am Teil selbst ankommen.
        texte.setMouseTransparent(true);
        getChildren().addAll(rahmen, luecke, form, texte);
        // Erledigte Klausuren und abgehakte Aufgaben: Fläche gedämpft; abgehakte zusätzlich durchgestrichen;
        // das Symbol (Haken) bleibt voll sichtbar.
        // Runde 10 (dunkles Design): nur die Fläche wird blasser, die Schrift bleibt voll (sonst unter 4,5 : 1 auf dunklem Grund)
        if (teil.termin().erledigt() || teil.termin().abgehakt()) {
            form.setOpacity(DAEMPFUNG);
        }
        if (teil.termin().abgehakt()) {
            titel.getStyleClass().add("erledigt-titel");
        }
    }

    /** Deckkraft von Fläche und Text bei abgehakten Aufgaben und Fristen. */
    static final double DAEMPFUNG = 0.8;

    /**
     * Setzt das Symbol (Erledigt-Kreis) ganz rechts im Teil; der Text kürzt sich mit "…", das Teil wird nicht größer.
     * Null = kein Symbol.
     */
    void symbolSetzen(Node neu) {
        if (symbol != null) {
            getChildren().remove(symbol);
        }
        symbol = neu;
        if (symbol != null) {
            getChildren().add(symbol);
        }
        requestLayout();
    }

    /** Kleine rote Marke links vom Symbol: Das Ende der Aufgabe ist überfällig. */
    void ueberfaelligMarkieren(double groesse) {
        if (marke != null) {
            getChildren().remove(marke);
        }
        marke = KachelSymbole.ueberfaelligMarke(groesse);
        getChildren().add(marke);
        requestLayout();
    }

    /** Frist heute: ein ⚠ vor dem Titel (der Tooltip sagt "Frist heute"). */
    void fristHeute() {
        titel.setText("⚠ " + teil.termin().titel());
    }

    Teil teil() {
        return teil;
    }

    /** Die zweite Zeile (Zeit) wird nur bei genug Höhe gezeigt (Marker im Zeitraster: ab 30 px). */
    void zeile2Sichtbar(boolean sichtbar) {
        if (zeile2 != null) {
            Formularbausteine.sichtbar(zeile2, sichtbar);
        }
    }

    /** Hover: dunklerer Farbton und 1 px weißer Rand (für beide Teile eines Vorkommens gleich). */
    void hervorgehoben(boolean an) {
        hover = an;
        darstellen();
    }

    /** Auswahl: 2 px Rand in #1976D2 (an beiden Teilen eines Vorkommens). */
    void gewaehlt(boolean an) {
        gewaehlt = an;
        darstellen();
    }

    private void darstellen() {
        form.setFill(hover ? grundfarbe.darker() : grundfarbe);
        rahmen.setVisible(gewaehlt);
        luecke.setVisible(gewaehlt);
        if (hover && !gewaehlt) {
            form.setStroke(Color.WHITE);
            form.setStrokeWidth(1);
        } else {
            form.setStroke(null);
        }
    }

    @Override
    protected void layoutChildren() {
        double b = getWidth();
        double h = getHeight();
        double links = typ == Typ.ENDE ? SPITZE + rand : rand;
        double rechts = typ == Typ.START ? SPITZE + rand : rand;
        for (Shape s : new Shape[] {form, rahmen, luecke}) {
            if (s instanceof Polygon polygon) {
                if (typ == Typ.START) {
                    polygon.getPoints().setAll(0.0, 0.0, b - SPITZE, 0.0, b, h / 2, b - SPITZE, h, 0.0, h);
                } else {
                    polygon.getPoints().setAll(0.0, 0.0, b, 0.0, b, h, 0.0, h, SPITZE, h / 2);
                }
            } else if (s instanceof Rectangle rechteck) {
                rechteck.setWidth(b);
                rechteck.setHeight(h);
            }
        }
        // Symbole stehen am rechten Rand (vor der Spitze bzw. dem Rand), vertikal mittig; der Text wird entsprechend
        // schmaler und kürzt sich mit "…".
        double rechtsKante = b - rechts;
        double frei = 0;
        if (symbol != null) {
            double s = symbol.prefWidth(-1);
            symbol.resizeRelocate(rechtsKante - s, (h - s) / 2, s, s);
            rechtsKante -= s + 3;
            frei += s + 3;
        }
        if (marke != null) {
            double s = marke.prefWidth(-1);
            marke.resizeRelocate(rechtsKante - s, (h - s) / 2, s, s);
            frei += s + 3;
        }
        texte.resizeRelocate(links, randOben, Math.max(0, b - links - rechts - frei), Math.max(0, h - 2 * randOben));
    }
}
