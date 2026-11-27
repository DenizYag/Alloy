package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Alle Texte der Entwürfe an einer Stelle (rein). */
public final class EntwurfText {

    public static final String UNLESBAR = "Der Entwurf konnte nicht geladen werden. Du beginnst neu.";

    // Beim Verlassen eines Ablaufs mit Änderungen
    public static final String ZWISCHEN_TITEL = "Zwischenspeichern?";
    public static final String ZWISCHEN_TEXT = "Dann machst du später hier weiter."; // Runde 13c: Antwort zuerst, kurz
    public static final String ZWISCHENSPEICHERN = "Zwischenspeichern";
    public static final String NICHT_SPEICHERN = "Nicht speichern";
    public static final String ZURUECK = "Zurück";

    // Option "Automatisch zwischenspeichern": die grüne Meldung und die rote, wenn das stille Speichern nicht ging
    public static final String AUTO_GESPEICHERT = "Automatisch zwischengespeichert";
    public static final String AUTO_FEHLER = "Automatisch speichern war nicht möglich. Prüfe die Eingaben.";

    // Beim Öffnen eines Ablaufs mit vorhandenem Entwurf
    public static final String FORTSETZEN_TITEL = "Weiter machen, wo du zuletzt aufgehört hast?";
    public static final String WEITERMACHEN = "Weitermachen";
    public static final String LOESCHEN_NEU = "Löschen und neu beginnen";
    public static final String ABBRECHEN = "Abbrechen";

    public static final String IMPORT_BESCHREIBUNG = "Module-Import (Stine)";

    // Zweiter Entwurf für dasselbe Semester
    public static final String ERSETZEN_TITEL = "Entwurf ersetzen?";
    public static final String ERSETZEN_TEXT = "Für dieses Semester gibt es schon einen.";
    public static final String ERSETZEN = "Ersetzen";
    public static final String BEHALTEN = "Behalten";

    // Entwurf in der Liste der Lernpläne
    public static final String UNVOLLSTAENDIG = "Unvollständig";
    public static final String NOCH_NICHT_FERTIG = "Der Plan ist noch nicht fertig.";
    public static final String LOESCHEN_JA = "Löschen";
    public static final String GELOESCHT = "Der Entwurf wurde gelöscht.";

    /** Runde 13c: die Frage ist der Titel. */
    public static String loeschenTitel(String name) {
        return "Entwurf „" + name + "“ löschen?";
    }

    public static final String LOESCHEN_TEXT = "Das lässt sich nicht rückgängig machen.";

    public static String semesterplanLoeschenTitel(String name) {
        return "Semesterplan „" + name + "“ löschen?";
    }

    public static final String SEMESTERPLAN_LOESCHEN_TEXT = "Ist er aktiv, verschwinden seine Termine aus dem Kalender. Prüfungsversuche bleiben.";

    /** "Schritt 2 von 3". */
    public static String schrittText(int schrittAbNull, int gesamt) {
        return "Schritt " + (schrittAbNull + 1) + " von " + gesamt;
    }

    /** "Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern." */
    public static String statusText(int schrittAbNull, int gesamt, LocalDate zuletzt, LocalDate heute) {
        return UNVOLLSTAENDIG + ", " + schrittText(schrittAbNull, gesamt) + ", zuletzt bearbeitet " + zeit(zuletzt, heute) + ".";
    }

    private EntwurfText() {
    }

    /** "heute", "gestern", "vor 3 Tagen". */
    public static String zeit(LocalDate zuletzt, LocalDate heute) {
        long tage = Math.max(0, ChronoUnit.DAYS.between(zuletzt, heute));
        return tage == 0 ? "heute" : tage == 1 ? "gestern" : "vor " + tage + " Tagen";
    }

    /** "Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern." */
    public static String fortsetzenText(String beschreibung, int schrittAbNull, int gesamt, LocalDate zuletzt, LocalDate heute) {
        return beschreibung + ", " + schrittText(schrittAbNull, gesamt) + ", zuletzt bearbeitet " + zeit(zuletzt, heute) + ".";
    }
}
