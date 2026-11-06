package de.studienplaner.service;

/** Texte rund um Studienbeginn und Studienverlauf im Profil (Texte mit Zahlen sind Methoden). */
public final class ProfilText {

    private ProfilText() {
    }

    public static final String BEGINN_PLATZHALTER = "Wähle deinen Studienbeginn";
    public static final String AELTERE_ANZEIGEN = "Ältere anzeigen";

    public static final String HOCHSCHULE = "Hochschule";
    public static final String STUDIENBEGINN = "Studienbeginn";
    public static final String ANGERECHNETE_FACHSEMESTER = "Angerechnete Fachsemester";
    public static final String WUNSCHNOTE = "Wunsch-Abschlussnote";
    public static final String WUNSCHNOTE_PLATZHALTER = "Wähle deine Wunschnote";
    public static final String HOCHSCHULE_ERKLAERUNG = "Freiwillig. Steht nur in deinem Profil.";
    public static final String BEGINN_ERKLAERUNG =
            "Freiwillig. Mit dem Studienbeginn rechnet das Programm dein aktuelles Fachsemester selbst aus.";
    public static final String ANGERECHNET_ERKLAERUNG =
            "Freiwillig. Fachsemester, die dir von früher angerechnet wurden. Sie zählen zum Fachsemester dazu.";
    public static final String WUNSCHNOTE_ERKLAERUNG =
            "Freiwillig. Deine Wunschnote für den Abschluss. Die Prognose nimmt sie als Startwert für die Zielnote.";

    /** Die graue Zeile, die das berechnete Fachsemester zeigt: "Aktuelles Fachsemester: 5". */
    public static String aktuellesFachsemester(int fachsemester) {
        return "Aktuelles Fachsemester: " + fachsemester;
    }

    /** Neutraler Hinweis, kein Warnzeichen: "Regelstudienzeit überschritten (Semester 7 von 6)". */
    public static String regelstudienzeitUeberschritten(int fachsemester, int regelstudienzeit) {
        return "Regelstudienzeit überschritten (Semester " + fachsemester + " von " + regelstudienzeit + ")";
    }
}
