package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (9): Texte des Reiters „Karteikarten“ im Lern-Planer. */
public final class KarteikartenText {

    public static final String REITER = "Karteikarten";
    public static final String ERKLAERUNG = "Jede Karte hat eine Frage vorne und die Antwort hinten. Gewusst: Die Karte rückt ein Fach weiter "
            + "und kommt später wieder (nach 1, 2, 4, 8 oder 16 Tagen). Nicht gewusst: zurück in Fach 1, morgen wieder. Die Zeit im Lernmodus "
            + "zählt als Lernzeit.";
    public static final String ALLE_MODULE = "Alle Module";
    public static final String MODUL = "Modul";
    public static final String VORNE = "Vorderseite (Frage)";
    public static final String HINTEN = "Rückseite (Antwort)";
    public static final String NEU = "Neue Karte";
    public static final String LEER = "Noch keine Karte. Leg rechts deine erste an.";
    public static final String MODUL_FEHLT = "Wähle das Modul der Karte.";
    public static final String VORNE_FEHLT = "Schreib die Frage auf die Vorderseite.";
    public static final String HINTEN_FEHLT = "Schreib die Antwort auf die Rückseite.";
    public static final String NICHT_GEFUNDEN = "Die Karte gibt es nicht mehr.";
    public static final String GESPEICHERT = "Karte gespeichert.";
    public static final String LERNEN = "Fällige lernen";
    public static final String LERNEN_GESPERRT = "Heute ist keine Karte fällig.";
    public static final String UMDREHEN = "Umdrehen";
    public static final String GEWUSST = "✓ Gewusst";
    public static final String NICHT_GEWUSST = "✕ Nicht gewusst";
    public static final String BEENDEN = "Beenden";
    public static final String OHNE_MODUL = "ohne Modul";
    public static final String IMPORT = "Aus Anki importieren";
    public static final String IMPORT_TIPP = "Liest eine Textdatei (Anki: Datei, Exportieren, „Notizen als Klartext“) oder eine CSV-Datei. "
            + "Spalte 1 wird die Vorderseite, Spalte 2 die Rückseite. Neue Karten starten in Fach 1; gleiche Vorderseiten im Modul werden "
            + "übersprungen. Das Anki-Paket (.apkg) geht nicht.";
    public static final String IMPORT_DATEITITEL = "Karten aus Anki importieren";
    public static final String IMPORT_DATEITYP = "Anki-Text oder CSV";
    public static final String IMPORT_MODUL_TITEL = "In welches Modul?";
    public static final String IMPORT_MODUL_FRAGE = "Modul der neuen Karten:";
    public static final String IMPORT_LESEFEHLER = "Die Datei konnte nicht gelesen werden. Wähle eine Textdatei im UTF-8-Format.";
    public static final int VORNE_MAX = 500;
    public static final int HINTEN_MAX = 1000;

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");

    private KarteikartenText() {
    }

    /** Die Zeile unter einer Karte in der Liste. */
    public static String stand(int fach, LocalDate faellig, boolean istFaellig) {
        return "Fach " + fach + " · " + (istFaellig ? "heute fällig" : "fällig am " + TAG.format(faellig));
    }

    /** Hinweis-Link im Lern-Planer. */
    public static String faelligLink(int anzahl) {
        return anzahl + (anzahl == 1 ? " Karteikarte" : " Karteikarten") + " heute fällig ›";
    }

    /** Kopf des Reiters. */
    public static String faellig(int anzahl) {
        return "Heute fällig: " + anzahl;
    }

    /** Fortschritt im Lernmodus. */
    public static String fortschritt(int nummer, int von) {
        return "Karte " + nummer + " von " + von;
    }

    public static String zuLang(int max) {
        return "Höchstens " + max + " Zeichen.";
    }

    /** Meldung nach dem Import. */
    public static String importiert(int neu, int uebersprungen) {
        return neu + " importiert, " + uebersprungen + " übersprungen.";
    }

    /** Meldung nach dem Lernmodus. */
    public static String fertig(int karten, int gewusst, int minuten) {
        return karten + (karten == 1 ? " Karte" : " Karten") + " wiederholt, " + gewusst + " gewusst"
                + (minuten > 0 ? ", " + LernzeitText.minuten(minuten) + " Lernzeit gespeichert." : ".");
    }
}
