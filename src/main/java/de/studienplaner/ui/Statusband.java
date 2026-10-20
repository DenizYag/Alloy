package de.studienplaner.ui;

import javafx.animation.PauseTransition;
import javafx.util.Duration;

/**
 * Das Meldungsband in der Statusleiste unten (volle Breite, etwa 32 px hoch, 13 px Schrift). Erfolgsmeldungen der
 * ganzen App (Speichern, Löschen, Einplanen, Aktualisieren) und Fehler aus der Tabellenbearbeitung erscheinen hier.
 * ERFOLG und HINWEIS blenden nach etwa 6 Sekunden aus; FEHLER und WARNUNG bleiben stehen, bis etwas anderes passiert.
 */
final class Statusband {

    private static final Duration ANZEIGEDAUER = Duration.seconds(6);

    private static MeldungBox band;
    private static PauseTransition ausblenden;

    private Statusband() {
    }

    /** Wird einmal von StudienplanerFx aufgerufen. */
    static void installieren(MeldungBox meldungsband) {
        band = meldungsband;
        band.schriftgroesse(13);
    }

    /** Gibt es ein Band? (Ohne Band, etwa in Tests, bleiben die Meldungen an ihrem Ort.) */
    static boolean aktiv() {
        return band != null;
    }

    static boolean istBand(MeldungBox box) {
        return box == band;
    }

    /** Zeigt eine Meldung im Band. ERFOLG und HINWEIS verschwinden nach etwa 6 Sekunden von selbst. */
    static void zeigen(MeldungBox.Typ typ, String text) {
        if (band == null) {
            return;
        }
        if (ausblenden != null) {
            ausblenden.stop();
        }
        band.zeigen(typ, text);
        if (text != null && !text.isBlank() && (typ == MeldungBox.Typ.ERFOLG || typ == MeldungBox.Typ.HINWEIS)) {
            ausblenden = new PauseTransition(ANZEIGEDAUER);
            ausblenden.setOnFinished(event -> {
                if (text.equals(band.getText())) {
                    band.leeren();
                }
            });
            ausblenden.play();
        }
    }
}
