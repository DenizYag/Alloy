package de.studienplaner.service;

/** Alle Texte des Bereichs Produktivität (Notizen, To-dos, Lern-Timer). Texte mit Zahlen sind Methoden. */
public final class ProduktivText {

    public static final String NOTIZEN = Sprache.t("Notizen", "Notes");
    public static final String TODO = Sprache.t("To-do", "To-do");
    public static final String TODO_TEXT_FEHLT = Sprache.t("Schreib, was zu tun ist.", "Write what needs to be done.");
    public static final String NOTIZ_TITEL_FEHLT = Sprache.t("Gib der Notiz einen Titel.", "Give the note a title.");
    public static final String NICHT_GEFUNDEN = Sprache.t("Der Eintrag wurde nicht gefunden.", "The entry was not found.");
    public static final String TODO_LEER = Sprache.t("Noch keine To-dos. Schreib oben, was zu tun ist, und drück Enter.",
            "No to-dos yet. Write what needs to be done above and press Enter.");
    public static final String NOTIZ_LEER = Sprache.t("Noch keine Notizen. Lege die erste an.", "No notes yet. Create the first one.");
    public static final String NOTIZ_MODUL_LEER = Sprache.t("Zu diesem Modul gibt es noch keine Notizen.", "This module has no notes yet.");

    /** Link im Modul-Panel. */
    public static String notizenLink(int anzahl) {
        return Sprache.t("Notizen (", "Notes (") + anzahl + ") ›";
    }

    public static final String NOTIZ_SUCHE_LEER = Sprache.t("Keine Notiz passt zur Suche.", "No note matches the search.");
    public static final String HEUTE_TITEL = Sprache.t("To-dos", "To-dos");

    public static final String TIMER = Sprache.t("Lern-Timer", "Study timer");
    public static final String WAS_LERNEN = Sprache.t("Wähle eine Option", "Choose an option");
    public static final String ERST_WAEHLEN = Sprache.t("Wähle zuerst, was du lernst.", "First choose what you are studying.");
    public static final String LERNZEIT = Sprache.t("Lernzeit", "Study time");
    public static final String START = Sprache.t("Start", "Start");
    public static final String PAUSE = Sprache.t("Pause", "Pause");
    public static final String WEITER = Sprache.t("Weiter", "Resume");
    public static final String STOPP = Sprache.t("Stopp", "Stop");
    public static final String FERTIG = Sprache.t("Fertig", "Done");
    public static final String BIS = Sprache.t("Bis Seite/Aufgabe", "Up to page/task");
    public static final String NICHT_SPEICHERN = Sprache.t("Nicht speichern", "Don't save");
    public static final String VERWERFEN = Sprache.t("Verwerfen", "Discard");
    public static final String SPEICHERN = Sprache.t("Speichern", "Save");
    public static final String TIMER_LIEF = Sprache.t("Timer lief noch.", "Timer was still running.");
    public static final String TIMER_NICHT_GESPEICHERT = Sprache.t("Die Lernzeit ließ sich nicht speichern: Profil oder Modul gibt es nicht mehr. Der Timer ist zurückgesetzt.",
            "The study time could not be saved: the profile or module no longer exists. The timer was reset.");
    public static final String NICHTS_OFFEN = Sprache.t("Heute ist nichts offen. Wähle „Lernzeit“ und ein Modul.",
            "Nothing is open today. Choose “Study time” and a module.");
    public static final String LERNZEIT_GESPEICHERT = Sprache.t("Lernzeit gespeichert.", "Study time saved.");
    public static final String TIMER_ERKLAERUNG = Sprache.t("Gespeicherte Lernzeit steht als erledigte Lerneinheit im Kalender und zählt im Lernfortschritt des Moduls."
            + " Pausen zählen nicht.",
            "Saved study time appears in the calendar as a completed study session and counts towards the module's progress."
            + " Breaks do not count.");
    public static final String NOTIZ_GESPEICHERT = Sprache.t("Notiz gespeichert.", "Note saved.");

    public static final String BEENDEN = Sprache.t("Beenden", "Quit");
    public static final String BEENDEN_TITEL = Sprache.t("Beenden", "Quit");
    public static final String BEENDEN_TEXT = Sprache.t("Die App wird beendet.", "The app will close.");
    public static final String BEENDEN_FRAGE = Sprache.t("Wirklich beenden?", "Really quit?"); // Runde 12: keine Minimieren-Wahl mehr (− in der Titelleiste)
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    private ProduktivText() {
    }

    public static String zuLang(int max) {
        return Sprache.englisch() ? "The text is too long (at most " + max + " characters)." : "Der Text ist zu lang (höchstens " + max + " Zeichen).";
    }

    /** "01:25 gelernt für Beispielmodul. Speichern?" */
    /** Runde 13c: die Frage nach einem noch laufenden Timer ist der Titel. */
    public static String timerFrage(int minuten, String modul) {
        return Sprache.englisch() ? "Save " + LernTimer.stundenMinuten(minuten) + " of study time" + fuer(modul) + "?"
                : LernTimer.stundenMinuten(minuten) + " Lernzeit" + fuer(modul) + " speichern?";
    }

    public static String gelernt(int minuten, String modul) {
        return Sprache.englisch() ? LernTimer.stundenMinuten(minuten) + " studied" + fuer(modul) + ". Save?"
                : LernTimer.stundenMinuten(minuten) + " gelernt" + fuer(modul) + ". Speichern?";
    }

    public static String gespeichert(int minuten, String modul) {
        return Sprache.englisch() ? LernTimer.stundenMinuten(minuten) + " of study time" + fuer(modul) + " saved to the calendar."
                : LernTimer.stundenMinuten(minuten) + " Lernzeit" + fuer(modul) + " im Kalender gespeichert.";
    }

    /** Runde 15: „ für Modul“; leer bei freier Lernzeit ohne Modul. */
    private static String fuer(String modul) {
        return modul == null || modul.isBlank() ? "" : Sprache.t(" für ", " for ") + modul;
    }

    // ---------- Runde 14 (B6): Pomodoro und Tagesziel

    public static final String POMODORO = Sprache.t("Pomodoro", "Pomodoro");
    public static final String POMODORO_TIPP = Sprache.t("Fokus und Pause wechseln sich von selbst ab, nach einigen Runden kommt eine lange Pause. "
            + "Nur die Fokuszeit zählt als Lernzeit. Die Zeiten stellst du über das Zahnrad daneben ein.",
            "Focus and break alternate automatically, and after a few rounds comes a long break. "
            + "Only focus time counts as study time. Set the times with the gear next to it.");
    /** Runde 15: das Zahnrad neben dem Pomodoro-Schalter und sein kleines Fenster. */
    public static final String ZAHNRAD = "⚙"; // bleibt deutsch: Symbol ohne Sprache
    public static final String ZAHNRAD_TIPP = Sprache.t("Pomodoro und Tagesziel einstellen", "Set Pomodoro and daily goal");
    public static final String EINSTELLUNGEN_TITEL = Sprache.t("Lern-Timer einstellen", "Study timer settings");
    public static final String EINSTELLUNGEN_GESPEICHERT = Sprache.t("Einstellungen des Lern-Timers gespeichert.", "Study timer settings saved.");

    /** "Fokus · Runde 2 von 4 · noch 12:30" (Standard: {@value Pomodoro#RUNDEN} Runden) */
    public static String fokus(int runde, long restMillis) {
        return fokus(runde, Pomodoro.RUNDEN, restMillis);
    }

    /** Runde 15: "Fokus · Runde 2 von 3 · noch 01:00" mit den eingestellten Runden. */
    public static String fokus(int runde, int runden, long restMillis) {
        return Sprache.englisch() ? "Focus · Round " + runde + " of " + runden + " · " + LernTimer.anzeige(restMillis) + " left"
                : "Fokus · Runde " + runde + " von " + runden + " · noch " + LernTimer.anzeige(restMillis);
    }

    /** "Pause · noch 04:10 (zählt nicht)" */
    public static String pause(long restMillis) {
        return Sprache.englisch() ? "Break · " + LernTimer.anzeige(restMillis) + " left (doesn't count)"
                : "Pause · noch " + LernTimer.anzeige(restMillis) + " (zählt nicht)";
    }

    /** Meldung beim Wechsel in die Pause. */
    public static String pauseBeginnt(long pauseMillis, boolean lang) {
        return Sprache.englisch()
                ? (lang ? "Long break: " : "Break: ") + pauseMillis / 60_000 + " min. The timer then continues on its own."
                : (lang ? "Lange Pause: " : "Pause: ") + pauseMillis / 60_000 + " min. Der Timer läuft danach von selbst weiter.";
    }

    public static String fokusBeginnt(int fokusMin) {
        return Sprache.englisch() ? "Back to it: " + fokusMin + " min focus." : "Weiter geht's: " + fokusMin + " min Fokus.";
    }

    /** "45 von 120 min heute", erreicht mit ✓. */
    public static String tagesziel(Pomodoro.Tagesziel z) {
        if (Sprache.englisch()) {
            return z.erreicht() ? "Daily goal reached ✓ (" + z.minuten() + " min)" : z.minuten() + " of " + z.ziel() + " min today";
        }
        return z.erreicht() ? "Tagesziel erreicht ✓ (" + z.minuten() + " min)" : z.minuten() + " von " + z.ziel() + " min heute";
    }

    public static final String TAGESZIEL_TIPP = Sprache.t("Heute gespeicherte Lernzeit (abgehakte Lerneinheiten) und die laufende Zeit des Timers. "
            + "Das Ziel stellst du in den Einstellungen ein.",
            "Study time saved today (checked-off study sessions) plus the timer's running time. "
            + "You set the goal in the settings.");

    public static String faellig(int anzahl) {
        if (Sprache.englisch()) {
            return anzahl == 1 ? "1 to-do is due." : anzahl + " to-dos are due.";
        }
        return anzahl == 1 ? "1 To-do ist fällig." : anzahl + " To-dos sind fällig.";
    }
}
