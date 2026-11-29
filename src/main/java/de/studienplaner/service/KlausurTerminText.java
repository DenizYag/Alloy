package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;

import java.util.List;

/** Alle Texte des Klausur-Termin-Imports (und des Felds "Art") an einer Stelle; Texte mit Zahlen sind Methoden. */
public final class KlausurTerminText {

    private KlausurTerminText() {
    }

    /** Die Tipp-Zeile unter Klausur-Planer, Klausurübersicht und Versuchstabelle: Datum, Uhrzeit und Ort ändert man nur im Formular. */
    public static final String TABELLE_TIPP = "Doppelklick auf eine Zeile öffnet alle Angaben.";
    /** Runde 15: Klausurübersicht mit Lern-Planer: wo die Klausur-Bereitschaft steht. */
    public static final String UEBERSICHT_TIPP = TABELLE_TIPP + " Ist keine Klausur gewählt, steht rechts die Bereitschaft.";

    public static final String ART = "Art";
    public static final String TITEL = "Klausur-Termin-Import (Stine)";
    public static final String KNOPF = "Klausur-Termin-Import (Stine)";
    public static final String HINWEIS_TERMINE = "Du kannst Prüfungstermine aus Stine übernehmen.";
    /** Wo ein Knopf steht, ist der Hinweis sein Tooltip (daneben kein Text-Link). */
    public static final String KNOPF_TIPP = HINWEIS_TERMINE;
    /** Der Satz als Link für Texte mit {@code VerweisText}. */
    public static final String HINWEIS_LINK = "[" + HINWEIS_TERMINE + "|KLAUSUR_IMPORT]";
    public static final String OPTIONEN_ERKLAERUNG = "Prüfungstermine aus „Meine Prüfungen“ in Stine.";
    public static final String LINK = "Zum Klausur-Termin-Import";

    public static final String SCHRITT_TEXT = "1 Text";
    public static final String SCHRITT_VORSCHAU = "2 Vorschau";
    public static final String SCHRITT_ERGEBNIS = "3 Ergebnis";

    /** Die Wegbeschreibung wie beim Leistungskonto ({@code ImportText.HILFE_KONTO_SCHRITTE}): gleicher Satzbau. */
    public static final List<String> HILFE_SCHRITTE = List.of("Fahre in Stine oben mit der Maus über „Studium“.",
            "Klicke dann unter „Prüfungen“ auf „Meine Prüfungen“ und wähle das Semester.",
            "Drücke dort Strg + A und Strg + C und füge den Text hier ein.", "Die ganze Seite darf dabei mit; die App ignoriert den Rest.");
    public static final String ANLEITUNG = "So findest du deine Prüfungstermine: " + String.join(" ", HILFE_SCHRITTE);
    public static final String KEINE_PRUEFUNG = "Das sieht nicht nach „Meine Prüfungen“ aus. Kopiere den Text aus Stine noch einmal vollständig.";
    public static final String NICHT_GELESEN = "Der Text konnte nicht gelesen werden. Kopiere den ganzen Text aus Stine noch einmal und füge ihn ein.";
    public static final String FEHLER_TIPP = "Füge den Text noch einmal ein.";
    public static final String WEITER_GRUND_LIEST = "Der Text wird noch gelesen.";
    public static final String WEITER_GRUND_FEHLER = "Der Text konnte nicht gelesen werden. Füge ihn noch einmal ein.";

    public static String gelesen(int pruefungen, long ohneTermin) {
        return "Meine Prüfungen gelesen: " + pruefungen + (pruefungen == 1 ? " Prüfung, " : " Prüfungen, ") + ohneTermin + " ohne Termin.";
    }

    public static final String DATENSCHUTZ = "Der Text wird nicht gespeichert. Dein Name aus der Überschrift wird nie gelesen.";
    public static final String WEITER = "Weiter";
    public static final String UEBERNEHMEN = "Übernehmen";
    public static final String ZURUECK = "Zurück";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String ZUR_UEBERSICHT = "Zur Klausurübersicht";

    public static final String GRUND_LEER = "Füge zuerst den Text aus Stine ein.";
    public static final String GRUND_FEHLER = "Eine gewählte Zeile hat noch einen Fehler. Behebe ihn oder nimm den Haken weg.";
    public static final String GRUND_NICHTS_ZU_TUN = "Wähle mindestens eine Zeile, die übernommen werden kann.";

    public static final String KOPF_HAKEN = "Wählen";
    public static final String KOPF_HAKEN_TIPP = "Alle wählbaren Zeilen an oder aus.";
    public static final String KOPF_MODUL = "Modul";
    public static final String KOPF_DATUM = "Datum";
    public static final String KOPF_UHRZEIT = "Uhrzeit";
    public static final String KOPF_ORT = "Ort";
    public static final String KOPF_VERSUCH = "Versuch";
    public static final String KOPF_TERMIN = "Termin";
    public static final String KOPF_STATUS = "Status";

    public static final String NEUES_MODUL = "Neues Modul anlegen";
    public static final String ERSETZEN = "Ersetzen?";
    public static final String ART_DES_MODULS = "Art des Moduls";
    public static final String OHNE_TERMIN_HINWEIS = "Termin selbst beantragen";

    public static final String QUICK_TITEL = "Neues Modul anlegen";
    public static final String QUICK_NAME = "Name";
    public static final String QUICK_KUERZEL = "Kürzel";
    public static final String QUICK_PUNKTE = "Punkte";
    public static final String QUICK_HINWEIS = "Alles andere trägst du später in den Modulen ein.";
    public static final String QUICK_ANLEGEN = "Anlegen";
    public static final String QUICK_PUNKTE_FEHLT = "Trage die Punkte als ganze Zahl ein.";

    public static final String ART_WARNUNG_TITEL = "Modul-Art anpassen?"; // Runde 13c: die Frage ist der Titel
    public static final String ART_WEITER = "Weiter (Modul-Art wird angepasst)";
    public static final String ART_NOCHMAL = "Nochmal bearbeiten";

    public static String artAbweichung(String modulArt, String neueArt) {
        return "Die Art (" + neueArt + ") weicht von der Art des Moduls (" + modulArt + ") ab.";
    }

    public static String artWarnung(List<String> zeilen) {
        return "Abweichende Art:\n" + String.join("\n", zeilen);
    }

    public static String artZeile(String modul, String modulArt, String neueArt) {
        return modul + ": Modul-Art " + modulArt + ", neue Art " + neueArt;
    }

    public static String alleInsAktuelle(String semester) {
        return "Alles kommt in " + semester + ". Für andere Semester wähle oben ein anderes Semester.";
    }

    public static final String SEMESTER_AUS_TEXT = "Aus dem Text übernommenes Semester";

    public static String semesterNichtImVerlauf(String text) {
        return "Semester " + text + " aus dem Text liegt nicht in deinem Studienverlauf. Wähle ein Semester.";
    }

    /** Der Platzhalter für ein Modul, das es nicht gibt: "99-001 (nicht angelegt)". */
    public static String nichtAngelegt(String kuerzel) {
        return kuerzel + " (nicht angelegt)";
    }

    public static String semesterWiderspruch(String beschriftung, String daten) {
        return "Die Beschriftung nennt " + beschriftung + ", die Prüfdaten liegen in " + daten + ". Es gilt die Beschriftung (" + beschriftung + ").";
    }

    public static final String SEMESTER = "Semester";
    public static final String SEMESTER_TIPP = "In dieses Semester kommen alle Termine. Die Prüfungsphase des Semesters bestimmt, welche Tage wählbar sind.";

    public static final String UEBERSCHREIBEN_TITEL = "Diese Einträge ändern?"; // Runde 13c: die Frage ist der Titel
    public static final String UEBERSCHREIBEN_KOPF = "Überschrieben, ersetzt oder Nicht bestanden:";
    public static final String UEBERSCHREIBEN_WEITER = "Weiter";
    public static final String UEBERSCHREIBEN_NOCHMAL = "Nochmal bearbeiten";

    public static String ueberschreibung(List<String> zeilen) {
        return UEBERSCHREIBEN_KOPF + "\n" + String.join("\n", zeilen);
    }

    /** Eine Zeile der Warnliste: was am vorhandenen Eintrag überschrieben wird und was danach gilt. */
    public static String ueberschreibt(String modul, int altTermin, java.time.LocalDate altDatum, String altErgebnis, int neuTermin,
                                       java.time.LocalDate neuDatum, boolean verschiebt, boolean terminAendert) {
        java.time.format.DateTimeFormatter tag = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");
        StringBuilder s = new StringBuilder(modul).append(": ").append(altTermin).append(". Termin");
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
        return z.uebernommen() + " Termine übernommen, " + z.uebersprungen() + " übersprungen, " + z.gesperrt() + " gesperrt.";
    }

    public static final String VERSUCH_FEHLT = "Wähle die Nummer des Versuchs.";
    public static final String VERSUCH_ANZEIGE_TIPP = "Nummer des vorhandenen Eintrags. Sie wird berechnet und nicht gespeichert.";

    public static String artName(Pruefungsform form) {
        return form == null ? Pruefungsform.KLAUSUR.getAnzeigename() : form.getAnzeigename();
    }
}
