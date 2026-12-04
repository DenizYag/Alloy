package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Alle Texte der Entwürfe an einer Stelle (rein). */
public final class EntwurfText {

    public static final String UNLESBAR = Sprache.t("Der Entwurf konnte nicht geladen werden. Du beginnst neu.", "The draft could not be loaded. You are starting over.");

    // Beim Verlassen eines Ablaufs mit Änderungen
    public static final String ZWISCHEN_TITEL = Sprache.t("Zwischenspeichern?", "Save as draft?");
    public static final String ZWISCHEN_TEXT = Sprache.t("Dann machst du später hier weiter.", "Then you can pick up here later."); // Runde 13c: Antwort zuerst, kurz
    public static final String ZWISCHENSPEICHERN = Sprache.t("Zwischenspeichern", "Save draft");
    public static final String NICHT_SPEICHERN = Sprache.t("Nicht speichern", "Don't save");
    public static final String ZURUECK = Sprache.t("Zurück", "Back");

    // Option "Automatisch zwischenspeichern": die grüne Meldung und die rote, wenn das stille Speichern nicht ging
    public static final String AUTO_GESPEICHERT = Sprache.t("Automatisch zwischengespeichert", "Draft saved automatically");
    public static final String AUTO_FEHLER = Sprache.t("Automatisch speichern war nicht möglich. Prüfe die Eingaben.", "Auto-save was not possible. Check your entries.");

    // Beim Öffnen eines Ablaufs mit vorhandenem Entwurf
    public static final String FORTSETZEN_TITEL = Sprache.t("Weiter machen, wo du zuletzt aufgehört hast?", "Continue where you left off?");
    public static final String WEITERMACHEN = Sprache.t("Weitermachen", "Continue");
    public static final String LOESCHEN_NEU = Sprache.t("Löschen und neu beginnen", "Delete and start over");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");

    public static final String IMPORT_BESCHREIBUNG = Sprache.t("Module-Import (Stine)", "Module import (Stine)");

    // Zweiter Entwurf für dasselbe Semester
    public static final String ERSETZEN_TITEL = Sprache.t("Entwurf ersetzen?", "Replace draft?");
    public static final String ERSETZEN_TEXT = Sprache.t("Für dieses Semester gibt es schon einen.", "There is already one for this semester.");
    public static final String ERSETZEN = Sprache.t("Ersetzen", "Replace");
    public static final String BEHALTEN = Sprache.t("Behalten", "Keep");

    // Entwurf in der Liste der Lernpläne
    public static final String UNVOLLSTAENDIG = Sprache.t("Unvollständig", "Incomplete");
    public static final String NOCH_NICHT_FERTIG = Sprache.t("Der Plan ist noch nicht fertig.", "The plan is not finished yet.");
    public static final String LOESCHEN_JA = Sprache.t("Löschen", "Delete");
    public static final String GELOESCHT = Sprache.t("Der Entwurf wurde gelöscht.", "The draft was deleted.");

    /** Runde 13c: die Frage ist der Titel. */
    public static String loeschenTitel(String name) {
        return Sprache.englisch() ? "Delete draft “" + name + "”?" : "Entwurf „" + name + "“ löschen?";
    }

    public static final String LOESCHEN_TEXT = Sprache.t("Das lässt sich nicht rückgängig machen.", "This can't be undone.");

    public static String semesterplanLoeschenTitel(String name) {
        return Sprache.englisch() ? "Delete semester plan “" + name + "”?" : "Semesterplan „" + name + "“ löschen?";
    }

    public static final String SEMESTERPLAN_LOESCHEN_TEXT = Sprache.t("Ist er aktiv, verschwinden seine Termine aus dem Kalender. Prüfungsversuche bleiben.",
            "If it is active, its events disappear from the calendar. Exam attempts are kept.");

    /** "Schritt 2 von 3". */
    public static String schrittText(int schrittAbNull, int gesamt) {
        return Sprache.englisch() ? "Step " + (schrittAbNull + 1) + " of " + gesamt : "Schritt " + (schrittAbNull + 1) + " von " + gesamt;
    }

    /** "Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern." */
    public static String statusText(int schrittAbNull, int gesamt, LocalDate zuletzt, LocalDate heute) {
        return UNVOLLSTAENDIG + ", " + schrittText(schrittAbNull, gesamt) + Sprache.t(", zuletzt bearbeitet ", ", last edited ") + zeit(zuletzt, heute) + ".";
    }

    private EntwurfText() {
    }

    /** "heute", "gestern", "vor 3 Tagen". */
    public static String zeit(LocalDate zuletzt, LocalDate heute) {
        long tage = Math.max(0, ChronoUnit.DAYS.between(zuletzt, heute));
        if (Sprache.englisch()) {
            return tage == 0 ? "today" : tage == 1 ? "yesterday" : tage + " days ago";
        }
        return tage == 0 ? "heute" : tage == 1 ? "gestern" : "vor " + tage + " Tagen";
    }

    /** "Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern." */
    public static String fortsetzenText(String beschreibung, int schrittAbNull, int gesamt, LocalDate zuletzt, LocalDate heute) {
        return beschreibung + ", " + schrittText(schrittAbNull, gesamt) + Sprache.t(", zuletzt bearbeitet ", ", last edited ") + zeit(zuletzt, heute) + ".";
    }
}
