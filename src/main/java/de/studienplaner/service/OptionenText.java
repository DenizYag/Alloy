package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.format.TextStyle;

/**
 * Alle Texte der Seite "Einstellungen" an einer Stelle (rein, mit Test gegen Auslassungspunkte und Kopien).
 * Klartext, kurze Sätze, keine Fachwörter. Runde 17: Vorbild für die Übersetzung, jeder Text über {@link Sprache#t}.
 */
public final class OptionenText {

    private OptionenText() {
    }

    public static final String SEITE = Sprache.t("Einstellungen", "Settings");
    public static final String ZURUECKSETZEN = Sprache.t("Auf Standard zurücksetzen", "Reset to default");
    public static final String GESPEICHERT = Sprache.t("Gespeichert.", "Saved.");
    public static final String TIPP = Sprache.t("Die Optionen unter „Allgemein“ gelten für alle Profile, die anderen nur für dieses. "
            + "Jede Änderung wird sofort gespeichert.",
            "Options under “General” apply to all profiles, the others only to this one. Every change is saved right away.");

    public static final String RUECKFRAGE_TITEL = Sprache.t("Alle Optionen zurücksetzen?", "Reset all options?"); // Runde 13c: die Frage ist der Titel
    public static final String RUECKFRAGE_TEXT = Sprache.t("Deine eigenen Einstellungen in diesem Profil gehen verloren.",
            "Your own settings in this profile will be lost.");
    public static final String RUECKFRAGE_JA = Sprache.t("Zurücksetzen", "Reset");
    public static final String UNGEWOEHNLICH_TITEL = Sprache.t("Wirklich so einstellen?", "Really use this setting?");
    public static final String UNGEWOEHNLICH_JA = Sprache.t("Trotzdem speichern", "Save anyway");
    public static final String SCHON_STANDARD = Sprache.t("Alle Optionen stehen schon auf dem Standard.", "All options are already set to default.");
    public static final String ZURUECKGESETZT = Sprache.t("Alle Optionen stehen wieder auf dem Standard.", "All options are back to default.");

    public static final String STINE_TITEL = Sprache.t("Module-Import (Stine)", "Module import (Stine)");
    public static final String STINE_KNOPF = Sprache.t("Module-Import (Stine)", "Module import (Stine)");
    /** Die eine Zeile unter den drei Import-Karten im Bereich Daten. */
    public static final String IMPORT_INFO = Sprache.t("Die App liest nur Dateien oder eingefügte Daten und verbindet sich nie mit Stine oder Moodle.",
            "The app only reads files or pasted data and never connects to Stine or Moodle.");
    public static final String STINE_ERKLAERUNG = Sprache.t("Modulhandbuch und Leistungskonto aus Stine.", "Module handbook and transcript from Stine.");
    /** Der Knopf jeder Import-Karte (der Name steht als Titel darüber). */
    public static final String KARTE_KNOPF = Sprache.t("Öffnen", "Open");

    // Runde 17: Sprache der App. Die Zeile heißt in beiden Sprachen gleich, damit man sie immer findet; die Sprachen nennen sich selbst.
    public static final String SPRACHE = "Sprache / Language";
    public static final String DEUTSCH = "Deutsch";
    public static final String ENGLISCH = "English";
    public static final String SPRACHE_ERKLAERUNG = Sprache.t("Die Sprache der App. Sie wechselt nach dem Neustart und gilt für alle Profile.",
            "The language of the app. It changes after a restart and applies to all profiles.");
    public static final String SPRACHE_NEUSTART = Sprache.t("Gespeichert. Die Sprache wechselt nach dem Neustart.",
            "Saved. The language changes after a restart.");
    public static final String SPRACHE_FEHLER = Sprache.t("Die Sprache ließ sich nicht speichern.", "The language could not be saved.");

    public static String gruppe(Option.Gruppe gruppe) {
        return switch (gruppe) {
            case ANZEIGE -> Sprache.t("Anzeige", "Display");
            case LERNPLANER -> Sprache.t("Lern-Planer", "Study planner");
            case ALLGEMEIN -> Sprache.t("Speichern", "Saving");
        };
    }

    public static final String GRUPPE_DATEN = Sprache.t("Daten", "Data");
    public static final String GRUPPE_ORDNER = Sprache.t("Ordner", "Folders");
    public static final String REITER_ALLGEMEIN = Sprache.t("Allgemein", "General");
    public static final String REITER_ANZEIGE = Sprache.t("Anzeige", "Display");
    public static final String REITER_LERNPLANER = Sprache.t("Lern-Planer", "Study planner");
    /** Runde 8: Angaben zur Person für Jobs, Finanzen, Steuern und Lifestyle. */
    public static final String REITER_STAMMDATEN = Sprache.t("Stammdaten", "Personal data");

    public static String bezeichnung(Option option) {
        return switch (option) {
            case EINHEITSDAUER -> Sprache.t("Dauer einer Einheit", "Length of a unit");
            case EINHEIT_BEZEICHNUNG -> Sprache.t("Punkte heißen:", "Points are called:");
            case ANSTEHEND_TAGE -> Sprache.t("Anstehend: Zeitraum", "Upcoming: period");
            case ANSTEHEND_ANZAHL -> Sprache.t("Anstehend: Anzahl", "Upcoming: number");
            case TIPPS_ANZEIGEN -> Sprache.t("Tipps anzeigen", "Show tips");
            case ANIMATION -> Sprache.t("Animationen", "Animations");
            case LERN_INTENSIV_WOCHEN -> Sprache.t("Intensivphase vor der Klausur", "Intensive phase before the exam");
            case LERN_TAGESLIMIT -> Sprache.t("Tageslimit zum Lernen", "Daily study limit");
            case LERN_MAX_MODULE -> Sprache.t("Höchstens Module pro Tag", "Maximum modules per day");
            case LERN_EINHEITEN_MODUL_TAG -> Sprache.t("Lerneinheiten pro Modul und Tag", "Study units per module and day");
            case LERN_FENSTER_BEGINN -> Sprache.t("Lernzeitfenster: Beginn", "Study window: start");
            case LERN_FENSTER_ENDE -> Sprache.t("Lernzeitfenster: Ende", "Study window: end");
            case LERN_FREIE_TAGE -> Sprache.t("Lernfreie Wochentage", "Days without studying");
            case LERN_ZIEL_STUFE -> Sprache.t("Standard-Ziel-Stufe", "Default goal level");
            case POMODORO_FOKUS -> Sprache.t("Pomodoro: Fokus", "Pomodoro: focus");
            case POMODORO_PAUSE -> Sprache.t("Pomodoro: Pause", "Pomodoro: break");
            case POMODORO_LANGE_PAUSE -> Sprache.t("Pomodoro: lange Pause", "Pomodoro: long break");
            case POMODORO_RUNDEN -> Sprache.t("Pomodoro: Runden bis zur langen Pause", "Pomodoro: rounds until the long break");
            case LERN_TAGESZIEL -> Sprache.t("Tagesziel im Lern-Timer", "Daily goal in the study timer");
            case AUTO_SPEICHERN -> Sprache.t("Automatisch zwischenspeichern", "Save drafts automatically");
            case PREISE_ABRUFEN -> Sprache.t("Preise der Wishlist abrufen", "Fetch wishlist prices");
            case ERINNERUNGEN -> Sprache.t("Erinnerungen", "Reminders");
        };
    }

    public static String erklaerung(Option option) {
        return Leistungseinheit.text(switch (option) {
            case EINHEITSDAUER -> Sprache.t("So lang ist eine Lerneinheit im Lernplan. Sie ist auch die Vorbelegung für die Bearbeitungszeit neuer Übungsblätter.",
                    "This is how long a study unit lasts in the study plan. It is also the preset working time for new exercise sheets.");
            case EINHEIT_BEZEICHNUNG -> Sprache.t("So nennt die App die Punkte für Module. Wähle, was bei dir an der Uni üblich ist.",
                    "This is what the app calls the points for modules. Choose what your university uses.");
            case ANSTEHEND_TAGE -> Sprache.t("So weit schaut die Liste „Anstehend“ im Kalender voraus.",
                    "This is how far ahead the “Upcoming” list in the calendar looks.");
            case ANSTEHEND_ANZAHL -> Sprache.t("So viele Einträge zeigt die Liste „Anstehend“ höchstens.",
                    "The “Upcoming” list shows at most this many entries.");
            case TIPPS_ANZEIGEN -> Sprache.t("Zeigt oben in der Leiste kurze Tipps. Aus: keine Tipps.",
                    "Shows short tips in the bar at the top. Off: no tips.");
            case ANIMATION -> Sprache.t("An: Startanimation, bewegter Hintergrund und weiche Übergänge. Aus: alles steht still, die App startet ohne"
                    + " Animation. Gilt für alle Profile.",
                    "On: start animation, moving background and smooth transitions. Off: everything stands still, the app starts without"
                    + " animation. Applies to all profiles.");
            case LERN_INTENSIV_WOCHEN -> Sprache.t("So viele Wochen vor einer Klausur lernst du dichter.",
                    "You study more intensively this many weeks before an exam.");
            case LERN_TAGESLIMIT -> Sprache.t("So viele Stunden lernst du höchstens pro Tag, alle Module zusammen.",
                    "You study at most this many hours per day, all modules together.");
            case LERN_MAX_MODULE -> LernplanText.MAX_MODULE_ERKLAERUNG;
            case LERN_EINHEITEN_MODUL_TAG -> LernplanText.EINHEITEN_MODUL_TAG_ERKLAERUNG;
            case LERN_FENSTER_BEGINN -> Sprache.t("Nur ab dieser Uhrzeit wird gelernt.", "Studying starts no earlier than this time.");
            case LERN_FENSTER_ENDE -> Sprache.t("Nur bis zu dieser Uhrzeit wird gelernt.", "Studying ends no later than this time.");
            case LERN_FREIE_TAGE -> Sprache.t("An diesen Tagen wird nie gelernt.", "There is never any studying on these days.");
            case LERN_ZIEL_STUFE -> LernplanText.stufenErklaerung();
            case POMODORO_FOKUS -> Sprache.t("So lang ist eine Fokusrunde im Pomodoro-Modus des Lern-Timers. Nur die Fokuszeit zählt als Lernzeit.",
                    "This is how long a focus round lasts in the Pomodoro mode of the study timer. Only focus time counts as study time.");
            case POMODORO_PAUSE -> Sprache.t("So lang ist die Pause nach einer Fokusrunde. Die Pause zählt nicht als Lernzeit.",
                    "This is how long the break after a focus round lasts. The break does not count as study time.");
            case POMODORO_LANGE_PAUSE -> Sprache.t("So lang ist die Pause nach den eingestellten Fokusrunden.",
                    "This is how long the break after the set number of focus rounds lasts.");
            case POMODORO_RUNDEN -> Sprache.t("Nach so vielen Fokusrunden kommt die lange Pause.", "The long break comes after this many focus rounds.");
            case LERN_TAGESZIEL -> Sprache.t("So viele Minuten willst du am Tag lernen. Der Lern-Timer zeigt, wie weit du heute bist. Aus: keine Anzeige.",
                    "You want to study this many minutes a day. The study timer shows how far you are today. Off: not shown.");
            case PREISE_ABRUFEN -> Sprache.t("An: Die App liest Name und Preis eines Artikels von seiner Shop-Seite (nur diese Adresse, keine persönlichen"
                    + " Daten), automatisch höchstens einmal am Tag, solange sie läuft. Aus: nie ins Netz.",
                    "On: The app reads the name and price of an item from its shop page (only this address, no personal"
                    + " data), automatically at most once a day while it is running. Off: never goes online.");
            case ERINNERUNGEN -> Sprache.t("An: Eine Windows-Meldung unten rechts im Infobereich erinnert dich an Klausuren in 3 Tagen und morgen, an Fristen"
                    + " morgen und an Einsätze von gestern ohne Status. Das geht nur, solange die App läuft; jede Erinnerung kommt nur einmal."
                    + " Aus: keine Erinnerungen.",
                    "On: A Windows notification at the bottom right of the notification area reminds you of exams in 3 days and tomorrow, of"
                    + " deadlines tomorrow and of yesterday's shifts without a status. This only works while the app is running; each reminder"
                    + " comes only once. Off: no reminders.");
            case AUTO_SPEICHERN -> Sprache.t("An: Wer ein Formular oder einen Ablauf verlässt, wird nicht gefragt. Die App speichert, wenn sich etwas "
                    + "geändert hat. Aus: Die App fragt vorher. Ein neuer Lernplan fragt immer. Gilt für alle Profile.",
                    "On: Leaving a form or a flow does not ask. The app saves if something has "
                    + "changed. Off: The app asks first. A new study plan always asks. Applies to all profiles.");
        });
    }

    /** Anzeige eines Wertes in der Auswahl, z. B. "1,5 Stunden", "30 Tage", "20 Einträge". */
    public static String wert(Option option, int wert) {
        return switch (option) {
            case EINHEITSDAUER -> wert == 60 ? Sprache.t("1 Stunde", "1 hour") : wert == 90 ? Sprache.t("1,5 Stunden", "1.5 hours")
                    : wert == 120 ? Sprache.t("2 Stunden", "2 hours") : wert + Sprache.t(" Minuten", " minutes");
            case EINHEIT_BEZEICHNUNG -> Leistungseinheit.Bezeichnung.von(wert).auswahl();
            case ANSTEHEND_TAGE -> wert + Sprache.t(" Tage", " days");
            case ANSTEHEND_ANZAHL -> wert + Sprache.t(" Einträge", " entries");
            case TIPPS_ANZEIGEN, ANIMATION, AUTO_SPEICHERN, PREISE_ABRUFEN, ERINNERUNGEN -> wert == 1 ? SchalterText.AN : SchalterText.AUS;
            case LERN_INTENSIV_WOCHEN -> wert + Sprache.t(" Wochen", " weeks");
            case LERN_TAGESLIMIT -> wert == 1 ? Sprache.t("1 Stunde", "1 hour") : wert + Sprache.t(" Stunden", " hours");
            case LERN_MAX_MODULE -> wert == 1 ? Sprache.t("1 Modul", "1 module") : wert + Sprache.t(" Module", " modules");
            case LERN_EINHEITEN_MODUL_TAG -> wert == 1 ? Sprache.t("1 Einheit", "1 unit") : wert + Sprache.t(" Einheiten", " units");
            case LERN_FENSTER_BEGINN, LERN_FENSTER_ENDE -> String.format(Sprache.t("%02d:00 Uhr", "%02d:00"), wert);
            case LERN_FREIE_TAGE -> freieTage(wert);
            case LERN_ZIEL_STUFE -> Lernstufe.values()[wert].getAnzeigename();
            case POMODORO_FOKUS, POMODORO_PAUSE, POMODORO_LANGE_PAUSE -> wert + Sprache.t(" Minuten", " minutes");
            case LERN_TAGESZIEL -> wert == 0 ? SchalterText.AUS : wert + Sprache.t(" Minuten", " minutes");
            case POMODORO_RUNDEN -> wert + Sprache.t(" Runden", " rounds");
        };
    }

    /** "Keine" bzw. die Kurznamen der gesetzten Tage ("Sa, So"). */
    static String freieTage(int maske) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((maske & (1 << i)) != 0) {
                text.append(text.length() == 0 ? "" : ", ").append(tagKurz(i));
            }
        }
        return text.length() == 0 ? Sprache.t("Keine", "None") : text.toString();
    }

    /** Voller Name eines Wochentags (0 = Montag) für den Tooltip der Knöpfe, aus der Sprache der App ("Montag", "Monday"). */
    public static String tagVoll(int index) {
        return DayOfWeek.of(index + 1).getDisplayName(TextStyle.FULL, Sprache.locale());
    }

    /** Kurzname eines Wochentags (0 = Mo) für die Knöpfe ("Mo", "Mon"; die freistehende Form hat keinen Punkt). */
    public static String tagKurz(int index) {
        return DayOfWeek.of(index + 1).getDisplayName(TextStyle.SHORT_STANDALONE, Sprache.locale());
    }

    /** Kleine graue Zeile unter der Erklärung: der Standardwert. */
    public static String standard(Option option) {
        return Sprache.t("Standard: ", "Default: ") + wert(option, option.getStandard());
    }
}
