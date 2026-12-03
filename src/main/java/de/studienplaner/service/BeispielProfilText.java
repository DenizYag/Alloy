package de.studienplaner.service;

/** Alle Texte des Abschnitts "Beispielprofil" in den Optionen (Texte mit Zahlen sind Methoden). */
public final class BeispielProfilText {

    private BeispielProfilText() {
    }

    public static final String GRUPPE = "Beispielprofil";
    public static final String TITEL = "Beispielprofil mit erfundenen Daten";
    public static final String ERKLAERUNG = "Legt ein neues Profil „Erika Beispiel“ mit erfundenen Daten in jedem Bereich der App an, zum Ausprobieren. "
            + "Dein eigenes Profil bleibt unberührt.";
    public static final String ANLEGEN = "Beispielprofil anlegen";
    public static final String LOESCHEN = "Beispielprofil löschen";
    public static final String ANLEGEN_TIPP = "Legt das Profil „Erika Beispiel“ neu an. Vorher sichert die App deine Daten.";
    public static final String LOESCHEN_TIPP = "Löscht nur das Profil „Erika Beispiel“, nie ein anderes. Vorher sichert die App deine Daten.";
    public static final String KEIN_BEISPIEL = "Es gibt kein Beispielprofil.";

    public static final String ANLEGEN_TITEL = "Beispielprofil anlegen?"; // Runde 13c: die Frage ist der Titel
    public static final String ANLEGEN_FRAGE = "Neues Profil „Erika Beispiel“ mit erfundenen Daten.\n\nVorher sichert die App deine Daten.";
    public static final String ANLEGEN_JA = "Anlegen";
    public static final String ERSETZEN_TITEL = "Beispielprofil ersetzen?";
    public static final String ERSETZEN_FRAGE = "Es wird gelöscht und neu angelegt; andere Profile bleiben unberührt.\n\n"
            + "Vorher sichert die App deine Daten.";
    public static final String ERSETZEN_JA = "Ersetzen";
    public static final String LOESCHEN_TITEL = "Beispielprofil löschen?";
    public static final String LOESCHEN_FRAGE = "„Erika Beispiel“ mit allen Daten; andere Profile bleiben unberührt.\n\n"
            + "Vorher sichert die App deine Daten.";
    public static final String LOESCHEN_JA = "Löschen";
    // Runde 15
    public static final String ZURUECKSETZEN = "Beispielprofil zurücksetzen";
    public static final String ZURUECKSETZEN_TIPP = "Löscht nur das Profil „Erika Beispiel“ und legt es mit frischen erfundenen Daten neu an. "
            + "Vorher sichert die App deine Daten.";
    public static final String ZURUECKSETZEN_TITEL = "Beispielprofil zurücksetzen?";
    public static final String ZURUECKSETZEN_FRAGE = "„Erika Beispiel“ wird gelöscht und mit frischen Daten neu angelegt; andere Profile bleiben "
            + "unberührt.\n\nVorher sichert die App deine Daten.";
    public static final String ZURUECKSETZEN_JA = "Zurücksetzen";
    public static final String ZURUECKGESETZT = "Das Beispielprofil ist zurückgesetzt.";

    public static final String ZUERST_WECHSELN = "Du benutzt gerade das Beispielprofil. Wechsle zuerst zu einem anderen Profil.";
    public static final String SICHERUNG_FEHLT = "Die Sicherung ist nicht gelungen. Es wurde nichts geändert.";
    public static final String ANGELEGT = "Das Beispielprofil „Erika Beispiel“ ist angelegt. Du findest es unter Profil wechseln.";
    public static final String GELOESCHT = "Das Beispielprofil ist gelöscht.";

    // Runde 15: erfundene Beispieldaten (Karriere, Ziele, Lernen, Notizen, Sparziel); alle Firmen und Inhalte sind frei erfunden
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
