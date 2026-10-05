package de.studienplaner.service;

/**
 * Wie dringend die Oberfläche vor dem nächsten Prüfungsversuch warnen soll.
 */
public enum Warnstufe {
    // Es bleiben noch mindestens zwei Versuche.
    KEINE,
    // Der nächste Versuch ist der letzte zulässige.
    LETZTER_VERSUCH,
    // Alle Versuche sind verbraucht, das Modul kann nicht mehr bestanden werden.
    AUFGEBRAUCHT
}
