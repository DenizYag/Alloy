package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Alle Texte des Kalender-Imports (ICS) an einer Stelle; Texte mit Zahlen sind Methoden. Es steht nie ein Titel, eine UID, eine Kategorie oder ein Name in
 * einem Text, der ins Log oder in eine Meldung geht: nur Zahlen.
 */
public final class IcsText {

    private IcsText() {
    }

    public static final String TITEL = Sprache.t("Kalender-Import (ICS)", "Calendar import (ICS)");
    public static final String KNOPF = Sprache.t("Kalender-Import (ICS)", "Calendar import (ICS)");
    public static final String KNOPF_TIPP = Sprache.t("Übernimmt Termine aus .ics-Dateien von Stine und Moodle in den Kalender.",
            "Adds events from .ics files from Stine and Moodle to the calendar.");
    public static final String OPTIONEN_ERKLAERUNG = Sprache.t("Lehrveranstaltungen aus Stine und Fristen aus Moodle, aus .ics-Dateien.",
            "Courses from Stine and deadlines from Moodle, from .ics files.");
    public static final String EXPORT = Sprache.t("Als .ics speichern", "Save as .ics");
    public static final String EXPORT_TIPP = Sprache.t("Speichert die Termine der nächsten 12 Monate als .ics-Datei für Handy und Outlook.",
            "Saves the events of the next 12 months as an .ics file for your phone and Outlook.");
    public static final String EXPORT_DATEINAME = "alloy-kalender.ics"; // bleibt deutsch: Dateiname
    public static final String EXPORT_OK = Sprache.t("Kalender gespeichert.", "Calendar saved.");
    public static final String EXPORT_FEHLER = Sprache.t("Der Kalender konnte nicht gespeichert werden.", "The calendar could not be saved.");
    public static final String OHNE_TITEL = Sprache.t("Termin ohne Titel", "Event without title");

    public static final String SCHRITT_DATEI = Sprache.t("1 Dateien", "1 Files");
    public static final String SCHRITT_VORSCHAU = Sprache.t("2 Vorschau", "2 Preview");
    public static final String SCHRITT_ERGEBNIS = Sprache.t("3 Ergebnis", "3 Result");
    public static final String WEITER = Sprache.t("Weiter", "Continue");
    public static final String UEBERNEHMEN = Sprache.t("Übernehmen", "Apply");
    public static final String ZUM_KALENDER = Sprache.t("Zum Kalender", "To calendar");

    // ---------- Stufe 1: Dateien ----------
    public static final String ERKLAERUNG = Sprache.t("Füge die .ics-Dateien aus Stine und Moodle hinzu. Die App erkennt, woher jede Datei stammt.",
            "Add the .ics files from Stine and Moodle. The app recognises where each file comes from.");
    public static final String DATEIEN_HINZU = Sprache.t("Dateien hinzufügen", "Add files");
    public static final String DATEI_FILTER = Sprache.t("ICS-Kalenderdatei", "ICS calendar file");
    public static final String LEER_LISTE = Sprache.t("Noch keine Datei. Füge eine oder mehrere .ics-Dateien hinzu oder ziehe sie hierher.",
            "No file yet. Add one or more .ics files or drag them here.");
    public static final String ANLEITUNG_TITEL = Sprache.t("So exportierst du die Dateien", "How to export the files");
    /** Beide Wegbeschreibungen sind aus allgemeinem Wissen geschrieben und vom Nutzer an der echten Seite zu prüfen (E14). */
    public static final String ANLEITUNG_STINE = Sprache.t("Stine: Fahre oben über „Termine“ und klicke auf „Terminexport“.\nWähle den Monat und speichere die .ics-Datei.",
            "Stine: Hover over “Termine” at the top and click “Terminexport”.\nChoose the month and save the .ics file.");
    public static final String ANLEITUNG_MOODLE = Sprache.t("Moodle: Öffne den Kalender und klicke auf „Kalender exportieren“.\nWähle den Monat und lade die .ics-Datei herunter.",
            "Moodle: Open the calendar and click “Export calendar”.\nChoose the month and download the .ics file.");
    public static final String ANLEITUNG_MONAT = Sprache.t("Stine und Moodle exportieren je einen Monat. Füge jeden Monat als eigene Datei hinzu.",
            "Stine and Moodle export one month each. Add each month as its own file.");
    /** Der Datenschutzhinweis steht genau einmal (Stufe 1); die Ausnahme für den Kurs steht nur am Modul der Vorschau. */
    public static final String DATENSCHUTZ = Sprache.t("Die Dateien werden nicht gespeichert. Namen und Beschreibungen werden nie gelesen.",
            "The files are not saved. Names and descriptions are never read.");

    public static final String KOPF_DATEI = Sprache.t("Datei", "File");
    public static final String KOPF_ERKANNT = Sprache.t("Erkannt als", "Detected as");
    public static final String KOPF_ZEITRAUM = Sprache.t("Zeitraum", "Period");
    public static final String ENTFERNEN_TIPP = Sprache.t("Datei aus der Liste nehmen", "Remove file from the list");
    public static final String QUELLE_PLATZHALTER = Sprache.t("Quelle wählen", "Choose source");
    public static final String QUELLE_TIPP = Sprache.t("Die Quelle ließ sich nicht erkennen. Wähle Stine oder Moodle.",
            "The source could not be detected. Choose Stine or Moodle.");
    public static final String QUELLE_UNKLAR = Sprache.t("Die Quelle ließ sich nicht sicher erkennen. Wähle in der Zeile Stine oder Moodle.",
            "The source could not be detected reliably. Choose Stine or Moodle in the row.");
    public static final String DATEI_LIEST = Sprache.t("wird gelesen", "reading");
    public static final String DATEI_OK = "OK"; // gleich in beiden Sprachen
    public static final String DATEI_HINWEIS = Sprache.t("Hinweis", "Note");
    public static final String DATEI_FEHLER = Sprache.t("Fehler", "Error");
    public static final String SCHON_IN_LISTE = Sprache.t("Schon in der Liste: Diese Datei ist schon hinzugefügt.",
            "Already in the list: this file has already been added.");

    public static String zuVieleDateien(int max) {
        return Sprache.englisch()
                ? "At most " + max + " files per import. Apply these first, then start a new import."
                : "Höchstens " + max + " Dateien je Import. Übernimm diese zuerst und starte dann einen neuen Import.";
    }

    public static String zuVieleTermine(int max) {
        return Sprache.englisch()
                ? "More than " + max + " events in total. Remove a file from the list and import it afterwards."
                : "Zusammen mehr als " + max + " Termine. Nimm eine Datei aus der Liste und importiere sie danach.";
    }

    public static String codierung(String name) {
        return Sprache.t("Codierung ", "Encoding ") + name;
    }

    public static String dateienAnzahl(int n) {
        return Sprache.englisch() ? n + (n == 1 ? " file" : " files") : n + (n == 1 ? " Datei" : " Dateien");
    }

    public static String format(LocalDate d) {
        return d == null ? "" : String.format("%02d.%02d.%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    // ---------- Fehler beim Lesen einer Datei ----------
    public static final String DATEI_FEHLT = Sprache.t("Die Datei wurde nicht gefunden oder lässt sich nicht öffnen. Nimm sie aus der Liste und füge sie neu hinzu.",
            "The file was not found or cannot be opened. Remove it from the list and add it again.");
    public static final String FALSCHE_ENDUNG = Sprache.t("Das ist keine .ics-Datei. Wähle die Datei mit der Endung .ics.",
            "This is not an .ics file. Choose the file ending in .ics.");
    public static final String ZU_GROSS = Sprache.t("Die Datei ist größer als 5 MB. Exportiere einen kürzeren Zeitraum.",
            "The file is larger than 5 MB. Export a shorter period.");
    public static final String LEER = Sprache.t("Diese Datei ist leer. Exportiere sie in Stine oder Moodle noch einmal.",
            "This file is empty. Export it from Stine or Moodle again.");
    public static final String KEIN_KALENDER = Sprache.t("Diese Datei enthält keinen Kalender (.ics). Exportiere ihn in Stine oder Moodle noch einmal.",
            "This file contains no calendar (.ics). Export it from Stine or Moodle again.");
    public static final String WEBSEITE = Sprache.t("Das ist eine Webseite, keine Kalenderdatei. Melde dich in Stine oder Moodle neu an und exportiere erneut.",
            "This is a web page, not a calendar file. Sign in to Stine or Moodle again and re-export.");
    public static final String ARCHIV_ZIP = Sprache.t("Das ist ein Archiv (ZIP). Entpacke es und wähle die .ics-Datei.",
            "This is an archive (ZIP). Unpack it and choose the .ics file.");
    public static final String ARCHIV_GZIP = Sprache.t("Das ist ein gepacktes Archiv (gzip). Entpacke es und wähle die .ics-Datei.",
            "This is a compressed archive (gzip). Unpack it and choose the .ics file.");
    public static final String ZU_VIELE = Sprache.t("Die Datei hat mehr als 5000 Termine. Exportiere einen kürzeren Zeitraum.",
            "The file has more than 5000 events. Export a shorter period.");
    public static final String KEINE_TERMINE = Sprache.t("In der Datei steht kein Termin. Exportiere einen Zeitraum mit Terminen.",
            "The file contains no events. Export a period that has events.");
    public static final String NICHT_GELESEN = Sprache.t("Die Datei konnte nicht gelesen werden. Exportiere sie noch einmal.",
            "The file could not be read. Export it again.");

    public static String grund(IcsParser.Grund g) {
        return switch (g) {
            case ZEITZONE -> Sprache.t("unbekannte Zeitzone", "unknown time zone");
            case OHNE_BEGINN -> Sprache.t("ohne gültigen Beginn", "without valid start");
            case UNGUELTIG -> Sprache.t("ungültige Zeit", "invalid time");
            case ABGESAGT -> Sprache.t("abgesagt", "cancelled");
            case REGEL -> Sprache.t("Regel nicht unterstützt", "rule not supported");
            case DOPPELT -> Sprache.t("doppelt in der Datei", "duplicate in the file");
            case MEHRTAEGIG -> Sprache.t("mehrtägig oder über Mitternacht", "multi-day or past midnight");
        };
    }

    /** Nach dem Lesen: nur Zahlen, nie ein Titel oder eine UID. */
    public static String gelesen(int erkannt, Map<IcsParser.Grund, Integer> uebersprungen) {
        int weg = uebersprungen.values().stream().mapToInt(Integer::intValue).sum();
        String gruende = uebersprungen.entrySet().stream().filter(e -> e.getValue() > 0)
                .map(e -> e.getValue() + " " + grund(e.getKey())).collect(Collectors.joining(", "));
        return Sprache.englisch()
                ? erkannt + (erkannt == 1 ? " event detected, " : " events detected, ") + weg + " skipped" + (gruende.isEmpty() ? "." : " (" + gruende + ").")
                : erkannt + (erkannt == 1 ? " Termin erkannt, " : " Termine erkannt, ") + weg + " übersprungen" + (gruende.isEmpty() ? "." : " (" + gruende + ").");
    }

    public static String vergangenAusgeblendet(int n) {
        return Sprache.englisch() ? n + (n == 1 ? " past event hidden" : " past events hidden")
                : n + (n == 1 ? " vergangener Termin ausgeblendet" : " vergangene ausgeblendet");
    }

    public static final String VERGANGENE_EINBEZIEHEN = Sprache.t("Vergangene einbeziehen", "Include past events");
    public static final String VERGANGENE_TIPP = Sprache.t("Zeigt auch Termine vor heute.", "Also shows events before today.");

    // ---------- Vorschau ----------
    public static final String KOPF_HAKEN = Sprache.t("Wählen", "Select");
    public static final String KOPF_HAKEN_TIPP = Sprache.t("Alle wählbaren Zeilen an oder aus.", "Select or deselect all selectable rows.");
    public static final String KOPF_ART = Sprache.t("Art", "Type");
    public static final String KOPF_TITEL = Sprache.t("Titel", "Title");
    public static final String KOPF_MODUL = Sprache.t("Modul", "Module");
    /** Die Ausnahme vom Datenschutzhinweis (F6) steht nur hier, wo sie gilt. */
    public static final String KOPF_MODUL_TIPP = Sprache.t("Wählst du ein Modul selbst, merkt sich die App für den nächsten Import nur den Kurs (Kurscode aus der Datei) "
            + "oder den Kern des Titels und dieses Modul.",
            "If you choose a module yourself, the app remembers only the course (course code from the file) "
            + "or the core of the title, together with this module, for the next import.");
    public static final String KOPF_DATUM = Sprache.t("Datum", "Date");
    public static final String KOPF_ZEIT = Sprache.t("Zeit", "Time");
    public static final String KOPF_ORT = Sprache.t("Ort", "Place");
    public static final String KOPF_TERMINE = Sprache.t("Termine", "Events");
    /** Spalte der Vorschau und Schalter im Panel (intern weiter "blockiert": an = der Lern-Planer plant dort nichts ein). */
    public static final String ANWESENHEIT = Sprache.t("Anwesenheitspflicht", "Attendance required");
    public static final String ANWESENHEIT_ERKLAERUNG = Sprache.t("Angehakt heißt: Du musst dort sein, deshalb plant der Lern-Planer in dieser Zeit nichts ein.",
            "Ticked means you have to be there, so the study planner schedules nothing during this time.");
    public static final String KOPF_STATUS = "Status";
    public static final String GANZTAEGIG = Sprache.t("ganztägig", "all day");
    public static final String ANWESENHEIT_FRIST = Sprache.t("Eine Frist hat keine Dauer und blockiert keine Lernzeit.",
            "A deadline has no duration and blocks no study time.");

    /** Tooltip am Haken (Vorschau) und am Schalter (Panel), je nach Zustand. */
    public static String anwesenheitTipp(boolean an) {
        return an ? Sprache.t("Anwesenheitspflicht: Lern-Planer plant hier nichts ein.", "Attendance required: the study planner schedules nothing here.")
                : Sprache.t("Keine Pflicht: Lern-Planer darf hier Lernen einplanen.", "Not required: the study planner may schedule studying here.");
    }

    public static final String STATUS_NEU = Sprache.t("Neu", "New");
    public static final String STATUS_SCHON = Sprache.t("Schon eingetragen", "Already added");
    public static final String STATUS_AKTUALISIEREN = Sprache.t("Aktualisieren", "Update");
    public static final String STATUS_PRUEFUNG = Sprache.t("Prüfung", "Exam");
    public static final String STATUS_REGEL = Sprache.t("Regel nicht unterstützt", "Rule not supported");
    public static final String STATUS_SEMESTERPLAN = Sprache.t("Im Semester-Planer", "In the semester planner");
    public static final String STATUS_NUR_MODUL = Sprache.t("Modul wird ergänzt.", "Module will be added.");

    public static String statusKurz(IcsVorschau.Status s) {
        return switch (s) {
            case NEU -> STATUS_NEU;
            case SCHON -> STATUS_SCHON;
            case AKTUALISIEREN -> STATUS_AKTUALISIEREN;
            case PRUEFUNG -> STATUS_PRUEFUNG;
            case REGEL -> STATUS_REGEL;
            case AUS_SEMESTERPLAN -> STATUS_SEMESTERPLAN;
        };
    }

    public static String statusLang(IcsVorschau.Status s) {
        return switch (s) {
            case NEU -> Sprache.t("Dieser Termin ist noch nicht im Kalender.", "This event is not in the calendar yet.");
            case SCHON -> Sprache.t("Dieser Termin ist schon eingetragen und hat sich nicht geändert.", "This event is already added and has not changed.");
            case AKTUALISIEREN -> Sprache.t("Dieser Termin ist eingetragen, in der Datei aber verschoben oder geändert (Uhrzeit, Ort oder Titel). Er wird aktualisiert.",
                    "This event is already added but moved or changed in the file (time, place or title). It will be updated.");
            case PRUEFUNG -> Sprache.t("Das sieht nach einer Prüfung aus. Prüfungstermine übernimmst du besser im Klausur-Termin-Import (Stine).",
                    "This looks like an exam. It's better to import exam dates with the exam date import (Stine).");
            case REGEL -> Sprache.t("Diese Wiederholungsregel wird nicht unterstützt. Der Termin wird nicht übernommen.",
                    "This recurrence rule is not supported. The event is not imported.");
            case AUS_SEMESTERPLAN -> Sprache.t("Dieser Termin steht schon im Kalender, aus deinem aktiven Semesterplan. Er wird nicht doppelt angelegt.",
                    "This event is already in the calendar, from your active semester plan. It is not created twice.");
        };
    }

    /** Der Tooltip des Status einer Zeile ("Modul wird ergänzt", wenn nur das Modul neu ist). */
    public static String statusLang(IcsVorschau.Zeile z) {
        return z.nurModul ? STATUS_NUR_MODUL : statusLang(z.status);
    }

    /** Der Tooltip am Modul einer Zeile, die die App selbst zugeordnet hat; null = keiner. */
    public static String herkunft(ModulErkennung.Herkunft h) {
        return switch (h) {
            case KUERZEL -> Sprache.t("Automatisch zugeordnet (Kürzel)", "Assigned automatically (code)");
            case NAME -> Sprache.t("Automatisch zugeordnet (Name)", "Assigned automatically (name)");
            case KURSCODE -> Sprache.t("Automatisch zugeordnet (Kurscode)", "Assigned automatically (course code)");
            case REGEL, GELERNT -> Sprache.t("Automatisch zugeordnet (Regel)", "Assigned automatically (rule)");
            case BESTAND -> Sprache.t("Schon so im Kalender", "Already like this in the calendar");
            case KEINE, GEWAEHLT -> null;
        };
    }

    public static final String SERIE_BEGRENZT = Sprache.t("Die Serie hat in der Datei kein Ende. Sie ist nur bis 24 Monate nach heute eingetragen.",
            "The series has no end in the file. It is only added up to 24 months from today.");
    public static final String OHNE_MODUL = Sprache.t("Ohne Modul. Der Termin steht trotzdem im Kalender.", "No module. The event is still added to the calendar.");
    public static final String MODUL_MEHRDEUTIG = Sprache.t("Mehrere Module passen", "Several modules match");
    public static final String MODUL_KEINEM = Sprache.t("Keinem Modul zuordnen", "Assign to no module");
    public static final String MODUL_NEU = Sprache.t("Neues Modul anlegen", "Create new module");
    public static final String MODUL_PLATZHALTER = Sprache.t("Modul wählen", "Choose module");
    public static final String PRUEFUNG_HINWEIS_LINK = Sprache.t("Zum Klausur-Termin-Import (Stine)", "To the exam date import (Stine)");

    public static String pruefungHinweis(int n) {
        return Sprache.englisch()
                ? n + (n == 1 ? " event looks like an exam and is not selected. " : " events look like exams and are not selected. ")
                        + "It's better to import exam dates with the exam date import (Stine)."
                : n + (n == 1 ? " Termin sieht nach einer Prüfung aus und ist nicht gewählt. " : " Termine sehen nach einer Prüfung aus und sind nicht gewählt. ")
                        + "Prüfungstermine übernimmst du besser im Klausur-Termin-Import (Stine).";
    }

    public static String ohneModul(int n) {
        return Sprache.englisch()
                ? n + (n == 1 ? " selected row has no module. It is still added to the calendar."
                        : " selected rows have no module. They are still added to the calendar.")
                : n + (n == 1 ? " gewählte Zeile hat kein Modul. Sie kommt trotzdem in den Kalender."
                        : " gewählte Zeilen haben kein Modul. Sie kommen trotzdem in den Kalender.");
    }

    public static String quelleImTooltip(String quelle) {
        return Sprache.t("Importiert aus ", "Imported from ") + quelle;
    }

    // ---------- Fehlt in der Datei ----------
    public static String fehltGruppe(int n) {
        return Sprache.t("Fehlt in der Datei (", "Missing from the file (") + n + ")";
    }

    public static final String FEHLT_ERKLAERUNG = Sprache.t("Diese Termine stehen im Kalender, aber nicht in den neuen Dateien. Wähle sie nur, wenn sie gelöscht werden sollen.",
            "These events are in the calendar but not in the new files. Select them only if they should be deleted.");

    /** Runde 13c: die Liste als ein Punkt (höchstens drei Zeilen, sonst "und N weitere"), darunter der Hinweis. */
    public static String loeschenFrage(List<String> zeilen) {
        List<String> liste = zeilen.size() <= 3 ? zeilen
                : List.of(zeilen.get(0), zeilen.get(1), Sprache.englisch() ? "and " + (zeilen.size() - 2) + " more" : "und " + (zeilen.size() - 2) + " weitere");
        return String.join("\n", liste) + "\n\n" + NICHT_RUECKGAENGIG;
    }

    public static String loeschenTitel(int anzahl) {
        return Sprache.englisch() ? (anzahl == 1 ? "Delete event?" : "Delete " + anzahl + " events?")
                : anzahl == 1 ? "Termin löschen?" : anzahl + " Termine löschen?";
    }

    public static final String NICHT_RUECKGAENGIG = Sprache.t("Das lässt sich nicht rückgängig machen.", "This cannot be undone.");
    public static final String LOESCHEN_TITEL = Sprache.t("Termine löschen?", "Delete events?");
    public static final String LOESCHEN_JA = Sprache.t("Löschen", "Delete");
    public static final String LOESCHEN_NEIN = Sprache.t("Abbrechen", "Cancel");

    // ---------- Weiter und Übernehmen ----------
    public static final String GRUND_KEINE_DATEI = Sprache.t("Füge zuerst eine .ics-Datei hinzu.", "First add an .ics file.");
    public static final String GRUND_LIEST = Sprache.t("Die Dateien werden noch gelesen.", "The files are still being read.");
    public static final String GRUND_RECHNET = Sprache.t("Die Vorschau wird gerechnet.", "The preview is being calculated.");
    public static final String GRUND_KEINE_OK = Sprache.t("Keine Datei lässt sich übernehmen. Klicke auf „Fehler“ in der Zeile, um den Grund zu sehen.",
            "No file can be imported. Click “Error” in the row to see the reason.");
    public static final String GRUND_NICHTS = Sprache.t("Wähle mindestens eine Zeile, die übernommen werden kann.",
            "Select at least one row that can be imported.");

    public static String ergebnis(int neu, int aktualisiert, int geloescht, int uebersprungen) {
        return Sprache.englisch()
                ? neu + " new, " + aktualisiert + " updated, " + geloescht + " deleted, " + uebersprungen + " skipped."
                : neu + " neu, " + aktualisiert + " aktualisiert, " + geloescht + " gelöscht, " + uebersprungen + " übersprungen.";
    }

    // ---------- Entwurf ----------
    public static final String ENTWURF_DATEI_FEHLT = Sprache.t("Die Datei aus dem Entwurf gibt es nicht mehr. Nimm sie aus der Liste oder füge sie neu hinzu.",
            "The file from the draft no longer exists. Remove it from the list or add it again.");
    public static final String ENTWURF_DATEI_GEAENDERT = Sprache.t("Die Datei hat sich seit dem Zwischenspeichern geändert. Prüfe die Auswahl noch einmal.",
            "The file has changed since the draft was saved. Check the selection again.");

    // ---------- Importierter Termin im Kalender ----------
    public static final String IMPORT_GRUND_AENDERN = Sprache.t("Titel, Zeit und Ort kommen aus der Datei. Ändere sie dort und importiere sie noch einmal.",
            "Title, time and place come from the file. Change them there and import again.");
    public static final String IMPORT_GRUND_VERSCHIEBEN = Sprache.t("Importierte Termine lassen sich nicht verschieben. Ändere sie in Stine oder Moodle und importiere sie noch einmal.",
            "Imported events cannot be moved. Change them in Stine or Moodle and import again.");
    public static final String PANEL_TITEL = Sprache.t("Importierter Termin", "Imported event");
    public static final String PANEL_SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String PANEL_LOESCHEN = Sprache.t("Löschen", "Delete");
    public static final String PANEL_LOESCHEN_FRAGE = Sprache.t("Diesen Termin löschen?", "Delete this event?");
    public static final String PANEL_MODUL = Sprache.t("Modul", "Module");
    public static final String ALLE_TITEL = Sprache.t("Für alle übernehmen?", "Apply to all?"); // Runde 13c: die Frage ist der Titel

    public static String alleFrage(int n) {
        return Sprache.englisch() ? "Applies to all " + n + " events of this type." : "Gilt für alle " + n + " Termine dieses Typs.";
    }

    public static final String ALLE_JA = Sprache.t("Ja, für alle", "Yes, all");
    public static final String ALLE_NEIN = Sprache.t("Nur diesen", "Only this one");

    // ---------- Gelernte Zuordnungen (Optionen) ----------
    public static String regelnZuruecksetzen(int n) {
        return Sprache.englisch() ? "Reset learned assignments (" + n + ")" : "Gelernte Zuordnungen (" + n + ") zurücksetzen";
    }

    public static final String REGELN_FRAGE_TITEL = Sprache.t("Gelernte Zuordnungen zurücksetzen?", "Reset learned assignments?");
    public static final String REGELN_FRAGE = Sprache.t("Der Kalender-Import vergisst, welches Modul du für welche Termine gewählt hast. Die Termine im Kalender bleiben, wie sie sind.",
            "The calendar import forgets which module you chose for which events. The events in the calendar stay as they are.");
    public static final String REGELN_JA = Sprache.t("Zurücksetzen", "Reset");
    public static final String REGELN_ZURUECKGESETZT = Sprache.t("Die gelernten Zuordnungen sind zurückgesetzt.", "The learned assignments have been reset.");
}
