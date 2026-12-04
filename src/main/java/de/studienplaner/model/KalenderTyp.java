package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/** Grobe Gruppe eines Kalendereintrags; bestimmt, welche Felder gebraucht werden. */
public enum KalenderTyp {
    FESTER_TERMIN(Sprache.t("Fester Termin", "Fixed event")),
    WOECHENTLICHE_AUFGABE(Sprache.t("Wöchentliche Aufgabe", "Weekly task")),
    EINMALIGE_FRIST(Sprache.t("Einmalige Frist", "One-time deadline"));

    private final String anzeigename;

    KalenderTyp(String anzeigename) {
        this.anzeigename = anzeigename;
    }

    public String getAnzeigename() {
        return anzeigename;
    }
}
