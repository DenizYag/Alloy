package de.studienplaner.service;

/**
 * Die EINE Regel für das Verlassen mit Änderungen (rein, ohne JavaFX): Gibt es nichts zu speichern, kommt nie eine Frage. Ist
 * "Automatisch zwischenspeichern" an, wird still gespeichert, es sei denn, die Stelle fragt immer (zum Beispiel ein neuer Lernplan,
 * der noch nie zwischengespeichert wurde). Ist die Option aus, fragt die Stelle.
 */
public final class ZwischenspeicherRegel {

    /** KEINE = nichts zu tun, AUTO = still speichern und melden, FRAGEN = die Rückfrage zeigen. */
    public enum Entscheidung { KEINE, AUTO, FRAGEN }

    private ZwischenspeicherRegel() {
    }

    /**
     * @param aenderungen es gibt ungespeicherte Änderungen
     * @param optionAn    "Automatisch zwischenspeichern" ist an
     * @param immerFragen die Stelle fragt unabhängig von der Option
     */
    public static Entscheidung entscheide(boolean aenderungen, boolean optionAn, boolean immerFragen) {
        if (!aenderungen) {
            return Entscheidung.KEINE;
        }
        return optionAn && !immerFragen ? Entscheidung.AUTO : Entscheidung.FRAGEN;
    }
}
