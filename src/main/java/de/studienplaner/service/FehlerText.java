package de.studienplaner.service;

/**
 * Die Sätze in den Sprechblasen (Fehlerkonzept): je fehlerhaftem Feld ein kurzer Satz, der sagt, was zu tun ist. Eine Blase erscheint
 * erst nach einem Klick auf Speichern, Weiter oder Übernehmen; vorher zeigt nur der rote Rand den Fehler.
 */
public final class FehlerText {

    private FehlerText() {
    }

    // ---------- Kontoauszug (P6: ohne Dateinamen, der Name kann Daten enthalten) ----------

    public static final String KONTOAUSZUG_UNLESBAR = "Die Kontoauszüge ließen sich nicht lesen.";
    public static final String KONTOAUSZUG_ZU_GROSS = "Eine Datei ist größer als 20 MB.";
    public static final String KONTOAUSZUG_DATEI_UNLESBAR = "Eine Datei ließ sich nicht lesen.";

    // ---------- Profilformular ----------

    public static final String PROFIL_NAME = "Trage deinen Namen ein.";
    public static final String PROFIL_STUDIENGANG = "Trage den Namen deines Studiengangs ein.";
    public static final String PROFIL_ABSCHLUSS = "Wähle deinen Abschluss.";
    public static final String PROFIL_SEMESTER = "Wähle dein aktuelles Semester.";
    public static final String PROFIL_REGELSTUDIENZEIT = "Trage die Regelstudienzeit in Semestern ein.";
    public static final String PROFIL_VERSUCHE = "Trage ein, wie viele Prüfungsversuche pro Modul erlaubt sind.";

    /** Der Satz für die Gesamtpunkte (die Bezeichnung der Punkte richtet sich nach dem Profil). */
    public static String profilGesamtpunkte() {
        return Leistungseinheit.text("Trage die Gesamt-{LP} deines Studiums ein.");
    }

    // ---------- Modul ----------

    public static final String MODUL_KEIN_BEREICH = "Lege zuerst einen Modulbereich an.";

    // ---------- Job und Einsatz ----------

    public static final String JOB_WAEHLEN = "Wähle ein Job-Profil aus oder lege ein neues an.";
    public static final String EINSATZ_WOCHENTAG = "Wähle mindestens einen Wochentag.";
    public static final String EINSATZ_DATUM = "Wähle ein Datum.";
    public static final String EINSATZ_BEGINN = "Trage den Beginn ein.";
    public static final String EINSATZ_ENDE = "Trage das Ende ein.";

    // ---------- Versuch ----------

    public static final String VERSUCH_MODUL = "Wähle ein Modul.";
    public static final String VERSUCH_SEMESTER = "Wähle ein Semester.";
    public static final String VERSUCH_TERMIN = "Wähle einen Termin.";

    // ---------- Allgemein (aus den Pflichtfeldern der Formulare) ----------

    /** Der Satz für ein leeres Eingabefeld: "Gib Name ein." */
    public static String eingeben(String feld) {
        return "Gib " + feld + " ein.";
    }

    /** Der Satz für eine fehlende Auswahl: "Wähle einen Bereich." */
    public static String waehlen(String was) {
        return "Wähle " + was + ".";
    }
}
