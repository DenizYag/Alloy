package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;

/** Alle Texte des Arbeitsstunden-Exports (PDF und Dialog) an einer Stelle. */
public final class ArbeitsstundenText {

    // bleibt deutsch: Formatmuster (Reihenfolge Tag.Monat.Jahr), kein sichtbarer Text
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TAG_MONAT = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private ArbeitsstundenText() {
    }

    // ---------- Knopf und Dialog ----------
    public static final String KNOPF = Sprache.t("Als PDF exportieren", "Export as PDF");
    public static final String KNOPF_TIPP = Sprache.t("Speichert die Arbeitsstunden eines Zeitraums als PDF, zum Beispiel für den Arbeitgeber.",
            "Saves the working hours of a period as a PDF, for example for your employer.");
    public static final String DIALOG_TITEL = Sprache.t("Arbeitsstunden als PDF", "Working hours as PDF");
    public static final String ZEITRAUM = Sprache.t("Zeitraum", "Period");
    public static final String ART_MONAT = Sprache.t("Monat", "Month");
    public static final String ART_EIGENER = Sprache.t("Eigener Zeitraum", "Custom period");
    public static final String ART_SEMESTER = Sprache.t("Ganzes Semester", "Whole semester");
    public static final String MONAT = Sprache.t("Monat", "Month");
    public static final String SEMESTER = Sprache.t("Semester", "Semester");
    public static final String VON = Sprache.t("Von", "From");
    public static final String BIS = Sprache.t("Bis", "To");
    public static final String JOB = Sprache.t("Job", "Job");
    public static final String ALLE_JOBS = Sprache.t("Alle Jobs", "All jobs");
    public static final String WEGZEIT = Sprache.t("Wegzeit einrechnen", "Include travel time");
    public static final String NAME = Sprache.t("Name anzeigen", "Show name");
    public static final String UNTERSCHRIFT = Sprache.t("Unterschriftsfeld", "Signature field");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String DATEIDIALOG_TITEL = Sprache.t("PDF speichern", "Save PDF");
    public static final String PDF_DATEITYP = Sprache.t("PDF-Datei", "PDF file");
    public static final String ORDNER_OEFFNEN = Sprache.t("Ordner öffnen", "Open folder");
    public static final String ORDNER_OEFFNEN_TIPP = Sprache.t("Öffnet den Ordner mit der PDF-Datei.", "Opens the folder with the PDF file.");

    // ---------- Fehler ----------
    public static final String DATUM_FEHLT = Sprache.t("Gib zuerst Von und Bis ein.", "Enter From and To first.");
    public static final String ENDE_VOR_BEGINN = Sprache.t("Das Ende liegt vor dem Beginn.", "The end is before the start.");
    public static final String KEINE_EINSAETZE = Sprache.t("In diesem Zeitraum gibt es keine Einsätze.", "There are no shifts in this period.");
    public static final String NICHT_GESPEICHERT = Sprache.t("Die Datei konnte nicht gespeichert werden. Ist sie noch geöffnet oder schreibgeschützt? "
            + "Wähle einen anderen Namen oder Ordner.",
            "The file could not be saved. Is it still open or write-protected? "
            + "Choose another name or folder.");
    public static final String NICHT_ERZEUGT = Sprache.t("Das PDF konnte nicht erstellt werden.", "The PDF could not be created.");
    public static final String PFAD_KOPIEREN = Sprache.t("Pfad kopieren", "Copy path");

    public static String ordnerNichtGeoeffnet(String pfad) {
        return Sprache.englisch() ? "The folder could not be opened. The file is here: " + pfad
                : "Der Ordner ließ sich nicht öffnen. Die Datei liegt hier: " + pfad;
    }

    public static String gespeichert(String dateiname) {
        return Sprache.t("PDF gespeichert: ", "PDF saved: ") + dateiname + ".";
    }

    // ---------- PDF ----------
    public static final String TITEL = Sprache.t("Arbeitsstunden", "Working hours");
    public static final String SPALTE_DATUM = Sprache.t("Datum", "Date");
    public static final String SPALTE_TAG = Sprache.t("Wochentag", "Weekday");
    public static final String SPALTE_BEGINN = Sprache.t("Beginn", "Start");
    public static final String SPALTE_ENDE = Sprache.t("Ende", "End");
    public static final String SPALTE_DAUER = Sprache.t("Dauer", "Duration");
    public static final String SPALTE_JOB = Sprache.t("Job", "Job");
    public static final String SPALTE_WEG = Sprache.t("Wegzeit", "Travel");
    public static final String FUSSNOTE = Sprache.t("* Einsatz ohne gültige Uhrzeit, zählt 0 h.", "* Shift without a valid time, counts as 0 h.");
    public static final String ARBEITSZEIT_OHNE_WEG = Sprache.t("Arbeitszeit ohne Wegzeit", "Work time without travel");
    public static final String ARBEITSZEIT = Sprache.t("Arbeitszeit gesamt", "Total work time");
    public static final String WEGZEIT_GESAMT = Sprache.t("Wegzeit gesamt", "Total travel time");
    public static final String GESAMT_MIT_WEG = Sprache.t("Gesamt mit Wegzeit", "Total with travel");
    public static final String GESAMT_ALLE_JOBS = Sprache.t("Gesamt aller Jobs", "Total of all jobs");
    public static final String GESAMT = Sprache.t("Gesamt", "Total");
    public static final String NAME_ZEILE = Sprache.t("Name", "Name");
    public static final String ORT_DATUM = Sprache.t("Ort, Datum", "Place, date");
    public static final String UNTERSCHRIFT_FELD = Sprache.t("Unterschrift", "Signature");

    public static String zeitraum(LocalDate von, LocalDate bis) {
        return datum(von) + Sprache.t(" bis ", " to ") + datum(bis);
    }

    public static String zeile(String bezeichnung, String wert) {
        return bezeichnung + ": " + wert;
    }

    public static String gesamtVon(String job) {
        return GESAMT + " " + job;
    }

    public static String erstellt(LocalDate heute) {
        return Sprache.t("Erstellt am: ", "Created on: ") + datum(heute);
    }

    public static String seite(int nummer, int gesamt) {
        return Sprache.englisch() ? "Page " + nummer + " of " + gesamt : "Seite " + nummer + " von " + gesamt;
    }

    public static String woche(int kalenderwoche, LocalDate von, LocalDate bis) {
        return Sprache.englisch()
                ? "Week " + kalenderwoche + ", " + von.format(TAG_MONAT) + " to " + bis.format(TAG_MONAT)
                : "Woche " + kalenderwoche + ", " + von.format(TAG_MONAT) + " bis " + bis.format(TAG_MONAT);
    }

    public static String monatSumme(java.time.YearMonth monat) {
        return Sprache.t("Summe ", "Total ") + ArbeitRechnung.monatText(monat);
    }

    public static String datum(LocalDate datum) {
        return datum.format(DATUM);
    }

    public static String wochentag(LocalDate datum) {
        return DayOfWeek.from(datum).getDisplayName(TextStyle.FULL, Sprache.locale());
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
