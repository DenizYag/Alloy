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
    public static final String NOTIZ_MODUL_LEER = "Zu diesem Modul gibt es noch keine Notizen.";

    /** Link im Modul-Panel. */
    public static String notizenLink(int anzahl) {
        return "Notizen (" + anzahl + ") ›";
    }

    public static final String NOTIZ_SUCHE_LEER = "Keine Notiz passt zur Suche.";
    public static final String HEUTE_TITEL = "To-dos";

    public static final String TIMER = "Lern-Timer";
    public static final String WAS_LERNEN = "Wähle eine Option";
    public static final String ERST_WAEHLEN = "Wähle zuerst, was du lernst.";
    public static final String LERNZEIT = "Lernzeit";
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
        return LernTimer.stundenMinuten(minuten) + " Lernzeit" + fuer(modul) + " speichern?";
    }

    public static String gelernt(int minuten, String modul) {
        return LernTimer.stundenMinuten(minuten) + " gelernt" + fuer(modul) + ". Speichern?";
    }

    public static String gespeichert(int minuten, String modul) {
        return LernTimer.stundenMinuten(minuten) + " Lernzeit" + fuer(modul) + " im Kalender gespeichert.";
    }

    /** Runde 15: „ für Modul“; leer bei freier Lernzeit ohne Modul. */
    private static String fuer(String modul) {
        return modul == null || modul.isBlank() ? "" : " für " + modul;
    }

    // ---------- Runde 14 (B6): Pomodoro und Tagesziel

    public static final String POMODORO = "Pomodoro";
    public static final String POMODORO_TIPP = "Fokus und Pause wechseln sich von selbst ab, nach einigen Runden kommt eine lange Pause. "
            + "Nur die Fokuszeit zählt als Lernzeit. Die Zeiten stellst du über das Zahnrad daneben ein.";
    /** Runde 15: das Zahnrad neben dem Pomodoro-Schalter und sein kleines Fenster. */
    public static final String ZAHNRAD = "⚙";
    public static final String ZAHNRAD_TIPP = "Pomodoro und Tagesziel einstellen";
    public static final String EINSTELLUNGEN_TITEL = "Lern-Timer einstellen";
    public static final String EINSTELLUNGEN_GESPEICHERT = "Einstellungen des Lern-Timers gespeichert.";

    /** "Fokus · Runde 2 von 4 · noch 12:30" (Standard: {@value Pomodoro#RUNDEN} Runden) */
    public static String fokus(int runde, long restMillis) {
        return fokus(runde, Pomodoro.RUNDEN, restMillis);
    }

    /** Runde 15: "Fokus · Runde 2 von 3 · noch 01:00" mit den eingestellten Runden. */
    public static String fokus(int runde, int runden, long restMillis) {
        return "Fokus · Runde " + runde + " von " + runden + " · noch " + LernTimer.anzeige(restMillis);
    }

    /** "Pause · noch 04:10 (zählt nicht)" */
    public static String pause(long restMillis) {
        return "Pause · noch " + LernTimer.anzeige(restMillis) + " (zählt nicht)";
    }

    /** Meldung beim Wechsel in die Pause. */
    public static String pauseBeginnt(long pauseMillis, boolean lang) {
        return (lang ? "Lange Pause: " : "Pause: ") + pauseMillis / 60_000 + " min. Der Timer läuft danach von selbst weiter.";
    }

    public static String fokusBeginnt(int fokusMin) {
        return "Weiter geht's: " + fokusMin + " min Fokus.";
    }

    /** "45 von 120 min heute", erreicht mit ✓. */
    public static String tagesziel(Pomodoro.Tagesziel z) {
        return z.erreicht() ? "Tagesziel erreicht ✓ (" + z.minuten() + " min)" : z.minuten() + " von " + z.ziel() + " min heute";
    }

    public static final String TAGESZIEL_TIPP = "Heute gespeicherte Lernzeit (abgehakte Lerneinheiten) und die laufende Zeit des Timers. "
            + "Das Ziel stellst du in den Einstellungen ein.";

    public static String faellig(int anzahl) {
        return anzahl == 1 ? "1 To-do ist fällig." : anzahl + " To-dos sind fällig.";
    }
}
