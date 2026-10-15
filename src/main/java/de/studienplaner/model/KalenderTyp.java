package de.studienplaner.model;

/** Grobe Gruppe eines Kalendereintrags; bestimmt, welche Felder gebraucht werden. */
public enum KalenderTyp {
    FESTER_TERMIN("Fester Termin"),
    WOECHENTLICHE_AUFGABE("Wöchentliche Aufgabe"),
    EINMALIGE_FRIST("Einmalige Frist");

    private final String anzeigename;

    KalenderTyp(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
