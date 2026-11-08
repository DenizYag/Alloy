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

    public static final String DIALOG_TITEL_DATEN = "Datenordner ändern";
    public static final String DIALOG_TITEL_SICHERUNG = "Sicherungsordner ändern";
    public static final String VERWENDEN = "Diese verwenden";
    public static final String KOPIEREN = "Kopieren";
    public static final String NICHT_KOPIEREN = "Nicht kopieren";
    public static final String ABBRECHEN = "Abbrechen";

    /** Im neuen Ordner liegt schon eine Datenbank: Sie wird verwendet, nichts wird kopiert und nichts überschrieben. */
    public static String schonEineDatenbank(Integer profile) {
        return "Dort liegt schon eine Datenbank" + (profile == null ? "" : " mit " + (profile == 1 ? "1 Profil" : profile + " Profilen"))
                + ". Wenn du sie verwendest, wird nichts kopiert und nichts überschrieben. Deine bisherige Datenbank bleibt unverändert liegen.";
    }

    public static final String KOPIEREN_FRAGE = "Soll deine Datenbank in den neuen Ordner kopiert werden? Die bisherige Datenbank bleibt unverändert "
            + "liegen, es wird nie etwas verschoben oder gelöscht. Ohne Kopie startet das Programm dort mit einer leeren Datenbank.";
    public static final String SICHERUNG_FRAGE = "Die Sicherungen im neuen Ordner beginnen leer; die bisherigen Sicherungen bleiben liegen. Der Datenstand "
            + "für die Verlust-Warnung wird mitgenommen.";
    public static final String CLOUD_HINWEIS = "Ein Ordner in der Cloud (OneDrive, Dropbox) oder auf einem Netzlaufwerk kann die Datenbank beschädigen. "
            + "Besser ist ein Ordner auf diesem Rechner.";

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
