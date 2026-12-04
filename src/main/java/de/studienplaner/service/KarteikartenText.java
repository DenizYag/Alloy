package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (9): Texte des Reiters „Karteikarten“ im Lern-Planer. */
public final class KarteikartenText {

    public static final String REITER = Sprache.t("Karteikarten", "Flashcards");
    public static final String ERKLAERUNG = Sprache.t("Jede Karte hat eine Frage vorne und die Antwort hinten. Gewusst: Die Karte rückt ein Fach weiter "
            + "und kommt später wieder (nach 1, 2, 4, 8 oder 16 Tagen). Nicht gewusst: zurück in Fach 1, morgen wieder. Die Zeit im Lernmodus "
            + "zählt als Lernzeit.",
            "Each card has a question on the front and the answer on the back. Known: the card moves up one box "
            + "and returns later (after 1, 2, 4, 8 or 16 days). Not known: back to box 1, due again tomorrow. Time spent in study mode "
            + "counts as study time.");
    public static final String ALLE_MODULE = Sprache.t("Alle Module", "All modules");
    public static final String MODUL = Sprache.t("Modul", "Module");
    public static final String VORNE = Sprache.t("Vorderseite (Frage)", "Front (question)");
    public static final String HINTEN = Sprache.t("Rückseite (Antwort)", "Back (answer)");
    public static final String NEU = Sprache.t("Neue Karte", "New card");
    public static final String LEER = Sprache.t("Noch keine Karte. Leg rechts deine erste an.", "No cards yet. Create your first one on the right.");
    public static final String MODUL_FEHLT = Sprache.t("Wähle das Modul der Karte.", "Choose the card's module.");
    public static final String VORNE_FEHLT = Sprache.t("Schreib die Frage auf die Vorderseite.", "Write the question on the front.");
    public static final String HINTEN_FEHLT = Sprache.t("Schreib die Antwort auf die Rückseite.", "Write the answer on the back.");
    public static final String NICHT_GEFUNDEN = Sprache.t("Die Karte gibt es nicht mehr.", "This card no longer exists.");
    public static final String GESPEICHERT = Sprache.t("Karte gespeichert.", "Card saved.");
    public static final String LERNEN = Sprache.t("Fällige lernen", "Study due cards");
    public static final String LERNEN_GESPERRT = Sprache.t("Heute ist keine Karte fällig.", "No card is due today.");
    public static final String UMDREHEN = Sprache.t("Umdrehen", "Flip");
    public static final String GEWUSST = Sprache.t("✓ Gewusst", "✓ Knew it");
    public static final String NICHT_GEWUSST = Sprache.t("✕ Nicht gewusst", "✕ Didn't know");
    public static final String BEENDEN = Sprache.t("Beenden", "Finish");
    public static final String OHNE_MODUL = Sprache.t("ohne Modul", "no module");
    public static final String IMPORT = Sprache.t("Aus Anki importieren", "Import from Anki");
    public static final String IMPORT_TIPP = Sprache.t("Liest eine Textdatei (Anki: Datei, Exportieren, „Notizen als Klartext“) oder eine CSV-Datei. "
            + "Spalte 1 wird die Vorderseite, Spalte 2 die Rückseite. Neue Karten starten in Fach 1; gleiche Vorderseiten im Modul werden "
            + "übersprungen. Das Anki-Paket (.apkg) geht nicht.",
            "Reads a text file (Anki: File, Export, “Notes in Plain Text”) or a CSV file. "
            + "Column 1 becomes the front, column 2 the back. New cards start in box 1; cards with the same front in the module are "
            + "skipped. Anki packages (.apkg) are not supported.");
    public static final String IMPORT_DATEITITEL = Sprache.t("Karten aus Anki importieren", "Import cards from Anki");
    public static final String IMPORT_DATEITYP = Sprache.t("Anki-Text oder CSV", "Anki text or CSV");
    public static final String IMPORT_MODUL_TITEL = Sprache.t("In welches Modul?", "Which module?");
    public static final String IMPORT_MODUL_FRAGE = Sprache.t("Modul der neuen Karten:", "Module for the new cards:");
    public static final String IMPORT_LESEFEHLER = Sprache.t("Die Datei konnte nicht gelesen werden. Wähle eine Textdatei im UTF-8-Format.",
            "The file could not be read. Choose a UTF-8 text file.");
    public static final int VORNE_MAX = 500;
    public static final int HINTEN_MAX = 1000;

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.", Sprache.locale());

    private KarteikartenText() {
    }

    /** Die Zeile unter einer Karte in der Liste. */
    public static String stand(int fach, LocalDate faellig, boolean istFaellig) {
        return Sprache.englisch()
                ? "Box " + fach + " · " + (istFaellig ? "due today" : "due " + TAG.format(faellig))
                : "Fach " + fach + " · " + (istFaellig ? "heute fällig" : "fällig am " + TAG.format(faellig));
    }

    /** Hinweis-Link im Lern-Planer. */
    public static String faelligLink(int anzahl) {
        return Sprache.englisch()
                ? anzahl + (anzahl == 1 ? " flashcard" : " flashcards") + " due today ›"
                : anzahl + (anzahl == 1 ? " Karteikarte" : " Karteikarten") + " heute fällig ›";
    }

    /** Kopf des Reiters. */
    public static String faellig(int anzahl) {
        return Sprache.t("Heute fällig: ", "Due today: ") + anzahl;
    }

    /** Fortschritt im Lernmodus. */
    public static String fortschritt(int nummer, int von) {
        return Sprache.englisch() ? "Card " + nummer + " of " + von : "Karte " + nummer + " von " + von;
    }

    public static String zuLang(int max) {
        return Sprache.englisch() ? "At most " + max + " characters." : "Höchstens " + max + " Zeichen.";
    }

    /** Meldung nach dem Import. */
    public static String importiert(int neu, int uebersprungen) {
        return Sprache.englisch() ? neu + " imported, " + uebersprungen + " skipped."
                : neu + " importiert, " + uebersprungen + " übersprungen.";
    }

    /** Meldung nach dem Lernmodus. */
    public static String fertig(int karten, int gewusst, int minuten) {
        String zeit = LernzeitText.minuten(minuten);
        return Sprache.englisch()
                ? karten + (karten == 1 ? " card" : " cards") + " reviewed, " + gewusst + " known"
                        + (minuten > 0 ? ", " + zeit + " study time saved." : ".")
                : karten + (karten == 1 ? " Karte" : " Karten") + " wiederholt, " + gewusst + " gewusst"
                        + (minuten > 0 ? ", " + zeit + " Lernzeit gespeichert." : ".");
    }
}
