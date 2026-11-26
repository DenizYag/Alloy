package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.util.Duration;

/**
 * Das Symbol zur Art eines Kalendereintrags, überall links vom Titel: in Tages-, Wochen- und Monatsansicht (Chips,
 * Balken, Blöcke, Aufgaben-Teile), in Tagesliste, "Anstehend", der Info-Box "Heute", den Popups und der Einträge-Tabelle.
 * Die Symbole sind Linien-Icons im Stil der Menü-Icons (24er Raster, abgerundete Linien). Größe 12 bis 14 px, in
 * schmalen Chips 11 px; die Farbe ist die der Schrift (auf farbigen Kacheln weiß, in Listen dunkel). Der Tooltip nennt
 * die Art. Das Symbol hat feste Größe: Bei Platzmangel kürzt sich der Titel mit "…", nicht das Symbol.
 * <ul>
 *   <li>Arbeit: Aktentasche · Vorlesung: aufgeschlagenes Buch · Übung: Tafel (Hörsaal) · Sonstiger Termin: Pin</li>
 *   <li>Übungsblatt: Klemmbrett · Online-Test: Globus · Folien: Checkliste</li>
 *   <li>Hausarbeit, Präsentation, Sonstige Frist (Fristen): Flagge</li>
 *   <li>Klausur: Dokument mit Stift</li>
 * </ul>
 */
final class KalenderSymbole {

    /** Größen in Pixeln: Standard, Chips im Monat (schmal). */
    static final double GROESSE = 13;
    static final double GROESSE_CHIP = 11;

    private KalenderSymbole() {
    }

    /** Der Pfad des Linien-Icons (24 x 24) zu einer Art. */
    static String pfad(KalenderArt art) {
        return switch (art) {
            case ARBEIT -> "M3 8h18v12H3z M9 8V5h6v3 M3 13h18";
            // Vorlesung: aufgeschlagenes Buch (breit, damit es nicht mit dem hohen Klemmbrett des Übungsblatts verwechselt wird)
            case VORLESUNG -> "M12 6.5C9.5 5 6 4.7 3 5.5v12c3-.8 6.5-.5 9 1 2.5-1.5 6-1.8 9-1v-12c-3-.8-6.5-.5-9 1z M12 6.5v12";
            case UEBUNG -> "M3 4h18v11H3z M12 15v6 M8 21h8";
            // Sport: Hantel
            case SPORT -> "M2 10v4 M5 7v10 M19 7v10 M22 10v4 M5 12h14";
            case SONSTIGES_TERMIN -> "M12 21s-6-6.2-6-11a6 6 0 0 1 12 0c0 4.8-6 11-6 11z M12 7.5a2.5 2.5 0 1 0 0.01 0z";
            // Lerneinheit: geschlossenes Buch mit Rücken und Zeile (Buch statt Klemmbrett; Vorlesung ist das aufgeschlagene Buch)
            case LERNEINHEIT -> "M6 3h13v18H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M9 3v18 M12 8h4";
            // Übungsblatt: Klemmbrett mit drei Zeilen (eigene Silhouette, nicht mit Klausur, Vorlesung oder Aufgabe zu verwechseln)
            case UEBUNGSBLATT -> "M6 5h12v16H6z M9 3h6v4H9z M9 11h6 M9 14.5h6 M9 18h4";
            // Online-Test: Globus (Kreis mit Äquator und zwei Meridianen), das einzige runde Art-Symbol; kein Rechteck wie Tafel,
            // Klemmbrett oder Checkliste
            case ONLINE_TEST -> "M12 3a9 9 0 1 0 0.01 0z M3 12h18 M12 3c-3.5 3-3.5 15 0 18 M12 3c3.5 3 3.5 15 0 18";
            // Folien (Aufgabe): Checkliste
            case FOLIEN -> "M4 6.5l1.8 1.8L9 5 M4 13.5l1.8 1.8L9 12 M12 7h8 M12 14h8 M4 20h5";
            case HAUSARBEIT, PRAESENTATION, SONSTIGE_FRIST -> "M5 21V4 M5 4h12l-2.5 4 2.5 4H5";
            // Lehrveranstaltung (Import): Gebäude mit Tür; Moodle-Frist (Import): Sanduhr
            case LEHRVERANSTALTUNG -> "M4 20V9l8-5 8 5v11z M9.5 20v-6h5v6";
            case MOODLE_FRIST -> "M6 3h12 M6 21h12 M7 3v4l5 5-5 5v4 M17 3v4l-5 5 5 5v4";
            case KLAUSUR -> "M6 2h9l5 5v5 M14 2v6h6 M6 2v20h6 M9 12h6 M14 21l1-3 6-6 2 2-6 6z";
        };
    }

    /** Der Name der Art (Tooltip am Symbol). */
    static String name(KalenderArt art) {
        return art.getAnzeigename();
    }

    /** Das Symbol in Standardgröße. */
    static Node symbol(KalenderArt art, String farbe) {
        return symbol(art, farbe, GROESSE);
    }

    /**
     * Das Symbol als Knoten fester Größe (Kantenlänge {@code groesse}), mit Tooltip. {@code farbe} ist die Schriftfarbe des
     * Eintrags ("white" oder ein Hex-Wert).
     */
    static Node symbol(KalenderArt art, String farbe, double groesse) {
        SVGPath pfad = new SVGPath();
        pfad.setContent(pfad(art));
        pfad.setFill(Color.TRANSPARENT);
        pfad.setStroke(Tokenfarbe.farbe(farbe));
        pfad.setStrokeWidth(1.8);
        pfad.setStrokeLineCap(StrokeLineCap.ROUND);
        pfad.setStrokeLineJoin(StrokeLineJoin.ROUND);
        // Das Raster ist 24 px groß; die Gruppe misst die skalierte Form, das StackPane zentriert sie.
        double massstab = groesse / 24.0;
        pfad.setScaleX(massstab);
        pfad.setScaleY(massstab);
        Group gruppe = new Group(pfad);
        StackPane feld = new StackPane(gruppe);
        feld.setMinSize(groesse, groesse);
        feld.setPrefSize(groesse, groesse);
        feld.setMaxSize(groesse, groesse);
        Tooltip tipp = TooltipFabrik.geteilt(name(art));
        Tooltip.install(feld, tipp);
        return feld;
    }
}
