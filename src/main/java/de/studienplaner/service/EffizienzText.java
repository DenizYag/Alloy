package de.studienplaner.service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Phase 2 (Gruppe C): die Texte von Schnellsuche, Schnellerfassung, Monatsabschluss und Erinnerungen. Texte mit Zahlen sind Methoden.
 * Keine Beträge und keine Gesundheitswerte (Meldungen und Tray).
 */
public final class EffizienzText {

    private EffizienzText() {
    }

    // ---------- Schnellsuche (Strg + K)

    public static final String SUCHE_PLATZHALTER = Sprache.t("Suchen: Module, Termine, Notizen, Seiten", "Search: modules, events, notes, pages");
    public static final String SUCHE_LEER = Sprache.t("Nichts gefunden.", "Nothing found.");
    public static final String SUCHE_HINWEIS = Sprache.t("↑ ↓ wählen, Enter öffnet, Esc schließt", "↑ ↓ select, Enter opens, Esc closes");

    // ---------- Schnellerfassung (Strg + N)

    public static final String ERFASSUNG_TITEL = Sprache.t("Schnell erfassen", "Quick add");
    public static final String ERFASSUNG_NICHTS = Sprache.t("Hier gibt es nichts schnell zu erfassen. Schalte einen Bereich ein (Finanzen, Notizen, Arbeit oder Lern-Planer).",
            "There is nothing to quick-add here. Switch on an area (Finances, Notes, Work or Study planner).");
    public static final String ART = Sprache.t("Was", "What");
    public static final String AUSGABE = Sprache.t("Ausgabe", "Expense");
    public static final String TODO = Sprache.t("To-do", "To-do");
    public static final String EINSATZ = Sprache.t("Einsatz", "Shift");
    public static final String LERNEINHEIT = Sprache.t("Lerneinheit", "Study session");
    public static final String DATUM = Sprache.t("Datum", "Date");
    public static final String BETRAG = Sprache.t("Betrag", "Amount");
    public static final String KATEGORIE = Sprache.t("Kategorie", "Category");
    public static final String NOTIZ = Sprache.t("Empfänger oder Zweck", "Payee or purpose");
    public static final String TEXT = Sprache.t("Aufgabe", "Task");
    public static final String FAELLIG = Sprache.t("Fällig am", "Due on");
    public static final String JOB_PROFIL = Sprache.t("Job-Profil", "Job profile");
    public static final String MODUL = Sprache.t("Modul", "Module");
    public static final String BEGINN = Sprache.t("Beginn", "Start");
    public static final String ENDE = Sprache.t("Ende", "End");
    public static final String SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String BETRAG_FEHLT = Sprache.t("Trag einen Betrag ein.", "Enter an amount.");
    public static final String TEXT_FEHLT = Sprache.t("Trag die Aufgabe ein.", "Enter the task.");
    public static final String DATUM_FEHLT = Sprache.t("Wähle ein Datum.", "Choose a date.");
    public static final String ZEIT_FEHLT = Sprache.t("Trag Beginn und Ende ein (zum Beispiel 09:00).", "Enter start and end (for example 09:00).");
    public static final String JOB_FEHLT = Sprache.t("Wähle ein Job-Profil.", "Choose a job profile.");
    public static final String MODUL_FEHLT = Sprache.t("Wähle ein Modul.", "Choose a module.");

    /** Erfolg nach dem Speichern; nennt nur die Art, nie einen Betrag. */
    public static String gespeichert(String art) {
        return art + Sprache.t(" gespeichert.", " saved.");
    }

    // ---------- Monatsabschluss

    public static final String ABSCHLUSS_SCHLIESSEN = Sprache.t("Für diesen Monat schließen", "Close this month");
    public static final String ABSCHLUSS_SPAETER = Sprache.t("Später", "Later");
    public static final String ABSCHLUSS_OEFFNEN = Sprache.t("Öffnen ›", "Open ›");
    public static final String ABSCHLUSS_ABHAKEN = Sprache.t("Als erledigt abhaken", "Mark as done");
    public static final String ABSCHLUSS_ZURUECK = Sprache.t("Haken entfernen", "Remove check mark");

    public static String abschlussTitel(YearMonth monat) {
        return Sprache.t("Monatsabschluss ", "Month-end review ") + ArbeitRechnung.monatText(monat);
    }

    public static String abschlussStand(long erledigt, int alle) {
        return Sprache.englisch() ? erledigt + " of " + alle + " done" : erledigt + " von " + alle + " erledigt";
    }

    public static String einsaetzeOhneStatus(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        if (Sprache.englisch()) {
            return anzahl == 0 ? "All shifts in " + m + " have a status"
                    : (anzahl == 1 ? "1 shift" : anzahl + " shifts") + " in " + m + " without a status";
        }
        return anzahl == 0 ? "Alle Einsätze im " + m + " haben einen Status"
                : (anzahl == 1 ? "1 Einsatz" : anzahl + " Einsätze") + " im " + m + " ohne Status";
    }

    public static String lohnOffen(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        if (Sprache.englisch()) {
            return anzahl == 0 ? "Pay for " + m + " received"
                    : "Pay for " + m + " not received yet (" + (anzahl == 1 ? "1 job profile" : anzahl + " job profiles") + ")";
        }
        return anzahl == 0 ? "Lohn und Gehalt für " + m + " erhalten"
                : "Lohn oder Gehalt für " + m + " noch nicht erhalten (" + (anzahl == 1 ? "1 Job-Profil" : anzahl + " Job-Profile") + ")";
    }

    public static String kontoauszug(boolean importiert, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        if (Sprache.englisch()) {
            return importiert ? "Bank statement for " + m + " imported" : "Bank statement for " + m + " not imported yet";
        }
        return importiert ? "Kontoauszug für " + m + " importiert" : "Kontoauszug für " + m + " noch nicht importiert";
    }

    public static String budgetsUeber(long anzahl, YearMonth monat) {
        String m = ArbeitRechnung.monatText(monat);
        if (Sprache.englisch()) {
            return anzahl == 0 ? "All budgets in " + m + " kept"
                    : (anzahl == 1 ? "1 budget" : anzahl + " budgets") + " exceeded in " + m;
        }
        return anzahl == 0 ? "Alle Budgets im " + m + " eingehalten"
                : (anzahl == 1 ? "1 Budget" : anzahl + " Budgets") + " im " + m + " überschritten";
    }

    // ---------- Erinnerungen im Tray

    public static final String FRIST_MORGEN = Sprache.t("Frist morgen", "Deadline tomorrow");
    public static final String EINSAETZE_GESTERN = Sprache.t("Einsätze von gestern ohne Status", "Yesterday's shifts without a status");

    private static final DateTimeFormatter WANN = DateTimeFormatter.ofPattern("dd.MM., HH:mm", Sprache.locale());
    private static final String[] TAGE = Sprache.englisch()
            ? new String[] {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}
            : new String[] {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};

    public static String klausurIn(long tage) {
        if (Sprache.englisch()) {
            return tage == 1 ? "Exam tomorrow" : "Exam in " + tage + " days";
        }
        return tage == 1 ? "Klausur morgen" : "Klausur in " + tage + " Tagen";
    }

    /** „Analysis I, Mo 30.11., 10:00“. */
    public static String wasWann(String was, LocalDateTime wann) {
        return (was == null ? "" : was + ", ") + TAGE[wann.getDayOfWeek().getValue() - 1] + " " + WANN.format(wann);
    }

    public static String einsaetzeGestern(int anzahl) {
        if (Sprache.englisch()) {
            return (anzahl == 1 ? "1 shift needs" : anzahl + " shifts need") + " a status. Open Work › Shifts.";
        }
        return (anzahl == 1 ? "1 Einsatz braucht" : anzahl + " Einsätze brauchen") + " einen Status. Öffne Arbeit › Einsätze.";
    }
}
