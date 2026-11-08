package de.studienplaner.ui;

import javafx.scene.control.Tooltip;
import javafx.util.Duration;

/**
 * Die EINZIGE Stelle, die Tooltips erzeugt: Alle erscheinen nach 0,5 s und bleiben so lange stehen, dass auch längere Sätze
 * gelesen werden können. Der Tooltip eines deaktivierten Elements gehört per {@code Tooltip.install} an einen umgebenden Knoten
 * (ein deaktivierter Knoten bekommt keine Mausereignisse).
 */
final class TooltipFabrik {

    static final Duration VERZOEGERUNG = Duration.millis(500);
    static final Duration ANZEIGEDAUER = Duration.seconds(30);

    private TooltipFabrik() {
    }

    /** Wie viele Tooltips bisher erzeugt wurden (der Leistungs-Grenztest prüft, dass ein Seitenaufbau nicht Hunderte erzeugt). */
    static int erzeugt;

    static Tooltip neu() {
        Tooltip tipp = new Tooltip();
        tipp.setShowDelay(VERZOEGERUNG);
        tipp.setShowDuration(ANZEIGEDAUER);
        erzeugt++;
        return tipp;
    }

    static Tooltip neu(String text) {
        Tooltip tipp = neu();
        tipp.setText(text);
        return tipp;
    }

    /** Wie viele Tooltips mit festem Text die Ablage höchstens hält (die am längsten ungenutzten fliegen raus). */
    static final int GETEILT_MAX = 400;

    private static final java.util.Map<String, Tooltip> GETEILT = new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<String, Tooltip> aeltester) {
            return size() > GETEILT_MAX;
        }
    };

    /**
     * Ein Tooltip mit festem Text, den sich alle Knoten mit demselben Text teilen. Ein Tooltip ist in JavaFX schwer (er enthält ein eigenes
     * Fensterobjekt, rund 0,2 bis 1 ms): In Tabellenzellen und Symbolknöpfen, die bei jedem Aufbau neu entstehen, verlängerte das jeden
     * Seitenwechsel um 30 bis 120 ms. Für Tooltips, die nach dem Erzeugen NICHT mehr geändert werden (Text, Umbruch, Verzögerung); wer sie
     * ändern will, nimmt {@link #neu(String)}.
     */
    static synchronized Tooltip geteilt(String text) {
        return GETEILT.computeIfAbsent(text, TooltipFabrik::neu);
    }
}
