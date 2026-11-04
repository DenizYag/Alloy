package de.studienplaner.ui;

import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.KlausurTerminText;

import java.util.function.Function;

/**
 * Die EINE Warnung beim Übernehmen des Klausur-Termin-Imports: die Liste aller Einträge, die überschrieben, ersetzt oder auf Nicht bestanden
 * gesetzt werden (Fehlversuche inklusive). "Weiter" übernimmt, "Nochmal bearbeiten" ändert nichts. In Tests ersetzbar.
 */
final class UebernehmenFrage {

    /** Test-Haken (Titel, Text, Weiter, Nochmal; true = Weiter, bei einem fallenden Termin: alten abschließen); null = der echte Dialog. */
    static Function<String[], Boolean> dialog = null;

    private UebernehmenFrage() {
    }

    /**
     * @param mitFehlversuch die Liste enthält einen geplanten Termin, der durchfallen würde: dann drei Wege (alten abschließen, beide geplant
     *                       lassen, abbrechen), sonst Weiter oder Nochmal bearbeiten
     * @return die Wahl; null = Nochmal bearbeiten (nichts übernehmen)
     */
    static GeplantRegel.Wahl fragen(java.util.List<String> liste, boolean mitFehlversuch) {
        String titel = KlausurTerminText.UEBERSCHREIBEN_TITEL;
        String text = KlausurTerminText.ueberschreibung(liste);
        if (dialog != null) {
            return dialog.apply(new String[] {titel, text, KlausurTerminText.UEBERSCHREIBEN_WEITER, KlausurTerminText.UEBERSCHREIBEN_NOCHMAL})
                    ? GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN : null;
        }
        if (mitFehlversuch) {
            return FehlversuchFrage.dreiWege.apply(new String[] {titel, text});
        }
        return Formularbausteine.bestaetigen(titel, text, KlausurTerminText.UEBERSCHREIBEN_WEITER, KlausurTerminText.UEBERSCHREIBEN_NOCHMAL)
                ? GeplantRegel.Wahl.ALTEN_ABSCHLIESSEN : null;
    }
}
