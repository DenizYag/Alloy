package de.studienplaner.ui;

import de.studienplaner.service.ErgebnisAendernText;

import java.util.function.Function;

/**
 * Die EINE Rückfrage der Regel "Ergebnis ändern": Wer einen Eintrag mit Ergebnis ändern will, löscht dessen Ergebnis. Überall gleich
 * (Import-Vorschau, Versuch-Formular, Klausurübersicht, Klausur-Planer); "Weiter" erlaubt die Änderung, "Zeile zurücksetzen" ändert nichts.
 * In Tests ersetzbar.
 */
final class ErgebnisAendernFrage {

    /** Titel und Text; true = Weiter. */
    static Function<String[], Boolean> dialog = t -> Formularbausteine.bestaetigen(t[0], t[1], ErgebnisAendernText.WEITER,
            ErgebnisAendernText.ZEILE_ZURUECKSETZEN);

    private ErgebnisAendernFrage() {
    }

    /** @param ergebnis "Bestanden, 2,0" (siehe {@link ErgebnisAendernText#ergebnis}) @return true = Weiter */
    static boolean fragen(String ergebnis) {
        return dialog.apply(new String[] {ErgebnisAendernText.TITEL, ErgebnisAendernText.frage(ergebnis)});
    }
}
