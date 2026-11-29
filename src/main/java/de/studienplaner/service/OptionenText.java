package de.studienplaner.service;

/**
 * Alle Texte der Seite "Einstellungen" an einer Stelle (rein, mit Test gegen Auslassungspunkte und Kopien).
 * Klartext, kurze Sätze, keine Fachwörter.
 */
public final class OptionenText {

    private OptionenText() {
    }

    public static final String SEITE = "Einstellungen";
    public static final String ZURUECKSETZEN = "Auf Standard zurücksetzen";
    public static final String GESPEICHERT = "Gespeichert.";
    public static final String TIPP = "Die Optionen unter „Allgemein“ gelten für alle Profile, die anderen nur für dieses. "
            + "Jede Änderung wird sofort gespeichert.";

    public static final String RUECKFRAGE_TITEL = "Alle Optionen zurücksetzen?"; // Runde 13c: die Frage ist der Titel
    public static final String RUECKFRAGE_TEXT = "Deine eigenen Einstellungen in diesem Profil gehen verloren.";
    public static final String RUECKFRAGE_JA = "Zurücksetzen";
    public static final String UNGEWOEHNLICH_TITEL = "Wirklich so einstellen?";
    public static final String UNGEWOEHNLICH_JA = "Trotzdem speichern";
    public static final String SCHON_STANDARD = "Alle Optionen stehen schon auf dem Standard.";
    public static final String ZURUECKGESETZT = "Alle Optionen stehen wieder auf dem Standard.";

    public static final String STINE_TITEL = "Module-Import (Stine)";
    public static final String STINE_KNOPF = "Module-Import (Stine)";
    /** Die eine Zeile unter den drei Import-Karten im Bereich Daten. */
    public static final String IMPORT_INFO = "Die App liest nur Dateien oder eingefügte Daten und verbindet sich nie mit Stine oder Moodle.";
    public static final String STINE_ERKLAERUNG = "Modulhandbuch und Leistungskonto aus Stine.";
    /** Der Knopf jeder Import-Karte (der Name steht als Titel darüber). */
    public static final String KARTE_KNOPF = "Öffnen";

    public static String gruppe(Option.Gruppe gruppe) {
        return switch (gruppe) {
            case ANZEIGE -> "Anzeige";
            case LERNPLANER -> "Lern-Planer";
            case ALLGEMEIN -> "Speichern";
        };
    }

    public static final String GRUPPE_DATEN = "Daten";
    public static final String GRUPPE_ORDNER = "Ordner";
    public static final String REITER_ALLGEMEIN = "Allgemein";
    public static final String REITER_ANZEIGE = "Anzeige";
    public static final String REITER_LERNPLANER = "Lern-Planer";
    /** Runde 8: Angaben zur Person für Jobs, Finanzen, Steuern und Lifestyle. */
    public static final String REITER_STAMMDATEN = "Stammdaten";

    public static String bezeichnung(Option option) {
        return switch (option) {
            case EINHEITSDAUER -> "Dauer einer Einheit";
            case EINHEIT_BEZEICHNUNG -> "Punkte heißen:";
            case ANSTEHEND_TAGE -> "Anstehend: Zeitraum";
            case ANSTEHEND_ANZAHL -> "Anstehend: Anzahl";
            case TIPPS_ANZEIGEN -> "Tipps anzeigen";
            case ANIMATION -> "Animationen";
            case LERN_INTENSIV_WOCHEN -> "Intensivphase vor der Klausur";
            case LERN_TAGESLIMIT -> "Tageslimit zum Lernen";
            case LERN_MAX_MODULE -> "Höchstens Module pro Tag";
            case LERN_EINHEITEN_MODUL_TAG -> "Lerneinheiten pro Modul und Tag";
            case LERN_FENSTER_BEGINN -> "Lernzeitfenster: Beginn";
            case LERN_FENSTER_ENDE -> "Lernzeitfenster: Ende";
            case LERN_FREIE_TAGE -> "Lernfreie Wochentage";
            case LERN_ZIEL_STUFE -> "Standard-Ziel-Stufe";
            case POMODORO_FOKUS -> "Pomodoro: Fokus";
            case POMODORO_PAUSE -> "Pomodoro: Pause";
            case POMODORO_LANGE_PAUSE -> "Pomodoro: lange Pause";
            case POMODORO_RUNDEN -> "Pomodoro: Runden bis zur langen Pause";
            case LERN_TAGESZIEL -> "Tagesziel im Lern-Timer";
            case AUTO_SPEICHERN -> "Automatisch zwischenspeichern";
            case PREISE_ABRUFEN -> "Preise der Wishlist abrufen";
            case ERINNERUNGEN -> "Erinnerungen";
        };
    }

    public static String erklaerung(Option option) {
        return Leistungseinheit.text(switch (option) {
            case EINHEITSDAUER -> "So lang ist eine Lerneinheit im Lernplan. Sie ist auch die Vorbelegung für die Bearbeitungszeit neuer Übungsblätter.";
            case EINHEIT_BEZEICHNUNG -> "So nennt die App die Punkte für Module. Wähle, was bei dir an der Uni üblich ist.";
            case ANSTEHEND_TAGE -> "So weit schaut die Liste „Anstehend“ im Kalender voraus.";
            case ANSTEHEND_ANZAHL -> "So viele Einträge zeigt die Liste „Anstehend“ höchstens.";
            case TIPPS_ANZEIGEN -> "Zeigt oben in der Leiste kurze Tipps. Aus: keine Tipps.";
            case ANIMATION -> "An: Startanimation, bewegter Hintergrund und weiche Übergänge. Aus: alles steht still, die App startet ohne"
                    + " Animation. Gilt für alle Profile.";
            case LERN_INTENSIV_WOCHEN -> "So viele Wochen vor einer Klausur lernst du dichter.";
            case LERN_TAGESLIMIT -> "So viele Stunden lernst du höchstens pro Tag, alle Module zusammen.";
            case LERN_MAX_MODULE -> LernplanText.MAX_MODULE_ERKLAERUNG;
            case LERN_EINHEITEN_MODUL_TAG -> LernplanText.EINHEITEN_MODUL_TAG_ERKLAERUNG;
            case LERN_FENSTER_BEGINN -> "Nur ab dieser Uhrzeit wird gelernt.";
            case LERN_FENSTER_ENDE -> "Nur bis zu dieser Uhrzeit wird gelernt.";
            case LERN_FREIE_TAGE -> "An diesen Tagen wird nie gelernt.";
            case LERN_ZIEL_STUFE -> LernplanText.stufenErklaerung();
            case POMODORO_FOKUS -> "So lang ist eine Fokusrunde im Pomodoro-Modus des Lern-Timers. Nur die Fokuszeit zählt als Lernzeit.";
            case POMODORO_PAUSE -> "So lang ist die Pause nach einer Fokusrunde. Die Pause zählt nicht als Lernzeit.";
            case POMODORO_LANGE_PAUSE -> "So lang ist die Pause nach den eingestellten Fokusrunden.";
            case POMODORO_RUNDEN -> "Nach so vielen Fokusrunden kommt die lange Pause.";
            case LERN_TAGESZIEL -> "So viele Minuten willst du am Tag lernen. Der Lern-Timer zeigt, wie weit du heute bist. Aus: keine Anzeige.";
            case PREISE_ABRUFEN -> "An: Die App liest Name und Preis eines Artikels von seiner Shop-Seite (nur diese Adresse, keine persönlichen"
                    + " Daten), automatisch höchstens einmal am Tag, solange sie läuft. Aus: nie ins Netz.";
            case ERINNERUNGEN -> "An: Eine Windows-Meldung unten rechts im Infobereich erinnert dich an Klausuren in 3 Tagen und morgen, an Fristen"
                    + " morgen und an Einsätze von gestern ohne Status. Das geht nur, solange die App läuft; jede Erinnerung kommt nur einmal."
                    + " Aus: keine Erinnerungen.";
            case AUTO_SPEICHERN -> "An: Wer ein Formular oder einen Ablauf verlässt, wird nicht gefragt. Die App speichert, wenn sich etwas "
                    + "geändert hat. Aus: Die App fragt vorher. Ein neuer Lernplan fragt immer. Gilt für alle Profile.";
        });
    }

    /** Anzeige eines Wertes in der Auswahl, z. B. "1,5 Stunden", "30 Tage", "20 Einträge". */
    public static String wert(Option option, int wert) {
        return switch (option) {
            case EINHEITSDAUER -> wert == 60 ? "1 Stunde" : wert == 90 ? "1,5 Stunden" : wert == 120 ? "2 Stunden" : wert + " Minuten";
            case EINHEIT_BEZEICHNUNG -> Leistungseinheit.Bezeichnung.von(wert).auswahl();
            case ANSTEHEND_TAGE -> wert + " Tage";
            case ANSTEHEND_ANZAHL -> wert + " Einträge";
            case TIPPS_ANZEIGEN, ANIMATION, AUTO_SPEICHERN, PREISE_ABRUFEN, ERINNERUNGEN -> wert == 1 ? SchalterText.AN : SchalterText.AUS;
            case LERN_INTENSIV_WOCHEN -> wert + " Wochen";
            case LERN_TAGESLIMIT -> wert == 1 ? "1 Stunde" : wert + " Stunden";
            case LERN_MAX_MODULE -> wert == 1 ? "1 Modul" : wert + " Module";
            case LERN_EINHEITEN_MODUL_TAG -> wert == 1 ? "1 Einheit" : wert + " Einheiten";
            case LERN_FENSTER_BEGINN, LERN_FENSTER_ENDE -> String.format("%02d:00 Uhr", wert);
            case LERN_FREIE_TAGE -> freieTage(wert);
            case LERN_ZIEL_STUFE -> Lernstufe.values()[wert].getAnzeigename();
            case POMODORO_FOKUS, POMODORO_PAUSE, POMODORO_LANGE_PAUSE -> wert + " Minuten";
            case LERN_TAGESZIEL -> wert == 0 ? SchalterText.AUS : wert + " Minuten";
            case POMODORO_RUNDEN -> wert + " Runden";
        };
    }

    private static final String[] TAGE = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
    private static final String[] TAGE_VOLL = {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};

    /** "Keine" bzw. die Kurznamen der gesetzten Tage ("Sa, So"). */
    static String freieTage(int maske) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < TAGE.length; i++) {
            if ((maske & (1 << i)) != 0) {
                text.append(text.length() == 0 ? "" : ", ").append(TAGE[i]);
            }
        }
        return text.length() == 0 ? "Keine" : text.toString();
    }

    /** Voller Name eines Wochentags (0 = Montag) für den Tooltip der Knöpfe. */
    public static String tagVoll(int index) {
        return TAGE_VOLL[index];
    }

    /** Kurzname eines Wochentags (0 = Mo) für die Knöpfe. */
    public static String tagKurz(int index) {
        return TAGE[index];
    }

    /** Kleine graue Zeile unter der Erklärung: der Standardwert. */
    public static String standard(Option option) {
        return "Standard: " + wert(option, option.getStandard());
    }
}
