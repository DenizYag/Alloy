package de.studienplaner.service;

/** Die Rückfrage "Versuch löschen" für alle Stellen der App (Klausurübersicht, Planer, Versuchsseite, Lernplan-Fenster). */
public final class VersuchLoeschenText {

    public static final String TITEL = "Versuch löschen?"; // Runde 13c: die Frage ist der Titel
    public static final String KNOPF = "Löschen";

    private VersuchLoeschenText() {
    }

    /** "Versuch löschen?"; mit Ergebnis steht darunter, was verloren geht. */
    public static DialogFrage frage(boolean mitErgebnis) {
        return DialogFrage.von(TITEL, mitErgebnis ? DialogFrage.leise("Das Ergebnis geht verloren, der Modulstatus wird neu berechnet.") : null);
    }
}
