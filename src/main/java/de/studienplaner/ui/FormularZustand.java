package de.studienplaner.ui;

/**
 * Der Ausgangszustand eines Formulars für die Frage "Änderungen speichern?" (reine Logik, getestet). Das Formular merkt sich
 * seine Eingaben als Text, und zwar ERST wenn es vollständig geladen ist ({@link #merken}); danach heißt "geändert", dass der
 * aktuelle Text davon abweicht. Vor dem ersten Merken gilt nichts als geändert: Ein Formular, das nach dem Laden noch Felder
 * setzt (Listener, Vorbelegung), meldet so nicht sofort "geändert".
 */
final class FormularZustand {

    private String basis;

    /** Der Ausgangszustand: aufrufen, wenn das Laden (neu, bearbeiten, zurücksetzen) ganz fertig ist. */
    void merken(String aktuell) {
        basis = aktuell;
    }

    /** Weicht der aktuelle Stand vom Ausgangszustand ab? */
    boolean geaendert(String aktuell) {
        return basis != null && !basis.equals(aktuell);
    }
}
