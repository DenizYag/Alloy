package de.studienplaner.service;

import java.nio.file.Path;

/**
 * Die Texte zu Datenordner und Sicherungsordner (Optionen, Dialog, Start). Pfade stehen nur in der App, nie in Logs, Tests oder Doku.
 */
public final class DatenOrtText {

    private DatenOrtText() {
    }

    // ---------- Optionen ----------

    public static final String DATENORDNER_TITEL = Sprache.t("Datenordner", "Data folder");
    public static final String SICHERUNGSORDNER_TITEL = Sprache.t("Sicherungsordner", "Backup folder");
    public static final String AENDERN = Sprache.t("Ändern", "Change");
    public static final String AUF_STANDARD = Sprache.t("Auf Standard zurück", "Reset to default");
    public static final String GILT_NACH_NEUSTART = Sprache.t("Gilt nach dem Neustart.", "Applies after restart.");
    public static final String SCHON_STANDARD = Sprache.t("Das ist schon der Standard.", "This is already the default.");
    public static final String WAHL_DATENORDNER = Sprache.t("Datenordner wählen", "Choose data folder");
    public static final String WAHL_SICHERUNGSORDNER = Sprache.t("Sicherungsordner wählen", "Choose backup folder");

    public static String vorgemerkt(Path ordner) {
        return Sprache.t("Vorgemerkt: ", "Scheduled: ") + ordner + ". " + GILT_NACH_NEUSTART;
    }

    public static final String VORGEMERKT_STANDARD = Sprache.t("Vorgemerkt: der Standard. ", "Scheduled: the default. ") + GILT_NACH_NEUSTART;

    /** Die Zeile unter dem Titel: Wo der Ordner jetzt ist, und ob es der Standard ist. */
    public static String zeile(Path ordner, boolean standard) {
        return ordner + (standard ? Sprache.t(" (Standard)", " (default)") : "");
    }

    // ---------- Prüfung des gewählten Ordners ----------

    public static final String GLEICHER_ORDNER = Sprache.t("Das ist schon der gewählte Ordner.", "This is already the selected folder.");
    public static final String NICHT_DA = Sprache.t("Diesen Ordner gibt es nicht.", "This folder does not exist.");
    public static final String KEIN_ORDNER = Sprache.t("Das ist kein Ordner.", "This is not a folder.");
    public static final String NICHT_BESCHREIBBAR = Sprache.t("In diesen Ordner kann nicht geschrieben werden.", "This folder is not writable.");
    public static final String SEMIKOLON = Sprache.t("Der Ordnerpfad darf kein Semikolon enthalten.", "The folder path must not contain a semicolon.");
    public static final String IM_ALTEN_ORDNER = Sprache.t("Der neue Ordner darf nicht im alten Ordner liegen und der alte nicht im neuen.",
            "The new folder must not be inside the old one, and the old one not inside the new one.");

    // ---------- Dialog: Datenordner wechseln ----------

    public static final String DIALOG_TITEL_DATEN = Sprache.t("Datenordner ändern?", "Change data folder?"); // Runde 13c: die Frage ist der Titel
    public static final String VERWENDEN_TITEL = Sprache.t("Vorhandene Datenbank verwenden?", "Use existing database?");
    public static final String KOPIEREN_TITEL = Sprache.t("Datenbank in den neuen Ordner kopieren?", "Copy database to the new folder?");
    public static final String DIALOG_TITEL_SICHERUNG = Sprache.t("Sicherungsordner ändern?", "Change backup folder?");
    public static final String VERWENDEN = Sprache.t("Diese verwenden", "Use this one");
    public static final String KOPIEREN = Sprache.t("Kopieren", "Copy");
    public static final String NICHT_KOPIEREN = Sprache.t("Nicht kopieren", "Don't copy");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    /** Im neuen Ordner liegt schon eine Datenbank: Sie wird verwendet, nichts wird kopiert und nichts überschrieben. */
    public static String schonEineDatenbank(Integer profile) {
        if (Sprache.englisch()) {
            return "There is already a database there" + (profile == null ? "" : " with " + (profile == 1 ? "1 profile" : profile + " profiles"))
                    + ".\n\nNothing is copied or overwritten; your current one stays where it is.";
        }
        return "Dort liegt schon eine Datenbank" + (profile == null ? "" : " mit " + (profile == 1 ? "1 Profil" : profile + " Profilen"))
                + ".\n\nEs wird nichts kopiert und nichts überschrieben; deine bisherige bleibt liegen.";
    }

    public static final String KOPIEREN_FRAGE = Sprache.t("Die bisherige bleibt liegen; nichts wird verschoben oder gelöscht.\n\n"
            + "Ohne Kopie startet das Programm dort leer.",
            "The current one stays where it is; nothing is moved or deleted.\n\n"
            + "Without a copy the program starts empty there.");
    public static final String SICHERUNG_FRAGE = Sprache.t("Neue Sicherungen beginnen dort; die bisherigen bleiben liegen.",
            "New backups start there; the existing ones stay where they are.");
    public static final String CLOUD_HINWEIS = Sprache.t("Cloud- oder Netzordner (OneDrive, Dropbox) können die Datenbank beschädigen.",
            "Cloud or network folders (OneDrive, Dropbox) can damage the database.");
    public static final String UNVERSCHLUESSELT_HINWEIS = Sprache.t("Sicherungen sind unverschlüsselt. Liegt der Ordner auf einem USB-Stick, schütze ihn mit BitLocker.",
            "Backups are not encrypted. If the folder is on a USB stick, protect it with BitLocker.");
    public static final String GLEICHES_LAUFWERK = Sprache.t("Sicherungen liegen auf demselben Laufwerk wie die Daten. Fällt es aus, sind beide weg; "
            + "wähle besser eine zweite Platte oder einen USB-Stick.",
            "Backups are on the same drive as the data. If it fails, both are gone; "
            + "better choose a second drive or a USB stick.");

    // ---------- Aus Sicherung wiederherstellen ----------

    public static final String WIEDERHERSTELLEN_TITEL = Sprache.t("Wiederherstellen", "Restore");
    public static final String AUS_SICHERUNG = Sprache.t("Aus Sicherung wiederherstellen", "Restore from backup");
    public static final String SICHERUNG_WAEHLEN = Sprache.t("Sicherung wählen", "Choose backup");
    public static final String KEINE_SICHERUNG = Sprache.t("Noch keine Sicherung", "No backup yet");
    public static final String ZUERST_WAEHLEN = Sprache.t("Wähle zuerst eine Sicherung.", "Choose a backup first.");
    public static final String NICHT_VOLLSTAENDIG = Sprache.t("Diese Sicherung lässt sich nicht als vollständig prüfen.", "This backup can't be verified as complete.");
    public static final String WIEDERHERSTELLEN_FRAGE_TITEL = Sprache.t("Aus dieser Sicherung wiederherstellen?", "Restore from this backup?");
    public static final String WIEDERHERSTELLEN_JA = Sprache.t("Wiederherstellen", "Restore");
    public static final String WIEDERHERSTELLEN_VORGEMERKT = Sprache.t("Wird beim nächsten Start wiederhergestellt.", "Will be restored at the next start.");
    // bleibt deutsch: Formatmuster, kein sichtbarer Text (Datum und Uhrzeit sind in beiden Sprachen gleich lesbar)
    private static final java.time.format.DateTimeFormatter SICHERUNG_ZEIT = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    /** Ein Eintrag der Auswahl: Datum und Uhrzeit, ein verdächtiger Stand ist markiert. */
    public static String sicherung(java.time.LocalDateTime zeit, boolean verdaechtig) {
        return SICHERUNG_ZEIT.format(zeit) + (verdaechtig ? Sprache.t(" ⚠ verdächtig (wenige Daten)", " ⚠ suspicious (little data)") : "");
    }

    public static String wiederherstellenFrage(java.time.LocalDateTime zeit) {
        return Sprache.englisch()
                ? "At the next start, the backup from " + SICHERUNG_ZEIT.format(zeit)
                + " replaces your current data.\n\nThe current database is copied to the backup folder first."
                : "Beim nächsten Start ersetzt die Sicherung vom " + SICHERUNG_ZEIT.format(zeit)
                + " deine jetzigen Daten.\n\nDie jetzige Datenbank wird vorher in den Sicherungsordner kopiert.";
    }

    // ---------- Start (Umzug) ----------

    public static String umgezogen(Path alt, Path neu, boolean kopiert) {
        if (Sprache.englisch()) {
            return "The data folder is now " + neu + (kopiert ? " (the database was copied)" : "") + ". The previous folder " + alt
                    + " stays unchanged.";
        }
        return "Der Datenordner ist jetzt " + neu + (kopiert ? " (die Datenbank wurde kopiert)" : "") + ". Der bisherige Ordner " + alt
                + " bleibt unverändert liegen.";
    }

    public static String sicherungUmgezogen(Path neu) {
        return Sprache.englisch()
                ? "The backup folder is now " + neu + ". The existing backups stay unchanged."
                : "Der Sicherungsordner ist jetzt " + neu + ". Die bisherigen Sicherungen bleiben unverändert liegen.";
    }

    public static String umzugGescheitert(Path ziel, String grund) {
        return Sprache.englisch()
                ? "Switching to " + ziel + " failed: " + grund + " The program keeps using the previous folder; your request stays scheduled."
                : "Der Wechsel nach " + ziel + " ging nicht: " + grund + " Das Programm benutzt weiter den bisherigen Ordner; der Wunsch bleibt vorgemerkt.";
    }

    public static final String KOPIE_UNVOLLSTAENDIG = Sprache.t("Die Kopie der Datenbank ist nicht vollständig.", "The copy of the database is incomplete.");
}
