package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Alle Texte des Fensters "Doppelte Versuche" und seiner Zeilen (Texte mit Zahlen sind Methoden). */
public final class DoppelteVersucheText {

    private DoppelteVersucheText() {
    }

    public static final String KNOPF = Sprache.t("Doppelte Versuche", "Duplicate attempts");
    public static final String KNOPF_TIPP = Sprache.t("Zeigt Versuche, die zweimal im Planer stehen: gleiches Modul, gleicher Tag, anderes Semester. "
            + "Du siehst erst eine Vorschau; gelöscht wird nur nach deiner Bestätigung.",
            "Shows attempts that appear twice in the planner: same module, same day, different semester. "
            + "You see a preview first; nothing is deleted without your confirmation.");
    public static final String TITEL = Sprache.t("Doppelte Versuche", "Duplicate attempts");
    public static final String LOESCHEN = Sprache.t("Doppelte löschen", "Delete duplicates");
    public static final String SCHLIESSEN = Sprache.t("Schließen", "Close");
    public static final String LOESCHEN_TIPP = Sprache.t("Löscht die markierten Doppelten. Vorher wird eine Sicherung geschrieben.",
            "Deletes the marked duplicates. A backup is written first.");
    public static final String NICHTS_MARKIERT = Sprache.t("Nichts markiert", "Nothing marked");
    public static final String SPALTE_LOESCHEN = Sprache.t("Löschen", "Delete");
    public static final String SPALTE_MODUL = Sprache.t("Modul", "Module");
    public static final String SPALTE_TAG = Sprache.t("Prüfungstag", "Exam day");
    public static final String SPALTE_BEHALTEN = Sprache.t("Bleibt", "Kept");
    public static final String SPALTE_DOPPELT = Sprache.t("Doppelt", "Duplicate");
    public static final String SPALTE_HINWEIS = Sprache.t("Hinweis", "Note");
    public static final String HINWEIS_LOESCHBAR = Sprache.t("Gleicher Eintrag", "Same entry");
    public static final String HINWEIS_PRUEFEN = Sprache.t("Ergebnisse weichen ab, bitte selbst prüfen", "Results differ, please check yourself");
    public static final String ERKLAERUNG = Sprache.t("Diese Versuche stehen mit gleichem Modul und gleichem Tag in zwei Semestern. Links bleibt der Eintrag, "
            + "rechts steht der Doppelte. Gelöscht wird nichts, bis du bestätigst.",
            "These attempts appear with the same module and day in two semesters. The entry on the left stays, "
            + "the duplicate is on the right. Nothing is deleted until you confirm.");

    /** Bestätigungsfrage vor dem Löschen. */
    /** Runde 13c: die Frage ist der Titel, die Sicherung ein leiser Nachsatz. */
    public static DialogFrage frage(int anzahl) {
        String titel = Sprache.englisch()
                ? (anzahl == 1 ? "Delete one duplicate attempt?" : "Delete " + anzahl + " duplicate attempts?")
                : (anzahl == 1 ? "Einen doppelten Versuch löschen?" : anzahl + " doppelte Versuche löschen?");
        return DialogFrage.von(titel, DialogFrage.leise(Sprache.t("Vorher wird eine Sicherung geschrieben.", "A backup is written first.")));
    }

    public static String ergebnis(int geloescht, String sicherungName) {
        String text = Sprache.englisch()
                ? (geloescht == 1 ? "One duplicate attempt deleted." : geloescht + " duplicate attempts deleted.")
                : (geloescht == 1 ? "Ein doppelter Versuch gelöscht." : geloescht + " doppelte Versuche gelöscht.");
        return text + Sprache.t(" Sicherung: ", " Backup: ") + sicherungName + ".";
    }

    public static final String SICHERUNG_FEHLT = Sprache.t("Die Sicherung vor dem Löschen hat nicht geklappt. Es wurde nichts gelöscht.",
            "The backup before deleting failed. Nothing was deleted.");

    /** Die Spalte "Bleibt" und "Doppelt": Semester, Termin und Ergebnis in einem Satz. */
    public static String versuch(String semester, int termin, Versuchsergebnis ergebnis, Double note) {
        // Deutsch Komma, Englisch Punkt als Dezimaltrenner
        Locale zahlLocale = Sprache.englisch() ? Locale.ENGLISH : Locale.GERMANY;
        return semester + (termin == 2 ? Sprache.t(", 2. Termin", ", 2nd date") : "") + ", " + ergebnis.getAnzeigename()
                + (note == null ? "" : " (" + String.format(zahlLocale, "%.1f", note) + ")");
    }

    public static String tag(LocalDate datum) {
        return datum.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    /** Zeile "Doppelte Versuche" im Knopf des Kopfes, wenn welche da sind. */
    public static String knopf(int anzahl) {
        return KNOPF + " (" + anzahl + ")";
    }
}
