package de.studienplaner.service;

/**
 * Die Sätze in den Sprechblasen (Fehlerkonzept): je fehlerhaftem Feld ein kurzer Satz, der sagt, was zu tun ist. Eine Blase erscheint
 * erst nach einem Klick auf Speichern, Weiter oder Übernehmen; vorher zeigt nur der rote Rand den Fehler.
 */
public final class FehlerText {

    private FehlerText() {
    }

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
}
