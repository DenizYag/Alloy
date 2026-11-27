package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

/** Alle Texte des Arbeitsstunden-Exports (PDF und Dialog) an einer Stelle. */
public final class ArbeitsstundenText {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private ArbeitsstundenText() {
    }

    // ---------- Knopf und Dialog ----------
    public static final String KNOPF = "Als PDF exportieren";
    public static final String KNOPF_TIPP = "Speichert die Arbeitsstunden eines Zeitraums als PDF, zum Beispiel für den Arbeitgeber.";
    public static final String DIALOG_TITEL = "Arbeitsstunden als PDF";
    public static final String ZEITRAUM = "Zeitraum";
    public static final String ART_MONAT = "Monat";
    public static final String ART_EIGENER = "Eigener Zeitraum";
    public static final String ART_SEMESTER = "Ganzes Semester";
    public static final String MONAT = "Monat";
    public static final String SEMESTER = "Semester";
    public static final String VON = "Von";
    public static final String BIS = "Bis";
    public static final String JOB = "Job";
    public static final String ALLE_JOBS = "Alle Jobs";
    public static final String WEGZEIT = "Wegzeit einrechnen";
    public static final String NAME = "Name anzeigen";
    public static final String UNTERSCHRIFT = "Unterschriftsfeld";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String DATEIDIALOG_TITEL = "PDF speichern";
    public static final String PDF_DATEITYP = "PDF-Datei";
    public static final String ORDNER_OEFFNEN = "Ordner öffnen";
    public static final String ORDNER_OEFFNEN_TIPP = "Öffnet den Ordner mit der PDF-Datei.";

    // ---------- Fehler ----------
    public static final String DATUM_FEHLT = "Gib zuerst Von und Bis ein.";
    public static final String ENDE_VOR_BEGINN = "Das Ende liegt vor dem Beginn.";
    public static final String KEINE_EINSAETZE = "In diesem Zeitraum gibt es keine Einsätze.";
    public static final String NICHT_GESPEICHERT = "Die Datei konnte nicht gespeichert werden. Ist sie noch geöffnet oder schreibgeschützt? "
            + "Wähle einen anderen Namen oder Ordner.";
    public static final String NICHT_ERZEUGT = "Das PDF konnte nicht erstellt werden.";
    public static final String PFAD_KOPIEREN = "Pfad kopieren";

    public static String ordnerNichtGeoeffnet(String pfad) {
        return "Der Ordner ließ sich nicht öffnen. Die Datei liegt hier: " + pfad;
    }

    public static String gespeichert(String dateiname) {
        return "PDF gespeichert: " + dateiname + ".";
    }

    // ---------- PDF ----------
    public static final String TITEL = "Arbeitsstunden";
    public static final String SPALTE_DATUM = "Datum";
    public static final String SPALTE_TAG = "Wochentag";
    public static final String SPALTE_BEGINN = "Beginn";
    public static final String SPALTE_ENDE = "Ende";
    public static final String SPALTE_DAUER = "Dauer";
    public static final String SPALTE_JOB = "Job";
    public static final String SPALTE_WEG = "Wegzeit";
    public static final String FUSSNOTE = "* Einsatz ohne gültige Uhrzeit, zählt 0 h.";
    public static final String ARBEITSZEIT_OHNE_WEG = "Arbeitszeit ohne Wegzeit";
    public static final String ARBEITSZEIT = "Arbeitszeit gesamt";
    public static final String WEGZEIT_GESAMT = "Wegzeit gesamt";
    public static final String GESAMT_MIT_WEG = "Gesamt mit Wegzeit";
    public static final String GESAMT_ALLE_JOBS = "Gesamt aller Jobs";
    public static final String GESAMT = "Gesamt";
    public static final String NAME_ZEILE = "Name";
    public static final String ORT_DATUM ="Ort, Datum";
    public static final String UNTERSCHRIFT_FELD = "Unterschrift";

    public static String zeitraum(LocalDate von, LocalDate bis) {
        return datum(von) + " bis " + datum(bis);
    }

    public static String zeile(String bezeichnung, String wert) {
        return bezeichnung + ": " + wert;
    }

    public static String gesamtVon(String job) {
        return GESAMT + " " + job;
    }

    public static String erstellt(LocalDate heute) {
        return "Erstellt am: " + datum(heute);
    }

    public static String seite(int nummer, int gesamt) {
        return "Seite " + nummer + " von " + gesamt;
    }

    public static String woche(int kalenderwoche, LocalDate von, LocalDate bis) {
        return "Woche " + kalenderwoche + ", " + von.format(TAG_MONAT) + " bis " + bis.format(TAG_MONAT);
    }

    public static String monatSumme(java.time.YearMonth monat) {
        return "Summe " + ArbeitRechnung.monatText(monat);
    }

    public static String datum(LocalDate datum) {
        return datum.format(DATUM);
    }

    public static String wochentag(LocalDate datum) {
        return DayOfWeek.from(datum).getDisplayName(TextStyle.FULL, Locale.GERMAN);
    }

    public static String uhrzeit(LocalTime zeit) {
        return zeit == null ? "–" : zeit.format(UHRZEIT);
    }

    /** P7: Das Ende; bei einer Nachtschicht mit "+1" (Folgetag), kurz, damit es in die schmale Spalte passt: "06:00 +1". */
    public static String ende(LocalTime beginn, LocalTime ende) {
        return uhrzeit(ende) + (ArbeitRechnung.endeAmFolgetag(beginn, ende) ? " +1" : "");
    }

    /** "12,50 h" (wie auf der Arbeitsseite). */
    public static String stunden(int minuten) {
        return ArbeitRechnung.stundenText(minuten);
    }
}
