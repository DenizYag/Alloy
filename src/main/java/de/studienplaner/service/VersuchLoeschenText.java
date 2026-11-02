package de.studienplaner.service;

/** Die Rückfrage "Versuch löschen" für alle Stellen der App (Klausurübersicht, Planer, Versuchsseite, Lernplan-Fenster). */
public final class VersuchLoeschenText {

    public static final String TITEL = "Versuch löschen";
    public static final String KNOPF = "Löschen";

    private VersuchLoeschenText() {
    }

    /** "Versuch wirklich löschen?"; mit Ergebnis steht dahinter, was verloren geht. */
    public static String frage(boolean mitErgebnis) {
        return "Versuch wirklich löschen?" + (mitErgebnis ? " Das Ergebnis geht verloren. Der Status des Moduls wird neu berechnet." : "");
    }
}
