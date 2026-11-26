package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.paint.Color;

/**
 * Die Kennzeichnung des bearbeiteten Eintrags im Kalender, mit allen Farben und Maßen an EINER Stelle.
 * Zusätzlich gibt es den Fokus-Effekt: Alle anderen Kacheln im Raster sind auf 60 % abgeblendet, solange ein Eintrag
 * bearbeitet wird (Listen und Tabellen nicht).
 * <ul>
 *   <li>Kacheln (Chips, Balken, Blöcke, Teile, Marker, Popup-Karten): bei jedem Eintrag gleich, unabhängig von seiner
 *       Farbe: 3 px Rand in der festen Farbe {@link #RAND_FARBE}, außen (mit 2 px Weiß dazwischen), dazu ein weicher
 *       Schein in derselben Farbe (Deckkraft {@link #SCHEIN_DECKKRAFT}, Radius {@link #SCHEIN_RADIUS}, ohne Versatz).
 *       Keine Füllung, die Farbe des Eintrags bleibt unverändert. Ist der Eintrag zugleich ausgewählt: außen 2 px Blau,
 *       dazwischen 2 px Weiß, innen Violett; alle Ringe sind vollständig sichtbar (ohne Schein, damit sie sich nicht
 *       überlagern).</li>
 *   <li>Rechte Listen (Tagesliste, Anstehend): dezent, Hintergrund {@link #LISTE_FUELLUNG}, 1 px Rand {@link #LISTE_RAND}.</li>
 * </ul>
 * Die Kennzeichnung der Kacheln sind Effekte ohne eigene Größe (kein Border, kein Padding, kein Listener auf die Größe),
 * so ändert sich nie etwas am Layout. Damit Nachbarkacheln den Rand nicht überdecken, wird die gekennzeichnete Kachel
 * über die Anzeigereihenfolge ({@code viewOrder}) nach vorn gezeichnet; die Reihenfolge der Kinder bleibt unberührt.
 * <p>
 * Farbwahl: {@link #RAND_FARBE} ist ein sehr dunkles Indigo (#311B92), das als Füllfarbe nirgends vorkommt (das gedämpfte
 * Violett #7E57C2 gehört bereits der Art "Sonstiger Termin"). Runde 10: Indigo liegt innen an der hellen Kachel,
 * außen ein weißer Ring, der auf dem dunklen Grund deutlich ist; der Test BearbeitetMarkierungTest prüft die
 * Kontraste zu allen Eintragsfarben.
 */
final class BearbeitetMarkierung {

    static final String RAND_FARBE = "#311B92";
    static final int RAND_BREITE = 3;
    static final int ABSTAND_INNEN = 2;
    /** Deckkraft der anderen Kacheln, solange ein Eintrag bearbeitet wird. */
    static final double ABGEBLENDET = 0.6;
    static final double SCHEIN_DECKKRAFT = 0.5;
    static final double SCHEIN_RADIUS = 8;
    static final int AUSWAHL_ABSTAND = 2;
    static final int AUSWAHL_BREITE = 2;
    static final String AUSWAHL_FARBE = "#1976D2";

    static final String LISTE_RAND = "#F9A825";
    /** Dunkler Bernstein-Grund (Token), damit die helle Zeilenschrift lesbar bleibt (ListenFarbenTest). */
    static final String LISTE_FUELLUNG = "-gruppe-frueher-grund";

    private BearbeitetMarkierung() {
    }

    /** Stil einer Listenzelle mit dem bearbeiteten Eintrag: 1 px Rand in Gelb, dunkler Bernstein-Grund (Hintergrundebenen). */
    static String listenStil() {
        return "-fx-background-color: " + LISTE_RAND + ", " + LISTE_FUELLUNG + "; -fx-background-insets: 0, 1;";
    }

    /**
     * Setzt oder entfernt die Kennzeichnung an einer Kachel.
     *
     * @param bearbeitet die Kachel gehört zum bearbeiteten Eintrag
     * @param gewaehlt   das Vorkommen ist zugleich ausgewählt (dann liegt der blaue Rand außen)
     */
    static void anwenden(Node knoten, boolean bearbeitet, boolean gewaehlt) {
        anwenden(knoten, bearbeitet, gewaehlt, false);
    }

    /**
     * Wie oben; {@code abgeblendet} zeichnet die Kachel auf {@link #ABGEBLENDET} ihrer Deckkraft (Fokus-Effekt: Solange
     * ein Eintrag bearbeitet wird, sind alle anderen Kacheln im Raster blasser). Die ursprüngliche Deckkraft der Kachel
     * (z. B. bei erledigten Klausuren) merkt sich der Knoten und stellt sie beim Ende wieder her.
     */
    static void anwenden(Node knoten, boolean bearbeitet, boolean gewaehlt, boolean abgeblendet) {
        knoten.setEffect(bearbeitet ? effekt(gewaehlt) : null);
        // Nach vorn zeichnen, ohne die Reihenfolge der Kinder (und damit das Layout) zu ändern.
        knoten.setViewOrder(bearbeitet ? -1 : 0);
        // Größere Kacheln (Blöcke, Balken, Aufgaben-Teile) tragen zusätzlich das ✎-Abzeichen als Formhinweis.
        BearbeitetAbzeichen.setzen(knoten, bearbeitet);
        Object basis = knoten.getProperties().get(BASIS_DECKKRAFT);
        if (abgeblendet) {
            if (basis == null) {
                basis = knoten.getOpacity();
                knoten.getProperties().put(BASIS_DECKKRAFT, basis);
            }
            knoten.setOpacity((Double) basis * ABGEBLENDET);
        } else if (basis != null) {
            knoten.setOpacity((Double) basis);
            knoten.getProperties().remove(BASIS_DECKKRAFT);
        }
    }

    private static final String BASIS_DECKKRAFT = "basisDeckkraft";

    static Effect effekt(boolean gewaehlt) {
        // Runde 10 (Teil 9): auf dunklem Grund liegt Indigo innen (trennt von der hellen Kachel), Weiß außen (deutlich auf dunkel).
        Effect violett = ring(Color.web(RAND_FARBE), RAND_BREITE, null);
        Effect weiss = ring(Color.WHITE, gewaehlt ? AUSWAHL_ABSTAND : ABSTAND_INNEN, violett);
        if (!gewaehlt) {
            // Dazu ein weicher heller Schein (der Rand liegt als Eingang darüber).
            DropShadow schein = new DropShadow(BlurType.GAUSSIAN, Color.web("#FFFFFF", SCHEIN_DECKKRAFT), SCHEIN_RADIUS, 0.0, 0, 0);
            schein.setInput(weiss);
            return schein;
        }
        return ring(Color.web(AUSWAHL_FARBE), AUSWAHL_BREITE, weiss);
    }

    /** Ein voller Ring (ohne Weichzeichnen) der gegebenen Breite um das Ergebnis des Eingangs. */
    private static DropShadow ring(Color farbe, int breite, Effect eingang) {
        DropShadow s = new DropShadow(BlurType.ONE_PASS_BOX, farbe, breite, 1.0, 0, 0);
        s.setInput(eingang);
        return s;
    }
}
