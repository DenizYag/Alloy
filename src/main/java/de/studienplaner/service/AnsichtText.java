package de.studienplaner.service;

/** Runde 16 (C1): feste Texte der Ansichten und Fenster (Knöpfe, Beschriftungen, leere Listen), die zu keiner anderen *Text-Klasse passen. */
public final class AnsichtText {

    private AnsichtText() {
    }

    public static final String KEINE_BUCHUNGEN_HINWEIS = Sprache.t("Noch keine Buchungen. Importiere Kontoauszüge (Reiter Einnahmen und Ausgaben oder Übersicht), dann zeigt diese"
            + " Seite deine Bilanz über zwölf Monate, eine Prognose und die wiederkehrenden Zahlungen.",
            "No entries yet. Import bank statements (Income and Expenses tab or Overview) and this"
            + " page will show your 12-month balance, a forecast and recurring payments.");
    public static final String AUS_LISTE_NEHMEN = Sprache.t("Aus der Liste nehmen (die Buchungen bleiben)", "Remove from list (entries are kept)");
    public static final String KEINE_KLAUSUREN_GEPLANT = Sprache.t("Noch keine Klausuren geplant. Klicke unten auf 'Versuch eintragen' "
            + "oder plane ein Modul im Klausur-Planer ein.",
            "No exams planned yet. Click 'Add attempt' below "
            + "or schedule a module in the exam planner.");
    public static final String KEINE_VERSUCHE_MODUL = Sprache.t("Noch keine Versuche. Plane das Modul im Klausur-Planer ein oder trage "
            + "einen Versuch ein.",
            "No attempts yet. Schedule the module in the exam planner or add "
            + "an attempt.");
    public static final String KEIN_STUNDENKONTO = Sprache.t("Noch kein Stundenkonto. Trage bei einem Job-Profil mit Gehalt die vereinbarten "
            + "Stunden pro Woche ein.",
            "No hour balance yet. For a job profile with a salary, enter the agreed "
            + "hours per week.");

    public static String umbuchungFrage(String betrag, String vonKonto, String vonDatum, String anKonto, String anDatum) {
        return Sprache.englisch()
                ? "Transfer? " + betrag + " from “" + vonKonto + "” (" + vonDatum + ") to “" + anKonto + "” (" + anDatum + ")"
                : "Umbuchung? " + betrag + " von „" + vonKonto + "“ (" + vonDatum + ") an „" + anKonto + "“ (" + anDatum + ")";
    }

    public static String neuesteBuchung(String stand) {
        return Sprache.englisch()
                ? "Your latest entry is from " + stand + ". Everything here counts up to then; for current figures import"
                + " newer bank statements."
                : "Deine neueste Buchung ist vom " + stand + ". Alles hier zählt bis dahin; für aktuelle Zahlen importiere"
                + " neuere Kontoauszüge.";
    }

    public static String inklGeplant(String stunden) {
        return Sprache.englisch() ? "incl. " + stunden + " planned" : "inkl. " + stunden + " geplant";
    }

    public static String stundenkontoTitel(String jobName) {
        return Sprache.t("Stundenkonto", "Hour balance") + " · " + jobName;
    }

    public static String termineInKalender(String semester) {
        return Sprache.englisch()
                ? "The events of the selected groups and lectures go into the calendar (" + semester + ")."
                : "Die Termine der gewählten Gruppen und Vorlesungen kommen in den Kalender (" + semester + ").";
    }

    public static String zusammenfassungName(String name) {
        return Sprache.t("Name: ", "Name: ") + name;
    }

    public static String zusammenfassungBereiche(String bereiche) {
        return Sprache.t("Bereiche: ", "Areas: ") + bereiche;
    }

    public static final String DREHEN_90_GRAD = Sprache.t("90° drehen", "Rotate 90°");
    public static final String JOB_PROFIL_ZUORDNEN = Sprache.t("Job-Profil zuordnen", "Assign job profile");
    public static final String ZU_DEN_JOB_PROFILEN = Sprache.t("Zu den Job-Profilen ›", "Go to job profiles ›");
    public static final String AN_DIESEM_TAG_NOCH_NICHTS = Sprache.t("An diesem Tag noch nichts eingetragen.", "Nothing entered for this day yet.");
    public static final String EINNAHME = Sprache.t("Einnahme", "Income");
    public static final String AUSGABE = Sprache.t("Ausgabe", "Expense");
    public static final String BUDGETS = Sprache.t("Budgets", "Budgets");
    public static final String IN_DIESEM_ZEITRAUM_GIBT_ES = Sprache.t("In diesem Zeitraum gibt es keine Einträge.", "There are no entries in this period.");
    public static final String IST_EINE_UMBUCHUNG = Sprache.t("Ist eine Umbuchung", "Is a transfer");
    public static final String FIXKOSTEN = Sprache.t("Fixkosten", "Fixed costs");
    public static final String SCHAETZEN = Sprache.t("Schätzen", "Estimate");
    public static final String TRAG_EINEN_BETRAG_EIN_DANN = Sprache.t("Trag einen Betrag ein, dann siehst du hier, wie viel früher du schuldenfrei bist.",
            "Enter an amount to see how much sooner you are debt-free.");
    public static final String SCHAETZUNG_KEINE_STEUERBERATUNG_PRUEFE_ALLES = Sprache.t("Schätzung, keine Steuerberatung. Prüfe alles, bevor du es in die Steuererklärung überträgst.",
            "An estimate, not tax advice. Check everything before you put it in your tax return.");
    public static final String ALLE_ZEIGEN = Sprache.t("Alle zeigen", "Show all");
    public static final String ALS_PDF_SPEICHERN = Sprache.t("Als PDF speichern", "Save as PDF");
    public static final String WAEHLE_EINE_DATEI_CSV_ODER = Sprache.t("Wähle eine Datei (CSV oder JSON).", "Choose a file (CSV or JSON).");
    public static final String DATEI_WAEHLEN = Sprache.t("Datei wählen", "Choose file");
    public static final String NOCH_KEINE_DATEI_GELESEN = Sprache.t("Noch keine Datei gelesen.", "No file read yet.");
    public static final String ZUSAMMENFUEHREN = Sprache.t("Zusammenführen", "Merge");
    public static final String ZEITRAUM = Sprache.t("Zeitraum", "Period");
    public static final String NOCH_KEIN_EINTRAG = Sprache.t("Noch kein Eintrag.", "No entry yet.");
    public static final String STANDARD = Sprache.t("Standard", "Default");
    public static final String EINLESEN = Sprache.t("Einlesen", "Import");
    public static final String VORLESUNG_EINTRAGEN = Sprache.t("Vorlesung eintragen", "Add lecture");
    public static final String VORLESUNG_EINLESEN = Sprache.t("Vorlesung einlesen", "Import lecture");
    public static final String NOCH_KEINE_JOB_PROFILE_ANGELEGT = Sprache.t("Noch keine Job-Profile angelegt. Klicke rechts auf 'Job-Profil hinzufügen'.",
            "No job profiles yet. Click 'Add job profile' on the right.");
    public static final String EINSAETZE = Sprache.t("Einsätze", "Shifts");
    public static final String JOB_PROFILE = Sprache.t("Job-Profile", "Job profiles");
    public static final String STUNDENKONTO = Sprache.t("Stundenkonto", "Hour balance");
    public static final String NOCH_KEINE_EINTRAEGE_WAEHLE_LINKS = Sprache.t("Noch keine Einträge. Wähle links eine Art und lege los.",
            "No entries yet. Pick a type on the left to get started.");
    public static final String HEUTE = Sprache.t("Heute", "Today");
    public static final String KEINE_EINTRAEGE_AN_DIESEM_TAG = Sprache.t("Keine Einträge an diesem Tag.", "No entries on this day.");
    public static final String NICHTS_IN_DEN_NAECHSTEN_30 = Sprache.t("Nichts in den nächsten 30 Tagen.", "Nothing in the next 30 days.");
    public static final String KEINE_AUFGABEN = Sprache.t("Keine Aufgaben", "No tasks");
    public static final String KEINE_GEPLANTEN_KLAUSUREN_IM_AKTUELLEN = Sprache.t("Keine geplanten Klausuren im aktuellen Semester.", "No planned exams in the current semester.");
    public static final String KEIN_TERMIN = Sprache.t("Kein Termin", "No event");
    public static final String NOTENSPIEGEL_EINTRAGEN = Sprache.t("Notenspiegel eintragen", "Enter grade distribution");
    public static final String FUER_DIE_RECHNUNG_FEHLT_NOCH = Sprache.t("Für die Rechnung fehlt noch ein Gewicht.", "A weight is still missing for the calculation.");
    public static final String NEU_PRUEFEN = Sprache.t("Neu prüfen", "Check again");
    public static final String VON = Sprache.t("von", "from");
    public static final String BIS = Sprache.t("bis", "to");
    public static final String SEMESTER = Sprache.t("Semester", "Semester");
    public static final String NOCH_KEINE_MODULBEREICHE_ANGELEGT_KLICKE = Sprache.t("Noch keine Modulbereiche angelegt. Klicke rechts auf 'Modulbereich hinzufügen'.",
            "No module areas yet. Click 'Add module area' on the right.");
    public static final String NEUE_NOTIZ = Sprache.t("Neue Notiz", "New note");
    public static final String EXPORTIEREN = Sprache.t("Exportieren", "Export");
    public static final String ALLE_EXPORTIEREN = Sprache.t("Alle exportieren", "Export all");
    public static final String ZURUECK = Sprache.t("Zurück", "Back");
    public static final String WEITER = Sprache.t("Weiter", "Next");
    public static final String BITTE_LINKS_EIN_SEMESTER_WAEHLEN = Sprache.t("Bitte links ein Semester wählen.", "Please choose a semester on the left.");
    public static final String ZUM_EINPLANEN_LINKS_EIN_SEMESTER = Sprache.t("Zum Einplanen links ein Semester wählen.", "To schedule, choose a semester on the left.");
    public static final String IN_DIESEM_SEMESTER_GIBT_ES = Sprache.t("In diesem Semester gibt es noch keine Versuche.", "There are no attempts in this semester yet.");
    public static final String VERSCHIEBEN = Sprache.t("Verschieben", "Move");
    public static final String PROFIL_OEFFNEN = Sprache.t("Profil öffnen", "Open profile");
    public static final String PROFIL_LOESCHEN = Sprache.t("Profil löschen", "Delete profile");
    public static final String NOCH_KEINE_PROFILE_GESPEICHERT_KLICKE = Sprache.t("Noch keine Profile gespeichert. Klicke rechts auf „Neues Profil erstellen“.",
            "No profiles saved yet. Click “Create new profile” on the right.");
    public static final String BALD_VERFUEGBAR = Sprache.t("Bald verfügbar", "Coming soon");
    public static final String BILD_ENTFERNEN = Sprache.t("Bild entfernen", "Remove picture");
    public static final String ZIELNOTE = Sprache.t("Zielnote", "Target grade");
    public static final String WAS_WAERE_WENN = Sprache.t("Was wäre wenn", "What if");
    public static final String WERTUNGEN = Sprache.t("Wertungen", "Weightings");
    public static final String HIER_SIEHST_DU_WO_DU = Sprache.t("Hier siehst du, wo du notenmäßig stehst und was du dafür noch brauchst.",
            "See where you stand grade-wise and what you still need.");
    public static final String DEINE_GESAMTNOTE_BISHER = Sprache.t("Deine Gesamtnote bisher", "Your overall grade so far");
    public static final String NOCH_KEINE_MODULE_ANGELEGT = Sprache.t("Noch keine Module angelegt.", "No modules yet.");
    public static final String NOCH_KEINE_NACHT = Sprache.t("Noch keine Nacht.", "No night yet.");
    public static final String NOCH_KEIN_TAG_EINGETRAGEN = Sprache.t("Noch kein Tag eingetragen.", "No day entered yet.");
    public static final String ZUR_SEITE_ARBEIT = Sprache.t("Zur Seite Arbeit ›", "Go to Work ›");
    public static final String WIEDER_BERECHNEN = Sprache.t("Wieder berechnen", "Recalculate");
    public static final String KONTEN_UND_IBAN_TEIL = Sprache.t("Konten und IBAN-Teil ›", "Accounts and IBAN part ›");
    public static final String BUCHUNG_HINZUFUEGEN = Sprache.t("Buchung hinzufügen", "Add entry");
    public static final String JOB_PROFIL = Sprache.t("Job-Profil", "Job profile");
    public static final String WAEHLE_EIN_JOB_PROFIL_UM = Sprache.t("Wähle ein Job-Profil, um das Stundenkonto zu sehen.", "Choose a job profile to see the hour balance.");
    public static final String JOB_PROFIL_EINRICHTEN = Sprache.t("Job-Profil einrichten", "Set up job profile");
    public static final String ANTEILIG = Sprache.t("anteilig", "pro rata");
    public static final String NOCH_KEIN_MONAT_SEIT_DEM = Sprache.t("Noch kein Monat seit dem Beginn der Beschäftigung.", "No month yet since the job started.");
    public static final String ZUM_STUNDENKONTO = Sprache.t("Zum Stundenkonto ›", "Go to hour balance ›");
    public static final String JETZT_EINRICHTEN = Sprache.t("Jetzt einrichten", "Set up now");
    public static final String DEIN_STUNDENKONTO = Sprache.t("Dein Stundenkonto", "Your hour balance");
    public static final String FUER_DIESEN_TAG_IST_NICHTS = Sprache.t("Für diesen Tag ist nichts geplant.", "Nothing planned for this day.");
    public static final String EINSATZ_HINZUFUEGEN = Sprache.t("Einsatz hinzufügen", "Add shift");
    public static final String IN_DIESEM_MONAT_GIBT_ES = Sprache.t("In diesem Monat gibt es keine Einsätze.", "There are no shifts this month.");
    public static final String STAND_SPEICHERN = Sprache.t("Stand speichern", "Save balance");
    public static final String OE_ARBEITSZEIT_PRO_WOCHE = Sprache.t("Ø Arbeitszeit pro Woche", "Avg. work time per week");
    public static final String OHNE_JOB_PROFIL_VERDIENST_NICHT = Sprache.t("Ohne Job-Profil: Verdienst nicht berechenbar", "No job profile: earnings can't be calculated");
    public static final String VERSUCH_EINPLANEN = Sprache.t("Versuch einplanen", "Schedule attempt");
    public static final String FRUEHEREN_FEHLVERSUCH_EINTRAGEN = Sprache.t("Früheren Fehlversuch eintragen", "Add earlier failed attempt");
    public static final String MODUL_BEARBEITEN = Sprache.t("Modul bearbeiten", "Edit module");
    public static final String EINTRAGEN = Sprache.t("Eintragen", "Add");
    public static final String BEISPIEL = Sprache.t("Beispiel", "Example");
    public static final String MO = Sprache.t("Mo", "Mon");
    public static final String ALS_AUFGABE_IN_DEN_KALENDER = Sprache.t("Als Aufgabe in den Kalender", "Add to calendar as task");
    public static final String PREIS_EINTRAGEN = Sprache.t("Preis eintragen", "Enter price");
    public static final String PREIS_VON_HAND = Sprache.t("Preis von Hand", "Price by hand");
}
