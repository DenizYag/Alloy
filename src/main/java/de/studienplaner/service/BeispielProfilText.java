package de.studienplaner.service;

/** Alle Texte des Abschnitts "Beispielprofil" in den Optionen (Texte mit Zahlen sind Methoden). */
public final class BeispielProfilText {

    private BeispielProfilText() {
    }

    public static final String GRUPPE = Sprache.t("Beispielprofil", "Sample profile");
    public static final String TITEL = Sprache.t("Beispielprofil mit erfundenen Daten", "Sample profile with made-up data");
    public static final String ERKLAERUNG = Sprache.t("Legt ein neues Profil „Erika Beispiel“ mit erfundenen Daten in jedem Bereich der App an, zum Ausprobieren. "
            + "Dein eigenes Profil bleibt unberührt.",
            "Creates a new profile “Erika Beispiel” with made-up data in every area of the app, for trying things out. "
            + "Your own profile stays untouched.");
    public static final String ANLEGEN = Sprache.t("Beispielprofil anlegen", "Create sample profile");
    public static final String LOESCHEN = Sprache.t("Beispielprofil löschen", "Delete sample profile");
    public static final String ANLEGEN_TIPP = Sprache.t("Legt das Profil „Erika Beispiel“ neu an. Vorher sichert die App deine Daten.",
            "Creates the profile “Erika Beispiel”. The app backs up your data first.");
    public static final String LOESCHEN_TIPP = Sprache.t("Löscht nur das Profil „Erika Beispiel“, nie ein anderes. Vorher sichert die App deine Daten.",
            "Deletes only the profile “Erika Beispiel”, never another one. The app backs up your data first.");
    public static final String KEIN_BEISPIEL = Sprache.t("Es gibt kein Beispielprofil.", "There is no sample profile.");

    public static final String ANLEGEN_TITEL = Sprache.t("Beispielprofil anlegen?", "Create sample profile?"); // Runde 13c: die Frage ist der Titel
    public static final String ANLEGEN_FRAGE = Sprache.t("Neues Profil „Erika Beispiel“ mit erfundenen Daten.\n\nVorher sichert die App deine Daten.",
            "New profile “Erika Beispiel” with made-up data.\n\nThe app backs up your data first.");
    public static final String ANLEGEN_JA = Sprache.t("Anlegen", "Create");
    public static final String ERSETZEN_TITEL = Sprache.t("Beispielprofil ersetzen?", "Replace sample profile?");
    public static final String ERSETZEN_FRAGE = Sprache.t("Es wird gelöscht und neu angelegt; andere Profile bleiben unberührt.\n\n"
            + "Vorher sichert die App deine Daten.",
            "It is deleted and created again; other profiles stay untouched.\n\n"
            + "The app backs up your data first.");
    public static final String ERSETZEN_JA = Sprache.t("Ersetzen", "Replace");
    public static final String LOESCHEN_TITEL = Sprache.t("Beispielprofil löschen?", "Delete sample profile?");
    public static final String LOESCHEN_FRAGE = Sprache.t("„Erika Beispiel“ mit allen Daten; andere Profile bleiben unberührt.\n\n"
            + "Vorher sichert die App deine Daten.",
            "“Erika Beispiel” with all its data; other profiles stay untouched.\n\n"
            + "The app backs up your data first.");
    public static final String LOESCHEN_JA = Sprache.t("Löschen", "Delete");
    // Runde 15
    public static final String ZURUECKSETZEN = Sprache.t("Beispielprofil zurücksetzen", "Reset sample profile");
    public static final String ZURUECKSETZEN_TIPP = Sprache.t("Löscht nur das Profil „Erika Beispiel“ und legt es mit frischen erfundenen Daten neu an. "
            + "Vorher sichert die App deine Daten.",
            "Deletes only the profile “Erika Beispiel” and creates it again with fresh made-up data. "
            + "The app backs up your data first.");
    public static final String ZURUECKSETZEN_TITEL = Sprache.t("Beispielprofil zurücksetzen?", "Reset sample profile?");
    public static final String ZURUECKSETZEN_FRAGE = Sprache.t("„Erika Beispiel“ wird gelöscht und mit frischen Daten neu angelegt; andere Profile bleiben "
            + "unberührt.\n\nVorher sichert die App deine Daten.",
            "“Erika Beispiel” is deleted and created again with fresh data; other profiles stay "
            + "untouched.\n\nThe app backs up your data first.");
    public static final String ZURUECKSETZEN_JA = Sprache.t("Zurücksetzen", "Reset");
    public static final String ZURUECKGESETZT = Sprache.t("Das Beispielprofil ist zurückgesetzt.", "The sample profile has been reset.");

    public static final String ZUERST_WECHSELN = Sprache.t("Du benutzt gerade das Beispielprofil. Wechsle zuerst zu einem anderen Profil.",
            "You are using the sample profile right now. Switch to another profile first.");
    public static final String SICHERUNG_FEHLT = Sprache.t("Die Sicherung ist nicht gelungen. Es wurde nichts geändert.",
            "The backup failed. Nothing was changed.");
    public static final String ANGELEGT = Sprache.t("Das Beispielprofil „Erika Beispiel“ ist angelegt. Du findest es unter Profil wechseln.",
            "The sample profile “Erika Beispiel” has been created. You will find it under Switch profile.");
    public static final String GELOESCHT = Sprache.t("Das Beispielprofil ist gelöscht.", "The sample profile has been deleted.");

    // Ab hier bleibt alles deutsch: erfundene Beispieldaten, die als Daten in die DB geschrieben werden (Runde 17: kein Übersetzen)
    // Runde 15: erfundene Beispieldaten (Karriere, Ziele, Lernen, Notizen, Sparziel); alle Firmen und Inhalte sind frei erfunden
    // bleibt deutsch: wird als Datensatz in die DB geschrieben (gilt für alle Konstanten bis zum Dateiende)
    public static final String FIRMA_MERKLISTE = "Nordlicht Software GmbH";
    public static final String FIRMA_MERKLISTE_SPAETER = "Beispielwerke AG";
    public static final String FIRMA_BEWORBEN = "Musterdaten Systeme GmbH";
    public static final String FIRMA_GESPRAECH = "Fiktiv Analytics GmbH";
    public static final String FIRMA_ZUSAGE = "Beispielhafen Digital GmbH";
    public static final String FIRMA_ABSAGE = "Erfunden Robotik GmbH";
    public static final String STELLE_WERKSTUDENT = "Werkstudent Softwareentwicklung";
    public static final String STELLE_PRAKTIKUM = "Praktikum Datenanalyse";
    public static final String STELLE_ASSISTENZ = "Studentische Hilfskraft";
    public static final String BEWERBUNG_NOTIZ = "Lebenslauf und Anschreiben vorbereitet.";

    public static final String[] GEWOHNHEITEN = {"Zwanzig Minuten lesen", "Sport", "Karteikarten wiederholen"};
    public static final String ZIEL_ZAEHLER = "Zehn Übungsblätter abgeben";
    public static final String ZIEL_MANUELL = "Eine Wohnung für das nächste Semester finden";

    public static final String ZIEL_MODUL = "Beispielsysteme mit einer guten Note bestehen";
    public static final String[] ZIEL_MODUL_SCHRITTE = {"Skript durcharbeiten", "Übungsblätter rechnen", "Probeklausur schreiben"};
    public static final String ZIEL_PRAKTIKUM = "Ein Praktikum für den Sommer finden";
    public static final String[] ZIEL_PRAKTIKUM_SCHRITTE = {"Lebenslauf aktualisieren", "Fünf Bewerbungen abschicken", "Gespräch vorbereiten",
            "Zusage klären"};
    public static final String ZIEL_ERLEDIGT = "Lernplan für das Semester anlegen";

    public static final String[] REFLEXION_GUT = {"Der Lernblock am Vormittag war konzentriert.", "Das Übungsblatt ist fertig.",
            "Ein Spaziergang in der Mittagspause.", "Die Lerngruppe hat Fragen geklärt.", "Der Tag war nach Plan.", "Alle drei Aufgaben erledigt."};
    public static final String[] REFLEXION_SCHWACH = {"Zu spät angefangen.", "Das Telefon hat den Lernblock unterbrochen.", "Die Pause war zu lang.",
            "Die Aufgabe war zu groß geplant.", "Zu wenig geschlafen."};
    public static final String[] REFLEXION_MORGEN = {"Früher mit den Datenbanken anfangen.", "Die Karteikarten wiederholen.",
            "Zuerst die schwerste Aufgabe.", "Pausen fest einplanen.", "Das Skript weiterlesen."};

    public static final String SPARZIEL = "Beispielreise";

    public static final String[][] NOTIZEN = {
            {"Zusammenfassung Systeme", "Prozesse, Threads und Scheduling: die drei Verfahren mit je einem Beispiel durchgehen."},
            {"Fragen zu Datenbanken", "Normalformen wiederholen. Offene Frage: Wann lohnt sich ein Index?"},
            {"Ideen für die Gruppenarbeit", "Aufgaben nach Stärken verteilen, wöchentliches Treffen in der Bibliothek."}};

    public static final String[][] KARTEN_SYSTEME = {{"Was ist ein Prozess?", "Ein Programm in Ausführung mit eigenem Adressraum."},
            {"Was ist ein Thread?", "Ein Ausführungsstrang innerhalb eines Prozesses."}, {"Was ist ein Deadlock?", "Mehrere Prozesse warten gegenseitig aufeinander."},
            {"Was macht der Scheduler?", "Er verteilt die Rechenzeit auf die bereiten Prozesse."},
            {"Was ist virtueller Speicher?", "Eine Abbildung von Adressen eines Prozesses auf den echten Speicher."}};
    public static final String[][] KARTEN_DATENBANKEN = {{"Was ist ein Primärschlüssel?", "Ein Merkmal, das jede Zeile eindeutig bestimmt."},
            {"Was regelt die dritte Normalform?", "Nichtschlüsselattribute hängen nur vom Schlüssel ab."},
            {"Wofür steht ACID?", "Atomarität, Konsistenz, Isolation, Dauerhaftigkeit."},
            {"Was bewirkt ein Index?", "Schnelleres Suchen, dafür langsameres Schreiben."},
            {"Was ist ein Join?", "Die Verknüpfung von Zeilen zweier Tabellen über ein gemeinsames Merkmal."}};
}
