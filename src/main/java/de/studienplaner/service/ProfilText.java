package de.studienplaner.service;

/** Texte rund um Studienbeginn und Studienverlauf im Profil (Texte mit Zahlen sind Methoden). */
public final class ProfilText {

    private ProfilText() {
    }

    public static final String BEGINN_PLATZHALTER = "Wähle deinen Studienbeginn";
    public static final String AELTERE_ANZEIGEN = "Ältere anzeigen";

    /** Neutraler Hinweis, kein Warnzeichen: "Regelstudienzeit überschritten (Semester 7 von 6)". */
    public static String regelstudienzeitUeberschritten(int fachsemester, int regelstudienzeit) {
        return "Regelstudienzeit überschritten (Semester " + fachsemester + " von " + regelstudienzeit + ")";
    }
}
