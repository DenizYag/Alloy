package de.studienplaner.service;

/** Texte rund um Studienbeginn und Studienverlauf im Profil (Texte mit Zahlen sind Methoden). */
public final class ProfilText {

    // Runde 9: Profil ohne Studium
    public static final String STUDIUM_FEHLT = "Studium noch nicht angelegt";
    /** Runde 10 (4.3): unter dem Link zu den Stammdaten. */
    public static final String STAMMDATEN_ERKLAERUNG = "Angaben zu Person, Studium, Arbeit, Finanzen und Körper. Die App rechnet damit Netto, "
            + "Steuern, Prognosen und Ziele.";
    public static final String BILD_AENDERN = "Profilbild ändern";
    public static final String STUDIUM_FEHLT_SATZ = "Lege dein Studium in den Stammdaten an (Gesamt-{LP}, Regelstudienzeit). Dann gibt es hier"
            + " Module, Klausuren und Lernpläne.";
    public static final String STUDIUM_ANLEGEN = "Studium anlegen ›";
    /** Runde 10 (Prüfung 26.11.): Pflichtfelder in Stammdaten (Blase am Feld). */
    public static final String PFLICHT_NAME = "Gib deinen Namen ein.";
    public static final String PFLICHT_STUDIENGANG = "Wie heißt dein Studiengang?";
    public static final String PFLICHT_REGELSTUDIENZEIT = "Trag die Regelstudienzeit in Semestern ein.";

    public static String pflichtGesamt() {
        return Leistungseinheit.text("Trag die Gesamt-{LP} deines Studiums ein.");
    }

    private ProfilText() {
    }

    public static final String BEGINN_PLATZHALTER = "Wähle deinen Studienbeginn";
    public static final String AELTERE_ANZEIGEN = "Ältere anzeigen";
    public static final String SEMESTER_PLATZHALTER = "Wähle dein aktuelles Semester";
    public static final String WEITERE_ANZEIGEN = "Weitere anzeigen";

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

    // ---------- Begrüßung und Initialen-Kreis ----------

    public static final String AVATAR_FARBE = "Farbe des Kreises";
    public static final String AVATAR_STANDARD = "Standardgrau";
    private static final String[] AVATAR_NAMEN = {"Blaugrau", "Rosenholz", "Sand", "Flieder", "Petrol", "Schiefer"};

    /** Name der Farbe für den Tooltip; null (oder außerhalb) ist das Standardgrau. */
    public static String avatarFarbName(Integer farbe) {
        return farbe == null || farbe < 0 || farbe >= AVATAR_NAMEN.length ? AVATAR_STANDARD : AVATAR_NAMEN[farbe];
    }

    /** Der Name im Profilformular ist Pflicht (Meldung des Dienstes, falls das Formular umgangen wird). */
    public static final String NAME_PFLICHT = "Bitte gib deinen Namen ein.";
    /** Die grüne Meldung nach dem Speichern des Profilformulars (beim Zwischenspeichern ersetzt sie "Automatisch zwischengespeichert"). */
    public static final String GESPEICHERT = "Profil gespeichert";
    /** P6: die Meldung nach dem Speichern der Bereiche auf der Profilseite. */
    public static final String BEREICHE_GESPEICHERT = "Bereiche gespeichert.";

    /** "Hallo, Anna"; ohne Namen nur "Hallo". */
    public static String hallo(String name) {
        return name == null || name.isBlank() ? "Hallo" : "Hallo, " + name.strip();
    }

    /** "Studium seit WiSe 24/25"; ohne lesbaren Studienbeginn leer (die Zeile entfällt). */
    public static String studiumSeit(String studienbeginn) {
        var halbjahr = Studienverlauf.beginn(studienbeginn);
        return halbjahr == null ? "" : "Studium seit " + SemesterName.halbjahr(halbjahr);
    }

    // ---------- "Aktuelles Semester ändern" bei gesetztem Studienbeginn ----------

    public static final String BEGINN_ZURUECK_TITEL = "Aktuelles Semester ändern?"; // Runde 13c: die Frage ist der Titel
    public static final String BEGINN_ZURUECK_FRAGE = "Dein Studienbeginn wird im Profil zurückgesetzt.";
    public static final String BEGINN_ZURUECK_WEITER = "Weiter";
    public static final String BEGINN_ZURUECK_ABBRECHEN = "Abbrechen";

    /** Die graue Zeile, die das berechnete Fachsemester zeigt: "Aktuelles Fachsemester: 5". */
    public static String aktuellesFachsemester(int fachsemester) {
        return "Aktuelles Fachsemester: " + fachsemester;
    }

    /** P2: "Ein neues Semester hat begonnen. Aktuelles Semester auf 4 erhöhen?" (Profil ohne Studienbeginn). */
    public static String neuesSemester(int vorschlag) {
        return "Ein neues Semester hat begonnen. Aktuelles Semester auf " + vorschlag + " erhöhen?";
    }

    /** Neutraler Hinweis, kein Warnzeichen: "Regelstudienzeit überschritten (Semester 7 von 6)". */
    public static String regelstudienzeitUeberschritten(int fachsemester, int regelstudienzeit) {
        return "Regelstudienzeit überschritten (Semester " + fachsemester + " von " + regelstudienzeit + ")";
    }
}
