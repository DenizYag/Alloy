package de.studienplaner.service;

/**
 * Die Sätze in den Sprechblasen (Fehlerkonzept): je fehlerhaftem Feld ein kurzer Satz, der sagt, was zu tun ist. Eine Blase erscheint
 * erst nach einem Klick auf Speichern, Weiter oder Übernehmen; vorher zeigt nur der rote Rand den Fehler.
 */
public final class FehlerText {

    private FehlerText() {
    }

    // ---------- Kontoauszug (P6: ohne Dateinamen, der Name kann Daten enthalten) ----------

    public static final String KONTOAUSZUG_UNLESBAR = Sprache.t("Die Kontoauszüge ließen sich nicht lesen.", "The bank statements could not be read.");
    public static final String KONTOAUSZUG_ZU_GROSS = Sprache.t("Eine Datei ist größer als 20 MB.", "A file is larger than 20 MB.");
    public static final String KONTOAUSZUG_DATEI_UNLESBAR = Sprache.t("Eine Datei ließ sich nicht lesen.", "A file could not be read.");

    // ---------- Profilformular ----------

    public static final String PROFIL_NAME = Sprache.t("Trage deinen Namen ein.", "Enter your name.");
    public static final String PROFIL_STUDIENGANG = Sprache.t("Trage den Namen deines Studiengangs ein.", "Enter the name of your degree program.");
    public static final String PROFIL_ABSCHLUSS = Sprache.t("Wähle deinen Abschluss.", "Choose your degree.");
    public static final String PROFIL_SEMESTER = Sprache.t("Wähle dein aktuelles Semester.", "Choose your current semester.");
    public static final String PROFIL_REGELSTUDIENZEIT = Sprache.t("Trage die Regelstudienzeit in Semestern ein.", "Enter the standard period of study in semesters.");
    public static final String PROFIL_VERSUCHE = Sprache.t("Trage ein, wie viele Prüfungsversuche pro Modul erlaubt sind.", "Enter how many exam attempts are allowed per module.");

    /** Der Satz für die Gesamtpunkte (die Bezeichnung der Punkte richtet sich nach dem Profil). */
    public static String profilGesamtpunkte() {
        return Leistungseinheit.text(Sprache.t("Trage die Gesamt-{LP} deines Studiums ein.", "Enter the total {LP} of your studies."));
    }

    // ---------- Modul ----------

    public static final String MODUL_KEIN_BEREICH = Sprache.t("Lege zuerst einen Modulbereich an.", "Create a module area first.");

    // ---------- Job und Einsatz ----------

    public static final String JOB_WAEHLEN = Sprache.t("Wähle ein Job-Profil aus oder lege ein neues an.", "Choose a job profile or create a new one.");
    public static final String EINSATZ_WOCHENTAG = Sprache.t("Wähle mindestens einen Wochentag.", "Choose at least one weekday.");
    public static final String EINSATZ_DATUM = Sprache.t("Wähle ein Datum.", "Choose a date.");
    public static final String EINSATZ_BEGINN = Sprache.t("Trage den Beginn ein.", "Enter the start.");
    public static final String EINSATZ_ENDE = Sprache.t("Trage das Ende ein.", "Enter the end.");

    // ---------- Versuch ----------

    public static final String VERSUCH_MODUL = Sprache.t("Wähle ein Modul.", "Choose a module.");
    public static final String VERSUCH_SEMESTER = Sprache.t("Wähle ein Semester.", "Choose a semester.");
    public static final String VERSUCH_TERMIN = Sprache.t("Wähle einen Termin.", "Choose a date.");

    // ---------- Allgemein (aus den Pflichtfeldern der Formulare) ----------

    /** Der Satz für ein leeres Eingabefeld: "Gib Name ein." */
    public static String eingeben(String feld) {
        return Sprache.englisch() ? "Enter " + feld + "." : "Gib " + feld + " ein.";
    }

    /** Der Satz für eine fehlende Auswahl: "Wähle einen Bereich." */
    public static String waehlen(String was) {
        return Sprache.englisch() ? "Choose " + was + "." : "Wähle " + was + ".";
    }
}
