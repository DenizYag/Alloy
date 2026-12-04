package de.studienplaner.service;

/** Texte rund um Studienbeginn und Studienverlauf im Profil (Texte mit Zahlen sind Methoden). */
public final class ProfilText {

    // Runde 9: Profil ohne Studium
    public static final String STUDIUM_FEHLT = Sprache.t("Studium noch nicht angelegt", "Studies not set up yet");
    /** Runde 10 (4.3): unter dem Link zu den Stammdaten. */
    public static final String STAMMDATEN_ERKLAERUNG = Sprache.t("Angaben zu Person, Studium, Arbeit, Finanzen und Körper. Die App rechnet damit Netto, "
            + "Steuern, Prognosen und Ziele.",
            "Details about you, your studies, work, finances and body. The app uses them to calculate net pay, "
            + "taxes, forecasts and goals.");
    public static final String BILD_AENDERN = Sprache.t("Profilbild ändern", "Change profile picture");
    public static final String STUDIUM_FEHLT_SATZ = Sprache.t("Lege dein Studium in den Stammdaten an (Gesamt-{LP}, Regelstudienzeit). Dann gibt es hier"
            + " Module, Klausuren und Lernpläne.",
            "Set up your studies in your personal details (total {LP}, standard period of study). Then you get"
            + " modules, exams and study plans here.");
    public static final String STUDIUM_ANLEGEN = Sprache.t("Studium anlegen ›", "Set up studies ›");
    /** Runde 10 (Prüfung 26.11.): Pflichtfelder in Stammdaten (Blase am Feld). */
    public static final String PFLICHT_NAME = Sprache.t("Gib deinen Namen ein.", "Enter your name.");
    public static final String PFLICHT_STUDIENGANG = Sprache.t("Wie heißt dein Studiengang?", "What is your degree program called?");
    public static final String PFLICHT_REGELSTUDIENZEIT = Sprache.t("Trag die Regelstudienzeit in Semestern ein.",
            "Enter the standard period of study in semesters.");

    public static String pflichtGesamt() {
        return Leistungseinheit.text(Sprache.t("Trag die Gesamt-{LP} deines Studiums ein.", "Enter the total {LP} of your studies."));
    }

    private ProfilText() {
    }

    public static final String BEGINN_PLATZHALTER = Sprache.t("Wähle deinen Studienbeginn", "Choose your start of studies");
    public static final String AELTERE_ANZEIGEN = Sprache.t("Ältere anzeigen", "Show older");
    public static final String SEMESTER_PLATZHALTER = Sprache.t("Wähle dein aktuelles Semester", "Choose your current semester");
    public static final String WEITERE_ANZEIGEN = Sprache.t("Weitere anzeigen", "Show more");

    public static final String HOCHSCHULE = Sprache.t("Hochschule", "University");
    public static final String STUDIENBEGINN = Sprache.t("Studienbeginn", "Start of studies");
    public static final String ANGERECHNETE_FACHSEMESTER = Sprache.t("Angerechnete Fachsemester", "Credited subject semesters");
    public static final String WUNSCHNOTE = Sprache.t("Wunsch-Abschlussnote", "Target final grade");
    public static final String WUNSCHNOTE_PLATZHALTER = Sprache.t("Wähle deine Wunschnote", "Choose your target grade");
    public static final String HOCHSCHULE_ERKLAERUNG = Sprache.t("Freiwillig. Steht nur in deinem Profil.", "Optional. Only appears in your profile.");
    public static final String BEGINN_ERKLAERUNG = Sprache.t(
            "Freiwillig. Mit dem Studienbeginn rechnet das Programm dein aktuelles Fachsemester selbst aus.",
            "Optional. From the start of studies the app works out your current subject semester itself.");
    public static final String ANGERECHNET_ERKLAERUNG = Sprache.t(
            "Freiwillig. Fachsemester, die dir von früher angerechnet wurden. Sie zählen zum Fachsemester dazu.",
            "Optional. Subject semesters credited from earlier. They count towards your subject semester.");
    public static final String WUNSCHNOTE_ERKLAERUNG = Sprache.t(
            "Freiwillig. Deine Wunschnote für den Abschluss. Die Prognose nimmt sie als Startwert für die Zielnote.",
            "Optional. Your target grade for graduation. The forecast uses it as the starting value for the target grade.");

    // ---------- Begrüßung und Initialen-Kreis ----------

    public static final String AVATAR_FARBE = Sprache.t("Farbe des Kreises", "Circle color");
    public static final String AVATAR_STANDARD = Sprache.t("Standardgrau", "Default gray");
    private static final String[] AVATAR_NAMEN = Sprache.englisch()
            ? new String[] {"Blue-gray", "Rosewood", "Sand", "Lilac", "Teal", "Slate"}
            : new String[] {"Blaugrau", "Rosenholz", "Sand", "Flieder", "Petrol", "Schiefer"};

    /** Name der Farbe für den Tooltip; null (oder außerhalb) ist das Standardgrau. */
    public static String avatarFarbName(Integer farbe) {
        return farbe == null || farbe < 0 || farbe >= AVATAR_NAMEN.length ? AVATAR_STANDARD : AVATAR_NAMEN[farbe];
    }

    /** Der Name im Profilformular ist Pflicht (Meldung des Dienstes, falls das Formular umgangen wird). */
    public static final String NAME_PFLICHT = Sprache.t("Bitte gib deinen Namen ein.", "Please enter your name.");
    /** Die grüne Meldung nach dem Speichern des Profilformulars (beim Zwischenspeichern ersetzt sie "Automatisch zwischengespeichert"). */
    public static final String GESPEICHERT = Sprache.t("Profil gespeichert", "Profile saved");
    /** P6: die Meldung nach dem Speichern der Bereiche auf der Profilseite. */
    public static final String BEREICHE_GESPEICHERT = Sprache.t("Bereiche gespeichert.", "Areas saved.");

    /** "Hallo, Anna"; ohne Namen nur "Hallo". */
    public static String hallo(String name) {
        String gruss = Sprache.t("Hallo", "Hello");
        return name == null || name.isBlank() ? gruss : gruss + ", " + name.strip();
    }

    /** "Studium seit WiSe 24/25"; ohne lesbaren Studienbeginn leer (die Zeile entfällt). */
    public static String studiumSeit(String studienbeginn) {
        var halbjahr = Studienverlauf.beginn(studienbeginn);
        return halbjahr == null ? "" : Sprache.t("Studium seit ", "Studying since ") + SemesterName.halbjahr(halbjahr);
    }

    // ---------- "Aktuelles Semester ändern" bei gesetztem Studienbeginn ----------

    public static final String BEGINN_ZURUECK_TITEL = Sprache.t("Aktuelles Semester ändern?", "Change current semester?"); // Runde 13c: die Frage ist der Titel
    public static final String BEGINN_ZURUECK_FRAGE = Sprache.t("Dein Studienbeginn wird im Profil zurückgesetzt.", "Your start of studies will be reset in the profile.");
    public static final String BEGINN_ZURUECK_WEITER = Sprache.t("Weiter", "Continue");
    public static final String BEGINN_ZURUECK_ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    /** Die graue Zeile, die das berechnete Fachsemester zeigt: "Aktuelles Fachsemester: 5". */
    public static String aktuellesFachsemester(int fachsemester) {
        return Sprache.t("Aktuelles Fachsemester: ", "Current subject semester: ") + fachsemester;
    }

    /** P2: "Ein neues Semester hat begonnen. Aktuelles Semester auf 4 erhöhen?" (Profil ohne Studienbeginn). */
    public static String neuesSemester(int vorschlag) {
        return Sprache.englisch() ? "A new semester has started. Raise the current semester to " + vorschlag + "?"
                : "Ein neues Semester hat begonnen. Aktuelles Semester auf " + vorschlag + " erhöhen?";
    }

    /** Neutraler Hinweis, kein Warnzeichen: "Regelstudienzeit überschritten (Semester 7 von 6)". */
    public static String regelstudienzeitUeberschritten(int fachsemester, int regelstudienzeit) {
        return Sprache.englisch() ? "Standard period of study exceeded (semester " + fachsemester + " of " + regelstudienzeit + ")"
                : "Regelstudienzeit überschritten (Semester " + fachsemester + " von " + regelstudienzeit + ")";
    }
}
