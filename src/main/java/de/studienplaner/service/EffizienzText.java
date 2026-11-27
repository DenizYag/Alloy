package de.studienplaner.service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Phase 2 (Gruppe C): die Texte von Schnellsuche, Schnellerfassung, Monatsabschluss und Erinnerungen. Texte mit Zahlen sind Methoden.
 * Keine Beträge und keine Gesundheitswerte (Meldungen und Tray).
 */
public final class EffizienzText {

    private EffizienzText() {
    }

    // ---------- Schnellsuche (Strg + K)

    public static final String SUCHE_PLATZHALTER = "Suchen: Module, Termine, Notizen, Seiten";
    public static final String SUCHE_LEER = "Nichts gefunden.";
    public static final String SUCHE_HINWEIS = "↑ ↓ wählen, Enter öffnet, Esc schließt";

    // ---------- Schnellerfassung (Strg + N)

    public static final String ERFASSUNG_TITEL = "Schnell erfassen";
    public static final String ERFASSUNG_NICHTS = "Hier gibt es nichts schnell zu erfassen. Schalte einen Bereich ein (Finanzen, Notizen, Arbeit oder Lern-Planer).";
    public static final String ART = "Was";
    public static final String AUSGABE = "Ausgabe";
    public static final String TODO = "To-do";
    public static final String EINSATZ = "Einsatz";
    public static final String LERNEINHEIT = "Lerneinheit";
    public static final String DATUM = "Datum";
    public static final String BETRAG = "Betrag";
    public static final String KATEGORIE = "Kategorie";
    public static final String NOTIZ = "Empfänger oder Zweck";
    public static final String TEXT = "Aufgabe";
    public static final String FAELLIG = "Fällig am";
    public static final String JOB_PROFIL = "Job-Profil";
    public static final String MODUL = "Modul";
    public static final String BEGINN = "Beginn";
    public static final String ENDE = "Ende";
    public static final String SPEICHERN = "Speichern";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String BETRAG_FEHLT = "Trag einen Betrag ein.";
    public static final String TEXT_FEHLT = "Trag die Aufgabe ein.";
    public static final String DATUM_FEHLT = "Wähle ein Datum.";
    public static final String ZEIT_FEHLT = "Trag Beginn und Ende ein (zum Beispiel 09:00).";
    public static final String JOB_FEHLT = "Wähle ein Job-Profil.";
    public static final String MODUL_FEHLT = "Wähle ein Modul.";

    /** Erfolg nach dem Speichern; nennt nur die Art, nie einen Betrag. */
    public static String gespeichert(String art) {
        return art + " gespeichert.";
    }

    // ---------- Monatsabschluss

    public static final String ABSCHLUSS_SCHLIESSEN = "Für diesen Monat schließen";
    public static final String ABSCHLUSS_SPAETER = "Später";
    public static final String ABSCHLUSS_OEFFNEN = "Öffnen ›";
    public static final String ABSCHLUSS_ABHAKEN = "Als erledigt abhaken";
    public static final String ABSCHLUSS_ZURUECK = "Haken entfernen";

    public static String abschlussTitel(YearMonth monat) {
        return "Monatsabschluss " + ArbeitRechnung.monatText(monat);
    }

    public static String abschlussStand(long erledigt, int alle) {
        return erledigt + " von " + alle + " erledigt";
    }

    public static String einsaetzeOhneStatus(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        return anzahl == 0 ? "Alle Einsätze im " + m + " haben einen Status"
                : (anzahl == 1 ? "1 Einsatz" : anzahl + " Einsätze") + " im " + m + " ohne Status";
    }

    public static String lohnOffen(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        return anzahl == 0 ? "Lohn und Gehalt für " + m + " erhalten"
                : "Lohn oder Gehalt für " + m + " noch nicht erhalten (" + (anzahl == 1 ? "1 Job-Profil" : anzahl + " Job-Profile") + ")";
    }

    public static String kontoauszug(boolean importiert, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        return importiert ? "Kontoauszug für " + m + " importiert" : "Kontoauszug für " + m + " noch nicht importiert";
    }

    public static String budgetsUeber(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        return anzahl == 0 ? "Alle Budgets im " + m + " eingehalten"
                : (anzahl == 1 ? "1 Budget" : anzahl + " Budgets") + " im " + m + " überschritten";
    }

    // ---------- Erinnerungen im Tray

    public static final String FRIST_MORGEN = "Frist morgen";
    public static final String EINSAETZE_GESTERN = "Einsätze von gestern ohne Status";

    private static final DateTimeFormatter WANN = DateTimeFormatter.ofPattern("dd.MM., HH:mm", Locale.GERMAN);
    private static final String[] TAGE = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    public static String klausurIn(long tage) {
        return tage == 1 ? "Klausur morgen" : "Klausur in " + tage + " Tagen";
    }

    /** „Analysis I, Mo 30.11., 10:00“. */
    public static String wasWann(String was, LocalDateTime wann) {
        return (was == null ? "" : was + ", ") + TAGE[wann.getDayOfWeek().getValue() - 1] + " " + WANN.format(wann);
    }

    public static String einsaetzeGestern(int anzahl) {
        return (anzahl == 1 ? "1 Einsatz braucht" : anzahl + " Einsätze brauchen") + " einen Status. Öffne Arbeit › Einsätze.";
    }
}
