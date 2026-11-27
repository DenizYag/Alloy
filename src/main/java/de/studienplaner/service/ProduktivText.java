package de.studienplaner.service;

/** Alle Texte des Bereichs Produktivität (Notizen, To-dos, Lern-Timer). Texte mit Zahlen sind Methoden. */
public final class ProduktivText {

    public static final String NOTIZEN = "Notizen";
    public static final String TODO = "To-do";
    public static final String TODO_TEXT_FEHLT = "Schreib, was zu tun ist.";
    public static final String NOTIZ_TITEL_FEHLT = "Gib der Notiz einen Titel.";
    public static final String NICHT_GEFUNDEN = "Der Eintrag wurde nicht gefunden.";
    public static final String TODO_LEER = "Noch keine To-dos. Schreib oben, was zu tun ist, und drück Enter.";
    public static final String NOTIZ_LEER = "Noch keine Notizen. Lege die erste an.";
    public static final String NOTIZ_SUCHE_LEER = "Keine Notiz passt zur Suche.";
    public static final String HEUTE_TITEL = "To-dos";

    public static final String TIMER = "Lern-Timer";
    public static final String WAS_LERNEN = "Wähle eine Option";
    public static final String ERST_WAEHLEN = "Wähle zuerst, was du lernst.";
    public static final String LERNZEIT = "Lernzeit";
    public static final String MODUL_WAEHLEN = "Wähle ein Modul.";
    public static final String START = "Start";
    public static final String PAUSE = "Pause";
    public static final String WEITER = "Weiter";
    public static final String STOPP = "Stopp";
    public static final String FERTIG = "Fertig";
    public static final String BIS = "Bis Seite/Aufgabe";
    public static final String NICHT_SPEICHERN = "Nicht speichern";
    public static final String VERWERFEN = "Verwerfen";
    public static final String SPEICHERN = "Speichern";
    public static final String TIMER_LIEF = "Timer lief noch.";
    public static final String TIMER_NICHT_GESPEICHERT = "Die Lernzeit ließ sich nicht speichern: Profil oder Modul gibt es nicht mehr. Der Timer ist zurückgesetzt.";
    public static final String NICHTS_OFFEN = "Heute ist nichts offen. Wähle „Lernzeit“ und ein Modul.";
    public static final String LERNZEIT_GESPEICHERT = "Lernzeit gespeichert.";
    public static final String TIMER_ERKLAERUNG = "Gespeicherte Lernzeit steht als erledigte Lerneinheit im Kalender und zählt im Lernfortschritt des Moduls."
            + " Pausen zählen nicht.";
    public static final String NOTIZ_GESPEICHERT = "Notiz gespeichert.";

    public static final String BEENDEN = "Beenden";
    public static final String BEENDEN_TITEL = "Beenden";
    public static final String BEENDEN_TEXT = "Die App wird beendet.";
    public static final String BEENDEN_FRAGE = "Wirklich beenden?"; // Runde 12: keine Minimieren-Wahl mehr (− in der Titelleiste)
    public static final String ABBRECHEN = "Abbrechen";

    private ProduktivText() {
    }

    public static String zuLang(int max) {
        return "Der Text ist zu lang (höchstens " + max + " Zeichen).";
    }

    /** "01:25 gelernt für Beispielmodul. Speichern?" */
    /** Runde 13c: die Frage nach einem noch laufenden Timer ist der Titel. */
    public static String timerFrage(int minuten, String modul) {
        return LernTimer.stundenMinuten(minuten) + " Lernzeit für " + modul + " speichern?";
    }

    public static String gelernt(int minuten, String modul) {
        return LernTimer.stundenMinuten(minuten) + " gelernt für " + modul + ". Speichern?";
    }

    public static String gespeichert(int minuten, String modul) {
        return LernTimer.stundenMinuten(minuten) + " Lernzeit für " + modul + " im Kalender gespeichert.";
    }

    public static String faellig(int anzahl) {
        return anzahl == 1 ? "1 To-do ist fällig." : anzahl + " To-dos sind fällig.";
    }
}
