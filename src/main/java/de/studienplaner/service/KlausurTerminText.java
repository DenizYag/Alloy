package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;

import java.util.List;

/** Alle Texte des Klausur-Termin-Imports (und des Felds "Art") an einer Stelle; Texte mit Zahlen sind Methoden. */
public final class KlausurTerminText {

    private KlausurTerminText() {
    }

    /** Die Tipp-Zeile unter Klausur-Planer, Klausurübersicht und Versuchstabelle: Datum, Uhrzeit und Ort ändert man nur im Formular. */
    public static final String TABELLE_TIPP = Sprache.t("Doppelklick auf eine Zeile öffnet alle Angaben.", "Double-click a row to open all details.");
    /** Runde 15: Klausurübersicht mit Lern-Planer: wo die Klausur-Bereitschaft steht. */
    public static final String UEBERSICHT_TIPP = TABELLE_TIPP + Sprache.t(" Ist keine Klausur gewählt, steht rechts die Bereitschaft.",
            " If no exam is selected, readiness shows on the right.");

    public static final String ART = Sprache.t("Art", "Type");
    public static final String TITEL = Sprache.t("Klausur-Termin-Import (Stine)", "Exam date import (Stine)");
    public static final String KNOPF = Sprache.t("Klausur-Termin-Import (Stine)", "Exam date import (Stine)");
    public static final String HINWEIS_TERMINE = Sprache.t("Du kannst Prüfungstermine aus Stine übernehmen.", "You can import exam dates from Stine.");
    /** Wo ein Knopf steht, ist der Hinweis sein Tooltip (daneben kein Text-Link). */
    public static final String KNOPF_TIPP = HINWEIS_TERMINE;
    /** Der Satz als Link für Texte mit {@code VerweisText}. */
    public static final String HINWEIS_LINK = "[" + HINWEIS_TERMINE + "|KLAUSUR_IMPORT]";
    public static final String OPTIONEN_ERKLAERUNG = Sprache.t("Prüfungstermine aus „Meine Prüfungen“ in Stine.",
            "Exam dates from “Meine Prüfungen” in Stine.");
    public static final String LINK = Sprache.t("Zum Klausur-Termin-Import", "Go to exam date import");

    public static final String SCHRITT_TEXT = Sprache.t("1 Text", "1 Text");
    public static final String SCHRITT_VORSCHAU = Sprache.t("2 Vorschau", "2 Preview");
    public static final String SCHRITT_ERGEBNIS = Sprache.t("3 Ergebnis", "3 Result");

    /** Die Wegbeschreibung wie beim Leistungskonto ({@code ImportText.HILFE_KONTO_SCHRITTE}): gleicher Satzbau. */
    public static final List<String> HILFE_SCHRITTE = List.of(
            Sprache.t("Fahre in Stine oben mit der Maus über „Studium“.", "In Stine, hover over “Studium” at the top."),
            Sprache.t("Klicke dann unter „Prüfungen“ auf „Meine Prüfungen“ und wähle das Semester.",
                    "Then click “Meine Prüfungen” under “Prüfungen” and choose the semester."),
            Sprache.t("Drücke dort Strg + A und Strg + C und füge den Text hier ein.", "Press Ctrl + A and Ctrl + C there and paste the text here."),
            Sprache.t("Die ganze Seite darf dabei mit; die App ignoriert den Rest.", "The whole page is fine; the app ignores the rest."));
    public static final String ANLEITUNG = Sprache.t("So findest du deine Prüfungstermine: ", "How to find your exam dates: ") + String.join(" ", HILFE_SCHRITTE);
    public static final String KEINE_PRUEFUNG = Sprache.t("Das sieht nicht nach „Meine Prüfungen“ aus. Kopiere den Text aus Stine noch einmal vollständig.",
            "This does not look like “Meine Prüfungen”. Copy the full text from Stine again.");
    public static final String NICHT_GELESEN = Sprache.t("Der Text konnte nicht gelesen werden. Kopiere den ganzen Text aus Stine noch einmal und füge ihn ein.",
            "The text could not be read. Copy the whole text from Stine again and paste it.");
    public static final String FEHLER_TIPP = Sprache.t("Füge den Text noch einmal ein.", "Paste the text again.");
    public static final String WEITER_GRUND_LIEST = Sprache.t("Der Text wird noch gelesen.", "The text is still being read.");
    public static final String WEITER_GRUND_FEHLER = Sprache.t("Der Text konnte nicht gelesen werden. Füge ihn noch einmal ein.",
            "The text could not be read. Paste it again.");

    public static String gelesen(int pruefungen, long ohneTermin) {
        if (Sprache.englisch()) {
            return "Meine Prüfungen read: " + pruefungen + (pruefungen == 1 ? " exam, " : " exams, ") + ohneTermin + " without a date.";
        }
        return "Meine Prüfungen gelesen: " + pruefungen + (pruefungen == 1 ? " Prüfung, " : " Prüfungen, ") + ohneTermin + " ohne Termin.";
    }

    public static final String DATENSCHUTZ = Sprache.t("Der Text wird nicht gespeichert. Dein Name aus der Überschrift wird nie gelesen.",
            "The text is not saved. Your name in the heading is never read.");
    public static final String WEITER = Sprache.t("Weiter", "Next");
    public static final String UEBERNEHMEN = Sprache.t("Übernehmen", "Apply");
    public static final String ZURUECK = Sprache.t("Zurück", "Back");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String ZUR_UEBERSICHT = Sprache.t("Zur Klausurübersicht", "Go to exam overview");

    public static final String GRUND_LEER = Sprache.t("Füge zuerst den Text aus Stine ein.", "Paste the text from Stine first.");
    public static final String GRUND_FEHLER = Sprache.t("Eine gewählte Zeile hat noch einen Fehler. Behebe ihn oder nimm den Haken weg.",
            "A selected row still has an error. Fix it or clear the checkmark.");
    public static final String GRUND_NICHTS_ZU_TUN = Sprache.t("Wähle mindestens eine Zeile, die übernommen werden kann.",
            "Select at least one row that can be applied.");

    public static final String KOPF_HAKEN = Sprache.t("Wählen", "Select");
    public static final String KOPF_HAKEN_TIPP = Sprache.t("Alle wählbaren Zeilen an oder aus.", "Select or clear all selectable rows.");
    public static final String KOPF_MODUL = Sprache.t("Modul", "Module");
    public static final String KOPF_DATUM = Sprache.t("Datum", "Date");
    public static final String KOPF_UHRZEIT = Sprache.t("Uhrzeit", "Time");
    public static final String KOPF_ORT = Sprache.t("Ort", "Location");
    public static final String KOPF_VERSUCH = Sprache.t("Versuch", "Attempt");
    public static final String KOPF_TERMIN = Sprache.t("Termin", "Date slot");
    public static final String KOPF_STATUS = Sprache.t("Status", "Status");

    public static final String NEUES_MODUL = Sprache.t("Neues Modul anlegen", "Create new module");
    public static final String ERSETZEN = Sprache.t("Ersetzen?", "Replace?");
    public static final String ART_DES_MODULS = Sprache.t("Art des Moduls", "Module type");
    public static final String OHNE_TERMIN_HINWEIS = Sprache.t("Termin selbst beantragen", "Request a date yourself");

    public static final String QUICK_TITEL = Sprache.t("Neues Modul anlegen", "Create new module");
    public static final String QUICK_NAME = Sprache.t("Name", "Name");
    public static final String QUICK_KUERZEL = Sprache.t("Kürzel", "Code");
    public static final String QUICK_PUNKTE = Sprache.t("Punkte", "Points");
    public static final String QUICK_HINWEIS = Sprache.t("Alles andere trägst du später in den Modulen ein.", "You can fill in everything else later under Modules.");
    public static final String QUICK_ANLEGEN = Sprache.t("Anlegen", "Create");
    public static final String QUICK_PUNKTE_FEHLT = Sprache.t("Trage die Punkte als ganze Zahl ein.", "Enter the points as a whole number.");

    public static final String ART_WARNUNG_TITEL = Sprache.t("Modul-Art anpassen?", "Adjust module type?"); // Runde 13c: die Frage ist der Titel
    public static final String ART_WEITER = Sprache.t("Weiter (Modul-Art wird angepasst)", "Next (module type is adjusted)");
    public static final String ART_NOCHMAL = Sprache.t("Nochmal bearbeiten", "Edit again");

    public static String artAbweichung(String modulArt, String neueArt) {
        return Sprache.englisch() ? "The type (" + neueArt + ") differs from the module type (" + modulArt + ")."
                : "Die Art (" + neueArt + ") weicht von der Art des Moduls (" + modulArt + ") ab.";
    }

    public static String artWarnung(List<String> zeilen) {
        return Sprache.t("Abweichende Art:\n", "Different type:\n") + String.join("\n", zeilen);
    }

    public static String artZeile(String modul, String modulArt, String neueArt) {
        return Sprache.englisch() ? modul + ": module type " + modulArt + ", new type " + neueArt
                : modul + ": Modul-Art " + modulArt + ", neue Art " + neueArt;
    }

    public static String alleInsAktuelle(String semester) {
        return Sprache.englisch() ? "Everything goes into " + semester + ". For other semesters, choose a different semester above."
                : "Alles kommt in " + semester + ". Für andere Semester wähle oben ein anderes Semester.";
    }

    public static final String SEMESTER_AUS_TEXT = Sprache.t("Aus dem Text übernommenes Semester", "Semester taken from the text");

    public static String semesterNichtImVerlauf(String text) {
        return Sprache.englisch() ? "Semester " + text + " from the text is not in your study timeline. Choose a semester."
                : "Semester " + text + " aus dem Text liegt nicht in deinem Studienverlauf. Wähle ein Semester.";
    }

    /** Der Platzhalter für ein Modul, das es nicht gibt: "99-001 (nicht angelegt)". */
    public static String nichtAngelegt(String kuerzel) {
        return kuerzel + Sprache.t(" (nicht angelegt)", " (not created)");
    }

    public static String semesterWiderspruch(String beschriftung, String daten) {
        return Sprache.englisch() ? "The label says " + beschriftung + ", the exam data is in " + daten + ". The label applies (" + beschriftung + ")."
                : "Die Beschriftung nennt " + beschriftung + ", die Prüfdaten liegen in " + daten + ". Es gilt die Beschriftung (" + beschriftung + ").";
    }

    public static final String SEMESTER = Sprache.t("Semester", "Semester");
    public static final String SEMESTER_TIPP = Sprache.t("In dieses Semester kommen alle Termine. Die Prüfungsphase des Semesters bestimmt, welche Tage wählbar sind.",
            "All dates go into this semester. The semester's exam period decides which days can be chosen.");

    public static final String UEBERSCHREIBEN_TITEL = Sprache.t("Diese Einträge ändern?", "Change these entries?"); // Runde 13c: die Frage ist der Titel
    public static final String UEBERSCHREIBEN_KOPF = Sprache.t("Überschrieben, ersetzt oder Nicht bestanden:", "Overwritten, replaced or Failed:");
    public static final String UEBERSCHREIBEN_WEITER = Sprache.t("Weiter", "Next");
    public static final String UEBERSCHREIBEN_NOCHMAL = Sprache.t("Nochmal bearbeiten", "Edit again");

    public static String ueberschreibung(List<String> zeilen) {
        return UEBERSCHREIBEN_KOPF + "\n" + String.join("\n", zeilen);
    }

    /** Eine Zeile der Warnliste: was am vorhandenen Eintrag überschrieben wird und was danach gilt. */
    public static String ueberschreibt(String modul, int altTermin, java.time.LocalDate altDatum, String altErgebnis, int neuTermin,
                                       java.time.LocalDate neuDatum, boolean verschiebt, boolean terminAendert) {
        java.time.format.DateTimeFormatter tag = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");
        StringBuilder s = new StringBuilder(modul).append(": ");
        if (Sprache.englisch()) {
            s.append("date slot ").append(altTermin);
            s.append(altDatum == null ? " (no date" : " (" + tag.format(altDatum));
            s.append(altErgebnis == null ? ")" : ", " + altErgebnis + ")");
            s.append(verschiebt ? " is moved to " : " is replaced by ").append(neuDatum == null ? "a date slot without a date" : tag.format(neuDatum));
            s.append(verschiebt ? "." : ".");
            if (altErgebnis != null) {
                s.append(" The result is deleted and the attempt is planned again afterwards.");
            }
            if (terminAendert) {
                s.append(" It becomes date slot ").append(neuTermin).append(".");
            }
            return s.toString();
        }
        s.append(altTermin).append(". Termin");
        s.append(altDatum == null ? " (ohne Datum" : " (" + tag.format(altDatum));
        s.append(altErgebnis == null ? ")" : ", " + altErgebnis + ")");
        s.append(verschiebt ? " wird auf " : " wird durch ").append(neuDatum == null ? "einen Termin ohne Datum" : tag.format(neuDatum));
        s.append(verschiebt ? " verschoben." : " ersetzt.");
        if (altErgebnis != null) {
            s.append(" Das Ergebnis wird gelöscht, der Versuch ist danach wieder geplant.");
        }
        if (terminAendert) {
            s.append(" Er wird der ").append(neuTermin).append(". Termin.");
        }
        return s.toString();
    }

    public static String ergebnis(KlausurTerminImportService.Zusammenfassung z) {
        return Sprache.englisch() ? z.uebernommen() + " dates applied, " + z.uebersprungen() + " skipped, " + z.gesperrt() + " blocked."
                : z.uebernommen() + " Termine übernommen, " + z.uebersprungen() + " übersprungen, " + z.gesperrt() + " gesperrt.";
    }

    public static final String VERSUCH_FEHLT = Sprache.t("Wähle die Nummer des Versuchs.", "Choose the attempt number.");
    public static final String VERSUCH_ANZEIGE_TIPP = Sprache.t("Nummer des vorhandenen Eintrags. Sie wird berechnet und nicht gespeichert.",
            "Number of the existing entry. It is calculated and not saved.");

    public static String artName(Pruefungsform form) {
        return form == null ? Pruefungsform.KLAUSUR.getAnzeigename() : form.getAnzeigename();
    }
}
