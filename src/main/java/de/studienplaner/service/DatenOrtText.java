package de.studienplaner.service;

import java.nio.file.Path;

/**
 * Die Texte zu Datenordner und Sicherungsordner (Optionen, Dialog, Start). Pfade stehen nur in der App, nie in Logs, Tests oder Doku.
 */
public final class DatenOrtText {

    private DatenOrtText() {
    }

    // ---------- Optionen ----------

    public static final String DATENORDNER_TITEL = "Datenordner";
    public static final String SICHERUNGSORDNER_TITEL = "Sicherungsordner";
    public static final String AENDERN = "Ändern";
    public static final String AUF_STANDARD = "Auf Standard zurück";
    public static final String GILT_NACH_NEUSTART = "Gilt nach dem Neustart.";
    public static final String SCHON_STANDARD = "Das ist schon der Standard.";
    public static final String WAHL_DATENORDNER = "Datenordner wählen";
    public static final String WAHL_SICHERUNGSORDNER = "Sicherungsordner wählen";

    public static String vorgemerkt(Path ordner) {
        return "Vorgemerkt: " + ordner + ". " + GILT_NACH_NEUSTART;
    }

    public static final String VORGEMERKT_STANDARD = "Vorgemerkt: der Standard. " + GILT_NACH_NEUSTART;

    /** Die Zeile unter dem Titel: Wo der Ordner jetzt ist, und ob es der Standard ist. */
    public static String zeile(Path ordner, boolean standard) {
        return ordner + (standard ? " (Standard)" : "");
    }

    // ---------- Prüfung des gewählten Ordners ----------

    public static final String GLEICHER_ORDNER = "Das ist schon der gewählte Ordner.";
    public static final String NICHT_DA = "Diesen Ordner gibt es nicht.";
    public static final String KEIN_ORDNER = "Das ist kein Ordner.";
    public static final String NICHT_BESCHREIBBAR = "In diesen Ordner kann nicht geschrieben werden.";
    public static final String SEMIKOLON = "Der Ordnerpfad darf kein Semikolon enthalten.";
    public static final String IM_ALTEN_ORDNER = "Der neue Ordner darf nicht im alten Ordner liegen und der alte nicht im neuen.";

    // ---------- Dialog: Datenordner wechseln ----------

    public static final String DIALOG_TITEL_DATEN = "Datenordner ändern?"; // Runde 13c: die Frage ist der Titel
    public static final String VERWENDEN_TITEL = "Vorhandene Datenbank verwenden?";
    public static final String KOPIEREN_TITEL = "Datenbank in den neuen Ordner kopieren?";
    public static final String DIALOG_TITEL_SICHERUNG = "Sicherungsordner ändern?";
    public static final String VERWENDEN = "Diese verwenden";
    public static final String KOPIEREN = "Kopieren";
    public static final String NICHT_KOPIEREN = "Nicht kopieren";
    public static final String ABBRECHEN = "Abbrechen";

    /** Im neuen Ordner liegt schon eine Datenbank: Sie wird verwendet, nichts wird kopiert und nichts überschrieben. */
    public static String schonEineDatenbank(Integer profile) {
        return "Dort liegt schon eine Datenbank" + (profile == null ? "" : " mit " + (profile == 1 ? "1 Profil" : profile + " Profilen"))
                + ".\n\nEs wird nichts kopiert und nichts überschrieben; deine bisherige bleibt liegen.";
    }

    public static final String KOPIEREN_FRAGE = "Die bisherige bleibt liegen; nichts wird verschoben oder gelöscht.\n\n"
            + "Ohne Kopie startet das Programm dort leer.";
    public static final String SICHERUNG_FRAGE = "Neue Sicherungen beginnen dort; die bisherigen bleiben liegen.";
    public static final String CLOUD_HINWEIS = "Cloud- oder Netzordner (OneDrive, Dropbox) können die Datenbank beschädigen.";
    public static final String UNVERSCHLUESSELT_HINWEIS = "Sicherungen sind unverschlüsselt. Liegt der Ordner auf einem USB-Stick, schütze ihn mit BitLocker.";
    public static final String GLEICHES_LAUFWERK = "Sicherungen liegen auf demselben Laufwerk wie die Daten. Fällt es aus, sind beide weg; "
            + "wähle besser eine zweite Platte oder einen USB-Stick.";

    // ---------- Aus Sicherung wiederherstellen ----------

    public static final String WIEDERHERSTELLEN_TITEL = "Wiederherstellen";
    public static final String AUS_SICHERUNG = "Aus Sicherung wiederherstellen";
    public static final String SICHERUNG_WAEHLEN = "Sicherung wählen";
    public static final String KEINE_SICHERUNG = "Noch keine Sicherung";
    public static final String ZUERST_WAEHLEN = "Wähle zuerst eine Sicherung.";
    public static final String NICHT_VOLLSTAENDIG = "Diese Sicherung lässt sich nicht als vollständig prüfen.";
    public static final String WIEDERHERSTELLEN_FRAGE_TITEL = "Aus dieser Sicherung wiederherstellen?";
    public static final String WIEDERHERSTELLEN_JA = "Wiederherstellen";
    public static final String WIEDERHERSTELLEN_VORGEMERKT = "Wird beim nächsten Start wiederhergestellt.";
    private static final java.time.format.DateTimeFormatter SICHERUNG_ZEIT = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    /** Ein Eintrag der Auswahl: Datum und Uhrzeit, ein verdächtiger Stand ist markiert. */
    public static String sicherung(java.time.LocalDateTime zeit, boolean verdaechtig) {
        return SICHERUNG_ZEIT.format(zeit) + (verdaechtig ? " ⚠ verdächtig (wenige Daten)" : "");
    }

    public static String wiederherstellenFrage(java.time.LocalDateTime zeit) {
        return "Beim nächsten Start ersetzt die Sicherung vom " + SICHERUNG_ZEIT.format(zeit)
                + " deine jetzigen Daten.\n\nDie jetzige Datenbank wird vorher in den Sicherungsordner kopiert.";
    }

    // ---------- Start (Umzug) ----------

    public static String umgezogen(Path alt, Path neu, boolean kopiert) {
        return "Der Datenordner ist jetzt " + neu + (kopiert ? " (die Datenbank wurde kopiert)" : "") + ". Der bisherige Ordner " + alt
                + " bleibt unverändert liegen.";
    }

    public static String sicherungUmgezogen(Path neu) {
        return "Der Sicherungsordner ist jetzt " + neu + ". Die bisherigen Sicherungen bleiben unverändert liegen.";
    }

    public static String umzugGescheitert(Path ziel, String grund) {
        return "Der Wechsel nach " + ziel + " ging nicht: " + grund + " Das Programm benutzt weiter den bisherigen Ordner; der Wunsch bleibt vorgemerkt.";
    }

    public static final String KOPIE_UNVOLLSTAENDIG = "Die Kopie der Datenbank ist nicht vollständig.";
}
