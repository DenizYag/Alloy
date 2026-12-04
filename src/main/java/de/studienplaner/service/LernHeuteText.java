package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Die Texte des Reiters "Heute" im Lern-Planer, des Nachholens und des Lernplan-Teils der Menü-Box "Dieses Semester"; Texte mit Zahlen sind Methoden. */
public final class LernHeuteText {

    private LernHeuteText() {
    }

    public static final String REITER_PLAENE = Sprache.t("Pläne", "Plans");
    public static final String REITER_HEUTE = Sprache.t("Heute", "Today");
    public static final String UEBERFAELLIG = Sprache.t("Überfällig", "Overdue");
    public static final String UEBERFAELLIG_TIPP = Sprache.t("Lerneinheiten vor heute und Blätter nach der Abgabe, nicht abgehakt, mit einer Prüfung vor dir.",
            "Study sessions before today and sheets past their deadline, not checked off, with an exam still ahead.");
    public static final String NICHTS_UEBERFAELLIG = Sprache.t("Nichts überfällig. Alle Einheiten vor heute sind erledigt oder gehören zu einer Prüfung, die vorbei ist.",
            "Nothing overdue. All sessions before today are done or belong to an exam that is over.");
    /** Der Knopf (Karte "Heute" im Menü und Reiter "Heute" im Lern-Planer) und der Titel des Fensters: überall derselbe Name. */
    public static final String NACHHOLEN = Sprache.t("Überfälliges nachholen", "Catch up on overdue");
    /** Der frühere Link in der Box "Lernfortschritt" (Runde 13: Überfälliges steht im Menü nur noch in der Karte "Heute"). */
    public static final String NACHHOLEN_LINK = Sprache.t("Nachholen ›", "Catch up ›");
    public static final String NACHHOLEN_TIPP = Sprache.t("Zeigt einen Vorschlag, wo du die überfälligen Einheiten nachholen kannst. Es wird nichts verschoben, bis du bestätigst.",
            "Shows a suggestion for where to catch up on the overdue sessions. Nothing is moved until you confirm.");
    public static final String NACHHOLEN_TITEL = NACHHOLEN;
    /** Höchstens zwei kurze Sätze; die Regeln des Verteilers stehen nicht hier (sie gelten ohnehin). */
    public static final String NACHHOLEN_ERKLAERUNG = Sprache.t("Überfällige Einheiten bekommen neue Termine. Es wird nichts gelöscht.",
            "Overdue sessions get new dates. Nothing is deleted.");
    /** Grund in der Zeile, wenn zwischen dem gewählten Tag und der Prüfung kein Tag liegt. */
    public static String grundKeinTag(LocalDate pruefung) {
        return Sprache.englisch() ? "No day left before the exam on " + tag(pruefung) + "." : "Bis zur Prüfung am " + tag(pruefung) + " bleibt kein Tag.";
    }

    /** Grund in der Zeile: gesucht wurde bis einen Tag vor die Prüfung, kein Tag hatte Platz. */
    public static String grundBisPruefung(LocalDate pruefung) {
        return Sprache.englisch() ? "No free slot before the exam on " + tag(pruefung) + "." : "Bis zur Prüfung am " + tag(pruefung) + " ist kein Platz frei.";
    }

    /** Grund in der Zeile bei Material mit laufender Frist: gesucht wurde bis zur Abgabe, kein Tag hatte Platz. */
    public static String grundBisAbgabe(LocalDate abgabe) {
        return Sprache.englisch() ? "No free slot before the deadline on " + tag(abgabe) + "." : "Bis zur Abgabe am " + tag(abgabe) + " ist kein Platz frei.";
    }

    /** Grund in der Zeile bei Material mit laufender Frist, wenn der gewählte Tag nach der Abgabe liegt. */
    public static String grundAbgabeVorbei(LocalDate abgabe) {
        return Sprache.englisch() ? "The deadline on " + tag(abgabe) + " is before the chosen day." : "Die Abgabe am " + tag(abgabe) + " liegt vor dem gewählten Tag.";
    }

    /**
     * Die eine Sammelzeile unter der Tabelle (null = keine): Einheiten ohne Platz zuerst, dann Einheiten über dem Tageslimit, sonst der Grund, warum heute kein
     * Platz mehr ist. Der Grund je Einheit steht in ihrer Zeile.
     */
    public static String sammelzeile(int ohnePlatz, int ueberLimit, String heuteGrund) {
        if (ohnePlatz > 0) {
            return "⚠ " + keinPlatzWarnung(ohnePlatz);
        }
        if (ueberLimit > 0) {
            return "⚠ " + limitWarnung(ueberLimit);
        }
        return heuteGrund == null ? null : "⚠ " + heuteKeinPlatz(heuteGrund);
    }
    public static final String AB_TITEL = Sprache.t("Nachholen ab", "Catch up from");
    public static final String LIMIT_SCHALTER = Sprache.t("Tageslimit überschreiten", "Exceed daily limit");
    /** Der Hinweis zum Schalter, ein kurzer Satz (gilt für jede Wahl bei „Nachholen ab“). */
    public static final String LIMIT_HINWEIS = Sprache.t("Das Tageslimit darf überschritten werden.", "The daily limit may be exceeded.");

    public static String abText(NachholenService.Ab ab) {
        return switch (ab) {
            case HEUTE -> Sprache.t("Heute", "Today");
            case MORGEN -> Sprache.t("Morgen", "Tomorrow");
            case IN_3_TAGEN -> Sprache.t("In 3 Tagen", "In 3 days");
            case IN_1_WOCHE -> Sprache.t("In 1 Woche", "In 1 week");
        };
    }

    /** Die Zeile, wenn bei "Heute" nicht alles heute Platz findet. */
    public static String heuteKeinPlatz(String grund) {
        return Sprache.t("Heute ist kein Platz mehr: ", "No room left today: ") + grund;
    }

    public static String limitWarnung(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "1 session is over the daily limit." : anzahl + " sessions are over the daily limit.";
        }
        return anzahl == 1 ? "1 Einheit liegt über dem Tageslimit." : anzahl + " Einheiten liegen über dem Tageslimit.";
    }

    public static final String VERSCHIEBEN = Sprache.t("Verschieben", "Move");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");
    public static final String KEIN_PLATZ = Sprache.t("Kein Platz bis zur Prüfung", "No room before the exam");
    public static final String NICHTS_ZU_VERSCHIEBEN = Sprache.t("Keine Einheit hat einen neuen Platz.", "No session has a new slot.");
    public static final String NICHTS_ZU_VERTEILEN = Sprache.t("Nichts zu verteilen.", "Nothing to reschedule.");
    public static final String SPALTE_MODUL = Sprache.t("Modul", "Module");
    public static final String SPALTE_EINHEIT = Sprache.t("Einheit", "Session");
    public static final String SPALTE_GEPLANT = Sprache.t("Geplant am", "Planned on");
    public static final String SPALTE_TAGE = Sprache.t("Überfällig", "Overdue");
    public static final String SPALTE_PRUEFUNG = Sprache.t("Prüfung", "Exam");
    public static final String SPALTE_NEU = Sprache.t("Neuer Platz", "New slot");
    public static final String FORTSCHRITT = Sprache.t("Fortschritt", "Progress");
    public static final String KEIN_PLAN = Sprache.t("Du hast noch keinen aktiven Lernplan. Lege im Reiter Pläne einen an.",
            "You have no active study plan yet. Create one on the Plans tab.");
    public static final String BOX_TITEL = Sprache.t("Lernplaner - Fortschritt", "Study planner - Progress");
    public static final String BOX_KEIN_PLAN = Sprache.t("Noch kein aktiver Lernplan.", "No active study plan yet.");
    public static final String BOX_OEFFNEN = Sprache.t("Zum Lern-Planer ›", "Go to study planner ›");

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter KURZ = DateTimeFormatter.ofPattern("dd.MM. HH:mm");

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }

    /** Der Abschnitt über den überfälligen Lerneinheiten und Blättern in der Karte "Heute". */
    public static final String UEBERFAELLIG_TITEL = Sprache.t("Überfällig", "Overdue");

    public static String tageUeberfaellig(long tage) {
        if (Sprache.englisch()) {
            return tage <= 0 ? "Since today" : tage == 1 ? "1 day" : tage + " days";
        }
        return tage <= 0 ? "Seit heute" : tage == 1 ? "1 Tag" : tage + " Tage"; // ein Blatt ist schon am Abgabetag überfällig
    }

    public static String ueberfaelligZeile(int anzahl) {
        return anzahl + Sprache.t(" überfällig", " overdue");
    }

    public static String frage(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "Move one session to its new slot?" : "Move " + anzahl + " sessions to their new slots?";
        }
        return anzahl == 1 ? "Eine Einheit an den neuen Platz verschieben?" : anzahl + " Einheiten an ihren neuen Platz verschieben?";
    }

    public static String verschoben(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "One session moved." : anzahl + " sessions moved.";
        }
        return anzahl == 1 ? "Eine Einheit verschoben." : anzahl + " Einheiten verschoben.";
    }

    /** Orange Zeile in der Vorschau (ein Satz): so viele Einheiten finden vor der Prüfung keinen Platz; der Grund steht in ihrer Zeile. */
    public static String keinPlatzWarnung(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "1 session has no slot." : anzahl + " sessions have no slot.";
        }
        return anzahl == 1 ? "1 Einheit hat keinen Platz." : anzahl + " Einheiten haben keinen Platz.";
    }

    /** Meldung nach dem Verschieben, wenn ein Teil keinen Platz hatte (Warnung). */
    public static String verschobenTeilweise(int verschoben, int ohnePlatz) {
        return verschoben(verschoben) + " " + keinPlatzWarnung(ohnePlatz);
    }

    /** Fortschritt des aktiven Plans: "34 % erledigt (12 von 35 Stunden)". */
    public static String fortschritt(int prozent, int erledigtMin, int geplantMin) {
        return Sprache.englisch() ? prozent + " % done (" + stunden(erledigtMin) + " of " + stunden(geplantMin) + " hours)"
                : prozent + " % erledigt (" + stunden(erledigtMin) + " von " + stunden(geplantMin) + " Stunden)";
    }

    public static String heuteZeile(int geplant, int erledigt) {
        if (Sprache.englisch()) {
            return geplant == 0 ? "No study session planned today." : "Today: " + erledigt + " of " + geplant + " sessions done.";
        }
        return geplant == 0 ? "Heute keine Lerneinheit geplant." : "Heute: " + erledigt + " von " + geplant + " Einheiten erledigt.";
    }

    private static String stunden(int minuten) {
        double h = minuten / 60.0;
        return h == Math.rint(h) ? String.valueOf((int) h) : String.format(Sprache.locale(), "%.1f", h);
    }
}
