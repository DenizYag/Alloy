package de.studienplaner.ui;

import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Die zentrale Meldung der ganzen App (Formularbausteine.meldung): drei Typen mit Symbol, Farbe und Streifen links.
 * <ul>
 *   <li>FEHLER: Hintergrund #FDECEA, 3 px Streifen #D32F2F, Symbol ✕</li>
 *   <li>WARNUNG: Hintergrund #FFF3E0, Streifen #F57C00, Symbol ⚠</li>
 *   <li>HINWEIS: Hintergrund #E3F2FD, Streifen #1976D2, Symbol ℹ</li>
 *   <li>ERFOLG: Hintergrund #E8F5E9, Streifen #2E7D32, Symbol ✓, fetter Text; erscheint als Overlay (Statusband)</li>
 * </ul>
 * Der Text bricht um und nutzt die volle Breite, nichts wird abgeschnitten. Ohne Text ist die Meldung unsichtbar und
 * belegt keinen Platz (managed = false). Für alten Code gibt es setText/setTextFill wie bei einem Label: Rot ergibt
 * FEHLER, Orange WARNUNG, alles andere HINWEIS.
 */
class MeldungBox extends VBox {

    /** Art der Meldung. */
    enum Typ {
        FEHLER(Symbole.ENTFERNEN, "-token-hover", "-token-fehler"),
        WARNUNG(Symbole.WARNUNG, "-karte-minus", "-gruppe-frueher-grund"),
        HINWEIS("ℹ", "-gruppe-aktuell-grund", "-token-akzent"),
        ERFOLG(Symbole.ERLEDIGT, "-token-hover", "-konto-plus");

        private final String symbol;
        private final String hintergrund;
        private final String streifen;

        Typ(String symbol, String hintergrund, String streifen) {
            this.symbol = symbol;
            this.hintergrund = hintergrund;
            this.streifen = streifen;
        }

        String symbol() {
            return symbol;
        }

        String hintergrund() {
            return hintergrund;
        }

        String streifen() {
            return streifen;
        }
    }

    private final Label text = new Label();
    private final Label symbol = new Label();
    private Typ typ = Typ.HINWEIS;
    private static final int SCHRIFT = 12;

    MeldungBox() {
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxWidth(Double.MAX_VALUE);
        text.setStyle("-fx-font-size: 12px; -fx-text-fill: -token-text-grau;");
        text.setGraphic(symbol);
        text.setGraphicTextGap(8);
        setMaxWidth(Double.MAX_VALUE);
        setMinHeight(Region.USE_PREF_SIZE);
        getChildren().add(text);
        darstellen();
        Formularbausteine.sichtbar(this, false);
    }

    MeldungBox(Typ typ, String meldungstext) {
        this();
        zeigen(typ, meldungstext);
    }

    /** Zeigt die Meldung in diesem Typ; leerer Text blendet sie aus. */
    void zeigen(Typ neuerTyp, String meldungstext) {
        // Erfolgs- und Fehlermeldungen der ganzen App erscheinen als Overlay (Statusband); hier bleibt nichts zurück. Fehler an einem
        // Formular zeigt das Fehlerkonzept (Rand und Blase); was hier noch ankommt, ist ein Fehler der Seite.
        if ((neuerTyp == Typ.ERFOLG || neuerTyp == Typ.FEHLER) && Statusband.aktiv()) {
            if (meldungstext != null && !meldungstext.isBlank()) {
                Statusband.zeigen(neuerTyp, meldungstext);
            }
            typ = neuerTyp;
            text.setText("");
            Formularbausteine.sichtbar(this, false);
            return;
        }
        typ = neuerTyp;
        darstellen();
        text.setText(meldungstext == null ? "" : meldungstext);
        Formularbausteine.sichtbar(this, meldungstext != null && !meldungstext.isBlank());
    }

    /** Blendet die Meldung aus. */
    void leeren() {
        zeigen(typ, "");
    }

    /** Wie bei einem Label: setzt den Text (leer = unsichtbar); der Typ bleibt der zuletzt gesetzte. */
    void setText(String meldungstext) {
        zeigen(typ, meldungstext);
    }

    String getText() {
        return text.getText();
    }

    /** Wie bei einem Label: Rot ergibt FEHLER, Orange WARNUNG, alles andere (z. B. Grün) HINWEIS. */
    void setTextFill(Color farbe) {
        // Runde 10: auch die Token-Farben (-token-fehler, -token-hinweis, -konto-plus) bedeuten Fehler, Warnung und Erfolg
        Typ neu = Color.RED.equals(farbe) || Tokenfarbe.von("-token-fehler").equals(farbe) ? Typ.FEHLER
                : Color.ORANGE.equals(farbe) || Color.DARKORANGE.equals(farbe) || Tokenfarbe.von("-token-hinweis").equals(farbe) ? Typ.WARNUNG
                : Color.GREEN.equals(farbe) || Tokenfarbe.von("-konto-plus").equals(farbe) ? Typ.ERFOLG : Typ.HINWEIS;
        String aktuell = text.getText();
        typ = neu;
        darstellen();
        // Erst der Text, dann die Farbe (so setzen die Seiten ihre Meldungen): Erfolg und Fehler wandern ins Statusband.
        if (neu == Typ.ERFOLG || neu == Typ.FEHLER) {
            zeigen(neu, aktuell);
        }
    }

    /** Frühere Label-Methode; der Text bricht immer um. */
    void setWrapText(boolean umbruch) {
    }

    private void darstellen() {
        text.setStyle("-fx-font-size: " + SCHRIFT + "px; -fx-text-fill: -token-text-grau;"
                + (typ == Typ.ERFOLG ? " -fx-font-weight: bold;" : ""));
        symbol.setText(typ.symbol());
        symbol.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-text-fill: " + typ.streifen() + ";");
        setStyle("-fx-background-color: " + typ.hintergrund() + "; -fx-padding: 6 10 6 10;"
                + " -fx-border-color: transparent transparent transparent " + typ.streifen() + ";"
                + " -fx-border-width: 0 0 0 3;");
    }
}
