package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Alle Texte des Fensters "Doppelte Versuche" und seiner Zeilen (Texte mit Zahlen sind Methoden). */
public final class DoppelteVersucheText {

    private DoppelteVersucheText() {
    }

    public static final String KNOPF = "Doppelte Versuche";
    public static final String KNOPF_TIPP = "Zeigt Versuche, die zweimal im Planer stehen: gleiches Modul, gleicher Tag, anderes Semester. "
            + "Du siehst erst eine Vorschau; gelöscht wird nur nach deiner Bestätigung.";
    public static final String TITEL = "Doppelte Versuche";
    public static final String LOESCHEN = "Doppelte löschen";
    public static final String SCHLIESSEN = "Schließen";
    public static final String LOESCHEN_TIPP = "Löscht die markierten Doppelten. Vorher wird eine Sicherung geschrieben.";
    public static final String NICHTS_MARKIERT = "Nichts markiert";
    public static final String SPALTE_LOESCHEN = "Löschen";
    public static final String SPALTE_MODUL = "Modul";
    public static final String SPALTE_TAG = "Prüfungstag";
    public static final String SPALTE_BEHALTEN = "Bleibt";
    public static final String SPALTE_DOPPELT = "Doppelt";
    public static final String SPALTE_HINWEIS = "Hinweis";
    public static final String HINWEIS_LOESCHBAR = "Gleicher Eintrag";
    public static final String HINWEIS_PRUEFEN = "Ergebnisse weichen ab, bitte selbst prüfen";
    public static final String ERKLAERUNG = "Diese Versuche stehen mit gleichem Modul und gleichem Tag in zwei Semestern. Links bleibt der Eintrag, "
            + "rechts steht der Doppelte. Gelöscht wird nichts, bis du bestätigst.";

    /** Bestätigungsfrage vor dem Löschen. */
    /** Runde 13c: die Frage ist der Titel, die Sicherung ein leiser Nachsatz. */
    public static DialogFrage frage(int anzahl) {
        return DialogFrage.von(anzahl == 1 ? "Einen doppelten Versuch löschen?" : anzahl + " doppelte Versuche löschen?",
                DialogFrage.leise("Vorher wird eine Sicherung geschrieben."));
    }

    public static String ergebnis(int geloescht, String sicherungName) {
        return (geloescht == 1 ? "Ein doppelter Versuch gelöscht." : geloescht + " doppelte Versuche gelöscht.")
                + " Sicherung: " + sicherungName + ".";
    }

    public static final String SICHERUNG_FEHLT = "Die Sicherung vor dem Löschen hat nicht geklappt. Es wurde nichts gelöscht.";

    /** Die Spalte "Bleibt" und "Doppelt": Semester, Termin und Ergebnis in einem Satz. */
    public static String versuch(String semester, int termin, Versuchsergebnis ergebnis, Double note) {
        return semester + (termin == 2 ? ", 2. Termin" : "") + ", " + ergebnis.getAnzeigename()
                + (note == null ? "" : " (" + String.format(Locale.GERMANY, "%.1f", note) + ")");
    }

    public static String tag(LocalDate datum) {
        return datum.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    /** Zeile "Doppelte Versuche" im Knopf des Kopfes, wenn welche da sind. */
    public static String knopf(int anzahl) {
        return KNOPF + " (" + anzahl + ")";
    }
}
