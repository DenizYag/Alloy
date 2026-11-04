package de.studienplaner.ui;

import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.GeplantText;

import java.util.function.Function;

/**
 * Die EINE Rückfrage der Regel "ein geplanter Versuch je Modul": Der geplante Termin würde zum Fehlversuch. Drei Wege: den alten auf Nicht
 * bestanden setzen, beide geplant lassen (zwei geplante Versuche) oder abbrechen. Überall gleich (Import, Versuch-Formular, Versuch-Dialog,
 * Klausurübersicht, Klausur-Planer). In Tests ersetzbar.
 */
final class FehlversuchFrage {

    /** Test-Haken mit nur zwei Wegen (Titel und Text; true = alten abschließen); null = der echte Dialog. */
    static Function<String[], Boolean> dialog = null;

    /** Titel und Text; null = Abbrechen. */
    static Function<String[], GeplantRegel.Wahl> dreiWege = t -> {
        int wahl = Formularbausteine.waehlen(t[0], t[1], GeplantText.ALTEN_ABSCHLIESSEN, GeplantText.BEIDE_LASSEN, GeplantText.ABBRECHEN);
        return wahl < 0 ? null : wahl == 0 ? GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN : GeplantRegel.Wahl.BEIDE_LASSEN;
    };

    private FehlversuchFrage() {
    }

    /** Die Wahl des Nutzers; null = Abbrechen (nichts ändern). */
    static GeplantRegel.Wahl fragen(String text) {
        String[] t = {GeplantText.TITEL, text};
        if (dialog != null) {
            return dialog.apply(t) ? GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN : null;
        }
        return dreiWege.apply(t);
    }
}
