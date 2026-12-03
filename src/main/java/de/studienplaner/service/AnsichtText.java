package de.studienplaner.service;

/** Runde 16 (C1): feste Texte der Ansichten und Fenster (Knöpfe, Beschriftungen, leere Listen), die zu keiner anderen *Text-Klasse passen. */
public final class AnsichtText {

    private AnsichtText() {
    }

    public static final String KEINE_BUCHUNGEN_HINWEIS = "Noch keine Buchungen. Importiere Kontoauszüge (Reiter Einnahmen und Ausgaben oder Übersicht), dann zeigt diese"
            + " Seite deine Bilanz über zwölf Monate, eine Prognose und die wiederkehrenden Zahlungen.";
    public static final String AUS_LISTE_NEHMEN = "Aus der Liste nehmen (die Buchungen bleiben)";
    public static final String KEINE_KLAUSUREN_GEPLANT = "Noch keine Klausuren geplant. Klicke unten auf 'Versuch eintragen' "
            + "oder plane ein Modul im Klausur-Planer ein.";
    public static final String KEINE_VERSUCHE_MODUL = "Noch keine Versuche. Plane das Modul im Klausur-Planer ein oder trage "
            + "einen Versuch ein.";
    public static final String KEIN_STUNDENKONTO = "Noch kein Stundenkonto. Trage bei einem Job-Profil mit Gehalt die vereinbarten "
            + "Stunden pro Woche ein.";

    public static String umbuchungFrage(String betrag, String vonKonto, String vonDatum, String anKonto, String anDatum) {
        return "Umbuchung? " + betrag + " von „" + vonKonto + "“ (" + vonDatum + ") an „" + anKonto + "“ (" + anDatum + ")";
    }

    public static String neuesteBuchung(String stand) {
        return "Deine neueste Buchung ist vom " + stand + ". Alles hier zählt bis dahin; für aktuelle Zahlen importiere"
                + " neuere Kontoauszüge.";
    }

    public static String inklGeplant(String stunden) {
        return "inkl. " + stunden + " geplant";
    }

    public static String stundenkontoTitel(String jobName) {
        return "Stundenkonto · " + jobName;
    }

    public static String termineInKalender(String semester) {
        return "Die Termine der gewählten Gruppen und Vorlesungen kommen in den Kalender (" + semester + ").";
    }

    public static String zusammenfassungName(String name) {
        return "Name: " + name;
    }

    public static String zusammenfassungBereiche(String bereiche) {
        return "Bereiche: " + bereiche;
    }

    public static final String DREHEN_90_GRAD = "90° drehen";
    public static final String JOB_PROFIL_ZUORDNEN = "Job-Profil zuordnen";
    public static final String ZU_DEN_JOB_PROFILEN = "Zu den Job-Profilen ›";
    public static final String AN_DIESEM_TAG_NOCH_NICHTS = "An diesem Tag noch nichts eingetragen.";
    public static final String EINNAHME = "Einnahme";
    public static final String AUSGABE = "Ausgabe";
    public static final String BUDGETS = "Budgets";
    public static final String IN_DIESEM_ZEITRAUM_GIBT_ES = "In diesem Zeitraum gibt es keine Einträge.";
    public static final String IST_EINE_UMBUCHUNG = "Ist eine Umbuchung";
    public static final String FIXKOSTEN = "Fixkosten";
    public static final String SCHAETZEN = "Schätzen";
    public static final String TRAG_EINEN_BETRAG_EIN_DANN = "Trag einen Betrag ein, dann siehst du hier, wie viel früher du schuldenfrei bist.";
    public static final String SCHAETZUNG_KEINE_STEUERBERATUNG_PRUEFE_ALLES = "Schätzung, keine Steuerberatung. Prüfe alles, bevor du es in die Steuererklärung überträgst.";
    public static final String ALLE_ZEIGEN = "Alle zeigen";
    public static final String ALS_PDF_SPEICHERN = "Als PDF speichern";
    public static final String WAEHLE_EINE_DATEI_CSV_ODER = "Wähle eine Datei (CSV oder JSON).";
    public static final String DATEI_WAEHLEN = "Datei wählen";
    public static final String NOCH_KEINE_DATEI_GELESEN = "Noch keine Datei gelesen.";
    public static final String ZUSAMMENFUEHREN = "Zusammenführen";
    public static final String ZEITRAUM = "Zeitraum";
    public static final String NOCH_KEIN_EINTRAG = "Noch kein Eintrag.";
    public static final String STANDARD = "Standard";
    public static final String EINLESEN = "Einlesen";
    public static final String VORLESUNG_EINTRAGEN = "Vorlesung eintragen";
    public static final String VORLESUNG_EINLESEN = "Vorlesung einlesen";
    public static final String NOCH_KEINE_JOB_PROFILE_ANGELEGT = "Noch keine Job-Profile angelegt. Klicke rechts auf 'Job-Profil hinzufügen'.";
    public static final String EINSAETZE = "Einsätze";
    public static final String JOB_PROFILE = "Job-Profile";
    public static final String STUNDENKONTO = "Stundenkonto";
    public static final String NOCH_KEINE_EINTRAEGE_WAEHLE_LINKS = "Noch keine Einträge. Wähle links eine Art und lege los.";
    public static final String HEUTE = "Heute";
    public static final String KEINE_EINTRAEGE_AN_DIESEM_TAG = "Keine Einträge an diesem Tag.";
    public static final String NICHTS_IN_DEN_NAECHSTEN_30 = "Nichts in den nächsten 30 Tagen.";
    public static final String KEINE_AUFGABEN = "Keine Aufgaben";
    public static final String KEINE_GEPLANTEN_KLAUSUREN_IM_AKTUELLEN = "Keine geplanten Klausuren im aktuellen Semester.";
    public static final String KEIN_TERMIN = "Kein Termin";
    public static final String NOTENSPIEGEL_EINTRAGEN = "Notenspiegel eintragen";
    public static final String FUER_DIE_RECHNUNG_FEHLT_NOCH = "Für die Rechnung fehlt noch ein Gewicht.";
    public static final String NEU_PRUEFEN = "Neu prüfen";
    public static final String VON = "von";
    public static final String BIS = "bis";
    public static final String SEMESTER = "Semester";
    public static final String NOCH_KEINE_MODULBEREICHE_ANGELEGT_KLICKE = "Noch keine Modulbereiche angelegt. Klicke rechts auf 'Modulbereich hinzufügen'.";
    public static final String NEUE_NOTIZ = "Neue Notiz";
    public static final String EXPORTIEREN = "Exportieren";
    public static final String ALLE_EXPORTIEREN = "Alle exportieren";
    public static final String ZURUECK = "Zurück";
    public static final String WEITER = "Weiter";
    public static final String BITTE_LINKS_EIN_SEMESTER_WAEHLEN = "Bitte links ein Semester wählen.";
    public static final String ZUM_EINPLANEN_LINKS_EIN_SEMESTER = "Zum Einplanen links ein Semester wählen.";
    public static final String IN_DIESEM_SEMESTER_GIBT_ES = "In diesem Semester gibt es noch keine Versuche.";
    public static final String VERSCHIEBEN = "Verschieben";
    public static final String PROFIL_OEFFNEN = "Profil öffnen";
    public static final String PROFIL_LOESCHEN = "Profil löschen";
    public static final String NOCH_KEINE_PROFILE_GESPEICHERT_KLICKE = "Noch keine Profile gespeichert. Klicke rechts auf „Neues Profil erstellen“.";
    public static final String BALD_VERFUEGBAR = "Bald verfügbar";
    public static final String BILD_ENTFERNEN = "Bild entfernen";
    public static final String ZIELNOTE = "Zielnote";
    public static final String WAS_WAERE_WENN = "Was wäre wenn";
    public static final String WERTUNGEN = "Wertungen";
    public static final String HIER_SIEHST_DU_WO_DU = "Hier siehst du, wo du notenmäßig stehst und was du dafür noch brauchst.";
    public static final String DEINE_GESAMTNOTE_BISHER = "Deine Gesamtnote bisher";
    public static final String NOCH_KEINE_MODULE_ANGELEGT = "Noch keine Module angelegt.";
    public static final String NOCH_KEINE_NACHT = "Noch keine Nacht.";
    public static final String NOCH_KEIN_TAG_EINGETRAGEN = "Noch kein Tag eingetragen.";
    public static final String ZUR_SEITE_ARBEIT = "Zur Seite Arbeit ›";
    public static final String WIEDER_BERECHNEN = "Wieder berechnen";
    public static final String KONTEN_UND_IBAN_TEIL = "Konten und IBAN-Teil ›";
    public static final String BUCHUNG_HINZUFUEGEN = "Buchung hinzufügen";
    public static final String JOB_PROFIL = "Job-Profil";
    public static final String WAEHLE_EIN_JOB_PROFIL_UM = "Wähle ein Job-Profil, um das Stundenkonto zu sehen.";
    public static final String JOB_PROFIL_EINRICHTEN = "Job-Profil einrichten";
    public static final String ANTEILIG = "anteilig";
    public static final String NOCH_KEIN_MONAT_SEIT_DEM = "Noch kein Monat seit dem Beginn der Beschäftigung.";
    public static final String ZUM_STUNDENKONTO = "Zum Stundenkonto ›";
    public static final String JETZT_EINRICHTEN = "Jetzt einrichten";
    public static final String DEIN_STUNDENKONTO = "Dein Stundenkonto";
    public static final String FUER_DIESEN_TAG_IST_NICHTS = "Für diesen Tag ist nichts geplant.";
    public static final String EINSATZ_HINZUFUEGEN = "Einsatz hinzufügen";
    public static final String IN_DIESEM_MONAT_GIBT_ES = "In diesem Monat gibt es keine Einsätze.";
    public static final String STAND_SPEICHERN = "Stand speichern";
    public static final String OE_ARBEITSZEIT_PRO_WOCHE = "Ø Arbeitszeit pro Woche";
    public static final String OHNE_JOB_PROFIL_VERDIENST_NICHT = "Ohne Job-Profil: Verdienst nicht berechenbar";
    public static final String VERSUCH_EINPLANEN = "Versuch einplanen";
    public static final String FRUEHEREN_FEHLVERSUCH_EINTRAGEN = "Früheren Fehlversuch eintragen";
    public static final String MODUL_BEARBEITEN = "Modul bearbeiten";
    public static final String EINTRAGEN = "Eintragen";
    public static final String BEISPIEL = "Beispiel";
    public static final String MO = "Mo";
    public static final String ALS_AUFGABE_IN_DEN_KALENDER = "Als Aufgabe in den Kalender";
    public static final String PREIS_EINTRAGEN = "Preis eintragen";
    public static final String PREIS_VON_HAND = "Preis von Hand";
}
