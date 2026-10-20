package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.paint.Color;

/**
 * Die Kennzeichnung des bearbeiteten Eintrags im Kalender, mit allen Farben und Breiten an EINER Stelle.
 * <ul>
 *   <li>Kacheln (Chips, Balken, Blöcke, Teile, Marker, Popup-Karten): 3 px Rand in der festen Farbe {@link #RAND_FARBE}
 *       (Violett, kommt sonst nirgends vor), außen, mit 1 px Weiß dazwischen, ohne Füllung. Ist der Eintrag zugleich
 *       ausgewählt: außen 2 px Blau, dazwischen 2 px Weiß, innen Violett.</li>
 *   <li>Rechte Listen (Tagesliste, Anstehend): dezent, Hintergrund {@link #LISTE_FUELLUNG}, 1 px Rand {@link #LISTE_RAND}.</li>
 * </ul>
 * Die Ränder der Kacheln sind Effekte ohne eigene Größe (kein Border, kein Padding, kein Listener auf die Größe), so
 * ändert sich nie etwas am Layout.
 */
final class BearbeitetMarkierung {

    static final String RAND_FARBE = "#AA00FF";
    static final int RAND_BREITE = 3;
    static final int ABSTAND_INNEN = 1;
    static final int AUSWAHL_ABSTAND = 2;
    static final int AUSWAHL_BREITE = 2;
    static final String AUSWAHL_FARBE = "#1976D2";

    static final String LISTE_RAND = "#F9A825";
    static final String LISTE_FUELLUNG = "#FFF8E1";

    private BearbeitetMarkierung() {
    }

    /** Stil einer Listenzelle mit dem bearbeiteten Eintrag: 1 px Rand in Gelb, hellgelber Grund (Hintergrundebenen). */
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
        knoten.setEffect(bearbeitet ? effekt(gewaehlt) : null);
    }

    private static Effect effekt(boolean gewaehlt) {
        Effect weissInnen = schatten(Color.WHITE, ABSTAND_INNEN, null);
        Effect violett = schatten(Color.web(RAND_FARBE), RAND_BREITE, weissInnen);
        if (!gewaehlt) {
            return violett;
        }
        Effect weissAussen = schatten(Color.WHITE, AUSWAHL_ABSTAND, violett);
        return schatten(Color.web(AUSWAHL_FARBE), AUSWAHL_BREITE, weissAussen);
    }

    private static DropShadow schatten(Color farbe, int breite, Effect eingang) {
        DropShadow s = new DropShadow(BlurType.ONE_PASS_BOX, farbe, breite, 1.0, 0, 0);
        s.setInput(eingang);
        return s;
    }
}
