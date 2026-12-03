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

    public static final String TITEL = "Kalender-Import (ICS)";
    public static final String KNOPF = "Kalender-Import (ICS)";
    public static final String KNOPF_TIPP = "Übernimmt Termine aus .ics-Dateien von Stine und Moodle in den Kalender.";
    public static final String OPTIONEN_ERKLAERUNG = "Lehrveranstaltungen aus Stine und Fristen aus Moodle, aus .ics-Dateien.";
    public static final String EXPORT = "Als .ics speichern";
    public static final String EXPORT_TIPP = "Speichert die Termine der nächsten 12 Monate als .ics-Datei für Handy und Outlook.";
    public static final String EXPORT_DATEINAME = "alloy-kalender.ics";
    public static final String EXPORT_OK = "Kalender gespeichert.";
    public static final String EXPORT_FEHLER = "Der Kalender konnte nicht gespeichert werden.";
    public static final String OHNE_TITEL = "Termin ohne Titel";

    public static final String SCHRITT_DATEI = "1 Dateien";
    public static final String SCHRITT_VORSCHAU = "2 Vorschau";
    public static final String SCHRITT_ERGEBNIS = "3 Ergebnis";
    public static final String WEITER = "Weiter";
    public static final String UEBERNEHMEN = "Übernehmen";
    public static final String ZUM_KALENDER = "Zum Kalender";

    // ---------- Stufe 1: Dateien ----------
    public static final String ERKLAERUNG = "Füge die .ics-Dateien aus Stine und Moodle hinzu. Die App erkennt, woher jede Datei stammt.";
    public static final String DATEIEN_HINZU = "Dateien hinzufügen";
    public static final String DATEI_FILTER = "ICS-Kalenderdatei";
    public static final String LEER_LISTE = "Noch keine Datei. Füge eine oder mehrere .ics-Dateien hinzu oder ziehe sie hierher.";
    public static final String ANLEITUNG_TITEL = "So exportierst du die Dateien";
    /** Beide Wegbeschreibungen sind aus allgemeinem Wissen geschrieben und vom Nutzer an der echten Seite zu prüfen (E14). */
    public static final String ANLEITUNG_STINE = "Stine: Fahre oben über „Termine“ und klicke auf „Terminexport“.\nWähle den Monat und speichere die .ics-Datei.";
    public static final String ANLEITUNG_MOODLE = "Moodle: Öffne den Kalender und klicke auf „Kalender exportieren“.\nWähle den Monat und lade die .ics-Datei herunter.";
    public static final String ANLEITUNG_MONAT = "Stine und Moodle exportieren je einen Monat. Füge jeden Monat als eigene Datei hinzu.";
    /** Der Datenschutzhinweis steht genau einmal (Stufe 1); die Ausnahme für den Kurs steht nur am Modul der Vorschau. */
    public static final String DATENSCHUTZ = "Die Dateien werden nicht gespeichert. Namen und Beschreibungen werden nie gelesen.";

    public static final String KOPF_DATEI = "Datei";
    public static final String KOPF_ERKANNT = "Erkannt als";
    public static final String KOPF_ZEITRAUM = "Zeitraum";
    public static final String ENTFERNEN_TIPP = "Datei aus der Liste nehmen";
    public static final String QUELLE_PLATZHALTER = "Quelle wählen";
    public static final String QUELLE_TIPP = "Die Quelle ließ sich nicht erkennen. Wähle Stine oder Moodle.";
    public static final String QUELLE_UNKLAR = "Die Quelle ließ sich nicht sicher erkennen. Wähle in der Zeile Stine oder Moodle.";
    public static final String DATEI_LIEST = "wird gelesen";
    public static final String DATEI_OK = "OK";
    public static final String DATEI_HINWEIS = "Hinweis";
    public static final String DATEI_FEHLER = "Fehler";
    public static final String SCHON_IN_LISTE = "Schon in der Liste: Diese Datei ist schon hinzugefügt.";

    public static String zuVieleDateien(int max) {
        return "Höchstens " + max + " Dateien je Import. Übernimm diese zuerst und starte dann einen neuen Import.";
    }

    public static String zuVieleTermine(int max) {
        return "Zusammen mehr als " + max + " Termine. Nimm eine Datei aus der Liste und importiere sie danach.";
    }

    public static String codierung(String name) {
        return "Codierung " + name;
    }

    public static String dateienAnzahl(int n) {
        return n + (n == 1 ? " Datei" : " Dateien");
    }

    public static String format(LocalDate d) {
        return d == null ? "" : String.format("%02d.%02d.%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    // ---------- Fehler beim Lesen einer Datei ----------
    public static final String DATEI_FEHLT = "Die Datei wurde nicht gefunden oder lässt sich nicht öffnen. Nimm sie aus der Liste und füge sie neu hinzu.";
    public static final String FALSCHE_ENDUNG = "Das ist keine .ics-Datei. Wähle die Datei mit der Endung .ics.";
    public static final String ZU_GROSS = "Die Datei ist größer als 5 MB. Exportiere einen kürzeren Zeitraum.";
    public static final String LEER = "Diese Datei ist leer. Exportiere sie in Stine oder Moodle noch einmal.";
    public static final String KEIN_KALENDER = "Diese Datei enthält keinen Kalender (.ics). Exportiere ihn in Stine oder Moodle noch einmal.";
    public static final String WEBSEITE = "Das ist eine Webseite, keine Kalenderdatei. Melde dich in Stine oder Moodle neu an und exportiere erneut.";
    public static final String ARCHIV_ZIP = "Das ist ein Archiv (ZIP). Entpacke es und wähle die .ics-Datei.";
    public static final String ARCHIV_GZIP = "Das ist ein gepacktes Archiv (gzip). Entpacke es und wähle die .ics-Datei.";
    public static final String ZU_VIELE = "Die Datei hat mehr als 5000 Termine. Exportiere einen kürzeren Zeitraum.";
    public static final String KEINE_TERMINE = "In der Datei steht kein Termin. Exportiere einen Zeitraum mit Terminen.";
    public static final String NICHT_GELESEN = "Die Datei konnte nicht gelesen werden. Exportiere sie noch einmal.";

    public static String grund(IcsParser.Grund g) {
        return switch (g) {
            case ZEITZONE -> "unbekannte Zeitzone";
            case OHNE_BEGINN -> "ohne gültigen Beginn";
            case UNGUELTIG -> "ungültige Zeit";
            case ABGESAGT -> "abgesagt";
            case REGEL -> "Regel nicht unterstützt";
            case DOPPELT -> "doppelt in der Datei";
            case MEHRTAEGIG -> "mehrtägig oder über Mitternacht";
        };
    }

    /** Nach dem Lesen: nur Zahlen, nie ein Titel oder eine UID. */
    public static String gelesen(int erkannt, Map<IcsParser.Grund, Integer> uebersprungen) {
        int weg = uebersprungen.values().stream().mapToInt(Integer::intValue).sum();
        String gruende = uebersprungen.entrySet().stream().filter(e -> e.getValue() > 0)
                .map(e -> e.getValue() + " " + grund(e.getKey())).collect(Collectors.joining(", "));
        return erkannt + (erkannt == 1 ? " Termin erkannt, " : " Termine erkannt, ") + weg + " übersprungen" + (gruende.isEmpty() ? "." : " (" + gruende + ").");
    }

    public static String vergangenAusgeblendet(int n) {
        return n + (n == 1 ? " vergangener Termin ausgeblendet" : " vergangene ausgeblendet");
    }

    public static final String VERGANGENE_EINBEZIEHEN = "Vergangene einbeziehen";
    public static final String VERGANGENE_TIPP = "Zeigt auch Termine vor heute.";

    // ---------- Vorschau ----------
    public static final String KOPF_HAKEN = "Wählen";
    public static final String KOPF_HAKEN_TIPP = "Alle wählbaren Zeilen an oder aus.";
    public static final String KOPF_ART = "Art";
    public static final String KOPF_TITEL = "Titel";
    public static final String KOPF_MODUL = "Modul";
    /** Die Ausnahme vom Datenschutzhinweis (F6) steht nur hier, wo sie gilt. */
    public static final String KOPF_MODUL_TIPP = "Wählst du ein Modul selbst, merkt sich die App für den nächsten Import nur den Kurs (Kurscode aus der Datei) "
            + "oder den Kern des Titels und dieses Modul.";
    public static final String KOPF_DATUM = "Datum";
    public static final String KOPF_ZEIT = "Zeit";
    public static final String KOPF_ORT = "Ort";
    public static final String KOPF_TERMINE = "Termine";
    /** Spalte der Vorschau und Schalter im Panel (intern weiter "blockiert": an = der Lern-Planer plant dort nichts ein). */
    public static final String ANWESENHEIT = "Anwesenheitspflicht";
    public static final String ANWESENHEIT_ERKLAERUNG = "Angehakt heißt: Du musst dort sein, deshalb plant der Lern-Planer in dieser Zeit nichts ein.";
    public static final String KOPF_STATUS = "Status";
    public static final String GANZTAEGIG = "ganztägig";
    public static final String ANWESENHEIT_FRIST = "Eine Frist hat keine Dauer und blockiert keine Lernzeit.";

    /** Tooltip am Haken (Vorschau) und am Schalter (Panel), je nach Zustand. */
    public static String anwesenheitTipp(boolean an) {
        return an ? "Anwesenheitspflicht: Lern-Planer plant hier nichts ein." : "Keine Pflicht: Lern-Planer darf hier Lernen einplanen.";
    }

    public static final String STATUS_NEU = "Neu";
    public static final String STATUS_SCHON = "Schon eingetragen";
    public static final String STATUS_AKTUALISIEREN = "Aktualisieren";
    public static final String STATUS_PRUEFUNG = "Prüfung";
    public static final String STATUS_REGEL = "Regel nicht unterstützt";
    public static final String STATUS_SEMESTERPLAN = "Im Semester-Planer";
    public static final String STATUS_NUR_MODUL = "Modul wird ergänzt.";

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
            case NEU -> "Dieser Termin ist noch nicht im Kalender.";
            case SCHON -> "Dieser Termin ist schon eingetragen und hat sich nicht geändert.";
            case AKTUALISIEREN -> "Dieser Termin ist eingetragen, in der Datei aber verschoben oder geändert (Uhrzeit, Ort oder Titel). Er wird aktualisiert.";
            case PRUEFUNG -> "Das sieht nach einer Prüfung aus. Prüfungstermine übernimmst du besser im Klausur-Termin-Import (Stine).";
            case REGEL -> "Diese Wiederholungsregel wird nicht unterstützt. Der Termin wird nicht übernommen.";
            case AUS_SEMESTERPLAN -> "Dieser Termin steht schon im Kalender, aus deinem aktiven Semesterplan. Er wird nicht doppelt angelegt.";
        };
    }

    /** Der Tooltip des Status einer Zeile ("Modul wird ergänzt", wenn nur das Modul neu ist). */
    public static String statusLang(IcsVorschau.Zeile z) {
        return z.nurModul ? STATUS_NUR_MODUL : statusLang(z.status);
    }

    /** Der Tooltip am Modul einer Zeile, die die App selbst zugeordnet hat; null = keiner. */
    public static String herkunft(ModulErkennung.Herkunft h) {
        return switch (h) {
            case KUERZEL -> "Automatisch zugeordnet (Kürzel)";
            case NAME -> "Automatisch zugeordnet (Name)";
            case KURSCODE -> "Automatisch zugeordnet (Kurscode)";
            case REGEL, GELERNT -> "Automatisch zugeordnet (Regel)";
            case BESTAND -> "Schon so im Kalender";
            case KEINE, GEWAEHLT -> null;
        };
    }

    public static final String SERIE_BEGRENZT = "Die Serie hat in der Datei kein Ende. Sie ist nur bis 24 Monate nach heute eingetragen.";
    public static final String OHNE_MODUL = "Ohne Modul. Der Termin steht trotzdem im Kalender.";
    public static final String MODUL_MEHRDEUTIG = "Mehrere Module passen";
    public static final String MODUL_KEINEM = "Keinem Modul zuordnen";
    public static final String MODUL_NEU = "Neues Modul anlegen";
    public static final String MODUL_PLATZHALTER = "Modul wählen";
    public static final String PRUEFUNG_HINWEIS_LINK = "Zum Klausur-Termin-Import (Stine)";

    public static String pruefungHinweis(int n) {
        return n + (n == 1 ? " Termin sieht nach einer Prüfung aus und ist nicht gewählt. " : " Termine sehen nach einer Prüfung aus und sind nicht gewählt. ")
                + "Prüfungstermine übernimmst du besser im Klausur-Termin-Import (Stine).";
    }

    public static String ohneModul(int n) {
        return n + (n == 1 ? " gewählte Zeile hat kein Modul. Sie kommt trotzdem in den Kalender."
                : " gewählte Zeilen haben kein Modul. Sie kommen trotzdem in den Kalender.");
    }

    public static String quelleImTooltip(String quelle) {
        return "Importiert aus " + quelle;
    }

    // ---------- Fehlt in der Datei ----------
    public static String fehltGruppe(int n) {
        return "Fehlt in der Datei (" + n + ")";
    }

    public static final String FEHLT_ERKLAERUNG = "Diese Termine stehen im Kalender, aber nicht in den neuen Dateien. Wähle sie nur, wenn sie gelöscht werden sollen.";

    /** Runde 13c: die Liste als ein Punkt (höchstens drei Zeilen, sonst "und N weitere"), darunter der Hinweis. */
    public static String loeschenFrage(List<String> zeilen) {
        List<String> liste = zeilen.size() <= 3 ? zeilen : List.of(zeilen.get(0), zeilen.get(1), "und " + (zeilen.size() - 2) + " weitere");
        return String.join("\n", liste) + "\n\n" + NICHT_RUECKGAENGIG;
    }

    public static String loeschenTitel(int anzahl) {
        return anzahl == 1 ? "Termin löschen?" : anzahl + " Termine löschen?";
    }

    public static final String NICHT_RUECKGAENGIG = "Das lässt sich nicht rückgängig machen.";
    public static final String LOESCHEN_TITEL = "Termine löschen?";
    public static final String LOESCHEN_JA = "Löschen";
    public static final String LOESCHEN_NEIN = "Abbrechen";

    // ---------- Weiter und Übernehmen ----------
    public static final String GRUND_KEINE_DATEI = "Füge zuerst eine .ics-Datei hinzu.";
    public static final String GRUND_LIEST = "Die Dateien werden noch gelesen.";
    public static final String GRUND_RECHNET = "Die Vorschau wird gerechnet.";
    public static final String GRUND_KEINE_OK = "Keine Datei lässt sich übernehmen. Klicke auf „Fehler“ in der Zeile, um den Grund zu sehen.";
    public static final String GRUND_NICHTS = "Wähle mindestens eine Zeile, die übernommen werden kann.";

    public static String ergebnis(int neu, int aktualisiert, int geloescht, int uebersprungen) {
        return neu + " neu, " + aktualisiert + " aktualisiert, " + geloescht + " gelöscht, " + uebersprungen + " übersprungen.";
    }

    // ---------- Entwurf ----------
    public static final String ENTWURF_DATEI_FEHLT = "Die Datei aus dem Entwurf gibt es nicht mehr. Nimm sie aus der Liste oder füge sie neu hinzu.";
    public static final String ENTWURF_DATEI_GEAENDERT = "Die Datei hat sich seit dem Zwischenspeichern geändert. Prüfe die Auswahl noch einmal.";

    // ---------- Importierter Termin im Kalender ----------
    public static final String IMPORT_GRUND_AENDERN = "Titel, Zeit und Ort kommen aus der Datei. Ändere sie dort und importiere sie noch einmal.";
    public static final String IMPORT_GRUND_VERSCHIEBEN = "Importierte Termine lassen sich nicht verschieben. Ändere sie in Stine oder Moodle und importiere sie noch einmal.";
    public static final String PANEL_TITEL = "Importierter Termin";
    public static final String PANEL_SPEICHERN = "Speichern";
    public static final String PANEL_LOESCHEN = "Löschen";
    public static final String PANEL_LOESCHEN_FRAGE = "Diesen Termin löschen?";
    public static final String PANEL_MODUL = "Modul";
    public static final String ALLE_TITEL = "Für alle übernehmen?"; // Runde 13c: die Frage ist der Titel

    public static String alleFrage(int n) {
        return "Gilt für alle " + n + " Termine dieses Typs.";
    }

    public static final String ALLE_JA = "Ja, für alle";
    public static final String ALLE_NEIN = "Nur diesen";

    // ---------- Gelernte Zuordnungen (Optionen) ----------
    public static String regelnZuruecksetzen(int n) {
        return "Gelernte Zuordnungen (" + n + ") zurücksetzen";
    }

    public static final String REGELN_FRAGE_TITEL = "Gelernte Zuordnungen zurücksetzen?";
    public static final String REGELN_FRAGE = "Der Kalender-Import vergisst, welches Modul du für welche Termine gewählt hast. Die Termine im Kalender bleiben, wie sie sind.";
    public static final String REGELN_JA = "Zurücksetzen";
    public static final String REGELN_ZURUECKGESETZT = "Die gelernten Zuordnungen sind zurückgesetzt.";
}
