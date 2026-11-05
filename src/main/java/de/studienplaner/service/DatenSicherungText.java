package de.studienplaner.service;

import java.util.Optional;

/** Texte zur Datensicherung beim Start (kurz und ohne Fachwörter). */
public final class DatenSicherungText {

    private DatenSicherungText() {
    }

    /** Als WARNUNG im Statusband, wenn die Kopie nicht geklappt hat. */
    public static final String KOPIERFEHLER = "Die Sicherung der Daten beim Start hat nicht geklappt. Die App läuft trotzdem.";

    /** Die Meldung zum Ergebnis; leer, wenn es nichts zu sagen gibt (erstellt, übersprungen, erste Installation). */
    public static Optional<String> meldung(DatenSicherung.Ergebnis ergebnis) {
        return ergebnis.status() == DatenSicherung.Status.FEHLER ? Optional.of(KOPIERFEHLER) : Optional.empty();
    }
}
