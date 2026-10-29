package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Alle Texte der Entwürfe an einer Stelle (rein). */
public final class EntwurfText {

    public static final String UNLESBAR = "Der Entwurf konnte nicht geladen werden. Du beginnst neu.";

    // Beim Verlassen eines Ablaufs mit Änderungen
    public static final String ZWISCHEN_TITEL = "Zwischenspeichern?";
    public static final String ZWISCHEN_TEXT = "Möchtest du deinen Stand speichern, um später weiterzumachen?";
    public static final String ZWISCHENSPEICHERN = "Zwischenspeichern";
    public static final String NICHT_SPEICHERN = "Nicht speichern";
    public static final String ZURUECK = "Zurück";

    // Beim Öffnen eines Ablaufs mit vorhandenem Entwurf
    public static final String FORTSETZEN_TITEL = "Weiter machen, wo du zuletzt aufgehört hast?";
    public static final String WEITERMACHEN = "Weitermachen";
    public static final String LOESCHEN_NEU = "Löschen und neu beginnen";
    public static final String ABBRECHEN = "Abbrechen";

    public static final String IMPORT_BESCHREIBUNG = "Stine-Import";
    public static final String LERNPLAN_ZEILE = "Du hast einen Lernplan begonnen. ";
    public static final String LERNPLAN_WEITER = "Weitermachen";

    private EntwurfText() {
    }

    /** "heute", "gestern", "vor 3 Tagen". */
    public static String zeit(LocalDate zuletzt, LocalDate heute) {
        long tage = Math.max(0, ChronoUnit.DAYS.between(zuletzt, heute));
        return tage == 0 ? "heute" : tage == 1 ? "gestern" : "vor " + tage + " Tagen";
    }

    /** "Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern." */
    public static String fortsetzenText(String beschreibung, int schrittAbNull, int gesamt, LocalDate zuletzt, LocalDate heute) {
        return beschreibung + ", Schritt " + (schrittAbNull + 1) + " von " + gesamt + ", zuletzt bearbeitet " + zeit(zuletzt, heute) + ".";
    }
}
