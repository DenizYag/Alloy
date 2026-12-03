package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;

/** Runde 15: alle Texte des Bereichs Karriere (Bewerbungen, Statistik, Lebenslauf) an einer Stelle; Texte mit Zahlen sind Methoden. */
public final class KarriereText {

    public static final String BEREICH = "Bewerbungen, Fristen und Lebenslauf als PDF.";
    public static final String BEWERBUNGEN = "Bewerbungen";
    public static final String LEBENSLAUF = "Lebenslauf";

    // Formular
    public static final String NEU = "Neue Bewerbung";
    public static final String BEARBEITEN = "Bewerbung bearbeiten";
    public static final String FIRMA = "Firma";
    public static final String STELLE = "Stelle";
    public static final String STATUS = "Status";
    public static final String BEWORBEN_AM = "Beworben am";
    public static final String FRIST = "Frist";
    public static final String GESPRAECH = "Gespräch";
    public static final String LINK = "Link";
    public static final String NOTIZ = "Notiz";
    public static final String FIRMA_FEHLT = "Trag die Firma ein.";
    public static final String ZU_LANG = "Der Text ist zu lang.";
    public static final String UHRZEIT_OHNE_DATUM = "Die Uhrzeit braucht ein Datum.";
    public static final String GESPEICHERT = "Bewerbung gespeichert.";
    public static final String GELOESCHT = "Bewerbung gelöscht.";
    public static final String LEER = "Noch keine Bewerbung. Trag unten die erste ein.";
    public static final String SPALTE_LEER = "Keine";
    public static final String WEITER_TIPP = "In die nächste Spalte schieben.";
    public static final String BEARBEITEN_TIPP = "Bewerbung bearbeiten.";
    public static final String LOESCHEN_TIPP = "Bewerbung löschen.";
    public static final String LINK_TIPP = "Nur zum Merken, die App öffnet keine Links.";
    public static final String FRIST_TIPP = "Bis wann du dich bewerben kannst. Steht im Kalender, solange die Bewerbung auf der Merkliste steht.";
    public static final String GESPRAECH_TIPP = "Datum und Uhrzeit (optional) des Gesprächs; steht im Kalender.";

    // Statistik
    public static final String STATISTIK_TIPP = "Quote: wie viele Bewerbungen zu einem Gespräch und wie viele Gespräche zu einer Zusage führten.";

    // Lebenslauf
    public static final String KENNTNISSE = "Kenntnisse";
    public static final String SPRACHEN = "Sprachen";
    public static final String KENNTNISSE_TIPP = "Zum Beispiel Programmiersprachen und Werkzeuge, mit Komma getrennt.";
    public static final String SPRACHEN_TIPP = "Zum Beispiel Deutsch (Muttersprache), Englisch (C1).";
    public static final String INHALT = "Inhalt des PDF";
    public static final String INHALT_TEXT = "Studium mit Semester und Durchschnitt, bestandene Module mit Note, Job-Profile mit Zeitraum sowie Kenntnisse und Sprachen.";
    public static final String EXPORT = "Als PDF speichern";
    public static final String EXPORT_TIPP = "Speichert erst Kenntnisse und Sprachen, dann fragt die App nach dem Ort.";
    public static final String DATEIDIALOG = "Lebenslauf speichern";
    public static final String PDF_DATEITYP = "PDF-Dokument";
    public static final String DATEINAME = "Lebenslauf.pdf";
    public static final String NICHT_GESPEICHERT = "Das PDF konnte nicht gespeichert werden.";
    public static final String ABSCHNITTE_GESPEICHERT = "Kenntnisse und Sprachen gespeichert.";
    public static final String ORDNER_OEFFNEN = "Ordner öffnen";
    public static final String ORDNER_OEFFNEN_TIPP = "Den Ordner mit dem PDF im Dateimanager öffnen.";

    // im PDF
    public static final String PDF_TITEL = "Lebenslauf";
    public static final String PDF_STUDIUM = "Studium";
    public static final String PDF_MODULE = "Bestandene Module";
    public static final String PDF_ARBEIT = "Berufserfahrung";
    public static final String PDF_KEINE_MODULE = "Noch keine bestandenen Module.";
    public static final String PDF_KEINE_JOBS = "Noch keine Job-Profile.";
    public static final String OHNE_NOTE = "bestanden";
    public static final String HEUTE = "heute";

    private KarriereText() {
    }

    public static String status(BewerbungStatus s) {
        return switch (s) {
            case MERKLISTE -> "Merkliste";
            case BEWORBEN -> "Beworben";
            case GESPRAECH -> "Gespräch";
            case ZUSAGE -> "Zusage";
            case ABSAGE -> "Absage";
        };
    }

    /** Titel der vierten Spalte (Zusage und Absage). */
    public static final String ERGEBNIS = "Zusage/Absage";

    /** Der Kopf der Seite: offene Bewerbungen, Quote und Tage seit der letzten Antwort (null = noch keine). */
    public static String statistik(KarriereRegeln.Stand s) {
        String quote = "Beworben " + s.beworben() + " › Gespräch " + s.gespraech() + prozent(s.quoteGespraech())
                + " › Zusage " + s.zusage() + prozent(s.quoteZusage());
        String antwort = s.tageSeitAntwort() == null ? "noch keine Antwort"
                : s.tageSeitAntwort() == 0 ? "letzte Antwort heute"
                : s.tageSeitAntwort() == 1 ? "1 Tag seit letzter Antwort" : s.tageSeitAntwort() + " Tage seit letzter Antwort";
        return s.offen() + " offen · " + quote + " · " + antwort;
    }

    private static String prozent(Integer p) {
        return p == null ? "" : " (" + p + " %)";
    }

    /** Titel im Kalender. */
    public static String kalenderFrist(String firma) {
        return "Bewerbungsfrist " + firma;
    }

    public static String kalenderGespraech(String firma) {
        return "Gespräch " + firma;
    }

    /** Nächster Schritt im Menü: eine Bewerbungsfrist in höchstens drei Tagen. */
    public static String fristBald(String firma, int tage) {
        return "Bewerbung bei " + firma + (tage == 0 ? ": Frist heute" : tage == 1 ? ": Frist morgen" : ": Frist in " + tage + " Tagen");
    }

    public static String gespeichert(String datei) {
        return "Lebenslauf gespeichert: " + datei;
    }

    public static String ordnerNichtGeoeffnet(String ordner) {
        return "Der Ordner ließ sich nicht öffnen: " + ordner;
    }

    public static final String TITEL = "Karriere";
    public static final String BEWORBEN_TIPP = "Leer = heute, sobald die Bewerbung nicht mehr auf der Merkliste steht.";

    public static String loeschenFrage(String firma) {
        return "Bewerbung bei „" + firma + "“ löschen?";
    }

    public static String hoechstens(int zeichen) {
        return "Höchstens " + zeichen + " Zeichen.";
    }

    public static String semester(int semester) {
        return semester + ". Fachsemester";
    }

    public static String schnitt(String note) {
        return "Durchschnitt " + note;
    }
}
