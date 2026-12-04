package de.studienplaner.service;

/** Die Rückfrage "Versuch löschen" für alle Stellen der App (Klausurübersicht, Planer, Versuchsseite, Lernplan-Fenster). */
public final class VersuchLoeschenText {

    public static final String TITEL = Sprache.t("Versuch löschen?", "Delete attempt?"); // Runde 13c: die Frage ist der Titel
    public static final String KNOPF = Sprache.t("Löschen", "Delete");

    private VersuchLoeschenText() {
    }

    /** "Versuch löschen?"; mit Ergebnis steht darunter, was verloren geht. */
    public static DialogFrage frage(boolean mitErgebnis) {
        return DialogFrage.von(TITEL, mitErgebnis ? DialogFrage.leise(Sprache.t("Das Ergebnis geht verloren, der Modulstatus wird neu berechnet.",
                "The result is lost and the module status is recalculated.")) : null);
    }
}
